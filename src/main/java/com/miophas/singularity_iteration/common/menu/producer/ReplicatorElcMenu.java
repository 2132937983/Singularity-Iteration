package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.integration.ae2.Ae2Plugin;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.network.ReplicatorPackets;
import com.miophas.singularity_iteration.common.processing.ReplicationQueue;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.util.AnswerSound;
import com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The replicator: the copy at work, its queue and its patterns. */
public class ReplicatorElcMenu extends ElectricMenu<mio_icif_replicator_elc> {

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, LEFT_X = 8, CELL_X = 9, UU_CELL_Y = 17, EMPTY_CELL_Y = 38, BOTTOM_Y = 137, MEMORY_X = 28, OUTPUT_X = 61;

    /** The copy in hundredths of a percent. */
    public final Value progress = value(mio_icif_replicator_elc::getReplicateProgress);
    /** 0.1.11.219: the status line ({@code mio_icif_replicator_elc.STATUS_*}). */
    public final Value status = value(mio_icif_replicator_elc::statusCode);
    /** 0.1.11.219, in 0.1 mB: the UU paid into the copy, its price, and the balance (refunds and leftovers, used first by the next steps). */
    public final Value paidTenths = value(mio_icif_replicator_elc::paidTenths), priceTenths = value(mio_icif_replicator_elc::priceTenths),
        balanceTenths = value(mio_icif_replicator_elc::balanceTenths);
    private final Value hundredths = value(m -> Math.round(m.getSpeed() * 100));
    /** 0.1.11.262: EU/t while it copies. */
    public final Value power = power();
    public final Tank fluid = tank(mio_icif_replicator_elc::getUuMatterTank);
    private final Player viewer;

    public ReplicatorElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public ReplicatorElcMenu(int id, Inventory inventory, @Nullable mio_icif_replicator_elc machine) {
        super(mio_icif_menus.REPLICATOR_ELC_MENU_TYPE.get(), id, inventory, machine, mio_icif_replicator_elc.SLOT_COUNT);
        viewer = inventory.player;
        input(0, CELL_X, UU_CELL_Y);
        output(1, CELL_X, EMPTY_CELL_Y);
        input(2, MEMORY_X, BOTTOM_Y);
        output(3, OUTPUT_X, BOTTOM_Y);
        battery(4, LEFT_X, BOTTOM_Y);
        upgrades(5, 4);
        int[] outputs = mio_icif_replicator_elc.outputSlots();   // 0.1.11.262: five more, after the upgrades as in the machine
        for (int i = 1; i < outputs.length; i++) output(outputs[i], OUTPUT_X + i * 18, BOTTOM_Y);
        player(inventory, 160, 218);
    }

    /** 0.1.11.262: steps a tick. */
    public double getSpeed() { return Math.max(1, hundredths.get() / 100.0); }

    /** The buttons until 0.1.11.261: stop, single, loop (see {@link mio_icif_replicator_elc#setWorkMode}). */
    @Override
    protected boolean pressed(mio_icif_replicator_elc replicator, Player player, int button) {
        if (button < 0 || button > 2 || !MachineMenuAccess.action(player, this, replicator)) return false;
        replicator.setWorkMode(button);
        return true;
    }

    // ---- 0.1.11.262: the queue and the patterns

    private static final int PATTERN_TICKS = 20, NUMBER_TICKS = 4;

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
        var replicator = blockEntity;
        if (replicator == null || !(viewer instanceof ServerPlayer player)) return;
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

    private static void send(ServerPlayer player, CustomPacketPayload packet) {
        if (player.connection != null && player.connection.hasChannel(packet.type())) PacketDistributor.sendToPlayer(player, packet);
    }

    /** Server: what the player did. Everything in it is checked here or by the machine; true when it changed something. */
    public boolean act(ServerPlayer player, ReplicatorPackets.Action action) {
        var replicator = blockEntity;
        if (!MachineMenuAccess.action(player, this, replicator)) return false;
        switch (action.action()) {
            case ReplicatorPackets.Action.PAUSE -> {
                if (action.value() != 0 && action.value() != 1) return false;
                replicator.setPaused(action.value() == 1);
                return true;
            }
            case ReplicatorPackets.Action.ADD -> {
                if (!names(action) || action.value() < 0 || action.value() > ReplicationQueue.MAX_COUNT) return false;
                boolean added = replicator.addToQueue(patterns.patterns().get(action.target()).item(), action.value());
                AnswerSound.play(player, added ? mio_icif_sounds.PATTERN_COPY : mio_icif_sounds.UI_REJECT);   // 0.1.11.451
                return added;
            }
            case ReplicatorPackets.Action.REMOVE -> {
                boolean removed = replicator.removeFromQueue(action.target());
                AnswerSound.play(player, removed ? mio_icif_sounds.UI_CANCEL : mio_icif_sounds.UI_REJECT);
                return removed;
            }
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
}
