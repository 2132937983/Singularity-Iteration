package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.common.recipe.mio_icif_PowderRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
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


/**
 * 打粉机方块实体类
 * 使用电力将物品粉碎成粉末
 */
@SuppressWarnings("null")
public class MaceratorBlockEntity extends com.miophas.singularity_iteration.common.machine.processing.SingleInputMachineBlockEntity<mio_icif_PowderRecipe> implements com.miophas.singularity_iteration.core.api.machine.ProcessCost.Source {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    private final com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput, com.miophas.singularity_iteration.common.recipe.mio_icif_PowderRecipe> recipeCache2 = new com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<>(mio_icif_ModRecipes.POWDER_TYPE);
    /** 0.1.11.372: the shared recipe step (find, fit, status, settle). */
    private final com.miophas.singularity_iteration.common.machine.processing.SingleInputRecipe<mio_icif_PowderRecipe> recipeLogic =
        new com.miophas.singularity_iteration.common.machine.processing.SingleInputRecipe<>(INPUT_SLOT, OUTPUT_SLOT,
            (lvl, input) -> recipeCache2.find(lvl, new mio_icif_SingleItemRecipeInput(input)),
            mio_icif_PowderRecipe::getIngredientCount, (recipe, registries) -> recipe.getResultItem(registries));

    @Override
    protected com.miophas.singularity_iteration.common.machine.processing.SingleInputRecipe<mio_icif_PowderRecipe> recipeLogic() {
        return recipeLogic;
    }

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .battery()
        .output(1)
        .upgrade(4)
        .build();

    // 槽位总数：1输入槽 + 电池槽 + 输出槽 + 4个升级件槽
    public static final int SLOT_COUNT = 7;
    // 输入槽索引
    public static final int INPUT_SLOT = 0;
    // 电池槽索引
    public static final int BATTERY_SLOT = 1;
    // 输出槽索引
    public static final int OUTPUT_SLOT = 2;
    // 升级件槽起始索引
    public static final int UPGRADE_SLOT_START = 3;

    // 默认配置
    // 默认配置（对应 IC2 原版）
    public static final long DEFAULT_CAPACITY = 600L;    // 2 EU/t × 300 ticks = 600 EU），对应 IC2 原版
    public static final long DEFAULT_MAX_RECEIVE = 32L;  // LV级最大输入
    public static final long DEFAULT_MAX_EXTRACT = 0L; // 打粉机不输出能量
    public static final int DEFAULT_WORK_TIME = 300; // 15秒（300 ticks）
    public static final long DEFAULT_ENERGY_PER_TICK = 2L; // 每tick耗电（2 EU），对应 IC2 原版

    /**
     * 用于 BlockEntityType.Builder 的构造函数
     * 传递已注册的方块实体类型给父类
     */
    public MaceratorBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.POWDER_ELC_ENTITY_TYPE.get());
    }

    public MaceratorBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);
    }

    public MaceratorBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                 long capacity, long maxReceive, long maxExtract,
                                 int workTime, long energyPerTick) {
        super(pos, state, type, capacity, maxReceive, maxExtract, workTime, LAYOUT, energyPerTick, CableTier.LV);
    }



    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == INPUT_SLOT) {
            // 输入槽：只接受有对应打粉配方的物品
            return isCrushable(stack);
        } else if (slot == BATTERY_SLOT) {
            // 电池槽：接受可充电的电池物品
            return isBattery(stack);
        } else if (slot == OUTPUT_SLOT) {
            // 输出槽位不允许自动插入
            return false;
        } else if (slot >= UPGRADE_SLOT_START && slot < UPGRADE_SLOT_START + 4) {
            return getItemAPI().isUpgrade(stack);
        }
        return false;
    }

    // 0.1.10.38: constant slot lists (they were new arrays on every call, several per tick); never modify them.
    private static final int[] SIDE_SLOTS = {INPUT_SLOT, BATTERY_SLOT, OUTPUT_SLOT}, INPUT_SLOTS = {INPUT_SLOT}, OUTPUT_SLOTS = {OUTPUT_SLOT};

    /**
     * 指定方向可访问的槽位
     * 打粉机槽位定义：0=输入, 1=电池, 2=输出, 3-6=升级件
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
     * 判断指定槽位是否可以从指定方向提取物品
     * @param slot 槽位
     * @param side 方向
     * @return 是否可以提取
     */
    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        // 输出槽可以从任何方向提取
        return slot == OUTPUT_SLOT;
    }

    /**
     * 判断物品是否可以被粉碎
     * @param stack 物品栈
     * @return 是否可以粉碎
     */
    private boolean isCrushable(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return false;
        }
        // 槽位校验时忽略数量，避免数量大于1的配方无法放入不足数量的材料
        return com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe.has(level, mio_icif_ModRecipes.POWDER_TYPE.get(), stack, mio_icif_SingleItemRecipeInput::new);   // 0.1.11.300: shared
    }

    /**
     * 判断当前输入是否有有效的打粉配方
     * 用于判断进度是否应该重置
     */
    @Override
    protected boolean hasValidRecipe() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        return isCrushable(input);
    }

    /**
     * 0.1.11.108 (processing overhaul M1): the cost of one operation follows the material's Bond work index at a fixed
     * 2 EU/t: 47.2 EU per unit of work index (iron ore 600 EU, 300 ticks as before; glass 146 EU; gravel 1,191 EU). A
     * recipe that sets its own time keeps it. Without input it is the old 600 EU.
     */
    @Override
    public com.miophas.singularity_iteration.core.api.machine.ProcessCost processCost() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty() || level == null)
            return com.miophas.singularity_iteration.core.api.machine.ProcessCost.fixed(DEFAULT_WORK_TIME, DEFAULT_ENERGY_PER_TICK);
        return com.miophas.singularity_iteration.common.processing.Comminution.maceratorCost(input,
            currentOperation().map(operation -> operation.recipe().value()).orElse(null), DEFAULT_ENERGY_PER_TICK, 1.0);
    }

    /** 0.1.11.110: the work index of the input ×10 (0 without input), for the screen. */
    public int workIndexTenths() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        return input.isEmpty() ? 0 : (int) Math.round(com.miophas.singularity_iteration.common.processing.SiMaterials.workIndexOrDefault(input) * 10);
    }

    /** 0.1.11.108: the energy of the hardest common operation (gravel, about 1,191 EU) sizes the buffer. */
    public static final long MAX_OPERATION_ENERGY = 1200L;

    /**
     * 0.1.11.108: the buffer holds the stock 600 EU plus the hardest operation at the current overclock, so it does not
     * change (and lose stored energy) when the input changes.
     */
    @Override
    protected long getProcessingCapacity() {
        double perOperation = frozenOperationEnergy(   // 0.1.11.294: no larger past one operation a tick
            MAX_OPERATION_ENERGY * upgradeStats.getEnergyUsageMultiplier() * upgradeStats.getProcessTimeMultiplier());
        return baseCapacity + upgradeStats.getEnergyStorageCount() * com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats.ENERGY_STORAGE_BONUS
            + Math.max((long) Math.ceil(perOperation), parallelBufferExtra());   // 0.1.11.286: or one tick of parallel operations
    }

    /**
     * 每 tick 更新方法
     */
    /** 0.1.10.8: canWork depends only on the inventory, the saved state and the stored energy. */
    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MaceratorBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 调用父类的 tick 方法（处理能量、工作状态、电池槽等）
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        // 更新方块状态（运行/停止）
        blockEntity.syncLit(level, pos, state, com.miophas.singularity_iteration.common.machine.StandardMachineBlock.LIT);   // 0.1.10.38: off after LIT_OFF_DELAY idle ticks
    }

    // MenuProvider implementation

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.powder_elc");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.machine.processing.MaceratorMenu(containerId, playerInventory, this);
    }
}