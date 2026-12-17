package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.network.ScannerDetailPacket;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetails;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The scanner: the scan, and what the price of the item is made of. */
public class ScannerElcMenu extends ElectricMenu<mio_icif_scanner_elc> {

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, SCANNER_X = 20, SCANNER_Y = 25, MEMORY_X = 119, MEMORY_Y = 28, BATTERY_X = 148, BATTERY_Y = 28;
    /** 0.1.11.260: goes one level up in what the price is made of. */
    public static final int BACK_BUTTON = 2;
    /** Buttons from here on open a row: this + (serial of the level % 1024) * 128 + row. */
    public static final int ROW_BUTTON = 1000;
    /** The most levels below the item. */
    private static final int MAX_DEPTH = 64;

    public final Value progress = value(mio_icif_scanner_elc::getProgress), maxProgress = value(m -> mio_icif_scanner_elc.DEFAULT_SCAN_TIME);
    public final Value scanComplete = flag(mio_icif_scanner_elc::isScanComplete), state = value(m -> m.getScanState().ordinal());
    private final Player viewer;

    public ScannerElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public ScannerElcMenu(int id, Inventory inventory, @Nullable mio_icif_scanner_elc machine) {
        super(mio_icif_menus.SCANNER_ELC_MENU_TYPE.get(), id, inventory, machine, 3);
        viewer = inventory.player;
        input(0, SCANNER_X, SCANNER_Y);
        input(1, BATTERY_X, BATTERY_Y);   // a shift-click tries the slot of the item to scan first, for a battery as well
        input(2, MEMORY_X, MEMORY_Y);
        player(inventory, 160, 218);
    }

    /** Discards the result, stores it, goes a level up or opens a row. */
    @Override
    protected boolean pressed(mio_icif_scanner_elc scanner, Player player, int button) {
        if (!MachineMenuAccess.action(player, this, scanner)) return false;
        switch (button) {
            case 0 -> { scanner.discardResult(); return true; }
            case 1 -> { return scanner.storeResult(); }
            case BACK_BUTTON -> {
                if (path.isEmpty()) return false;
                path.removeLast();
                send(scanner.viewedItem());
                return true;
            }
            default -> { return openRow(scanner, button - ROW_BUTTON); }
        }
    }

    // ---- 0.1.11.260: what the price is made of. The server keeps the opened levels and sends the one that is shown.

    /** What a level depends on: the item, its price, the recipes and the config. */
    private record Shown(ItemStack item, long generation, double price, Object recipes, boolean estimates) {
        boolean same(Shown other) {
            return other != null && ItemStack.matches(item, other.item) && generation == other.generation && Double.compare(price, other.price) == 0
                && recipes == other.recipes && estimates == other.estimates;
        }
    }

    private final List<IndependentUuValueIndex.Key> path = new ArrayList<>();
    private List<IndependentUuValueIndex.Key> rows = List.of();
    private @Nullable Shown shown;
    private @Nullable ScannerDetail detail;
    private int serial, depth;

    /** The level that is shown; null without an item (and on the client until it comes). */
    public @Nullable ScannerDetail detail() { return detail; }

    /** How many levels below the item in the Scanner. */
    public int depth() { return depth; }

    /** Goes up with each level. */
    public int serial() { return serial; }

    /** The button that opens a row of the level that is shown. */
    public int rowButton(int row) { return ROW_BUTTON + (serial & 1023) * 128 + row; }

    /** Client: the level from the server. */
    public void show(int serial, int depth, @Nullable ScannerDetail detail) {
        this.serial = serial;
        this.depth = depth;
        this.detail = detail;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (blockEntity == null || !(viewer.level() instanceof ServerLevel level)) return;
        var server = level.getServer();
        ItemStack item = blockEntity.viewedItem();
        var quote = UuQuoteBook.quote(server, item);
        Shown now = new Shown(item, UuQuoteBook.generation(server), quote == null ? 0 : quote.buckets(), server.getRecipeManager(),
            Singularity_Iteration_Config.SCANNER_ESTIMATE_OTHER_MODS.get());
        if (now.same(shown)) return;
        shown = now;
        path.clear();
        send(item);
    }

    private boolean openRow(mio_icif_scanner_elc scanner, int button) {
        int row = button & 127;
        if (button < 0 || button >> 7 != (serial & 1023) || row >= rows.size() || path.size() >= MAX_DEPTH) return false;
        path.add(rows.get(row));
        send(scanner.viewedItem());
        return true;
    }

    private void send(ItemStack item) {
        if (!(viewer instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        rows = List.of();
        ScannerDetail next = null;
        if (!item.isEmpty()) {
            var view = path.isEmpty() ? ScannerDetails.of(level.getServer(), item) : ScannerDetails.of(level.getServer(), path.getLast());
            next = view.detail();
            rows = view.keys();
        }
        show(serial + 1, path.size(), next);
        if (player.connection != null && player.connection.hasChannel(ScannerDetailPacket.TYPE))
            PacketDistributor.sendToPlayer(player, new ScannerDetailPacket(containerId, serial, depth, Optional.ofNullable(next)));
    }

    @Override public boolean stillValid(Player player) { return player.level().isClientSide || MachineMenuAccess.valid(player, blockEntity); }
}
