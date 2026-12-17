package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Ore washing plant menu.
 */
@SuppressWarnings("null")
public class WasherElcMenu extends mio_icif_machine_menu {

    public static final int INPUT_SLOT = 0;
    public static final int OUTPUT_SLOT_1 = 1;
    public static final int OUTPUT_SLOT_2 = 2;
    public static final int OUTPUT_SLOT_3 = 3;
    public static final int BATTERY_SLOT = 4;
    public static final int WATER_BUCKET_SLOT = 5;
    public static final int EMPTY_BUCKET_SLOT = 6;
    public static final int UPGRADE_SLOT_START = 7;
    public static final int SLOT_COUNT = 11;

    // 0.1.11.114: two columns on the left of the instrument screen
    private static final int INPUT_X = MergedSlots.Washer.IN_X;
    private static final int INPUT_Y = MergedSlots.Washer.IN_Y;
    private static final int[] OUTPUT_X = {MergedSlots.Washer.OUT_X, MergedSlots.Washer.OUT_X, MergedSlots.Washer.OUT_X};   // 0.1.11.118: the furnace block
    private static final int[] OUTPUT_Y = {MergedSlots.Washer.OUT_TOP_Y, MergedSlots.Washer.OUT_TOP_Y + MergedSlots.Washer.OUT_STEP, MergedSlots.Washer.OUT_TOP_Y + 2 * MergedSlots.Washer.OUT_STEP};
    private static final int BATTERY_X = MergedSlots.BATTERY_X;
    private static final int BATTERY_Y = MergedSlots.BATTERY_Y;
    private static final int WATER_BUCKET_X = MergedSlots.LEFT_X;
    private static final int WATER_BUCKET_Y = MergedSlots.LEFT_TOP_Y;
    private static final int EMPTY_BUCKET_X = MergedSlots.LEFT_X;
    private static final int EMPTY_BUCKET_Y = MergedSlots.LEFT_SECOND_Y;   // beside the water bucket
    private static final int UPGRADE_X = 152;
    private static final int[] UPGRADE_Y = {8, 26, 44, 62};

    private final ContainerLevelAccess access;
    public final mio_icif_washer_elc blockEntity;

    public WasherElcMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null);
    }

    public WasherElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_washer_elc blockEntity) {
        super(mio_icif_menus.WASHER_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT,
            playerInventory,
            blockEntity != null ? (IItemHandler) blockEntity.getItemHandler() : null,
            null, DATA_COUNT, blockEntity);

        this.access = ContainerLevelAccess.create(playerInventory.player.level(),
            blockEntity != null ? blockEntity.getBlockPos() : playerInventory.player.blockPosition());
        this.blockEntity = blockEntity;

        addCustomMoveRule(
            stack -> stack.is(Items.WATER_BUCKET) || mio_icif_cells.isCellContainingFluid(stack, Fluids.WATER),
            WATER_BUCKET_SLOT, WATER_BUCKET_SLOT + 1);
        registerMachineMoveRules();
    }

    @Override
    protected void addMachineSlots() {
        addInputSlot(INPUT_SLOT, INPUT_X, INPUT_Y);
        for (int i = 0; i < 3; i++) {
            addOutputSlot(OUTPUT_SLOT_1 + i, OUTPUT_X[i], OUTPUT_Y[i]);
        }
        addBatterySlot(BATTERY_SLOT, BATTERY_X, BATTERY_Y);
        this.addSlot(new SlotItemHandler(itemHandler, WATER_BUCKET_SLOT, WATER_BUCKET_X, WATER_BUCKET_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                boolean isWaterContainer = stack.is(Items.WATER_BUCKET) || mio_icif_cells.isCellContainingFluid(stack, Fluids.WATER);
                if (!isWaterContainer || !itemHandler.isItemValid(WATER_BUCKET_SLOT, stack)) return false;
                int amount = blockEntity != null ? blockEntity.getFluidAmount() : getFluidAmount();
                int capacity = blockEntity != null ? blockEntity.getFluidCapacity() : getFluidCapacity();
                return capacity > 0 && amount < capacity;
            }
        });
        addOutputSlot(EMPTY_BUCKET_SLOT, EMPTY_BUCKET_X, EMPTY_BUCKET_Y);
        for (int i = 0; i < 4; i++) {
            addUpgradeSlot(UPGRADE_SLOT_START + i, UPGRADE_X, UPGRADE_Y[i]);
        }
    }

    @Override
    protected int getInputSlotStart() {
        return INPUT_SLOT;
    }

    @Override
    protected int getInputSlotCount() {
        return 1;
    }

    @Override
    protected int getOutputSlotStart() {
        return OUTPUT_SLOT_1;
    }

    @Override
    protected int getOutputSlotCount() {
        return 3;
    }

    @Override
    protected int getBatterySlotIndex() {
        return BATTERY_SLOT;
    }

    @Override
    protected int getUpgradeSlotStart() {
        return UPGRADE_SLOT_START;
    }

    @Override
    protected int getUpgradeSlotCount() {
        return 4;
    }

    /** 0.1.11.114: data 7 status (ProcessStatus), 8 water flow per washing mB, 9 net water per washing mB (0-6 as before). */
    public static final int DATA_COUNT = 10;

    public int getStatus() { return data.get(7); }
    public int getGrossWater() { return data.get(8); }
    public int getNetWater() { return data.get(9); }

    // ---- 0.1.11.114: the instrument screen layout (248 x 204; docs/gui_processing_machines.md) ----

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

    public int getFluidAmount() {
        return data.get(5);
    }

    public int getFluidCapacity() {
        return data.get(6);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.access.evaluate((level, pos) ->
            com.miophas.singularity_iteration.common.machine.StandardMachineBlock.is(level.getBlockState(pos), com.miophas.singularity_iteration.common.machine.StandardMachines.ORE_WASHER)   // 0.1.11.376
                && player.distanceToSqr((double) pos.getX() + 0.5, (double) pos.getY() + 0.5, (double) pos.getZ() + 0.5) <= 64.0,
            true);
    }

    @Override
    public void broadcastChanges() {
        if (blockEntity != null) {
            this.setSyncData(0, blockEntity.getProgress());
            this.setSyncData(1, blockEntity.getMaxProgress());
            this.setSyncData(2, blockEntity.isWorking() ? 1 : 0);
            int energy = (int) blockEntity.getEnergyStorage().getAmount();
            int maxEnergy = (int) blockEntity.getEnergyStorage().getCapacity();
            this.setSyncData(3, energy);
            this.setSyncData(4, maxEnergy);
            this.setSyncData(5, blockEntity.getFluidAmount());
            this.setSyncData(6, blockEntity.getFluidCapacity());
            this.setSyncData(7, blockEntity.processStatus());
            this.setSyncData(8, (int) Math.min(Short.MAX_VALUE, blockEntity.grossWaterPerOperation()));
            this.setSyncData(9, (int) Math.min(Short.MAX_VALUE, blockEntity.netWaterPerOperation()));
        }
        // 0.1.11.369: send after the values are written, so the screen gets this tick's values, not last tick's.
        super.broadcastChanges();
    }
}
