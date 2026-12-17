package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.menu.base.OverclockInfo;
import java.util.function.Predicate;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The Armory: six suits of helmet, chestplate, leggings, boots, main hand and off hand, and what the side panel shows. */
public class ArmoryMenu extends ElectricMenu<mio_icif_armory> {

    public static final int GRID_X = 66, GRID_Y = 19, ROW_H = 18, BATTERY_X = 8, BATTERY_Y = 130, GUI_HEIGHT = 232;
    /** 0.1.11.314: the module slot sits on the side panel's Modify page, the upgrade slots on its Settings page. */
    public static final int MOD_SLOT_X = 181, MOD_SLOT_Y = 197, UPGRADE_X = 181, UPGRADE_Y = 100;
    /** 0.1.11.314: the side panel pages; the client menu shows only the slots of the open page (-1, the server: all). */
    public static final int SIDE_VIEW = 0, SIDE_MOD = 1, SIDE_SET = 2;
    public int sideTab = -1;

    private final Value automationMode = value(m -> m.automation().ordinal());
    public final Value bound = flag(m -> m.owner() != null), mana = value(mio_icif_armory::mana);
    public final Value maintenanceState = value(m -> m.maintenance().state()), etaTicks = value(m -> m.maintenance().etaTicks()),
        pendingPieces = value(m -> m.maintenance().pendingPieces()), euNeeded = value(m -> m.maintenance().euNeeded()),
        manaNeeded = value(m -> m.maintenance().manaNeeded());

    public ArmoryMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (mio_icif_armory) null);
        blockPos = opened.readBlockPos();
    }

    public ArmoryMenu(int id, Inventory inventory, @Nullable mio_icif_armory machine) {
        super(ArmoryRegistry.ARMORY_MENU.get(), id, inventory, machine, mio_icif_armory.SLOT_COUNT);
        battery(mio_icif_armory.BATTERY_SLOT, BATTERY_X, BATTERY_Y);
        for (int set = 0; set < mio_icif_armory.SETS; set++) for (int col = 0; col < mio_icif_armory.PIECES; col++) {
            ArmoryPiece piece = ArmoryPiece.COLUMNS[col];
            int row = set;
            // 0.1.11.307 (audit S6): the positions of a suit out as a Wingman are kept for it (automation already respected this)
            addSlot(new MachineSlot(mio_icif_armory.slotOf(set, piece), GRID_X + col * 18, GRID_Y + set * ROW_H, 1,
                stack -> ArmoryRules.fits(stack, piece) && !(machine != null && machine.deployed(row)))
                .setBackground(InventoryMenu.BLOCK_ATLAS, emptyIcon(piece)));
        }
        paged(SIDE_MOD, mio_icif_armory.MOD_SLOT, MOD_SLOT_X, MOD_SLOT_Y, mio_icif_armory::isModItem);
        for (int i = 0; i < mio_icif_armory.UPGRADES; i++)
            paged(SIDE_SET, mio_icif_armory.UPGRADE_SLOT + i, UPGRADE_X + i * 18, UPGRADE_Y, mio_icif_armory::isArmoryUpgrade);
        player(inventory, 150, 208);
    }

    private void paged(int page, int index, int x, int y, Predicate<ItemStack> accepts) {
        addSlot(new MachineSlot(index, x, y, Integer.MAX_VALUE, accepts) {
            @Override public boolean isActive() { return sideTab < 0 || sideTab == page; }
        });
    }

    /** 0.1.11.291: overclockers speed up the repair here; the machine overclock slider does not apply. */
    @Override public OverclockInfo overclockInfo() { return null; }

    /** Vanilla empty-slot silhouettes so each column reads at a glance. */
    private static ResourceLocation emptyIcon(ArmoryPiece piece) {
        return switch (piece) {
            case HEAD -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
            case CHEST -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
            case LEGS -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
            case FEET -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
            case OFFHAND -> InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
            case MAINHAND -> ResourceLocation.withDefaultNamespace("item/empty_slot_sword");
        };
    }

    /**
     * 0.1.8.0: a shift-click fills a suit slot first (an electric armor piece went to the battery slot): an empty matching
     * slot of a suit that has other pieces, then of any suit; modules and upgrades go to their own slots.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= mio_icif_armory.SLOT_COUNT && index < slots.size()) {
            Slot source = slots.get(index);
            ItemStack stack = source.getItem(), before = stack.copy();
            int first = stack.isEmpty() ? -1 : mio_icif_armory.isModItem(stack) ? mio_icif_armory.MOD_SLOT
                : mio_icif_armory.isArmoryUpgrade(stack) ? mio_icif_armory.UPGRADE_SLOT : -1;
            int target = stack.isEmpty() ? -1 : suitSlotFor(stack);
            if (first >= 0 && moveItemStackTo(stack, first, first + (first == mio_icif_armory.MOD_SLOT ? 1 : mio_icif_armory.UPGRADES), false)
                || target >= 0 && moveItemStackTo(stack, target, target + 1, false)) {
                source.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
                return before;
            }
        }
        return super.quickMoveStack(player, index);
    }

    /** The best empty suit slot for {@code stack}, or -1. */
    private int suitSlotFor(ItemStack stack) {
        int firstFree = -1;
        for (int set = 0; set < mio_icif_armory.SETS; set++) {
            boolean partial = false;
            int free = -1;
            for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
                int index = mio_icif_armory.slotOf(set, piece);
                if (slots.get(index).hasItem()) partial = true;
                else if (free < 0 && ArmoryRules.fits(stack, piece)) free = index;
            }
            if (free < 0) continue;
            if (partial) return free;
            if (firstFree < 0) firstFree = free;
        }
        return firstFree;
    }

    public mio_icif_armory.Automation automation() {
        return mio_icif_armory.Automation.values()[Math.floorMod(automationMode.get(), mio_icif_armory.Automation.values().length)];
    }

    @Override public boolean stillValid(Player player) { return (blockEntity == null || blockEntity.mayAccess(player)) && super.stillValid(player); }
}
