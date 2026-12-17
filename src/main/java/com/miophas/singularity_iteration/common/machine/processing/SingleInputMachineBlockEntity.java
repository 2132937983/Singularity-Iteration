package com.miophas.singularity_iteration.common.machine.processing;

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
            long capacity, long maxReceive, long maxExtract, int duration, SlotLayout layout,
            long energyPerTick, CableTier tier) {
        super(pos, state, type, capacity, maxReceive, maxExtract, duration, layout, energyPerTick, tier);
    }

    /** The recipe step of this machine; one instance per block entity (it holds the recipe memo). */
    protected abstract SingleInputRecipe<R> recipeLogic();

    /** The operation for the current input, if there is a recipe with a result. */
    protected final Optional<SingleInputRecipe.Operation<R>> currentOperation() {
        return recipeLogic().operation(level, itemHandler);
    }

    /** Called after {@code count} operations of {@code operation} were settled (for experience and the like). */
    protected void onOperationsFinished(SingleInputRecipe.Operation<R> operation, int count) {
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
        if (!canWorkRedstone()) return ProcessStatus.REDSTONE_OFF;
        int blocker = recipeLogic().blocker(level, itemHandler);
        return blocker != SingleInputRecipe.READY ? blocker : readyStatus();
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
}
