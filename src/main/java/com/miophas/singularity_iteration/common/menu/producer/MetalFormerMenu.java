package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Menu for the metal former.
 */
@SuppressWarnings("null")
public class MetalFormerMenu extends mio_icif_machine_menu {

    public static final int INPUT_SLOT = 0;
    public static final int BATTERY_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;
    public static final int PLUGIN_SLOT_1 = 3;
    public static final int PLUGIN_SLOT_COUNT = 4;
    public static final int SLOT_COUNT = 7;

    private static final int INPUT_X = MergedSlots.Former.IN_X;
    private static final int INPUT_Y = MergedSlots.Former.IN_Y;
    private static final int BATTERY_X = MergedSlots.BATTERY_X;
    private static final int BATTERY_Y = MergedSlots.BATTERY_Y;   // 0.1.11.118: the furnace block (bolt between input and battery)
    private static final int OUTPUT_X = MergedSlots.Former.OUT_X;
    private static final int OUTPUT_Y = MergedSlots.Former.OUT_Y;

    // Position of the plugin slots (free slots).
    private static final int PLUGIN_X = 152;
    private static final int PLUGIN_Y_START = 8;
    private static final int PLUGIN_SLOT_SPACING = 18;

    private final ContainerLevelAccess access;

    public MetalFormerMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null);
    }

    public MetalFormerMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_metal_former blockEntity) {
        super(mio_icif_menus.METAL_FORMER_MENU_TYPE.get(), containerId, SLOT_COUNT,
            playerInventory,
            blockEntity != null ? (IItemHandler) blockEntity.getItemHandler() : null,
            null, DATA_COUNT, blockEntity);

        this.access = ContainerLevelAccess.create(playerInventory.player.level(),
            blockEntity != null ? blockEntity.getBlockPos() : playerInventory.player.blockPosition());

        // Register the quick-move rules.
        registerMachineMoveRules();
    }

    @Override
    protected void addMachineSlots() {
        // Input slot.
        addInputSlot(INPUT_SLOT, INPUT_X, INPUT_Y);

        // Battery slot.
        addBatterySlot(BATTERY_SLOT, BATTERY_X, BATTERY_Y);

        // Output slot.
        addOutputSlot(OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y);

        for (int i = 0; i < PLUGIN_SLOT_COUNT; i++) {
            addUpgradeSlot(itemHandler, PLUGIN_SLOT_1 + i, PLUGIN_X, PLUGIN_Y_START + i * PLUGIN_SLOT_SPACING);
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
        return OUTPUT_SLOT;
    }

    @Override
    protected int getOutputSlotCount() {
        return 1;
    }

    @Override
    protected int getBatterySlotIndex() {
        return BATTERY_SLOT;
    }

    @Override
    protected int getUpgradeSlotStart() {
        return PLUGIN_SLOT_1;
    }

    @Override
    protected int getUpgradeSlotCount() {
        return PLUGIN_SLOT_COUNT;
    }

    @Override
    public mio_icif_metal_former getBlockEntity() {
        return this.blockEntity instanceof mio_icif_metal_former be ? be : null;
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        var be = getBlockEntity();
        if (be != null) {
            return be.isItemValidForSlot(INPUT_SLOT, stack);
        }
        return true;
    }

    /** 0.1.11.115: data 6 status (ProcessStatus), 7 EU/t of the current recipe (0-5 as before). */
    public static final int DATA_COUNT = 8;

    public int getStatus() { return data.get(6); }
    public int getPower() { return data.get(7); }

    // ---- 0.1.11.115: the instrument screen layout (248 x 204; docs/gui_processing_machines.md) ----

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

    public mio_icif_block_metal_former.MetalFormerMode getMode() {
        int modeIndex = data.get(5);
        return mio_icif_block_metal_former.MetalFormerMode.values()[modeIndex % 3];
    }

    @Override
    public boolean stillValid(Player player) {
        return this.access.evaluate((level, pos) ->
            level.getBlockState(pos).getBlock() instanceof com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former
                && player.distanceToSqr((double) pos.getX() + 0.5, (double) pos.getY() + 0.5, (double) pos.getZ() + 0.5) <= 64.0,
            true);
    }

    @Override
    public void broadcastChanges() {
        var be = getBlockEntity();
        if (be != null) {
            this.setSyncData(0, be.getProgress());
            this.setSyncData(1, be.getMaxProgress());
            this.setSyncData(2, be.isWorking() ? 1 : 0);
            this.setSyncData(3, (int) be.getEnergyStorage().getAmount());
            this.setSyncData(4, (int) be.getEnergyStorage().getCapacity());
            this.setSyncData(5, be.getMode().ordinal());
            this.setSyncData(6, be.processStatus());
            this.setSyncData(7, (int) Math.min(Short.MAX_VALUE, be.getEffectiveEnergyPerTick()));
        }
        // 0.1.11.369: send after the values are written, so the screen gets this tick's values, not last tick's.
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        var be = getBlockEntity();
        if (be == null || id != 0) {
            return false;
        }

        // Get the current mode and switch to the next mode.
        mio_icif_metal_former.MetalFormerMode currentMode = be.getMode();
        mio_icif_metal_former.MetalFormerMode nextMode = switch (currentMode) {
            case ROLLING -> mio_icif_metal_former.MetalFormerMode.CUTTING;
            case CUTTING -> mio_icif_metal_former.MetalFormerMode.EXTRUDING;
            case EXTRUDING -> mio_icif_metal_former.MetalFormerMode.ROLLING;
        };

        // Set the new mode.
        be.setMode(nextMode);
        if (be.getLevel() != null) be.getLevel().playSound(null, be.getBlockPos(),
            com.miophas.singularity_iteration.common.registry.mio_icif_sounds.METAL_FORMER_SWITCH.get(),
            net.minecraft.sounds.SoundSource.BLOCKS, 0.9F, 0.95F + player.getRandom().nextFloat() * 0.1F);

        // Update the block state.
        if (be.getLevel() != null) {
            be.getLevel().setBlockAndUpdate(be.getBlockPos(),
                be.getBlockState().setValue(mio_icif_block_metal_former.MODE,
                    mio_icif_block_metal_former.MetalFormerMode.valueOf(nextMode.name())));
            be.getLevel().sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), 3);
        }

        return true;
    }
}