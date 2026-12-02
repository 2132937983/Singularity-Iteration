package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.common.network.ScannerDetailPacket;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetails;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.runtime.uu.IndependentUuValueIndex;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Container menu for the pattern scanner.
 */
@SuppressWarnings({"null"}) public class ScannerElcMenu extends mio_icif_machine_menu {

    // Slot indexes.
    public static final int SCANNER_SLOT = 0;
    public static final int BATTERY_SLOT = 1;
    public static final int MEMORY_SLOT = 2;
    public static final int SLOT_COUNT = 3;

    // Slot positions.
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, SCANNER_X = 20, SCANNER_Y = 25, MEMORY_X = 119, MEMORY_Y = 28, BATTERY_X = 148, BATTERY_Y = 28;

    /** 0.1.11.260: goes one level up in what the price is made of. */
    public static final int BACK_BUTTON = 2;
    /** Buttons from here on open a row: this + (serial of the level % 1024) * 128 + row. */
    public static final int ROW_BUTTON = 1000;
    /** The most levels below the item. */
    private static final int MAX_DEPTH = 64;

    // Data synchronization indexes.
    private static final int DATA_PROGRESS = 0;
    private static final int DATA_MAX_PROGRESS = 1;
    private static final int DATA_IS_WORKING = 2;
    private static final int DATA_ENERGY = 3;
    private static final int DATA_MAX_ENERGY = 5;
    private static final int DATA_SCAN_COMPLETE = 7;
    private static final int DATA_STATE = 8;
    private static final int DATA_UU_COST = 9;
    private static final int DATA_EU_COST = 13;
    private static final int DATA_COUNT = 16;
    /** 0.1.10.36: {@link mio_icif_scanner_elc#SOURCE_PUBLISHED} .. SOURCE_EXCLUDED. */
    private static final int DATA_PRICE_SOURCE = 15;

    public ScannerElcMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null, null);
    }

    public ScannerElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler) {
        this(containerId, playerInventory, itemHandler, null);
    }

    public ScannerElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler, @Nullable ContainerData data) {
        super(mio_icif_menus.SCANNER_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory, itemHandler, data, DATA_COUNT);
        this.viewer = playerInventory.player;
    }

    public ScannerElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_scanner_elc blockEntity) {
        super(mio_icif_menus.SCANNER_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory,
              blockEntity != null ? blockEntity.getItemHandler() : null,
              blockEntity != null ? blockEntity.getContainerData() : null, DATA_COUNT, blockEntity);
        this.viewer = playerInventory.player;
    }

    public void setSyncData(int progress, int maxProgress, boolean isWorking, int energy, int maxEnergy, boolean scanComplete, int state, int uuCostHi, int uuCostLo, int euCost) {
        this.data.set(DATA_PROGRESS, progress);
        this.data.set(DATA_MAX_PROGRESS, maxProgress);
        this.data.set(DATA_IS_WORKING, isWorking ? 1 : 0);
        com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.write(data,DATA_ENERGY,2,energy);
        com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.write(data,DATA_MAX_ENERGY,2,maxEnergy);
        this.data.set(DATA_SCAN_COMPLETE, scanComplete ? 1 : 0);
        this.data.set(DATA_STATE, state);
        com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.write(data,DATA_UU_COST,4,((long)uuCostHi<<32)|(uuCostLo&0xFFFFFFFFL));
        com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.write(data,DATA_EU_COST,2,euCost);
    }

    public int getProgress() {
        return this.data.get(DATA_PROGRESS);
    }

    public int getMaxProgress() {
        return this.data.get(DATA_MAX_PROGRESS);
    }

    public boolean isWorking() {
        return this.data.get(DATA_IS_WORKING) == 1;
    }

    public int getEnergy() {
        return (int)com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.read(data,DATA_ENERGY,2);
    }

    public int getMaxEnergy() {
        return (int)com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.read(data,DATA_MAX_ENERGY,2);
    }

    public boolean isScanComplete() {
        return this.data.get(DATA_SCAN_COMPLETE) == 1;
    }

    public int getState() {
        return this.data.get(DATA_STATE);
    }

    public double getUuCost() {
        long bits = com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.read(data,DATA_UU_COST,4);
        return Double.longBitsToDouble(bits);
    }

    /** 0.1.10.36: where the price comes from: 0 published, 1 recipes, 2 estimate, 3 excluded. */
    public int getPriceSource() {
        return this.data.get(DATA_PRICE_SOURCE);
    }

    public int getEuCost() {
        return (int)com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData.read(data,DATA_EU_COST,2);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (this.blockEntity instanceof mio_icif_scanner_elc scanner
                && com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess.action(player,this,scanner)) {
            switch (buttonId) {
                case 0: // Delete/cancel button
                    scanner.discardResult();
                    return true;
                case 1: // Save button
                    return scanner.storeResult();
                case BACK_BUTTON:
                    if (path.isEmpty()) return false;
                    path.removeLast();
                    send(scanner.viewedItem());
                    return true;
                default:
                    return openRow(scanner, buttonId - ROW_BUTTON);
            }
        }
        return false;
    }

    // ---- 0.1.11.260: what the price is made of. The server keeps the opened levels and sends the one that is shown.

    /** What a level depends on: the item, its price, the recipes and the config. */
    private record Shown(ItemStack item, long generation, double price, Object recipes, boolean estimates) {
        boolean same(Shown other) {
            return other != null && ItemStack.matches(item, other.item) && generation == other.generation && Double.compare(price, other.price) == 0
                && recipes == other.recipes && estimates == other.estimates;
        }
    }

    private final Player viewer;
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
        if (!(blockEntity instanceof mio_icif_scanner_elc scanner) || !(viewer.level() instanceof ServerLevel level)) return;
        var server = level.getServer();
        ItemStack item = scanner.viewedItem();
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

    @Override protected int getPlayerInventoryY() { return 160; }
    @Override protected int getPlayerHotbarY() { return 218; }

    @Override public boolean stillValid(Player player) {
        return player.level().isClientSide() || this.blockEntity instanceof mio_icif_scanner_elc scanner
            && com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess.valid(player,scanner);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new SlotItemHandler(itemHandler, SCANNER_SLOT, SCANNER_X, SCANNER_Y));
        this.addSlot(new SlotItemHandler(itemHandler, BATTERY_SLOT, BATTERY_X, BATTERY_Y));
        this.addSlot(new SlotItemHandler(itemHandler, MEMORY_SLOT, MEMORY_X, MEMORY_Y));
    }
}
