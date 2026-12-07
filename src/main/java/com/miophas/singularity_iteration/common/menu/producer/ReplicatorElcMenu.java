package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.integration.ae2.Ae2Plugin;
import com.miophas.singularity_iteration.common.network.ReplicatorPackets;
import com.miophas.singularity_iteration.common.processing.ReplicationQueue;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Container menu class for the replicator.
 */
@SuppressWarnings({"null"}) public class ReplicatorElcMenu extends mio_icif_machine_menu {

    // 槽位索引
    public static final int UU_CELL_SLOT = 0;
    public static final int EMPTY_CELL_SLOT = 1;
    public static final int MEMORY_SLOT = 2;
    public static final int OUTPUT_SLOT = 3;
    public static final int BATTERY_SLOT = 4;
    public static final int UPGRADE_SLOT_START = 5;
    public static final int SLOT_COUNT = mio_icif_replicator_elc.SLOT_COUNT;

    // 槽位位置
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, LEFT_X = 8, CELL_X = 9, UU_CELL_Y = 17, EMPTY_CELL_Y = 38, BOTTOM_Y = 137, MEMORY_X = 28, OUTPUT_X = 61;
    private static final int UPGRADE_BASE_X = 152;
    private static final int UPGRADE_BASE_Y = 8;

    // 数据同步索引
    private static final int DATA_PROGRESS = 0;
    private static final int DATA_MAX_PROGRESS = 1;
    private static final int DATA_IS_REPLICATING = 2;
    private static final int DATA_ENERGY = 3;
    private static final int DATA_MAX_ENERGY = 4;
    private static final int DATA_FLUID_AMOUNT = 5;
    private static final int DATA_FLUID_CAPACITY = 6;
    private static final int DATA_WORK_MODE = 7;
    // 0.1.11.219: status line, paid UU, price and UU balance (0.1 mB units)
    private static final int DATA_STATUS = 8;
    private static final int DATA_PAID = 9;
    private static final int DATA_PRICE = 10;
    private static final int DATA_BALANCE = 11;
    // 0.1.11.262: rows, speed (hundredths), EU/t
    private static final int DATA_ROWS = 12, DATA_SPEED = 13, DATA_POWER = 14;
    private static final int DATA_COUNT = mio_icif_replicator_elc.DATA_COUNT;

    public ReplicatorElcMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null, null);
    }

    public ReplicatorElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler) {
        this(containerId, playerInventory, itemHandler, null);
    }

    @Override
    protected int getPlayerInventoryY() { return 160; }

    @Override
    protected int getPlayerHotbarY() { return 218; }

    public ReplicatorElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler, @Nullable ContainerData data) {
        super(mio_icif_menus.REPLICATOR_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory, itemHandler, data, DATA_COUNT);
        this.viewer = playerInventory.player;
    }

    public ReplicatorElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_replicator_elc blockEntity) {
        super(mio_icif_menus.REPLICATOR_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory,
              blockEntity != null ? blockEntity.getItemHandler() : null,
              blockEntity != null ? blockEntity.getContainerData() : null, DATA_COUNT, blockEntity);
        this.viewer = playerInventory.player;
    }

    public void setSyncData(int progress, int maxProgress, boolean isReplicating, int energy, int maxEnergy, int fluidAmount, int fluidCapacity, int workMode) {
        this.data.set(DATA_PROGRESS, progress);
        this.data.set(DATA_MAX_PROGRESS, maxProgress);
        this.data.set(DATA_IS_REPLICATING, isReplicating ? 1 : 0);
        this.data.set(DATA_ENERGY, energy);
        this.data.set(DATA_MAX_ENERGY, maxEnergy);
        this.data.set(DATA_FLUID_AMOUNT, fluidAmount);
        this.data.set(DATA_FLUID_CAPACITY, fluidCapacity);
        this.data.set(DATA_WORK_MODE, workMode);
    }

    public int getProgress() {
        return this.data.get(DATA_PROGRESS);
    }

    public int getMaxProgress() {
        return this.data.get(DATA_MAX_PROGRESS);
    }

    public boolean isReplicating() {
        return this.data.get(DATA_IS_REPLICATING) == 1;
    }

    public int getEnergy() {
        return this.data.get(DATA_ENERGY);
    }

    public int getMaxEnergy() {
        return this.data.get(DATA_MAX_ENERGY);
    }

    public int getFluidAmount() {
        return this.data.get(DATA_FLUID_AMOUNT);
    }

    public int getFluidCapacity() {
        return this.data.get(DATA_FLUID_CAPACITY);
    }

    public int getWorkMode() {
        return this.data.get(DATA_WORK_MODE);
    }

    /** 0.1.11.219: the status line ({@code mio_icif_replicator_elc.STATUS_*}). */
    public int getStatus() {
        return this.data.get(DATA_STATUS);
    }

    /** 0.1.11.219: UU paid into the copy so far, in 0.1 mB. */
    public int getPaidTenths() {
        return this.data.get(DATA_PAID);
    }

    /** 0.1.11.219: the UU price of the copy, in 0.1 mB. */
    public int getPriceTenths() {
        return this.data.get(DATA_PRICE);
    }

    /** 0.1.11.219: the UU balance (refunds and leftovers, used first by the next steps), in 0.1 mB. */
    public int getBalanceTenths() {
        return this.data.get(DATA_BALANCE);
    }

    public int getRowCount() { return this.data.get(DATA_ROWS); }

    /** 0.1.11.262: steps a tick. */
    public double getSpeed() { return Math.max(1, this.data.get(DATA_SPEED) / 100.0); }

    /** 0.1.11.262: EU/t while it copies. */
    public int getPower() { return this.data.get(DATA_POWER); }

    /** The buttons until 0.1.11.261: stop, single, loop (see {@link mio_icif_replicator_elc#setWorkMode}). */
    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (blockEntity instanceof mio_icif_replicator_elc replicator && buttonId >= 0 && buttonId <= 2) {
            if (!MachineMenuAccess.action(player, this, replicator)) return false;
            replicator.setWorkMode(buttonId);
            return true;
        }
        return super.clickMenuButton(player, buttonId);
    }

    // ---- 0.1.11.262: the queue and the patterns

    private static final int PATTERN_TICKS = 20, NUMBER_TICKS = 4;

    private final Player viewer;
    private @Nullable ReplicatorPackets.Queue queue;
    private @Nullable ReplicatorPackets.Patterns patterns;
    private @Nullable ReplicatorPackets.Network network;
    private boolean watching;
    private int patternTimer, numberTimer;

    /** The queue as the server sent it; null before that. */
    public @Nullable ReplicatorPackets.Queue queue() { return queue; }

    /** The patterns as the server sent them; null before that. */
    public @Nullable ReplicatorPackets.Patterns patterns() { return patterns; }

    public void showQueue(ReplicatorPackets.Queue packet) { queue = packet; }

    /** The AE2 settings as the server sent them; null before that. */
    public @Nullable ReplicatorPackets.Network network() { return network; }

    public void showNetwork(ReplicatorPackets.Network packet) { network = packet; }

    public void showPatterns(ReplicatorPackets.Patterns packet) { patterns = packet; }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!(blockEntity instanceof mio_icif_replicator_elc replicator) || !(viewer instanceof ServerPlayer player)) return;
        var now = new ReplicatorPackets.Queue(containerId, replicator.currentItem(), replicator.currentRow(), ReplicatorPackets.rows(replicator.queue(), replicator.network(), replicator::priceOf));
        if (numberTimer > 0) numberTimer--;
        boolean same = now.sameRows(queue);
        if (!same || numberTimer == 0 && !now.sameNumbers(queue)) {
            queue = now;
            numberTimer = NUMBER_TICKS;
            send(player, now);
        }
        var settings = new ReplicatorPackets.Network(containerId, Ae2Plugin.replication(), replicator.network().enabled(), replicator.isNetworkOnline(),
            replicator.network().priority());
        if (!settings.equals(network)) {
            network = settings;
            send(player, settings);
        }
        if (watching && --patternTimer <= 0) sendPatterns(player, replicator, false);
    }

    private void sendPatterns(ServerPlayer player, mio_icif_replicator_elc replicator, boolean always) {
        patternTimer = PATTERN_TICKS;
        List<ReplicatorPackets.Pattern> list = new ArrayList<>();
        for (ItemStack item : replicator.patterns()) {
            if (list.size() == ReplicatorPackets.MAX_PATTERNS) break;
            double price = replicator.priceOf(item);
            list.add(new ReplicatorPackets.Pattern(item, price, replicator.copyEu(item, price), !replicator.network().excluded(item)));
        }
        if (patterns == null || !patterns.samePatterns(list))
            patterns = new ReplicatorPackets.Patterns(containerId, patterns == null ? 1 : patterns.serial() + 1, List.copyOf(list));
        else if (!always) return;
        send(player, patterns);
    }

    private static void send(ServerPlayer player, net.minecraft.network.protocol.common.custom.CustomPacketPayload packet) {
        if (player.connection != null && player.connection.hasChannel(packet.type())) PacketDistributor.sendToPlayer(player, packet);
    }

    /** Server: what the player did. Everything in it is checked here or by the machine; true when it changed something. */
    public boolean act(ServerPlayer player, ReplicatorPackets.Action action) {
        if (!(blockEntity instanceof mio_icif_replicator_elc replicator) || !MachineMenuAccess.action(player, this, replicator)) return false;
        switch (action.action()) {
            case ReplicatorPackets.Action.PAUSE -> {
                if (action.value() != 0 && action.value() != 1) return false;
                replicator.setPaused(action.value() == 1);
                return true;
            }
            case ReplicatorPackets.Action.ADD -> {
                if (!names(action) || action.value() < 0 || action.value() > ReplicationQueue.MAX_COUNT) return false;
                return replicator.addToQueue(patterns.patterns().get(action.target()).item(), action.value());
            }
            case ReplicatorPackets.Action.REMOVE -> { return replicator.removeFromQueue(action.target()); }
            case ReplicatorPackets.Action.MOVE -> { return replicator.moveInQueue(action.target(), action.value()); }
            case ReplicatorPackets.Action.WATCH -> {
                boolean start = action.value() == 1 && !watching;
                watching = action.value() == 1;
                if (start) sendPatterns(player, replicator, true);
                return true;
            }
            case ReplicatorPackets.Action.ALLOW -> {
                return Ae2Plugin.replication() && (action.value() == 0 || action.value() == 1) && replicator.setNetworkEnabled(action.value() == 1);
            }
            case ReplicatorPackets.Action.PRIORITY -> { return Ae2Plugin.replication() && replicator.setNetworkPriority(action.value()); }
            case ReplicatorPackets.Action.OFFER -> {
                if (!Ae2Plugin.replication() || !names(action) || action.value() != 0 && action.value() != 1
                    || !replicator.setNetworkExcluded(patterns.patterns().get(action.target()).item(), action.value() == 0)) return false;
                sendPatterns(player, replicator, false);
                return true;
            }
            default -> { return false; }
        }
    }

    /** Whether the action names a pattern of the list that was sent last. */
    private boolean names(ReplicatorPackets.Action action) {
        return patterns != null && action.serial() == patterns.serial() && action.target() >= 0 && action.target() < patterns.patterns().size();
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new SlotItemHandler(itemHandler, UU_CELL_SLOT, CELL_X, UU_CELL_Y));
        addOutputSlot(EMPTY_CELL_SLOT, CELL_X, EMPTY_CELL_Y);
        this.addSlot(new SlotItemHandler(itemHandler, MEMORY_SLOT, MEMORY_X, BOTTOM_Y));
        addOutputSlot(OUTPUT_SLOT, OUTPUT_X, BOTTOM_Y);
        this.addSlot(new SlotItemHandler(itemHandler, BATTERY_SLOT, LEFT_X, BOTTOM_Y));
        // Upgrade slots start at (152, 8) and go down in one column.
        for (int i = 0; i < 4; i++) {
            addUpgradeSlot(itemHandler, UPGRADE_SLOT_START + i, UPGRADE_BASE_X, UPGRADE_BASE_Y + i * 18);
        }
        // 0.1.11.262: five more output slots (after the upgrades, as in the machine)
        int[] outputs = mio_icif_replicator_elc.outputSlots();
        for (int i = 1; i < outputs.length; i++) addOutputSlot(outputs[i], OUTPUT_X + i * 18, BOTTOM_Y);
    }
}
