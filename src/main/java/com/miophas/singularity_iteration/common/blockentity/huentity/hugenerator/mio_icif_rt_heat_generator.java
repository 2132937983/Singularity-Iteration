package com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatGeneratorBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Block entity for the radioisotope thermoelectric heat generator (RTG Heat Generator).
 *
 * Features:
 * - 6 slots hold RTG fuel pellets.
 * - The pellets have infinite durability. You do not need to replace them.
 * - The generator outputs heat only from the front face.
 * - The generator outputs heat only when a machine that accepts heat is at the front face.
 * - The heat output depends on the number of pellets:
 *   1 pellet = 2 HU/t
 *   2 pellets = 4 HU/t
 *   3 pellets = 8 HU/t
 *   4 pellets = 16 HU/t
 *   5 pellets = 32 HU/t
 *   6 pellets = 64 HU/t
 */
@SuppressWarnings("null")
public class mio_icif_rt_heat_generator extends AbstractHeatGeneratorBlockEntity implements com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities.ItemOwner, com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities.HeatOwner {

    // Number of slots: 6 pellet slots.
public static final int SLOT_COUNT = 6;
    // Heat capacity matches the original IC2. The heat buffer limit is the maximum heat output in one tick (6 pellets = 64 HU).
    public static final int HEAT_CAPACITY = 64;
    // 最大输出速率
    public static final int MAX_EXTRACT = 64;
    // 最高温
public static final int MAX_TEMP = 200;

 // 当前放入的靶丸数量（存，避免每tick重新计算
private int cachedPelletCount = -1;
    // 当前产热
private int currentHeatRate = 0;

    // 产热量表 - 根据靶丸数量对应的产热量 (HU/t)
    private static final int[] HEAT_RATES = {0, 2, 4, 8, 16, 32, 64};

    private static final SlotLayout RTG_LAYOUT = SlotLayout.builder()
        .rtgPellet(SLOT_COUNT)
        .build();

    /**
     * 构造函数
 */
    public mio_icif_rt_heat_generator(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.RT_HEAT_GENERATOR.get(), pos, state,
              RTG_LAYOUT, 0, HEAT_CAPACITY, MAX_EXTRACT, MAX_TEMP);

        this.itemHandler.setValidator((slot, stack, slotType) -> stack.is(mio_icif_resources.RTG_PELLET.get()));
    }

    /**
     * 每tick更新逻辑
     */
    /** 0.1.10.42: the heat is offered on the front face only (where the machine it heats sits). */
    @Nullable
    @Override
    public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        return side == null || side == getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING) ? this : null;
    }

    /** 0.1.11.20: the chart of the heat offered (HU/t) for the screen. */
    private final com.miophas.singularity_iteration.common.energy.Recorder chart = new com.miophas.singularity_iteration.common.energy.Recorder();
    public com.miophas.singularity_iteration.common.energy.Recorder getChart() { return chart; }
    public int getPellets() { return Math.max(0, cachedPelletCount); }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_rt_heat_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.chart.tick(level.getGameTime(), blockEntity.currentHeatRate);

        int count = blockEntity.countPellets();
        boolean changed = count != blockEntity.cachedPelletCount;
        blockEntity.cachedPelletCount = count;
        blockEntity.currentHeatRate = HEAT_RATES[count];
        com.miophas.singularity_iteration.core.runtime.energy.ThermalOutput.offer(com.miophas.singularity_iteration.core.runtime.energy.ThermalOutput.front(blockEntity), blockEntity.currentHeatRate);
        // 对齐原版 IC2：激活状态只看“是否有靶丸在产热”，不看本 tick 是否真的输出出去了
        boolean active = blockEntity.currentHeatRate > 0;
        var property = com.miophas.singularity_iteration.common.block.hugenerator.mio_icif_block_rt_heat_generator.ACTIVE;
        if (state.getValue(property) != active) { level.setBlock(pos, state.setValue(property, active), 3); changed = true; }
        if (changed) blockEntity.setChanged();
    }

    /**
     * 统计放入的RTG靶丸数量
     */
    private int countPellets() {
        int count = 0;
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty() && stack.is(mio_icif_resources.RTG_PELLET.get())) {
                count++;
            }
        }
        return count;
    }

    /**
     * 获取当前产热
 */
    public int getCurrentHeatRate() {
        return currentHeatRate;
    }

    /**
     * 获取燃料燃烧时间 - RTG不使用传统燃料燃烧机
 */
    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        // RTG不使用传统燃料燃烧机制，返回0
        return 0;
    }

    /**
     * 获取当前放入的靶丸数
 */
    public int getPelletCount() {
        return cachedPelletCount >= 0 ? cachedPelletCount : countPellets();
    }

    /**
     * 获取物品处理器
 */
    public MachineItemHandler getItemHandler() {
        return itemHandler;
    }

    /**
     * 获取物品处理器（用于Capability
 */
    public IItemHandler getItemHandlerCapability(@Nullable Direction direction) {
        return itemHandler;
    }

    // ==================== WorldlyContainer 实现 ====================

    @Override
    public int[] getSlotsForFace(Direction side) {
        // 所有面都可以访问所有槽位
    int[] slots = new int[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) {
            slots[i] = i;
        }
        return slots;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        // 只允许放入RTG靶丸
        return stack.is(mio_icif_resources.RTG_PELLET.get());
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        // 允许取出
        return true;
    }

    // ==================== Container 实现 ====================

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (!itemHandler.getStackInSlot(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return itemHandler.getStackInSlot(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return itemHandler.extractItem(slot, amount, false);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = itemHandler.getStackInSlot(slot);
        itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        itemHandler.setStackInSlot(slot, stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return player != null && Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            itemHandler.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    // ==================== NBT 数据保存/读取 ====================

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("CachedPelletCount", cachedPelletCount);
        tag.putInt("CurrentHeatRate", currentHeatRate);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.cachedPelletCount = -1;
        this.currentHeatRate = 0;
        if (!tag.contains("Items") && tag.contains("RTGItems")) {
            com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler tempHandler = new com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler(RTG_LAYOUT);
            tempHandler.deserializeNBT(registries, tag.getCompound("RTGItems"));
            for (int i = 0; i < SLOT_COUNT; i++) {
                itemHandler.setStackInSlot(i, tempHandler.getStackInSlot(i));
            }
        }
    }

    // ==================== MenuProvider 实现 ====================

    @Override
    public net.minecraft.network.chat.Component getDisplayName() {
        return Component.translatable("container.mio_icif.rt_heat_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.huentity.RTHeatGeneratorMenu(containerId, playerInventory, this);
    }

    // ==================== IHeatGeneratorBlock 接口实现 ====================

    @Override
    public int getHeatOutput() {
        return currentHeatRate;
    }

    @Override
    public boolean isGenerating() {
        return currentHeatRate > 0;
    }

    @Override
    public int getBurnTime() {
        return 0;
    }

    @Override
    public int getBurnDuration() {
        return 0;
    }

    @Override
    public int getHeatGenerationRate() {
        return currentHeatRate;
    }
}
