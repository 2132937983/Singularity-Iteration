package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_induction_elc;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings({"null"}) public class InductionElcMenu extends mio_icif_machine_menu {
    public static final int INPUT_SLOT_1 = 0;
    public static final int INPUT_SLOT_2 = 1;
    public static final int BATTERY_SLOT = 2;
    public static final int OUTPUT_SLOT_1 = 3;
    public static final int OUTPUT_SLOT_2 = 4;
    public static final int UPGRADE_SLOT_1 = 5;
    public static final int UPGRADE_SLOT_2 = 6;
    public static final int SLOT_COUNT = 7;

    public InductionElcMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null);
    }

    public InductionElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_induction_elc blockEntity) {
        super(mio_icif_menus.INDUCTION_ELC_MENU_TYPE.get(), containerId, playerInventory, blockEntity, SLOT_COUNT, 15);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new SlotItemHandler(itemHandler, INPUT_SLOT_1, MergedSlots.Induction.IN_A_X, MergedSlots.Induction.IN_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return itemHandler.isItemValid(INPUT_SLOT_1, stack);
            }
        });
        this.addSlot(new SlotItemHandler(itemHandler, INPUT_SLOT_2, MergedSlots.Induction.IN_B_X, MergedSlots.Induction.IN_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return itemHandler.isItemValid(INPUT_SLOT_2, stack);
            }
        });
        this.addSlot(new SlotItemHandler(itemHandler, BATTERY_SLOT, MergedSlots.BATTERY_X, MergedSlots.BATTERY_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return MioIcifAPI.instance().getItemAPI().isBattery(stack);
            }
        });
        this.addSlot(new SlotItemHandler(itemHandler, OUTPUT_SLOT_1, MergedSlots.Induction.OUT_X, MergedSlots.Induction.OUT_A_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(net.minecraft.world.entity.player.Player player, ItemStack stack) {
                super.onTake(player, stack);
                collectXp(player);   // taking smelted items pours the banked XP straight into the XP bar
            }
        });
        this.addSlot(new SlotItemHandler(itemHandler, OUTPUT_SLOT_2, MergedSlots.Induction.OUT_X, MergedSlots.Induction.OUT_B_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(net.minecraft.world.entity.player.Player player, ItemStack stack) {
                super.onTake(player, stack);
                collectXp(player);   // taking smelted items pours the banked XP straight into the XP bar
            }
        });
        this.addUpgradeSlot(UPGRADE_SLOT_1, 152, 26);
        this.addUpgradeSlot(UPGRADE_SLOT_2, 152, 44);
    }

    @Override
    protected int getBatterySlotIndex() { return BATTERY_SLOT; }

    @Override
    protected int getDataSlotCount() { return 15; }

    /** 0.1.9.1: the Thermal Retention Unit goes into this furnace's upgrade slots. */
    @Override
    protected boolean acceptsThermalRetention() { return true; }

    /** 0.1.11.113: data 11 status (ProcessStatus), 12 °C, 13 EU/t now (heater and melt), 14 smelting rate ‰. */
    public int getStatus() { return data.get(11); }
    public int getTemperature() { return data.get(12); }
    public int getPowerNow() { return data.get(13); }
    public int getSmeltRatePermille() { return data.get(14); }

    // ---- 0.1.11.113: the instrument screen layout (248 x 204; docs/gui_processing_machines.md) ----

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

    /** 0.1.9.1: heat hold switch on. */
    public boolean isHeatHold() { return (data.get(9) & 1) != 0; }
    /** 0.1.9.1: a Thermal Retention Unit is installed. */
    public boolean isInsulated() { return (data.get(9) & 2) != 0; }
    /** Seconds until full heat (0 when full). */
    public int secondsToFullHeat() { return data.get(10); }

    public int getProgress1() { return data.get(0); }
    public int getMaxProgress1() { return data.get(1); }
    public int getProgress2() { return data.get(2); }
    public int getMaxProgress2() { return data.get(3); }
    public boolean isWorking() { return data.get(4) == 1; }
    public int getHeatPercent() { return data.get(7); }
    /** Banked XP x10. */
    public int getStoredXpTenths() { return data.get(8); }

    public static final int BUTTON_COLLECT_XP = 0, BUTTON_HEAT_HOLD = 1;

    void collectXp(net.minecraft.world.entity.player.Player player) {
        if (blockEntity instanceof mio_icif_induction_elc induction && player instanceof net.minecraft.server.level.ServerPlayer sp) induction.collectExperience(sp);
    }

    @Override
    public boolean clickMenuButton(net.minecraft.world.entity.player.Player player, int id) {
        if (id == BUTTON_HEAT_HOLD) {
            if (blockEntity instanceof mio_icif_induction_elc induction) induction.toggleHeatHold();
            return true;
        }
        if (id != BUTTON_COLLECT_XP) return false;
        collectXp(player);
        return true;
    }

    @Override
    public void removed(net.minecraft.world.entity.player.Player player) {
        super.removed(player);
        collectXp(player);
    }

    @Override
    public int getEnergy() { return data.get(5); }

    @Override
    public int getMaxEnergy() { return data.get(6); }

    public int getProgressPixels() {
        int progress = getProgress1();
        int maxProgress = getMaxProgress1();
        if (maxProgress == 0) return 0;
        return (progress * 24) / maxProgress;
    }

    @Override
    public void broadcastChanges() {
        if (blockEntity instanceof mio_icif_induction_elc induction) {
            this.setSyncData(0, induction.getProgress1());
            this.setSyncData(1, induction.getMaxProgress1());
            this.setSyncData(2, induction.getProgress2());
            this.setSyncData(3, induction.getMaxProgress2());
            this.setSyncData(4, induction.isWorking() ? 1 : 0);
            this.setSyncData(5, (int) induction.getEnergyStorage().getAmount());
            this.setSyncData(6, (int) induction.getEnergyStorage().getCapacity());
            this.setSyncData(7, induction.getHeatPercent());
            this.setSyncData(8, (int) Math.min(Integer.MAX_VALUE, induction.getStoredExperience() * 10));
            this.setSyncData(9, (induction.heatHold() ? 1 : 0) | (induction.thermalRetention() ? 2 : 0));
            this.setSyncData(10, (induction.ticksToFullHeat() + 19) / 20);
            this.setSyncData(11, induction.processStatus());
            this.setSyncData(12, (int) Math.round(induction.temperature()));
            this.setSyncData(13, (int) Math.min(Integer.MAX_VALUE, induction.getCurrentEnergyCost()));
            this.setSyncData(14, (int) Math.round(induction.smeltRate() * 1000));
        }
        // 0.1.11.369: send after the values are written, so the screen gets this tick's values, not last tick's.
        super.broadcastChanges();
    }

    /** 0.1.10.6: index 0 of the synced data is not a progress. */
    @Override protected int progressDataIndex() { return -1; }
}
