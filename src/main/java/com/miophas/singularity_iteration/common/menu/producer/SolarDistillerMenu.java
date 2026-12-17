package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_solar_distiller;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings({"null"}) public class SolarDistillerMenu extends mio_icif_machine_menu {
    public static final int WATER_INPUT_SLOT = 0;
    public static final int DISTILLED_INPUT_SLOT = 1;
    public static final int WATER_OUTPUT_SLOT = 2;
    public static final int DISTILLED_OUTPUT_SLOT = 3;
    public static final int UPGRADE_SLOT_1 = 4;
    public static final int UPGRADE_SLOT_2 = 5;
    public static final int SLOT_COUNT = 6;
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240;
    /** 0.1.11.266: after working, progress, water and distilled water: the group's size and working count (one word each),
     *  then its water, room, distilled water and room (two 16-bit words each, low first). */
    public static final int GROUP = 4, GROUP_WORKING = 5, GROUP_WATER = 6, GROUP_WATER_ROOM = 8, GROUP_DISTILLED = 10, GROUP_DISTILLED_ROOM = 12;
    /** 0.1.11.266: the map of the group (this one's cell, then two bits a cell, eight cells a word) and why it stops. */
    public static final int MAP_W = 16, MAP_H = 6, MAP_WORDS = MAP_W * MAP_H / 8, SELF = 14, REASON = SELF + 1 + MAP_WORDS, DATA_COUNT = REASON + 1;

    public SolarDistillerMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null, null);
    }

    public SolarDistillerMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler) {
        this(containerId, playerInventory, itemHandler, null);
    }

    public SolarDistillerMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler, @Nullable ContainerData data) {
        super(mio_icif_menus.SOLAR_DISTILLER_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory, itemHandler, data, DATA_COUNT);
    }

    public SolarDistillerMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_solar_distiller blockEntity) {
        this(containerId, playerInventory,
              blockEntity != null ? blockEntity.getItemHandler() : null,
              blockEntity != null ? blockEntity.getContainerData() : null, blockEntity);
    }

    public SolarDistillerMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler,
                              @Nullable ContainerData data, @Nullable mio_icif_solar_distiller blockEntity) {
        super(mio_icif_menus.SOLAR_DISTILLER_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory,
              itemHandler, data, DATA_COUNT, blockEntity);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new SlotItemHandler(itemHandler, WATER_INPUT_SLOT, 8, 18));
        this.addSlot(new SlotItemHandler(itemHandler, DISTILLED_INPUT_SLOT, 152, 18));
        this.addSlot(new SlotItemHandler(itemHandler, WATER_OUTPUT_SLOT, 8, 38));
        this.addSlot(new SlotItemHandler(itemHandler, DISTILLED_OUTPUT_SLOT, 152, 38));
        this.addUpgradeSlot(UPGRADE_SLOT_1, 152, 8);
        this.addUpgradeSlot(UPGRADE_SLOT_2, 152, 26);
    }

    // 0.1.11.266: the machine chamber, 176 x 240, the player inventory from y 160
    @Override
    protected int getPlayerInventoryY() { return 160; }

    @Override
    protected int getPlayerHotbarY() { return 218; }

    @Override
    protected int getDataSlotCount() { return DATA_COUNT; }

    public boolean isWorking() { return data.get(0) == 1; }
    public int getProgress() { return data.get(1); }
    public int getWaterAmount() { return data.get(2); }
    public int getDistilledAmount() { return data.get(3); }
    private int wide(int first) { return (int) com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.read(data, first, 2); }
    /** 0.1.11.266: how many are in its group (1 alone), and how many of them work. */
    public int getGroupSize() { return Math.max(1, data.get(GROUP) & 0xFFFF); }
    public int getGroupWorking() { return data.get(GROUP_WORKING) & 0xFFFF; }
    /** 0.1.11.266: the group's water and distilled water, and room for how much. */
    public int getGroupWater() { return wide(GROUP_WATER); }
    public int getGroupWaterRoom() { return wide(GROUP_WATER_ROOM); }
    public int getGroupDistilled() { return wide(GROUP_DISTILLED); }
    public int getGroupDistilledRoom() { return wide(GROUP_DISTILLED_ROOM); }
    /** 0.1.11.266: why it does not work, see the distiller's REASON_ values (0: it works). */
    public int getReason() { return data.get(REASON) & 0xFFFF; }
    /** 0.1.11.266: this one's cell on the map (x + MAP_W y). */
    public int getSelfCell() { return data.get(SELF) & 0xFFFF; }
    /** 0.1.11.266: what is on the map at (x, y), north up: see the distiller's CELL_ values. */
    public int getCell(int x, int y) {
        if (x < 0 || y < 0 || x >= MAP_W || y >= MAP_H) return 0;
        int i = x + MAP_W * y;
        return (data.get(SELF + 1 + i / 8) & 0xFFFF) >>> (2 * (i % 8)) & 3;
    }

    @Override
    public void broadcastChanges() {
        if (blockEntity instanceof mio_icif_solar_distiller distiller) {
            setSyncData(0, distiller.isWorking() ? 1 : 0);
            setSyncData(1, distiller.getProgress());
            setSyncData(2, distiller.getWaterTank().getFluidAmount());
            setSyncData(3, distiller.getDistilledTank().getFluidAmount());
        }
        // 0.1.11.369: send after the values are written, so the screen gets this tick's values, not last tick's.
        super.broadcastChanges();
    }

    protected void addCustomMoveRules() {
        addCustomMoveRule(stack -> MioIcifAPI.instance().getItemAPI().isUpgrade(stack), UPGRADE_SLOT_1, SLOT_COUNT);
    }

    /** 0.1.10.6: the progress is at index 1 of the synced data. */
    @Override protected int progressDataIndex() { return 1; }
}
