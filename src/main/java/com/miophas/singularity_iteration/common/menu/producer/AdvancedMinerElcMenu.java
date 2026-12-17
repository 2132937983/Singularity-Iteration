package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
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
public class AdvancedMinerElcMenu extends mio_icif_machine_menu implements MinerMenu {

    // 槽位定义 - 匹配原版IC2高级采矿机GUI布局
    public static final int SLOT_BATTERY = 0;        // 电池槽 (8, 80)
    public static final int SLOT_SCANNER = 1;        // 扫描仪槽 (8, 26)
    public static final int SLOT_UPGRADE_START = 2;  // 升级槽起始(152, 26) - 4个(垂直排列)
    public static final int SLOT_UPGRADE_COUNT = 4;
    public static final int SLOT_UPGRADE_END = SLOT_UPGRADE_START + SLOT_UPGRADE_COUNT; // 6
    public static final int TOTAL_SLOTS = 6;         // itemHandler实际槽位数（电池、扫描仪、升级）

    // 过滤槽定义（幽灵槽，不占用itemHandler）
    public static final int FILTER_COUNT = 15;       // 用于黑白名单
    /**
     * 0.1.11.253: synced values: 0-4 as in the other machines, 5 Silk Touch, 6 whitelist, 7 ores only, 8 fills the holes,
     * then the readings ({@link MinerStateProvider#readings}), the kinds of ore and the picture of the ground.
     */
    private static final int READINGS = 9, ORES = READINGS + MinerStateProvider.READINGS, MAP = ORES + 2 * mio_icif_advanced_miner_elc.MAX_ORES,
        DATA = MAP + (mio_icif_advanced_miner_elc.MAP_W * mio_icif_advanced_miner_elc.MAP_H + 3) / 4;

    /** 0.1.11.253: the vanilla width; the scanner and the battery beside the window, the filters in the place of the ore list. */
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, MACHINE_X = 152, SCANNER_Y = 16, BATTERY_Y = 34;
    public static final int FILTER_ROWS = 2;
    public static final int FILTER_COLS = 9;
    public static final int FILTER_START_X = 8;
    public static final int FILTER_START_Y = 119;
    /** Client: the list of filters is shown, not the list of ores. */
    public boolean showFilters;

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

        // 电池槽 (0)
        addBatterySlot(SLOT_BATTERY, MACHINE_X, BATTERY_Y);

        // 扫描仪槽 (1)
        this.addSlot(new SlotItemHandler(handler, SLOT_SCANNER, MACHINE_X, SCANNER_Y));

        // 过滤槽 - 15个，9 个一行
        // 使用幽灵槽（PhantomSlot），不占用itemHandler，用于设置黑白名单
        for (int row = 0; row < FILTER_ROWS; row++) {
            for (int col = 0; col < FILTER_COLS; col++) {
                final int filterIndex = row * FILTER_COLS + col;
                if (filterIndex >= FILTER_COUNT) continue;
                PhantomSlot phantomSlot = new PhantomSlot(FILTER_COUNT + filterIndex, FILTER_START_X + col * 18, FILTER_START_Y + row * 18, 1) {
                    @Override
                    public boolean isActive() { return showFilters || viewerLevel == null || !viewerLevel.isClientSide; }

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
        return 160;
    }

    @Override
    protected void addPlayerInventory(Inventory playerInventory, int startY, int hotbarY) {
        playerInventoryListStart = this.slots.size();
        super.addPlayerInventory(playerInventory, startY, hotbarY);
    }

    @Override
    protected int getPlayerHotbarY() {
        return 218;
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

    @Override
    public int reading(int i) { return data.get(READINGS + i); }

    public boolean isOresOnly() { return data.get(7) == 1; }
    public boolean isFillHoles() { return data.get(8) == 1; }
    /** The language key of the mode: ores, everything or whitelist. */
    public String modeKey() {
        return "gui.mio_icif.advanced_miner.mode." + (isWhitelistMode() ? "whitelist" : isOresOnly() ? "ores" : "all");
    }

    /** The block that stands for a kind of ore (0 to MAX_ORES - 1), or null. */
    @Nullable
    public net.minecraft.world.level.block.Block ore(int i) {
        int id = data.get(ORES + 2 * i) & ~(1 << 30);
        return id <= 0 ? null : net.minecraft.core.registries.BuiltInRegistries.BLOCK.byId(id - 1);
    }
    public boolean oreLeft(int i) { return (data.get(ORES + 2 * i) & 1 << 30) != 0; }
    public int oreCount(int i) { return data.get(ORES + 2 * i + 1); }
    /** A cell of the picture: 0 or the place of its ore in the list + 1. */
    public int mapCell(int column, int row) {
        int cell = row * mio_icif_advanced_miner_elc.MAP_W + column;
        return data.get(MAP + cell / 4) >>> 8 * (cell % 4) & 0xFF;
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
        if (minerBlockEntity != null && stillValid(player)) {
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
        // 同步数据到客户端
        if (minerBlockEntity != null) {
            this.data.set(0, minerBlockEntity.getProgress());
            this.data.set(1, minerBlockEntity.getMaxProgress());
            this.data.set(2, minerBlockEntity.isWorking() ? 1 : 0);
            this.data.set(3, (int) minerBlockEntity.getEnergyStorage().getAmount());
            this.data.set(4, (int) minerBlockEntity.getEnergyStorage().getCapacity());
            this.data.set(5, minerBlockEntity.isSilkTouchMode() ? 1 : 0);
            this.data.set(6, minerBlockEntity.isWhitelistMode() ? 1 : 0);
            this.data.set(7, minerBlockEntity.isOresOnly() ? 1 : 0);
            this.data.set(8, minerBlockEntity.isFillHoles() ? 1 : 0);
            send(READINGS, minerBlockEntity.readings());
            send(ORES, minerBlockEntity.oreData());
            send(MAP, minerBlockEntity.mapData());
        }
        // 0.1.11.369: send after the values are written, so the screen gets this tick's values, not last tick's.
        super.broadcastChanges();
    }

    private void send(int first, int[] values) {
        for (int i = 0; i < values.length; i++) data.set(first + i, values[i]);
    }
}
