package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.menu.base.OverclockInfo;
import java.util.function.Predicate;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The Armory: six suits of helmet, chestplate, leggings, boots, main hand and off hand, and what the window shows of it.
 * 0.1.11.445: the window ({@link ArmoryLayout}) shows the pieces of one suit at a time; the slots of all six lie on the same places.
 */
public class ArmoryMenu extends ElectricMenu<mio_icif_armory> {

    /** The open page ({@link ArmoryLayout#VIEW}, MODIFY, SETTINGS) and the chosen suit: a client shows only their slots (-1, the server: all). */
    public int page = -1, shown = -1;
    /** The suit a shift-click fills first; -1: none. */
    private int chosen = -1;
    /** Client: the bay the window was opened at, or -1. */
    public final int openedAt;

    private final Value automationMode = value(m -> m.automation().ordinal());
    public final Value bound = flag(m -> m.owner() != null), mana = value(mio_icif_armory::mana);
    public final Value maintenanceState = value(m -> m.maintenance().state()), etaTicks = value(m -> m.maintenance().etaTicks()),
        pendingPieces = value(m -> m.maintenance().pendingPieces()), euNeeded = value(m -> m.maintenance().euNeeded()),
        manaNeeded = value(m -> m.maintenance().manaNeeded());
    /** 0.1.11.445: ticks until the suit under way is worn; the suit serviced first (-1: none); the player's Wingmen and how many are allowed. */
    public final Value busy = value(mio_icif_armory::busyLeft), first = value(mio_icif_armory::serviceFirst), wingmen, wingmenMax;
    /** 0.1.11.445: ticks until each suit is whole and full ({@link ArmoryMaintenance#suitEta}). */
    public final Values suitEta = values(mio_icif_armory.SETS, m -> m.maintenance().suitEta());

    public ArmoryMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, null, opened);
    }

    public ArmoryMenu(int id, Inventory inventory, @Nullable mio_icif_armory machine) { this(id, inventory, machine, null); }

    private ArmoryMenu(int id, Inventory inventory, @Nullable mio_icif_armory machine, @Nullable FriendlyByteBuf opened) {
        super(ArmoryRegistry.ARMORY_MENU.get(), id, inventory, machine, mio_icif_armory.SLOT_COUNT);
        if (opened != null) blockPos = opened.readBlockPos();
        openedAt = opened != null && opened.isReadable() ? Math.min(mio_icif_armory.SETS, opened.readUnsignedByte()) - 1 : -1;
        Player player = inventory.player;
        wingmen = value(m -> player instanceof ServerPlayer p ? WingmanService.count(p) : 0);
        wingmenMax = value(m -> WingmanConfig.maxPerPlayer());
        battery(mio_icif_armory.BATTERY_SLOT, ArmoryLayout.BATTERY_X, ArmoryLayout.BATTERY_Y);
        for (int set = 0; set < mio_icif_armory.SETS; set++) for (int col = 0; col < mio_icif_armory.PIECES; col++) {
            ArmoryPiece piece = ArmoryPiece.COLUMNS[col];
            int row = set;
            // 0.1.11.307 (audit S6): the positions of a suit out as a Wingman are kept for it (automation already respected this)
            addSlot(new MachineSlot(mio_icif_armory.slotOf(set, piece), ArmoryLayout.PIECE_X + col * 18, ArmoryLayout.PIECE_Y, 1,
                stack -> ArmoryRules.fits(stack, piece) && !(machine != null && machine.deployed(row))) {
                    @Override public boolean isActive() { return shown < 0 || shown == row; }
                }.setBackground(InventoryMenu.BLOCK_ATLAS, emptyIcon(piece)));
        }
        paged(ArmoryLayout.MODIFY, mio_icif_armory.MOD_SLOT, ArmoryLayout.MOD_X, ArmoryLayout.MOD_Y, mio_icif_armory::isModItem);
        for (int i = 0; i < mio_icif_armory.UPGRADES; i++)
            paged(ArmoryLayout.SETTINGS, mio_icif_armory.UPGRADE_SLOT + i, ArmoryLayout.UPGRADE_X + i * 18, ArmoryLayout.UPGRADE_Y, mio_icif_armory::isArmoryUpgrade);
        player(inventory, ArmoryLayout.INVENTORY_Y, ArmoryLayout.HOTBAR_Y);
    }

    /** The player chose suit {@code set} (both sides: the client shows it, the server fills it first). */
    public void choose(int set) { chosen = set; }

    /** Button {@code n}: the player chose suit {@code n}. */
    @Override
    protected boolean pressed(mio_icif_armory machine, Player player, int button) {
        if (button < 0 || button >= mio_icif_armory.SETS) return false;
        choose(button);
        return true;
    }

    private void paged(int side, int index, int x, int y, Predicate<ItemStack> accepts) {
        addSlot(new MachineSlot(index, x, y, Integer.MAX_VALUE, accepts) {
            @Override public boolean isActive() { return page < 0 || page == side; }
        });
    }

    /** 0.1.11.445: a double click gathers a stack from the inventory, not what is stored or built in here: its page may not even be open. */
    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) { return slot.container instanceof Inventory && super.canTakeItemForPickAll(stack, slot); }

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
     * slot of the chosen suit (0.1.11.445), then of a suit that has other pieces, then of any suit; modules and upgrades go to
     * their own slots.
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
        for (int i = -1; i < mio_icif_armory.SETS; i++) {
            int set = i < 0 ? chosen : i;
            if (set < 0) continue;
            boolean partial = i < 0;
            int free = -1;
            for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
                int index = mio_icif_armory.slotOf(set, piece);
                if (slots.get(index).hasItem()) partial = true;
                else if (free < 0 && ArmoryRules.fits(stack, piece) && slots.get(index).mayPlace(stack)) free = index;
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

    @Override public boolean stillValid(Player player) {
        return blockEntity == null ? super.stillValid(player) : blockEntity.mayAccess(player) && (super.stillValid(player) || atHangar(player));
    }

    /** 0.1.11.445: the window opened at a bay of the hangar stays open there; the Armory itself may stand 16 blocks away. */
    private boolean atHangar(Player player) {
        if (player.level().isClientSide || !player.isAlive() || blockEntity.isRemoved() || blockEntity.getLevel() != player.level()) return false;
        ArmoryHangarBlockEntity hangar = blockEntity.activeHangar();
        return hangar != null && hangar.getBlockPos().getCenter().distanceToSqr(player.position()) <= 81
            && player.level().getBlockEntity(blockEntity.getBlockPos()) == blockEntity;
    }
}
