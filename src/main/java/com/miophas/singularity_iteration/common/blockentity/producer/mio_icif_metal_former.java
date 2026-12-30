package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import java.util.Locale;
import java.util.function.IntConsumer;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import com.miophas.singularity_iteration.common.recipe.ItemRecipeKind;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.block.BlockStateMirror;
import com.miophas.singularity_iteration.common.menu.producer.MetalFormerMenu;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe;
import java.util.List;

/**
 * 金属成型机方块实体类
 * 支持三种加工模式：辊压/切割/挤压
 * 包含7个槽位：输入槽、电池槽、输出槽、4个升级件槽
 */
@SuppressWarnings("null")
public class mio_icif_metal_former extends AbstractProcessingMachineBlockEntity implements BlockStateMirror {
    /** The recipes of each mode, remembered for the current input: canWork() asks every tick and a search reads them all. */
    private final Map<MetalFormerMode, RecipeLookupCache<mio_icif_SingleItemRecipeInput, ItemRecipe>> recipes = new EnumMap<>(MetalFormerMode.class);

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .battery()
        .output(1)
        .upgrade(4)
        .build();

    // 槽位总数
    public static final int SLOT_COUNT = 7;
    // 输入槽索引
    public static final int INPUT_SLOT = 0;
    // 电池槽索引
    public static final int BATTERY_SLOT = 1;
    // 输出槽索引
    public static final int OUTPUT_SLOT = 2;
    // 升级件槽起始索引
    public static final int PLUGIN_SLOT_START = 3;
    // 升级件槽数量
    public static final int PLUGIN_SLOT_COUNT = 4;

    // 默认配置（对应 IC2 原版）
    public static final long DEFAULT_CAPACITY = 2000L;   // 10 EU/t × 200 ticks = 2000 EU
    public static final long DEFAULT_MAX_RECEIVE = 32L;  // LV级最大输入
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_WORK_TIME = 200; // 10秒（200 ticks）
    public static final long DEFAULT_ENERGY_PER_TICK = 10L; // 每tick耗电（10 EU），对应 IC2 原版

    // 加工模式枚举
    public enum MetalFormerMode {
        ROLLING(ItemRecipes.ROLLING),
        CUTTING(ItemRecipes.CUTTING),
        EXTRUDING(ItemRecipes.EXTRUDING);

        /** The recipes this mode runs. */
        final ItemRecipeKind<ItemRecipe> kind;

        MetalFormerMode(ItemRecipeKind<ItemRecipe> kind) { this.kind = kind; }
    }

    // 当前模式
    private MetalFormerMode currentMode = MetalFormerMode.ROLLING;

    /**
     * 用于 BlockEntityType.Builder 的构造函数
     */
    public mio_icif_metal_former(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.METAL_FORMER_ENTITY_TYPE.get());
    }

    public mio_icif_metal_former(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slot == INPUT_SLOT ? isValidMetalFormerInput(stack) : acceptsCommonSlot(slot, stack);
    }

    /**
     * 判断物品是否可以被金属成型机接受为输入
     * 物品必须被至少一种模式（辊压/切割/挤压）的配方匹配
     */
    private boolean isValidMetalFormerInput(ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (isBattery(stack)) return false;
        if (getItemAPI().isUpgrade(stack)) return false;

        if (level == null) return true;

        return formable(level, stack);
    }

    private static final Object FORMABLE = new Object();

    /**
     * 0.1.11.300: whether a rolling, cutting or extruding recipe takes {@code stack} (any count), shared by both metal formers
     * ({@link com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe}).
     */
    public static boolean formable(Level level, ItemStack stack) {
        return RecipeProbe.test(level, FORMABLE, stack, (l, s) -> Arrays.stream(MetalFormerMode.values()).anyMatch(mode ->
            l.getRecipeManager().getRecipeFor(mode.kind.type(), new mio_icif_SingleItemRecipeInput(s), l).isPresent()));
    }

    @Override
    protected boolean canWork() {
        // Check that the input slot is not empty.
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) {
            return false;
        }

        // Check that the machine has enough energy.
        if (getEffectiveEnergyPerTick() <= 0 || progress < maxProgress && !hasEnoughEnergy()) {
            return false;
        }

        // Check the recipe for the current mode.
        ItemRecipe recipe = currentRecipe();
        return recipe != null && hasRoom(recipe);
    }

    /**
     * 判断是否应该重置进度
     * 当输入槽为空或配方不匹配时重置，断电不保留进度
     */
    @Override
    protected boolean shouldResetProgress() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        // 输入槽为空，重置进度
        if (input.isEmpty()) {
            return true;
        }

        // 判断当前模式是否有匹配的配方
        return currentRecipe() == null;
    }

    /** The input has the items one operation takes and the output slot has room for what it makes. */
    private boolean hasRoom(ItemRecipe recipe) {
        return RecipeSlots.fits(itemHandler, INPUT_SLOT, recipe.getIngredientCount(), getOutputSlots(), List.of(recipe.getResult()));
    }

    @Override
    protected void doWork() {
        updateProcessingParameters();   // 0.1.11.117: the length follows the current recipe and mode
        if (progress < maxProgress && !consumeEnergy()) { stopWork(); return; }
        isWorking = true;
        if (inParallelBatch() && progress >= maxProgress) finishProcessing();   // 0.1.11.286: one whole operation
    }

    /** 0.1.11.286: past one operation a tick it runs several in the same tick (overclock parallel). */
    @Override
    protected boolean parallelCapable() {
        return true;
    }

    /**
     * 0.1.11.295: the batch of one tick in one step (one recipe lookup, the input taken and the output put once), as the
     * macerator does; one operation at a time looked the recipe up and copied the slots up to 64 times a tick.
     */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        ItemRecipe recipe = currentRecipe();
        if (recipe == null) return 0;
        return settleBatch(operations, energyPerOperation, INPUT_SLOT, recipe.getIngredientCount(), getOutputSlots(), List.of(recipe.getResult()));
    }

    /**
     * 更新工作进度 - 覆盖父类以使用配方相关的时间（超频时减少时间/增加频率）
     */
    @Override
    protected void updateProgress() {
        if (isWorking) {
            int recipeMaxProgress = maxProgress;   // 0.1.11.117: the field (was the recipe time beside a stale field)
            int progressPerTick = takeProgressStep();   // 0.1.11.111: exact 0.7^n
            if (progress < recipeMaxProgress) {
                progress = (int) Math.min(recipeMaxProgress, (long) progress + progressPerTick);
            }
            // 检查是否完成
            if (progress >= recipeMaxProgress) {
                finishProcessing();
            }
        }
    }

    /**
     * 完成加工
     */
    private void finishProcessing() {
        ItemRecipe recipe = currentRecipe();
        if (recipe == null) { stopWork(); return; }
        var operation = RecipeSlots.prepare(itemHandler, INPUT_SLOT, recipe.getIngredientCount(), getOutputSlots(), List.of(recipe.getResult()));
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

    /** The recipe of the current mode for the input, or null. */
    private @Nullable ItemRecipe currentRecipe() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (level == null || input.isEmpty()) return null;
        return recipes.computeIfAbsent(currentMode, mode -> RecipeLookupCache.of(mode.kind.type()))
            .findValue(level, new mio_icif_SingleItemRecipeInput(input));
    }

    /** The usual cost; a recipe can set its own. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.use", energyPerTick, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.BY_RECIPE);
        out.main("spec.mio_icif.time", baseMaxProgress, SpecSheet.Unit.TICKS, SpecSheet.Sense.BY_RECIPE);
        out.detail("spec.mio_icif.per_operation", (double) energyPerTick * baseMaxProgress, SpecSheet.Unit.EU, SpecSheet.Sense.BY_RECIPE);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        formerMode(out, currentMode.ordinal(), i -> setMode(MetalFormerMode.values()[i]));
    }

    /** The mode of both metal formers, in the order of {@link MetalFormerMode}. */
    static void formerMode(SettingSheet out, int now, IntConsumer set) {
        out.choice("setting.mio_icif.former_mode", now, 0, MetalFormerMode.values().length, set,
            i -> Component.translatable("gui.mio_icif.metal_former.mode_" + MetalFormerMode.values()[i].name().toLowerCase(Locale.ROOT)));
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (itemHandler.getStackInSlot(INPUT_SLOT).isEmpty()) { out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(INPUT_SLOT)); return; }
        ItemRecipe recipe = currentRecipe();
        if (recipe == null) out.add(Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, INPUT_SLOT));
        else if (itemHandler.getStackInSlot(INPUT_SLOT).getCount() < recipe.getIngredientCount()) out.add(Explain.tooFew(itemHandler, INPUT_SLOT, recipe.getIngredientCount()));
        else if (!hasRoom(recipe)) out.add(Explain.outputFull(itemHandler, getOutputSlots()));
    }

    /** 0.1.11.115: why the metal former runs or stands (a {@link com.miophas.singularity_iteration.common.processing.ProcessStatus} code). */
    public int processStatus() {
        if (level == null) return ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return ProcessStatus.stopped(this);
        if (itemHandler.getStackInSlot(INPUT_SLOT).isEmpty()) return ProcessStatus.NO_INPUT;
        ItemRecipe recipe = currentRecipe();
        if (recipe == null) return ProcessStatus.NO_RECIPE;
        if (!hasRoom(recipe)) return ProcessStatus.OUTPUT_FULL;
        if (isWorking()) return ProcessStatus.RUNNING;
        // 0.1.11.174: idle with everything ready means it starts on the next tick; "not enough power" only when it is short
        return hasEnoughEnergy() ? ProcessStatus.RUNNING : ProcessStatus.NO_POWER;
    }

    /**
     * 0.1.11.115 (processing overhaul M8): the recipe's power (10 EU/t for the recipes that give none, the machine's
     * stock power), at the overclock's energy multiplier. The time was already the recipe's.
     */
    @Override
    public long getEffectiveEnergyPerTick() {
        long base = super.getEffectiveEnergyPerTick();
        return Math.max(1, Math.round(base * (double) getRecipeEnergyPerTick() / DEFAULT_ENERGY_PER_TICK));
    }

    /**
     * 获取当前配方相关的处理时间
     */
    public int getRecipeProcessingTime() {
        ItemRecipe recipe = currentRecipe();
        return recipe != null ? recipe.getProcessingTime() : DEFAULT_WORK_TIME;
    }

    /**
     * 获取当前配方相关的每tick耗电量
     */
    public long getRecipeEnergyPerTick() {
        ItemRecipe recipe = currentRecipe();
        return recipe != null ? recipe.getEnergyPerTick() : DEFAULT_ENERGY_PER_TICK;
    }

    @Override
    public void mirrorToBlockState() {
        if (level == null || level.isClientSide || !getBlockState().hasProperty(mio_icif_block_metal_former.MODE)) return;
        var want = mio_icif_block_metal_former.MetalFormerMode.valueOf(currentMode.name());
        if (getBlockState().getValue(mio_icif_block_metal_former.MODE) != want)
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(mio_icif_block_metal_former.MODE, want));
    }

    /**
     * 设置加工模式
     */
    public void setMode(MetalFormerMode mode) {
        if (mode == null || mode == currentMode) return;
        stopWork();
        this.currentMode = mode;
        this.progress = 0;
        if (getLevel() != null && !getLevel().isClientSide) {
            getLevel().setBlockAndUpdate(getBlockPos(), getBlockState().setValue(mio_icif_block_metal_former.MODE,
                mio_icif_block_metal_former.MetalFormerMode.valueOf(mode.name())));
        }
        setChanged();
    }

    /**
     * 获取当前加工模式
     */
    public MetalFormerMode getMode() {
        return currentMode;
    }

    /**
     * 0.1.11.117: the operation's length is the field, set from the recipe of the current mode (with the work cycle
     * factor), like the advanced former; it stayed at the stock 200 before, so the overclocked ticks per operation and
     * the work cycle were off for every recipe of another length.
     */
    @Override
    protected void updateProcessingParameters() {
        int target = cycleScaledTicks(Math.max(1, getRecipeProcessingTime()));
        if (maxProgress != target) {
            maxProgress = target;
            if (progress > maxProgress) progress = maxProgress;
        }
    }

    @Override
    public int getMaxProgress() {
        return maxProgress;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        int mode = s.io("Mode", currentMode.ordinal());
        if (mode >= 0 && mode < MetalFormerMode.values().length) currentMode = MetalFormerMode.values()[mode];
    }

    /**
     * Runs the machine logic on each tick.
     */
    /** 0.1.10.8: canWork depends only on the inventory, the saved state and the stored energy. */
    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_metal_former blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 调用父类的 tick 方法（处理能量、电池槽等）
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        // 更新方块状态（运行/停止）
        blockEntity.syncLit(level, pos, state, mio_icif_block_metal_former.LIT);   // 0.1.10.38: off after LIT_OFF_DELAY idle ticks
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.metal_former");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new MetalFormerMenu(id, playerInventory, this);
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
    }
}