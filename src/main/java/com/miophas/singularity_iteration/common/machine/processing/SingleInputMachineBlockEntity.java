package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import java.util.List;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import net.minecraft.world.level.Level;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractStandardMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.item.crafting.Recipe;

/**
 * 0.1.11.372 (architecture audit P3): a standard machine that turns one input stack into one output stack through a
 * {@link SingleInputRecipe}. It owns "can work", the work step, the parallel settlement, the recipe id for work cycle
 * upgrades and the screen status, so the six pilot machines only say which recipe they use and what is special about
 * them (heat, rotor speed, accumulator).
 *
 * @param <R> the recipe value type
 */
public abstract class SingleInputMachineBlockEntity<R extends Recipe<?>> extends AbstractStandardMachineBlockEntity {
    protected SingleInputMachineBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
            long capacity, long maxReceive, int duration, SlotLayout layout,
            long energyPerTick, CableTier tier) {
        super(pos, state, type, capacity, maxReceive, 0, duration, layout, energyPerTick, tier);
    }

    /** The recipe step of this machine; one instance per block entity (it holds the recipe memo). */
    protected abstract SingleInputRecipe<R> recipeLogic();

    /** The operation for the current input, if there is a recipe with a result. */
    protected final Optional<SingleInputRecipe.Operation<R>> currentOperation() {
        return level == null ? Optional.empty() : recipeLogic().operation(level, itemHandler);
    }

    /** Called after {@code count} operations of {@code operation} were settled (for experience and the like). */
    protected void onOperationsFinished(SingleInputRecipe.Operation<R> operation, int count) {
    }

    /** The recipe of the current input, or null. */
    public final @Nullable R currentRecipe() {
        return currentOperation().map(operation -> operation.recipe().value()).orElse(null);
    }

    /** The input slot takes what a recipe takes; a recipe that needs several items accepts fewer while they are put in. */
    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slotLayout.isType(slot, SlotType.INPUT) ? recipeLogic().accepts(level, stack) : acceptsCommonSlot(slot, stack);
    }

    @Override
    protected boolean hasValidRecipe() {
        return recipeLogic().accepts(level, getInputItem());
    }

    /** 0.1.11.415: the server tick of these machines: work, what is special ({@link #afterWork}), the lamp. */
    public static void tick(Level level, BlockPos pos, BlockState state, SingleInputMachineBlockEntity<?> machine) {
        if (level.isClientSide()) return;
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, machine);
        machine.afterWork();
        machine.syncLit(level, pos, state, StandardMachineBlock.LIT);   // 0.1.10.38: off after LIT_OFF_DELAY idle ticks
    }

    /** Once a tick, after the work (heat, rotor, accumulator). */
    protected void afterWork() {
    }

    /**
     * 0.1.11.108: the stock buffer plus {@code hardest} EU, the hardest common operation, at the current overclock: it does
     * not change (and lose stored energy) with the input. 0.1.11.286: or one tick of parallel operations; 0.1.11.294: no
     * larger past one operation a tick.
     */
    protected final long capacityFor(double hardest) {
        double perOperation = frozenOperationEnergy(hardest * upgradeStats.getEnergyUsageMultiplier() * upgradeStats.getProcessTimeMultiplier());
        return baseCapacity + upgradeStats.getEnergyStorageCount() * MachineUpgradeStats.ENERGY_STORAGE_BONUS
            + Math.max((long) Math.ceil(perOperation), parallelBufferExtra());
    }

    @Override
    protected boolean canWork() {
        return hasEnoughEnergy() && recipeLogic().ready(level, itemHandler);
    }

    @Override
    protected void doWork() {
        if (!consumeEnergy()) { stopWork(); return; }
        isWorking = true;
        if (currentOperation().isEmpty()) { stopWork(); return; }
        if (progress >= maxProgress) {
            var done = recipeLogic().finishOne(level, itemHandler);
            if (done.isEmpty()) { stopWork(); return; }
            onOperationsFinished(done.get(), 1);
            finishWork();
            if (canWork()) isWorking = true;
        }
    }

    /** 0.1.11.286: a parallel tick in one step: one recipe lookup, the inputs taken and the outputs put once. */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        var operation = currentOperation();
        if (operation.isEmpty()) return 0;
        var logic = recipeLogic();
        int n = settleBatch(operations, energyPerOperation, logic.inputSlot(), operation.get().consumed(),
            logic.outputSlots(), operation.get().results());
        if (n > 0) onOperationsFinished(operation.get(), n);
        return n;
    }

    /** 0.1.11.2: the id of the recipe of the current input (for work cycle upgrades). */
    @Override
    protected @Nullable ResourceLocation currentRecipeId() {
        return currentOperation().map(operation -> operation.recipe().id()).orElse(null);
    }

    /** Why the machine runs or stands, a {@link ProcessStatus} code for the screen. */
    public int processStatus() {
        if (level == null) return ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return ProcessStatus.stopped(this);
        int blocker = recipeLogic().blocker(level, itemHandler);
        return blocker != SingleInputRecipe.READY ? blocker : readyStatus();
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        MachineProblem items = recipeLogic().problem(level, itemHandler);
        if (items != null) out.add(items);
    }

    /**
     * The status when input, recipe and output room are all there. 0.1.11.174: idle with everything ready means it
     * starts on the next tick; "not enough power" only when it is short.
     */
    protected int readyStatus() {
        if (isWorking()) return ProcessStatus.RUNNING;
        return hasEnoughEnergy() ? ProcessStatus.RUNNING : ProcessStatus.NO_POWER;
    }

    /** The result of the current input (a copy), or empty; for the screen. */
    public ItemStack getResultItem() {
        return currentOperation().map(operation -> operation.result().copy()).orElse(ItemStack.EMPTY);
    }

    public final int inputSlot() {
        return recipeLogic().inputSlot();
    }

    public final int outputSlot() {
        return recipeLogic().outputSlot();
    }

    public ItemStack getInputItem() {
        return itemHandler.getStackInSlot(inputSlot());
    }

    public ItemStack getOutputItem() {
        return itemHandler.getStackInSlot(outputSlot());
    }

    /** 0.1.11.456: what is seen in its window. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (isWorking()) currentOperation().ifPresent(next -> showWork(out, getInputItem(), next.consumed(), next.result()));
    }
}
