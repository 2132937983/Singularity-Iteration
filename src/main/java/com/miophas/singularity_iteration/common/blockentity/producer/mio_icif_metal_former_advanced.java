package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.menu.producer.MetalFormerAdvancedMenu;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.GenericMachineBlockEntity;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.machine.ISlotLayout;
import com.miophas.singularity_iteration.core.api.machine.ISlotType;
import com.miophas.singularity_iteration.core.api.machine.builder.IElectricMachineBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeAPI;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import com.miophas.singularity_iteration.common.block.BlockStateMirror;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former_advanced;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import java.util.List;

@SuppressWarnings("null")
public class mio_icif_metal_former_advanced extends GenericMachineBlockEntity implements BlockStateMirror {

    public static final long DEFAULT_CAPACITY = 1000L;
    public static final long DEFAULT_MAX_RECEIVE = 128L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_WORK_TIME = 24;
    public static final long DEFAULT_ENERGY_PER_TICK = 50L;

    private static IMachineBuilderAPI.MachineConfiguration CACHED_CONFIGURATION;
    private static ISlotLayout CACHED_LAYOUT;
    private static ICableTier CACHED_TIER;

    private final int inputSlot;
    private final int batterySlot;
    private final int outputSlot;

    private IMachineAPI.MetalFormerMode currentMode = IMachineAPI.MetalFormerMode.ROLLING;

    public mio_icif_metal_former_advanced(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.METAL_FORMER_ADVANCED_ENTITY_TYPE.get());
    }

    public mio_icif_metal_former_advanced(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            getOrCreateLayout(),
            DEFAULT_ENERGY_PER_TICK,
            getOrCreateTier());
        ISlotLayout layout = getOrCreateLayout();
        this.inputSlot = layout.getInputSlots()[0];
        this.batterySlot = layout.getBatterySlots()[0];
        this.outputSlot = layout.getOutputSlots()[0];
        setConfiguration(getOrCreateConfiguration());
    }

    public static ISlotLayout getOrCreateLayout() {
        if (CACHED_LAYOUT == null) {
            CACHED_LAYOUT = MioIcifAPI.instance().getMachineBuilderAPI()
                .createStandardLayout(1, 1, true, 4);
        }
        return CACHED_LAYOUT;
    }

    public static ICableTier getOrCreateTier() {
        if (CACHED_TIER == null) {
            CACHED_TIER = MioIcifAPI.instance().getEnergyNetAPI().getCableTier("mv");
        }
        return CACHED_TIER;
    }

    public static IMachineBuilderAPI.MachineConfiguration getOrCreateConfiguration() {
        if (CACHED_CONFIGURATION == null) {
            CACHED_CONFIGURATION = buildMachineDefinition();
        }
        return CACHED_CONFIGURATION;
    }

    private static IMachineBuilderAPI.MachineConfiguration buildMachineDefinition() {
        IElectricMachineBuilder builder = MioIcifAPI.instance().getMachineBuilderAPI()
            .createElectricMachineBuilder()
            .setName("metal_former_advanced")
            .setTranslationKey("container.mio_icif.metal_former_advanced")
            .setEnergyCapacity(DEFAULT_CAPACITY)
            .setMaxReceive(DEFAULT_MAX_RECEIVE)
            .setMaxExtract(DEFAULT_MAX_EXTRACT)
            .setEnergyPerTick(DEFAULT_ENERGY_PER_TICK)
            .setProcessTime(DEFAULT_WORK_TIME)
            .setCableTier(getOrCreateTier())
            .useStandardLayout(1, 1, true, 4)
            .setSupportsUpgrades(true)
            .setMachineType(IMachineAPI.MachineType.METAL_FORMER)
            .withEntityType(mio_icif_block_entities.METAL_FORMER_ADVANCED_ENTITY_TYPE.get());

        builder.buildAndRegister("mio_icif");
        return builder.getConfiguration();
    }



    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        ISlotType type = getOrCreateLayout().getType(slot);
        if (type.isInput()) return isValidMetalFormerInput(stack);
        if (type.isBattery()) return isBattery(stack);
        if (type.isOutput()) return false;
        if (type.isUpgrade()) return getItemAPI().isUpgrade(stack);
        return false;
    }

    private boolean isValidMetalFormerInput(ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (isBattery(stack)) return false;
        if (getItemAPI().isUpgrade(stack)) return false;
        if (level == null) return true;

        // 0.1.11.300: the same shared check as the metal former (the recipe API only tests a recipe's first ingredient)
        return mio_icif_metal_former.formable(level, stack);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{inputSlot, batterySlot, outputSlot};
    }

    @Override
    protected boolean canWork() {
        return getEffectiveEnergyPerTick() > 0 && (progress >= maxProgress || hasEnoughEnergy())
            && prepareOperation().isPresent();
    }

    private Optional<RecipeSlots.Prepared> prepareOperation() {
        var recipe = findRecipeForMode();
        if (recipe.isEmpty()) return Optional.empty();
        var api = MioIcifAPI.instance().getRecipeAPI();
        return RecipeSlots.prepare(itemHandler, inputSlot, api.getRecipeIngredientCount(recipe.get()),
            new int[]{outputSlot}, List.of(api.getRecipeOutput(recipe.get())));
    }

    @Override
    protected boolean shouldResetProgress() {
        ItemStack input = itemHandler.getStackInSlot(inputSlot);
        if (input.isEmpty()) return true;
        return findRecipeForMode().isEmpty();
    }

    private Optional<? extends RecipeHolder<?>> findRecipeForMode() {
        if (level == null) return Optional.empty();
        ItemStack input = itemHandler.getStackInSlot(inputSlot);
        if (input.isEmpty()) return Optional.empty();

        IRecipeAPI recipeAPI = MioIcifAPI.instance().getRecipeAPI();
        return switch (currentMode) {
            case ROLLING -> recipeAPI.findRollingRecipe(input, level);
            case CUTTING -> recipeAPI.findCuttingRecipe(input, level);
            case EXTRUDING -> recipeAPI.findExtrudingRecipe(input, level);
        };
    }







    // ---- 0.1.11.115 (processing overhaul M8): the recipe's time, five times faster ----

    /** The advanced former runs a recipe in a fifth of its time at its own 50 EU/t (120 ticks: 24). */
    public static final int SPEED_FACTOR = 5;

    /** Ticks of the current recipe: ⌈recipe time ÷ 5⌉ (24 without a recipe). */
    public int recipeTicks() {
        return findRecipeForMode().isEmpty() ? DEFAULT_WORK_TIME : Math.max(1, (getRecipeProcessingTime() + SPEED_FACTOR - 1) / SPEED_FACTOR);
    }

    @Override
    protected void updateProcessingParameters() {
        int target = cycleScaledTicks(recipeTicks());
        if (maxProgress != target) {
            maxProgress = target;
            if (progress > maxProgress) progress = maxProgress;
        }
    }

    /** The usual recipe of the metal former in a fifth of its time, at a fixed power ({@link #recipeTicks}). */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        int ticks = (mio_icif_metal_former.DEFAULT_WORK_TIME + SPEED_FACTOR - 1) / SPEED_FACTOR;
        out.main("spec.mio_icif.time", ticks, SpecSheet.Unit.TICKS, SpecSheet.Sense.BY_RECIPE);
        out.detail("spec.mio_icif.per_operation", (double) energyPerTick * ticks, SpecSheet.Unit.EU, SpecSheet.Sense.BY_RECIPE);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        mio_icif_metal_former.formerMode(out, currentMode.getId(), i -> setMetalFormerMode(IMachineAPI.MetalFormerMode.fromId(i)));
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (itemHandler.getStackInSlot(inputSlot).isEmpty()) { out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(inputSlot)); return; }
        var recipe = findRecipeForMode();
        if (recipe.isEmpty()) { out.add(Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, inputSlot)); return; }
        int need = MioIcifAPI.instance().getRecipeAPI().getRecipeIngredientCount(recipe.get());
        if (itemHandler.getStackInSlot(inputSlot).getCount() < need) out.add(Explain.tooFew(itemHandler, inputSlot, need));
        else if (prepareOperation().isEmpty()) out.add(Explain.outputFull(itemHandler, outputSlot));
    }

    /** 0.1.11.115: why the metal former runs or stands (a {@link com.miophas.singularity_iteration.common.processing.ProcessStatus} code). */
    public int processStatus() {
        if (level == null) return ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return ProcessStatus.stopped(this);
        if (itemHandler.getStackInSlot(inputSlot).isEmpty()) return ProcessStatus.NO_INPUT;
        if (findRecipeForMode().isEmpty()) return ProcessStatus.NO_RECIPE;
        if (prepareOperation().isEmpty()) return ProcessStatus.OUTPUT_FULL;
        if (isWorking()) return ProcessStatus.RUNNING;
        // 0.1.11.174: idle with everything ready means it starts on the next tick; "not enough power" only when it is short
        return hasEnoughEnergy() ? ProcessStatus.RUNNING : ProcessStatus.NO_POWER;
    }

    @Override
    protected void doWork() {
        updateProcessingParameters();   // 0.1.11.115: the length follows the current recipe and mode
        if (prepareOperation().isEmpty()) { stopWork(); return; }
        if (progress < maxProgress) {
            if (getEffectiveEnergyPerTick() <= 0 || !hasEnoughEnergy() || !consumeEnergy()) { stopWork(); return; }
            advanceProgress();
        }
        isWorking = true;
        if (progress >= maxProgress) finishProcessing();
    }

    @Override
    protected void updateProgress() { /* doWork owns the paid increment. */ }

    /** 0.1.11.361: past one forming a tick it forms several in the same tick, as the metal former does. */
    @Override
    protected boolean parallelCapable() {
        return true;
    }

    /** 0.1.11.361: the batch of one tick in one step: one recipe lookup (for the mode), take N, put N, one payment. */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        updateProcessingParameters();   // the length follows the current recipe and mode, as in doWork
        var recipe = findRecipeForMode();
        if (recipe.isEmpty()) return 0;
        var api = MioIcifAPI.instance().getRecipeAPI();
        int count = api.getRecipeIngredientCount(recipe.get());
        ItemStack result = api.getRecipeOutput(recipe.get());
        if (count <= 0 || result.isEmpty()) return 0;
        return settleBatch(operations, energyPerOperation, inputSlot, count, new int[]{outputSlot}, List.of(result));
    }

    private void finishProcessing() {
        var operation = prepareOperation();
        if (operation.isEmpty()) { stopWork(); return; }
        int completed = progress;
        progress = 0;
        if (!operation.get().commit()) { progress = completed; stopWork(); return; }
        finishWork();
        // 0.1.11.174: goes on at once when it can, as the compressor does: it stood still for a tick after each operation
        // (the screen read "not enough power" then, and the advanced metal former seemed to switch off once per item)
        if (canWork()) isWorking = true;
        setChanged();
    }

    public int getRecipeProcessingTime() {
        Optional<? extends RecipeHolder<?>> recipe = findRecipeForMode();
        if (recipe.isEmpty()) return DEFAULT_WORK_TIME;
        return MioIcifAPI.instance().getRecipeAPI().getRecipeProcessTime(recipe.get());
    }

    public long getRecipeEnergyPerTick() {
        Optional<? extends RecipeHolder<?>> recipe = findRecipeForMode();
        if (recipe.isEmpty()) return DEFAULT_ENERGY_PER_TICK;
        return MioIcifAPI.instance().getRecipeAPI().getRecipeEnergyPerTick(recipe.get());
    }

    @Override
    public IMachineAPI.MetalFormerMode getMetalFormerMode() {
        return currentMode;
    }

    @Override
    public void setMetalFormerMode(IMachineAPI.MetalFormerMode mode) {
        if (mode == null || mode == currentMode) return;
        stopWork();
        this.currentMode = mode;
        this.progress = 0;
        setLit(isWorking());
        mirrorToBlockState();   // the advanced former never showed its mode on the block before
        setChanged();
    }

    @Override
    public void mirrorToBlockState() {
        var prop = mio_icif_block_metal_former_advanced.MODE;
        if (level == null || level.isClientSide || !getBlockState().hasProperty(prop)) return;
        var want = mio_icif_block_metal_former_advanced.MetalFormerMode.valueOf(currentMode.name());
        if (getBlockState().getValue(prop) != want) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(prop, want));
    }

    public void setMode(IMachineAPI.MetalFormerMode mode) {
        setMetalFormerMode(mode);
    }

    public IMachineAPI.MetalFormerMode getMode() {
        return getMetalFormerMode();
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        currentMode = IMachineAPI.MetalFormerMode.fromId(s.io("Mode", currentMode.getId()));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_metal_former_advanced blockEntity) {
        if (level.isClientSide()) return;
        if (blockEntity instanceof IProducerBlock producer) {
            producer.serverTick();
        }
        blockEntity.syncLit();   // 0.1.11.361: off 20 ticks after the work
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.metal_former_advanced");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MetalFormerAdvancedMenu(containerId, playerInventory, this);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return getSlotsForDirection(side);
    }

    /** 0.1.11.448: rolling, cutting or extruding, too. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.variant(getMode().ordinal());
        var recipe = isWorking() ? findRecipeForMode() : Optional.<RecipeHolder<?>>empty();   // 0.1.11.456
        var api = MioIcifAPI.instance().getRecipeAPI();
        recipe.ifPresent(r -> showWork(out, itemHandler.getStackInSlot(inputSlot), api.getRecipeIngredientCount(r), api.getRecipeOutput(r)));
    }

    /** 0.1.11.455: a short supply slows it down instead of stopping it, and running on adds work. */
    @Override
    protected boolean followsSupply() { return true; }
}
