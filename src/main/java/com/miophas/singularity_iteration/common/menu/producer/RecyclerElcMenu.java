package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_recycler_elc;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 回收机的容器菜单
 */
@SuppressWarnings({"null"}) public class RecyclerElcMenu extends mio_icif_machine_menu {

    public static final int INPUT_SLOT = 0;
    public static final int BATTERY_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;
    public static final int UPGRADE_SLOT_START = 3;
    public static final int UPGRADE_SLOT_COUNT = 4;
    public static final int SLOT_COUNT = 7;

    // 0.1.11.116: the instrument screen's left columns
    private static final int INPUT_X = MergedSlots.Shredder.IN_X;
    private static final int INPUT_Y = MergedSlots.Shredder.IN_Y;
    private static final int BATTERY_X = MergedSlots.BATTERY_X;
    private static final int BATTERY_Y = MergedSlots.BATTERY_Y;   // 0.1.11.118: the furnace block
    private static final int OUTPUT_X = MergedSlots.Shredder.OUT_X;
    private static final int OUTPUT_Y = MergedSlots.Shredder.OUT_Y;
    private static final int UPGRADE_X = 152;
    private static final int[] UPGRADE_Y = {8, 26, 44, 62};

    private static final int DATA_PROGRESS = 0;
    private static final int DATA_MAX_PROGRESS = 1;
    private static final int DATA_ENERGY = 2;
    private static final int DATA_MAX_ENERGY = 3;
    /** 0.1.11.116: 4 status (ProcessStatus), 5 yield share ‰, 6 carry towards the next product ‰, 7 EU/t, 8 stored energy ‰. */
    private static final int DATA_COUNT = 9;

    public RecyclerElcMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null, null);
    }

    public RecyclerElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler) {
        this(containerId, playerInventory, itemHandler, null);
    }

    public RecyclerElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler, @Nullable ContainerData data) {
        super(mio_icif_menus.RECYCLER_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory, itemHandler, data, DATA_COUNT);
    }

    public RecyclerElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_recycler_elc blockEntity) {
        this(containerId, playerInventory,
              blockEntity != null ? blockEntity.getItemHandler() : null,
              null, blockEntity);   // 0.1.11.116: the menu's own data, set in broadcastChanges
    }

    public RecyclerElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler,
                           @Nullable ContainerData data, @Nullable mio_icif_recycler_elc blockEntity) {
        super(mio_icif_menus.RECYCLER_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory,
              itemHandler, data, DATA_COUNT, blockEntity);
    }

    public void setSyncData(int progress, int maxProgress, int energy, int maxEnergy) {
        this.data.set(DATA_PROGRESS, progress);
        this.data.set(DATA_MAX_PROGRESS, maxProgress);
        this.data.set(DATA_ENERGY, energy);
        this.data.set(DATA_MAX_ENERGY, maxEnergy);
    }

    public int getProgress() {
        return this.data.get(DATA_PROGRESS);
    }

    public int getMaxProgress() {
        return this.data.get(DATA_MAX_PROGRESS);
    }

    public int getEnergy() {
        return this.data.get(DATA_ENERGY);
    }

    public int getMaxEnergy() {
        return this.data.get(DATA_MAX_ENERGY);
    }

    @Override
    public void broadcastChanges() {
        if (blockEntity instanceof mio_icif_recycler_elc recycler) {
            setSyncData(DATA_PROGRESS, recycler.getProgress());
            setSyncData(DATA_MAX_PROGRESS, recycler.getMaxProgress());
            setSyncData(DATA_ENERGY, (int) recycler.getEnergyStorage().getAmount());
            setSyncData(DATA_MAX_ENERGY, (int) recycler.getEnergyStorage().getCapacity());
            setSyncData(4, recycler.processStatus());
            setSyncData(5, (int) Math.round(1000 * recycler.yieldShare()));
            setSyncData(6, (int) Math.round(1000 * recycler.yieldCarry()));
            setSyncData(7, (int) Math.min(Short.MAX_VALUE, recycler.getEffectiveEnergyPerTick()));
            setSyncData(8, (int) Math.round(1000.0 * recycler.getEnergyStorage().getAmount() / Math.max(1, recycler.getEnergyStorage().getCapacity())));
        }
        // 0.1.11.369: send after the values are written, so the screen gets this tick's values, not last tick's.
        super.broadcastChanges();
    }

    public int getStatus() { return data.get(4); }
    public int getYieldPermille() { return data.get(5); }
    public int getCarryPermille() { return data.get(6); }
    public int getPower() { return data.get(7); }
    public int getEnergyPermille() { return data.get(8); }

    // ---- 0.1.11.116: the instrument screen layout (248 x 204; docs/gui_processing_machines.md) ----

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, INVENTORY_X = 8, INVENTORY_Y = 160, HOTBAR_Y = 218;   // 0.1.11.180: the vanilla width

    @Override
    protected int getPlayerInventoryY() { return INVENTORY_Y; }

    @Override
    protected int getPlayerHotbarY() { return HOTBAR_Y; }

    @Override
    protected void addPlayerInventory(Inventory playerInventory, int startY, int hotbarY) {
        for (int i = 0; i < 3; ++i) for (int j = 0; j < 9; ++j)
            this.addSlot(new net.minecraft.world.inventory.Slot(playerInventory, j + i * 9 + 9, INVENTORY_X + j * 18, startY + i * 18));
        for (int i = 0; i < 9; ++i) this.addSlot(new net.minecraft.world.inventory.Slot(playerInventory, i, INVENTORY_X + i * 18, hotbarY));
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new SlotItemHandler(itemHandler, INPUT_SLOT, INPUT_X, INPUT_Y));
        this.addSlot(new SlotItemHandler(itemHandler, BATTERY_SLOT, BATTERY_X, BATTERY_Y));
        this.addSlot(new com.miophas.singularity_iteration.common.menu.slot.OutputSlot(itemHandler, OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y));
        for (int i = 0; i < UPGRADE_SLOT_COUNT; i++) {
            addUpgradeSlot(itemHandler, UPGRADE_SLOT_START + i, UPGRADE_X, UPGRADE_Y[i]);
        }
    }

    @Override
    protected void registerMachineMoveRules() {
        super.registerMachineMoveRules();
        addCustomMoveRule(stack -> MioIcifAPI.instance().getItemAPI().isUpgrade(stack), UPGRADE_SLOT_START, UPGRADE_SLOT_START + UPGRADE_SLOT_COUNT);
    }

    @Override
    protected int getUpgradeSlotStart() { return UPGRADE_SLOT_START; }

    @Override
    protected int getUpgradeSlotCount() { return UPGRADE_SLOT_COUNT; }
}