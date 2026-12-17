package com.miophas.singularity_iteration.common.menu.huentity;

import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_generator_elc;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null") public class HeatGeneratorElcMenu extends mio_icif_machine_menu {
    public static final int BATTERY_SLOT = 0;
    public static final int COIL_SLOT_START = 1;
    public static final int COIL_SLOT_COUNT = 10;
    public static final int SLOT_COUNT = 11;

    public HeatGeneratorElcMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null);
    }

    public HeatGeneratorElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_heat_generator_elc blockEntity) {
        super(mio_icif_menus.HEAT_GENERATOR_ELC_MENU_TYPE.get(), containerId, playerInventory, blockEntity, SLOT_COUNT, 9);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new SlotItemHandler(itemHandler, BATTERY_SLOT, 8, 62) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                // 与自动化同一规则：可放电的电池（含红石/FE 桥接）+ IC2 InvSlotDischarge 的等级上限
                return isBattery(stack) && mio_icif_heat_generator_elc.isBatteryTierAllowed(stack);
            }
        });

        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 5; col++) {
                int slotIndex = COIL_SLOT_START + row * 5 + col;
                int slotX = 44 + col * 18;
                int slotY = 27 + row * 18;
                this.addSlot(new SlotItemHandler(itemHandler, slotIndex, slotX, slotY) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return stack.is(mio_icif_resources.COIL.get());
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
            }
        }
    }

    @Override
    protected int getDataSlotCount() { return 9; }

    public boolean isWorking() { return data.get(0) == 1; }
    public int getEnergy() { return data.get(1); }
    public int getMaxEnergy() { return data.get(2); }
    public int getHeat() { return data.get(3); }
    public int getMaxHeat() { return data.get(4); }
    public int getTemperature() { return data.get(5); }
    public int getCoilCount() { return data.get(6); }
    /** 对齐 IC2 TileEntityHeatSourceInventory#transmitHeat：最近一次实际被抽走的 HU。 */
    public int getTransmitHeat() { return data.get(7); }
    /** 对齐 IC2 getMaxHeatEmittedPerTick()：线圈数 × 10。 */
    public int getMaxHeatEmittedPerTick() { return data.get(8); }

    @Override
    public mio_icif_heat_generator_elc getBlockEntity() {
        return this.blockEntity instanceof mio_icif_heat_generator_elc be ? be : null;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack itemStack1 = slot.getItem();
            itemstack = itemStack1.copy();
            if (index < SLOT_COUNT) {
                if (!this.moveItemStackTo(itemStack1, SLOT_COUNT, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (isBattery(itemStack1) && mio_icif_heat_generator_elc.isBatteryTierAllowed(itemStack1)) {
                    if (!this.moveItemStackTo(itemStack1, BATTERY_SLOT, BATTERY_SLOT + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (itemStack1.is(mio_icif_resources.COIL.get())) {
                    // 线圈一个一个地放入空槽位
                    if (!moveCoilOneByOne(itemStack1)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    return ItemStack.EMPTY;
                }
            }
            if (itemStack1.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.set(itemStack1);
            }
        }
        return itemstack;
    }

    /**
     * 将线圈一个一个地放入空槽位
     * @return 是否成功移动了至少一个物品
     */
    private boolean moveCoilOneByOne(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(mio_icif_resources.COIL.get())) {
            return false;
        }

        // 找到第一个空的线圈槽位
        for (int i = 0; i < COIL_SLOT_COUNT; i++) {
            int slotIndex = COIL_SLOT_START + i;
            Slot targetSlot = this.slots.get(slotIndex);
            if (targetSlot != null && !targetSlot.hasItem()) {
                // 只移动一个物品到该槽位
                ItemStack singleItem = stack.split(1);
                targetSlot.set(singleItem);
                return true;
            }
        }
        return false;
    }

    @Override
    public void broadcastChanges() {
        if (blockEntity instanceof mio_icif_heat_generator_elc gen) {
            this.setSyncData(0, gen.isWorking() ? 1 : 0);
            this.setSyncData(1, (int) gen.getEnergyStorage().getAmount());
            this.setSyncData(2, (int) gen.getEnergyStorage().getCapacity());
            this.setSyncData(3, (int) gen.getHeatStored());
            this.setSyncData(4, (int) gen.getHeatCapacity());
            this.setSyncData(5, gen.getTemperature());
            this.setSyncData(6, gen.getCoilCount());
            this.setSyncData(7, gen.getTransmitHeat());
            this.setSyncData(8, gen.getMaxHeatEmittedPerTick());
        }
        // 0.1.11.369: send after the values are written, so the screen gets this tick's values, not last tick's.
        super.broadcastChanges();
    }

    /** 0.1.10.6: index 0 of the synced data is not a progress. */
    @Override protected int progressDataIndex() { return -1; }
}
