package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.common.recipe.extractor.mio_icif_ExtractorRecipe;
import com.miophas.singularity_iteration.common.recipe.extractor.mio_icif_ExtractorRecipeInput;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;


/**
 * 提取机方块实体类
 * 使用电力从原材料中提取更多资
 * 槽位结构
输入 + 1输出 + 1电池 + 4物品
= 7
 */
@SuppressWarnings("null")
public class mio_icif_extrator_elc extends com.miophas.singularity_iteration.common.machine.processing.SingleInputMachineBlockEntity<mio_icif_ExtractorRecipe> {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    private final com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<com.miophas.singularity_iteration.common.recipe.extractor.mio_icif_ExtractorRecipeInput, com.miophas.singularity_iteration.common.recipe.extractor.mio_icif_ExtractorRecipe> recipeCache2 = new com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<>(mio_icif_ModRecipes.EXTRACTOR_TYPE);
    /** 0.1.11.372: the shared recipe step (find, fit, status, settle); one item per operation. */
    private final com.miophas.singularity_iteration.common.machine.processing.SingleInputRecipe<mio_icif_ExtractorRecipe> recipeLogic =
        new com.miophas.singularity_iteration.common.machine.processing.SingleInputRecipe<>(INPUT_SLOT, OUTPUT_SLOT,
            (lvl, input) -> recipeCache2.find(lvl, new mio_icif_ExtractorRecipeInput(input)),
            recipe -> 1, (recipe, registries) -> recipe.getResultItem(registries));

    @Override
    protected com.miophas.singularity_iteration.common.machine.processing.SingleInputRecipe<mio_icif_ExtractorRecipe> recipeLogic() {
        return recipeLogic;
    }

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .output(1)
        .battery()
        .upgrade(4)
        .build();

    // 槽位数量
public static final int SLOT_COUNT = 7;
    // 输入槽索
public static final int INPUT_SLOT = 0;
    // 输出槽索
public static final int OUTPUT_SLOT = 1;
    // 电池槽索
public static final int BATTERY_SLOT = 2;
    // 升级槽起始索引（4个升级槽
public static final int UPGRADE_SLOT_START = 3;

    // 默认配置（对
public static final long DEFAULT_CAPACITY = 600L;   // 2 EU/t × 300 ticks = 600 EU
    public static final long DEFAULT_MAX_RECEIVE = 32L;  // LV级最大输
public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_WORK_TIME = 300; // 15秒（300 ticks
public static final long DEFAULT_ENERGY_PER_TICK = 2L; // 每tick消

    /**
     * 用于 BlockEntityType.Builder 的构造函
 */
    public mio_icif_extrator_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.EXTRACTOR_ELC_ENTITY_TYPE.get());
    }

    public mio_icif_extrator_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);
    }

    public mio_icif_extrator_elc(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                  long capacity, long maxReceive, long maxExtract,
                                  int workTime, long energyPerTick) {
        super(pos, state, type, capacity, maxReceive, maxExtract, workTime, LAYOUT, energyPerTick, CableTier.LV);
    }



    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == INPUT_SLOT) {
            return isExtractable(stack);
        } else if (slot == OUTPUT_SLOT) {
            return false;
        } else if (slot == BATTERY_SLOT) {
            return isBattery(stack);
        } else if (slot >= UPGRADE_SLOT_START && slot < UPGRADE_SLOT_START + 4) {
            return getItemAPI().isUpgrade(stack);
        }
        return false;
    }

    /**
     * 检查物品是否可以被提取机加
     */
    private boolean isExtractable(ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (getItemAPI().isUpgrade(stack)) return false;
        if (level == null) return true;

        return com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe.has(level, mio_icif_ModRecipes.EXTRACTOR_TYPE.get(), stack, mio_icif_ExtractorRecipeInput::new);   // 0.1.11.300: shared, any count
    }

    // 0.1.10.38: constant slot lists (they were new arrays on every call, several per tick); never modify them.
    private static final int[] SIDE_SLOTS = {INPUT_SLOT, OUTPUT_SLOT, BATTERY_SLOT}, INPUT_SLOTS = {INPUT_SLOT}, OUTPUT_SLOTS = {OUTPUT_SLOT};

    /**
     * 获取指定方向可访问的槽位
     * 提取机槽位结构：0=输入, 1=输出, 2=电池, 3-6=升级
 * @param side 方向
     * @return 可访问的槽位数组
     */
    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return SIDE_SLOTS;
    }

    @Override
    protected int[] getInputSlots() {
        return INPUT_SLOTS;
    }

    @Override
    protected int[] getOutputSlots() {
        return OUTPUT_SLOTS;
    }

    @Override
    protected int getBatterySlot() {
        return BATTERY_SLOT;
    }

    /**
     * 检查指定槽位是否可以从指定方向提取物品
     * @param slot 槽位
     * @param side 方向
     * @return 是否可以提取
     */
    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        return slot == OUTPUT_SLOT;
    }

    /**
     * 检查当前输入物品是否有有效的提取配
     * 用于判断当输入物品变更时是否应该重置进度
     */
    private @Nullable mio_icif_ExtractorRecipe findRecipe() {
        return currentOperation().map(operation -> operation.recipe().value()).orElse(null);
    }

    @Override
    protected boolean hasValidRecipe() {
        return findRecipe() != null;
    }

    // ---- 0.1.11.116 (processing overhaul M9): the recipe's own time and power ----

    /**
     * One extraction runs as the recipe writes it (most 100 t × 10 EU/t; gravel, gunpowder and the sulfur ones
     * 150 t × 12 EU/t; tin cans 50 t × 5 EU/t); what it leaves out, the stock 300 t at 2 EU/t.
     */
    public static com.miophas.singularity_iteration.core.api.machine.ProcessCost costOf(@Nullable mio_icif_ExtractorRecipe recipe) {
        if (recipe == null) return com.miophas.singularity_iteration.core.api.machine.ProcessCost.fixed(DEFAULT_WORK_TIME, DEFAULT_ENERGY_PER_TICK);
        int ticks = recipe.processingTimeOverride().orElse(DEFAULT_WORK_TIME);
        long power = recipe.energyPerTickOverride().isPresent() ? recipe.energyPerTickOverride().getAsInt() : DEFAULT_ENERGY_PER_TICK;
        return com.miophas.singularity_iteration.core.api.machine.ProcessCost.fixed(ticks, power);
    }

    @Override
    public com.miophas.singularity_iteration.core.api.machine.ProcessCost processCost() {
        return costOf(findRecipe());
    }

    /**
     * 获取电池槽物
 * @return 电池槽物
 */
    public ItemStack getBatteryItem() {
        return itemHandler.getStackInSlot(BATTERY_SLOT);
    }

    /**
     * 获取指定物品槽的物品
     * @param index 物品槽索引（0-3
 * @return 物品槽中的物
 */
    public ItemStack getUpgradeSlot(int index) {
        if (index >= 0 && index < 4) {
            return itemHandler.getStackInSlot(UPGRADE_SLOT_START + index);
        }
        return ItemStack.EMPTY;
    }

    /**
     * 
tick 更新逻辑
     */
    /** 0.1.10.8: canWork depends only on the inventory, the saved state and the stored energy. */
    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_extrator_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 先调用父类的 tick 逻辑（消耗能量进行工作，包含电池槽放电）
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        // 更新方块状态（运行/停止
    blockEntity.syncLit(level, pos, state, com.miophas.singularity_iteration.common.machine.StandardMachineBlock.LIT);   // 0.1.10.38: off after LIT_OFF_DELAY idle ticks
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // 保存当前配方信息（如果需要）
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // 加载当前配方信息（如果需要）
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.extrator_elc");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.producer.ExtractorElcMenu(containerId, playerInventory, this);
    }
}