// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.canner;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import net.minecraft.network.chat.Component;
import java.util.Locale;
import com.miophas.singularity_iteration.common.recipe.canner.canning.DynamicCanningRecipe;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.item.build.CFSprayerItem;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipe;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.fluid.ISeparateFluidPorts;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeProcessingInfo;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * The canner: four modes ({@link CannerMode}), two slots to take from, one to give to, a tank for each side. It looks for the
 * recipe of its mode, which gives the time and the power, and works while there is a {@link CannerOperation} that fits;
 * emptying and filling need no recipe and take the machine's own values.
 */
@SuppressWarnings("null")
public final class CannerBlockEntity extends AbstractProcessingMachineBlockEntity implements ISeparateFluidPorts, BlockEntityCapabilities.FluidOwner {
    public static final int INPUT_SLOT = 0, OUTPUT_SLOT = 1, MATERIAL_SLOT = 2, BATTERY_SLOT = 3, UPGRADE_SLOT_START = 4, SLOT_COUNT = 10;
    /** The last two slots have no use; they stay so that saved machines keep their items. */
    private static final SlotLayout LAYOUT = SlotLayout.builder().input(1).output(1).extra(1).battery().upgrade(4).fluidInput(1).fluidOutput(1).build();
    private static final int[] INPUT_SLOTS = {INPUT_SLOT, MATERIAL_SLOT}, OUTPUT_SLOTS = {OUTPUT_SLOT}, TOP_SLOTS = {INPUT_SLOT},
        SIDE_SLOTS = {INPUT_SLOT, OUTPUT_SLOT, MATERIAL_SLOT, BATTERY_SLOT};

    /** The stock operation: 100 ticks at 4 EU/t (200 before 0.1.11.455). */
    public static final int DEFAULT_WORK_TIME = 100;
    public static final long DEFAULT_ENERGY_PER_TICK = 4L;
    public static final long DEFAULT_CAPACITY = 800L, DEFAULT_MAX_RECEIVE = 32L;
    public static final int FLUID_CAPACITY = 8000;

    private final FluidTank inputTank = tank(), outputTank = tank();
    private final IFluidHandler tanks = FluidTankGroup.inputOutput(inputTank, outputTank);
    private final CannerRecipes recipes = new CannerRecipes();
    private CannerMode mode = CannerMode.CANNING;

    /** The recipe of this tick, its time and its power. */
    private @Nullable RecipeHolder<?> recipe;
    private int recipeTicks = DEFAULT_WORK_TIME;
    private long recipePower = DEFAULT_ENERGY_PER_TICK;

    public CannerBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.CANNER_ELC_ENTITY_TYPE.get(), DEFAULT_CAPACITY, DEFAULT_MAX_RECEIVE, 0, DEFAULT_WORK_TIME, LAYOUT,
            DEFAULT_ENERGY_PER_TICK, CableTier.LV);
    }

    /** The block state waits for the end of the tick, when all tanks and slots have changed. */
    private FluidTank tank() {
        return new FluidTank(FLUID_CAPACITY) {
            @Override
            protected void onContentsChanged() {
                setChanged();
                ContainerToTank.markUnsaved(CannerBlockEntity.this);
            }
        };
    }

    // ------------------------------------------------------------------ slots

    private ItemStack in(int slot) { return itemHandler.getStackInSlot(slot); }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT_SLOT -> CannerRecipes.acceptsInput(level, mode, stack);
            case MATERIAL_SLOT -> CannerRecipes.acceptsMaterial(level, mode, in(INPUT_SLOT), stack);
            default -> acceptsCommonSlot(slot, stack);
        };
    }

    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        // 0.1.11.446: not the upgrade slots, as in the other machines
        return (slot == INPUT_SLOT || slot == MATERIAL_SLOT || slot == BATTERY_SLOT) && isItemValidForSlot(slot, stack);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return side == Direction.UP ? TOP_SLOTS : side == Direction.DOWN ? OUTPUT_SLOTS : SIDE_SLOTS;
    }

    @Override
    protected int[] getInputSlots() { return INPUT_SLOTS; }

    // ------------------------------------------------------------------ work

    private @Nullable RecipeHolder<?> findRecipe() {
        if (level == null) return null;
        return switch (mode) {
            case CANNING -> recipes.canning(level, in(INPUT_SLOT), in(MATERIAL_SLOT));
            case MIX -> recipes.mixing(level, inputTank.getFluid(), in(MATERIAL_SLOT));
            case EMPTY_TO_TANK, FILL_FROM_TANK -> null;
        };
    }

    /** What the machine would do now, or null when something is missing or has no room. */
    private @Nullable CannerOperation operation(@Nullable RecipeHolder<?> recipe) {
        CannerOperation next = plan(recipe);
        return next != null && next.fits(in(OUTPUT_SLOT), inputTank, outputTank) ? next : null;
    }

    /** What the containers and the material in the slots give, also when there is no room for it. */
    private @Nullable CannerOperation plan(@Nullable RecipeHolder<?> recipe) {
        ItemStack container = in(INPUT_SLOT), material = in(MATERIAL_SLOT);
        return switch (mode) {
            case CANNING -> recipe == null ? null : CannerOperation.canning(recipe.value(), recipes.input(container, material), level.registryAccess());
            case EMPTY_TO_TANK -> CannerOperation.emptying(container);
            case FILL_FROM_TANK -> CannerOperation.filling(container, inputTank.getFluid());
            case MIX -> material.getItem() instanceof CFSprayerItem sprayer ? CannerOperation.refilling(sprayer, material, inputTank.getFluid())
                : recipe != null && recipe.value() instanceof MixRecipe mix ? CannerOperation.mixing(mix, container) : null;
        };
    }

    @Override
    protected boolean hasValidRecipe() {
        return mode == CannerMode.EMPTY_TO_TANK || mode == CannerMode.FILL_FROM_TANK || findRecipe() != null;
    }

    @Override
    protected boolean canWork() {
        use(findRecipe());
        return hasEnoughEnergy() && operation(recipe) != null;
    }

    /** Takes the time and the power of {@code next}. Another recipe starts from the beginning. */
    private void use(@Nullable RecipeHolder<?> next) {
        if (next != recipe) {
            recipe = next;
            progress = 0;
        }
        IRecipeProcessingInfo info = next != null && next.value() instanceof IRecipeProcessingInfo i ? i : null;
        recipeTicks = info == null ? DEFAULT_WORK_TIME : Math.max(1, info.getProcessingTime());
        recipePower = info == null ? DEFAULT_ENERGY_PER_TICK : Math.max(0L, info.getEnergyPerTick());
        updateProcessingParameters();
    }

    /** The recipe gives the time, not the base class; overclockers work through the progress of a tick. */
    @Override
    protected void updateProcessingParameters() {
        maxProgress = recipeTicks;
        progress = Math.min(progress, maxProgress);
    }

    @Override
    public long getEffectiveEnergyPerTick() { return upgradeStats.getEnergyPerTick(recipePower); }

    /** 0.1.11.286: past one operation a tick it runs several in the same tick (overclock parallel). */
    @Override
    protected boolean parallelCapable() { return true; }

    @Override
    protected void doWork() {
        if (!consumeEnergy()) {
            stopWork();
            return;
        }
        isWorking = true;
        if (progress < maxProgress) return;
        if (finish(operation(findRecipe()))) {
            finishWork();
            isWorking = canWork();
        } else {   // something changed since the question: start again, or it would pay for nothing at the end
            progress = 0;
            stopWork();
        }
    }

    /** 0.1.11.437: equal operations in one step; the default asked for the recipe and changed the slots up to 64 times a tick. */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        int done = 0, left = affordableOperations(operations, energyPerOperation);
        while (left > 0) {
            CannerOperation next = operation(recipe);
            if (next == null) break;
            int n = next.repeats(left, in(INPUT_SLOT), in(MATERIAL_SLOT), in(OUTPUT_SLOT), inputTank, outputTank);
            if (!finish(next.times(n))) break;
            payParallelOperations(n, energyPerOperation);
            countFinishedOperations(n);
            done += n;
            left -= n;
            if (findRecipe() != recipe) break;   // another recipe has another time and power: from the next tick on
        }
        return done;
    }

    private boolean finish(@Nullable CannerOperation done) {
        if (done == null || !done.commit(inputTank, outputTank, in(MATERIAL_SLOT))) return false;
        itemHandler.take(INPUT_SLOT, done.containers());
        itemHandler.take(MATERIAL_SLOT, done.materials());
        itemHandler.giveBack(OUTPUT_SLOT, done.made());
        // 0.1.11.437: each slot says that it changed; the pulling upgrade slept on while the canner used up its cans
        for (int slot : new int[] {INPUT_SLOT, MATERIAL_SLOT, OUTPUT_SLOT}) itemHandler.changed(slot);
        return true;
    }

    /** Why the canner runs or stands (a {@link ProcessStatus} code): the most urgent of {@link #explain}. */
    public int processStatus() {
        return isWorking ? ProcessStatus.RUNNING : ProcessStatus.of(problems());
    }

    /** The usual cost; a recipe can set its own. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.use", energyPerTick, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.BY_RECIPE);
        out.main("spec.mio_icif.time", baseMaxProgress, SpecSheet.Unit.TICKS, SpecSheet.Sense.BY_RECIPE);
        out.detail("spec.mio_icif.per_operation", (double) energyPerTick * baseMaxProgress, SpecSheet.Unit.EU, SpecSheet.Sense.BY_RECIPE);

        out.detail("spec.mio_icif.tank_in", FLUID_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
        out.detail("spec.mio_icif.tank_out", FLUID_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.choice("setting.mio_icif.canner_mode", getModeId(), CannerMode.CANNING.getId(), CannerMode.values().length, this::setMode,
            i -> Component.translatable("gui.mio_icif.canner.mode_" + CannerMode.fromId(i).name().toLowerCase(Locale.ROOT)));
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (level == null || isWorking) return;
        RecipeHolder<?> found = findRecipe();
        CannerOperation next = plan(found);
        if (next == null) { out.add(missing(found)); return; }
        if (next.fits(in(OUTPUT_SLOT), inputTank, outputTank)) return;
        if (!next.drained().isEmpty() && inputTank.getFluidAmount() < next.drained().getAmount())
            out.add(Explain.noFluid(next.drained().getHoverName(), inputTank.getFluidAmount(), next.drained().getAmount()));
        else if (!next.poured().isEmpty() && outputTank.fill(next.poured(), IFluidHandler.FluidAction.SIMULATE) < next.poured().getAmount())
            out.add(Explain.tankFull(outputTank));
        else out.add(Explain.outputFull(itemHandler, OUTPUT_SLOT));
    }

    /** What the mode needs and does not have. */
    private MachineProblem missing(@Nullable RecipeHolder<?> found) {
        ItemStack container = in(INPUT_SLOT), material = in(MATERIAL_SLOT);
        boolean fromTank = mode == CannerMode.FILL_FROM_TANK || mode == CannerMode.MIX;
        if (fromTank && inputTank.isEmpty()) return MachineProblem.of(MachineProblem.Cause.NO_FLUID);
        if (mode == CannerMode.MIX) {
            if (material.isEmpty()) return MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(MATERIAL_SLOT);
            return Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, MATERIAL_SLOT);
        }
        if (container.isEmpty()) return MachineProblem.of(MachineProblem.Cause.NO_CONTAINER).about(Explain.about(switch (mode) {
            case CANNING -> "can";
            case EMPTY_TO_TANK -> "full_container";
            default -> "empty_container";
        })).at(INPUT_SLOT);
        if (mode != CannerMode.CANNING) return Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, INPUT_SLOT);
        if (material.isEmpty()) return MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(MATERIAL_SLOT);
        if (found != null && found.value() instanceof DynamicCanningRecipe counted)
            return Explain.tooFew(itemHandler, INPUT_SLOT, counted.getRequiredCanCount(recipes.input(container, material)));
        return Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, MATERIAL_SLOT);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CannerBlockEntity canner) {
        if (level.isClientSide()) return;
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, canner);
        if (canner.isRemoved()) return;
        // once, after the work: also right for old saves and for the changes that no tank reports (set, swap, clear)
        BlockState now = canner.getBlockState(), next = now.setValue(CannerBlock.LIT, canner.isWorking())
            .setValue(CannerBlock.HAS_FLUID, !canner.inputTank.isEmpty() || !canner.outputTank.isEmpty());
        if (next != now) level.setBlock(pos, next, Block.UPDATE_CLIENTS);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("InputFluidTank", inputTank);
        s.tank("OutputFluidTank", outputTank);
        mode = CannerMode.fromId(s.io("Mode", mode.getId()));
    }

    // ------------------------------------------------------------------ the buttons of the screen

    public CannerMode getMode() { return mode; }

    public int getModeId() { return mode.getId(); }

    public void setMode(int id) {
        CannerMode next = CannerMode.fromId(id);
        if (next == mode) return;
        mode = next;
        setChanged();
    }

    public void nextMode() { setMode(mode.next().getId()); }

    /** Swaps the fluids of the two tanks; not during an operation, as in IC2. */
    public void swapFluids() {
        if (level == null || level.isClientSide() || isWorking || progress != 0) return;
        FluidStack left = inputTank.getFluid();
        inputTank.setFluid(outputTank.getFluid());
        outputTank.setFluid(left);
        setChanged();
    }

    public void clearFluidTank(boolean input) {
        FluidTank tank = input ? inputTank : outputTank;
        if (level == null || level.isClientSide() || tank.isEmpty()) return;
        // another fluid can come in before the next tick: it starts an operation of its own
        if (input && (mode == CannerMode.FILL_FROM_TANK || mode == CannerMode.MIX)) forceStopWork();
        tank.drain(tank.getFluidAmount(), IFluidHandler.FluidAction.EXECUTE);
    }

    // ------------------------------------------------------------------ fluids

    @Override
    public FluidTank getInputFluidTank() { return inputTank; }

    @Override
    public FluidTank getOutputFluidTank() { return outputTank; }

    public FluidStack getInputFluid() { return inputTank.getFluid(); }

    public FluidStack getOutputFluid() { return outputTank.getFluid(); }

    /** The registry number of the fluid for the screen, -1 for none. */
    public static int fluidId(FluidStack fluid) { return fluid.isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(fluid.getFluid()); }

    @Override
    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) { return tanks; }

    /** 0.1.11.455: a short supply slows it down instead of stopping it, and running on adds work. */
    @Override
    protected boolean followsSupply() { return true; }

    /** 0.1.11.456: what is seen in its window. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        boolean packs = mode == CannerMode.CANNING || mode == CannerMode.MIX;   // the other two only fill or empty the container
        if (isWorking()) showWork(out, in(packs ? MATERIAL_SLOT : INPUT_SLOT), 1, in(OUTPUT_SLOT));
        out.fluid(inputTank.getFluid());
    }
}
