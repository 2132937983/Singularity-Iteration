package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_advanced_miner_elc;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import com.miophas.singularity_iteration.common.menu.slot.PhantomSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class AdvancedMinerElcMenu extends mio_icif_machine_menu {

    // 槽位定义 - 匹配原版IC2高级采矿机GUI布局
    public static final int SLOT_BATTERY = 0;        // 电池槽 (8, 80)
    public static final int SLOT_SCANNER = 1;        // 扫描仪槽 (8, 26)
    public static final int SLOT_UPGRADE_START = 2;  // 升级槽起始(152, 26) - 4个(垂直排列)
    public static final int SLOT_UPGRADE_COUNT = 4;
    public static final int SLOT_UPGRADE_END = SLOT_UPGRADE_START + SLOT_UPGRADE_COUNT; // 6
    public static final int TOTAL_SLOTS = 6;         // itemHandler实际槽位数（电池、扫描仪、升级）

    // 过滤槽定义（幽灵槽，不占用itemHandler）
    public static final int FILTER_COUNT = 15;       // 15个(3行5列) - 用于黑白名单
    /** Synced values: 0-6 as before, 7 state, 8 depth, 9 left out, 10 a part was not loaded (0.1.11.251), 11 percent of the state, 12 EU/t at full speed, 13 blocks left, 14 ores only (0.1.11.252). */
    private static final int DATA = 15;
    public static final int FILTER_ROWS = 3;
    public static final int FILTER_COLS = 5;
    public static final int FILTER_START_X = 36;
    public static final int FILTER_START_Y = 44;

    @Nullable
    private BlockPos blockPos;

    @Nullable
    private mio_icif_advanced_miner_elc minerBlockEntity;
    /** Level of the viewing player: the block entity is looked up again if the cached one was replaced. */
    private net.minecraft.world.level.Level viewerLevel;

    /**
     * 升级槽在 Menu.slots 列表中的起始索引。
     *
     * <p>注意两点：
     * 1) AbstractContainerMenu#addSlot 会把 Slot.index 设为槽位在 slots 列表中的位置，
     *    而不是容器的槽位索引；由于高级采矿机在升级槽之前插入了 15 个过滤幽灵槽，
     *    两者并不相同（前者为 17，后者为 2）。
     * 2) 该值在 super() 构造期间由 addMachineSlots() 记录，因此这里<b>不能</b>写显式字段初值：
     *    字段初始化在 super() 之后才执行，会把已记录的值覆盖掉。
     */
    private int upgradeSlotListStart;

    /**
     * 玩家背包槽位在 Menu.slots 列表中的起始索引（由 {@link #addPlayerInventory} 记录，
     * 同样不能写显式字段初值，原因见上）。
     * 基类的 getPlayerInventoryStart() 对高级采矿机不可用：它在幽灵槽场景下不标记槽位，
     * 会回退到构造参数 machineSlotCount(6)。
     */
    private int playerInventoryListStart;

    public AdvancedMinerElcMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null, new SimpleContainerData(DATA));
    }

    public AdvancedMinerElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_advanced_miner_elc blockEntity) {
        this(containerId, playerInventory, blockEntity, new SimpleContainerData(DATA));
    }

    public AdvancedMinerElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_advanced_miner_elc blockEntity, ContainerData data) {
        super(mio_icif_menus.ADVANCED_MINER_ELC_MENU_TYPE.get(), containerId, playerInventory,
              blockEntity, TOTAL_SLOTS, DATA);
        this.minerBlockEntity = blockEntity;
        this.viewerLevel = playerInventory.player.level();
        if (blockEntity != null) this.blockPos = blockEntity.getBlockPos();
    }

    public AdvancedMinerElcMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf data) {
        this(containerId, playerInventory, null, new SimpleContainerData(DATA));
        if (data != null) {
            this.blockPos = data.readBlockPos();
            if (this.blockPos != null && playerInventory.player.level().getBlockEntity(this.blockPos) instanceof mio_icif_advanced_miner_elc miner) {
                this.minerBlockEntity = miner;
            }
        }
    }

    @Override
    protected void addMachineSlots() {
        IItemHandler handler = this.itemHandler;

        // 电池槽 (0) - 位置 (8, 80) - 原版IC2位置
        addBatterySlot(SLOT_BATTERY, 8, 80);

        // 扫描仪槽 (1) - 位置 (8, 26) - 原版IC2位置
        this.addSlot(new SlotItemHandler(handler, SLOT_SCANNER, 8, 26));

        // 过滤槽 - 15个(3行5列), 第一个在 (36, 44) - 原版IC2过滤器槽位置
        // 使用幽灵槽（PhantomSlot），不占用itemHandler，用于设置黑白名单
        for (int row = 0; row < FILTER_ROWS; row++) {
            for (int col = 0; col < FILTER_COLS; col++) {
                final int filterIndex = row * FILTER_COLS + col;
                PhantomSlot phantomSlot = new PhantomSlot(FILTER_COUNT + filterIndex, FILTER_START_X + col * 18, FILTER_START_Y + row * 18, 1) {
                    @Override
                    public ItemStack getItem() {
                        mio_icif_advanced_miner_elc miner = getMinerBlockEntity();
                        if (miner != null) return miner.getFilterStack(filterIndex);
                        return super.getItem();
                    }

                    @Override
                    public void set(ItemStack stack) {
                        mio_icif_advanced_miner_elc miner = getMinerBlockEntity();
                        if (miner != null) {
                            miner.setFilterStack(filterIndex, stack);
                        } else {
                            super.set(stack);
                        }
                    }
                };
                this.addSlot(phantomSlot);
            }
        }

        // 升级槽(2-5) - 4个(垂直排列), 最顶上的(152, 26) - 原版IC2位置
        // 先记录升级槽在 slots 列表中的起始索引（供兼容提示与快速移动使用）
        upgradeSlotListStart = this.slots.size();
        for (int i = 0; i < SLOT_UPGRADE_COUNT; i++) {
            addUpgradeSlot(handler, SLOT_UPGRADE_START + i, 152, 26 + i * 18);
        }
    }

    @Override
    protected int getPlayerInventoryY() {
        return 121; // 玩家背包起始Y坐标
    }

    @Override
    protected void addPlayerInventory(Inventory playerInventory, int startY, int hotbarY) {
        playerInventoryListStart = this.slots.size();
        super.addPlayerInventory(playerInventory, startY, hotbarY);
    }

    @Override
    protected int getPlayerHotbarY() {
        return 179; // 玩家快捷栏起始Y坐标
    }

    @Override
    protected int getBatterySlotIndex() {
        return SLOT_BATTERY;
    }

    @Override
    protected int getUpgradeSlotStart() {
        // 基类的 hasUpgradeHint/isUpgradeSlot/getCompatibleUpgradeHints/快速移动均以
        // "槽位在 slots 列表中的索引"为准，因此这里必须返回 upgradeSlotListStart，
        // 而不是容器槽位索引 SLOT_UPGRADE_START，否则升级插件提示无法匹配到升级槽。
        return upgradeSlotListStart;
    }

    @Override
    protected int getUpgradeSlotCount() {
        return SLOT_UPGRADE_COUNT;
    }

    public int getProgress() {
        return this.data.get(0);
    }

    public int getMaxProgress() {
        return this.data.get(1);
    }

    public boolean isWorking() {
        return this.data.get(2) == 1;
    }

    public int getEnergy() {
        return this.data.get(3);
    }

    public int getMaxEnergy() {
        return this.data.get(4);
    }

    public boolean isSilkTouchMode() {
        return this.data.get(5) == 1;
    }

    public boolean isWhitelistMode() {
        return this.data.get(6) == 1;
    }

    /** 0.1.11.251: the state, its depth and what was left out, for the strip on top of the screen. */
    public com.miophas.singularity_iteration.common.machine.MinerState state() {
        return com.miophas.singularity_iteration.common.machine.MinerState.byId(data.get(7));
    }
    public int depth() { return data.get(8); }
    public int skipped() { return data.get(9); }
    public boolean missedUnloaded() { return data.get(10) == 1; }
    /** 0.1.11.252: numbers of the state, what the scan found and is not mined yet (-1: not known), and the mode. */
    public int statePercent() { return data.get(11); }
    public int fullSpeedPower() { return data.get(12); }
    public int remaining() { return data.get(13); }
    /** The language key of the mode: ores, everything or whitelist. */
    public String modeKey() {
        return "gui.mio_icif.advanced_miner.mode." + (isWhitelistMode() ? "whitelist" : data.get(14) == 1 ? "ores" : "all");
    }

    public int getProgressPixels() {
        int progress = getProgress();
        int maxProgress = getMaxProgress();
        if (maxProgress == 0) return 0;
        return (progress * 24) / maxProgress;
    }

    @Nullable
    public mio_icif_advanced_miner_elc getBlockEntity() { return minerBlockEntity; }

    @Nullable
    /**
     * The live block entity at the menu's position. A chunk resend or a block-entity swap on the
     * client leaves the cached reference stale (its ghost filters would stop updating), so a removed
     * reference is looked up again.
     */
    public mio_icif_advanced_miner_elc getMinerBlockEntity() {
        if ((minerBlockEntity == null || minerBlockEntity.isRemoved()) && blockPos != null && viewerLevel != null
                && viewerLevel.isLoaded(blockPos) && viewerLevel.getBlockEntity(blockPos) instanceof mio_icif_advanced_miner_elc live)
            minerBlockEntity = live;
        return minerBlockEntity;
    }

    @Override
    public boolean stillValid(Player player) {
        var miner = getMinerBlockEntity();
        // close when the machine is broken / wrenched away or the player walks off (was: always open)
        return miner == null ? blockPos == null
            : !miner.isRemoved() && player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(miner.getBlockPos())) <= 64.0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        // 处理按钮点击事件
        if (minerBlockEntity != null) {
            minerBlockEntity.handleButtonClick(id);
            return true;
        }
        return false;
    }

    @Override
    public void clicked(int slotId, int dragType, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < slots.size()) {
            Slot slot = slots.get(slotId);
            if (slot instanceof PhantomSlot phantomSlot) {
                if (clickType == ClickType.PICKUP && (dragType == 0 || dragType == 1)) {
                    phantomSlot.onSlotClick(dragType, player);
                }
                return;
            }
        }
        super.clicked(slotId, dragType, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot instanceof PhantomSlot) {
            return ItemStack.EMPTY;
        }

        ItemStack itemstack = ItemStack.EMPTY;
        if (slot != null && slot.hasItem()) {
            ItemStack itemstack1 = slot.getItem();
            itemstack = itemstack1.copy();

            // 判断是否是机器槽位（电池槽、扫描仪槽、升级槽）
            // 注意：这里的 index 是槽位在 slots 列表中的索引，而不是容器槽位索引。
            // 电池/扫描仪最先被添加，其列表索引恰好等于容器索引；升级槽位于 15 个
            // 过滤幽灵槽之后，其列表索引由 upgradeSlotListStart 记录。
            int upgradeStart = getUpgradeSlotStart();
            int upgradeEnd = upgradeStart + getUpgradeSlotCount();
            boolean isUpgradeSlot = upgradeStart >= 0 && index >= upgradeStart && index < upgradeEnd;
            boolean isMachineSlot = (index == SLOT_BATTERY || index == SLOT_SCANNER || isUpgradeSlot);

            // 从机器槽位移出到玩家背包
            if (isMachineSlot) {
                if (!this.moveItemStackTo(itemstack1, playerInventoryListStart, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            }
            // 从玩家背包移入到机器槽位
            else {
                boolean moved = false;

                // 升级物品优先放入升级槽
                if (itemstack1.getItem() instanceof com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade) {
                    if (upgradeStart >= 0 && this.moveItemStackTo(itemstack1, upgradeStart, upgradeEnd, false)) {
                        moved = true;
                    }
                }
                
                // 扫描仪放入扫描仪槽
                if (!moved && minerBlockEntity != null && minerBlockEntity.isItemValidForSlot(SLOT_SCANNER, itemstack1)) {
                    if (this.moveItemStackTo(itemstack1, SLOT_SCANNER, SLOT_SCANNER + 1, false)) {
                        moved = true;
                    }
                }
                
                // 电池放入电池槽
                if (!moved && minerBlockEntity != null && minerBlockEntity.isItemValidForSlot(SLOT_BATTERY, itemstack1)) {
                    if (this.moveItemStackTo(itemstack1, SLOT_BATTERY, SLOT_BATTERY + 1, false)) {
                        moved = true;
                    }
                }

                if (!moved) {
                    return ItemStack.EMPTY;
                }
            }

            if (itemstack1.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }

        return itemstack;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        // 同步数据到客户端
        if (minerBlockEntity != null) {
            this.data.set(0, minerBlockEntity.getProgress());
            this.data.set(1, minerBlockEntity.getMaxProgress());
            this.data.set(2, minerBlockEntity.isWorking() ? 1 : 0);
            this.data.set(3, (int) minerBlockEntity.getEnergyStorage().getAmount());
            this.data.set(4, (int) minerBlockEntity.getEnergyStorage().getCapacity());
            this.data.set(5, minerBlockEntity.isSilkTouchMode() ? 1 : 0);
            this.data.set(6, minerBlockEntity.isWhitelistMode() ? 1 : 0);
            this.data.set(7, minerBlockEntity.minerState().ordinal());
            this.data.set(8, minerBlockEntity.getCurrentDepth());
            this.data.set(9, Math.min(minerBlockEntity.skippedBlocks(), Short.MAX_VALUE));
            this.data.set(10, minerBlockEntity.missedUnloaded() ? 1 : 0);
            this.data.set(11, minerBlockEntity.statePercent());
            this.data.set(12, minerBlockEntity.fullSpeedPower());
            this.data.set(13, minerBlockEntity.remainingBlocks());
            this.data.set(14, minerBlockEntity.isOresOnly() ? 1 : 0);
        }
    }
}