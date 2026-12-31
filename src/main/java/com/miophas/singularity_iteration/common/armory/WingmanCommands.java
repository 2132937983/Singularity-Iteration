// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.nano.NanoCoreState;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCore;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCoreState;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.armory.ArmoryEvent;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.core.GlobalPos;

/**
 * Quantum command, server side (0.1.10.2): the orders of the command wheel (key X, since 0.1.11.230) and the holo
 * table, the data link setting, the quantum recall and the squad view sent to the owner.
 *
 * <h2>Rules</h2>
 * <ul>
 *   <li>The command link needs an active entanglement relay on a worn quantum piece. Without it
 *       every order is refused with a message.</li>
 *   <li>Orders reach the owner's loaded Wingmen in the owner's dimension, at any distance
 *       ({@link WingmanOrder}). A Wingman in an unloaded chunk cannot move; it is listed as
 *       unloaded and only the quantum recall reaches it.</li>
 *   <li>Quantum recall: every Wingman of the owner, in any dimension, loaded or not, goes back to
 *       its Armory at once (the suit items return as in a normal return). It costs coherence and
 *       has a cooldown. An unloaded Wingman's chunk loads for up to 15 s with a ticket; the suit is
 *       sent home as soon as the entity appears.</li>
 *   <li>Every order posts {@code ArmoryEvent.WingmanCommand} first; a canceled event refuses it. A deployment and an eject
 *       post {@code ArmoryEvent.WingmanDeploy} for the suit instead; a setting (data link, automatic finisher, temper) posts none.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanCommands {
    private WingmanCommands() {}

    public static final byte A_MOVE = 0, A_HOLD = 1, A_SUPPRESS = 2, A_FOCUS = 3, A_FORM_UP = 4, A_MODE = 5,
        A_VOLLEY = 7, A_DATALINK = 8, A_RETURN = 9, A_QUANTUM_RECALL = 10, A_SUIT_UP = 11, A_EJECT = 12, A_CLEAN_SLATE = 13,
        A_PILOT = 14, A_PILOT_EXIT = 15, A_STANCE = 16,
        // 0.1.11.427: A_MODE is "back to me" (arg 1, WingmanMode.CLOSE) or "act freely" (0); 6 (follow squad) and 17 (retreat) are
        // gone with the modes
        // 0.1.11.310 (audit P2, P3): cease fire (arg 1) or free fire (0); role (arg -1 automatic, -2 the next one, else a
        // WingmanRole ordinal); deploy from the paired remote's Armory (arg 0 the next ready suit, 1 all of them)
        A_CEASE = 18, A_ROLE = 19, A_DEPLOY = 20;
    /** 0.1.11.311 (P8): release the squad finisher; switch its automatic release ({@code arg} 1 on, 0 off). */
    public static final byte A_FINISHER = 21, A_AUTO_FINISH = 22;
    /** 0.1.11.445: protect the friend {@code target}; how the squad is to carry itself ({@code arg} -1 careful, 0 as it sees fit, 1 bold). */
    public static final byte A_PROTECT = 23, A_TEMPER = 24;
    /** 0.1.11.310 (audit P1, D4): the command link: none, basic (a paired Armory remote), full (an entanglement relay). */
    public static final int LINK_NONE = 0, LINK_BASIC = 1, LINK_FULL = 2;
    /** Cooldown key of the quantum recall in the nano core cooldown map. */
    public static final String RECALL_KEY = "mio_icif:quantum_recall";
    /** Ticks of the chunk ticket of an unloaded Wingman's recall. */
    static final int RECALL_TICKET_TICKS = 300;
    static final TicketType<ChunkPos> RECALL_TICKET = TicketType.create("mio_icif_wingman_recall", Comparator.comparingLong(ChunkPos::toLong),
        RECALL_TICKET_TICKS);

    private record Pending(ResourceKey<Level> dimension, UUID owner, long deadline, Vec3 pos) { }
    /** 0.1.11.307 (audit S9): recalls that found no Wingman, per Wingman; the roster forgets it after {@link #RECALL_TRIES}. */
    private static final Map<UUID, Integer> FAILED = ServerState.map();
    static final int RECALL_TRIES = 3;
    /** Recalls that wait for an unloaded Wingman to appear, by Wingman UUID. Server thread only. */
    private static final Map<UUID, Pending> PENDING = ServerState.map();

    // ------------------------------------------------------------------ queries

    /** True when the command link works: an active entanglement relay on a worn quantum piece. */
    public static boolean commander(ServerPlayer player) {
        var piece = SuitModules.wornPieceWith(player, SuitModuleType.ENTANGLEMENT_RELAY);
        return !piece.isEmpty() && SuitModules.isQuantumPiece(piece) && SuitModules.isActive(player, SuitModuleType.ENTANGLEMENT_RELAY);
    }

    /**
     * 0.1.11.310 (audit P1, D4): the command link of {@code player}. The relay gives the full command; without it a paired Armory
     * remote gives the basic orders ({@link #basic}): where to go, what to attack, modes, retreat, cease fire, roles, deploy.
     */
    public static int link(ServerPlayer player) {
        if (commander(player)) return LINK_FULL;
        return ArmoryRemoteService.findRemote(player).isEmpty() ? LINK_NONE : LINK_BASIC;
    }

    /** 0.1.11.310: true for the orders a paired remote gives without the relay. */
    public static boolean basic(byte action) {
        return switch (action) {
            case A_MOVE, A_HOLD, A_FOCUS, A_FORM_UP, A_MODE, A_STANCE, A_RETURN, A_CEASE, A_ROLE, A_DEPLOY, A_FINISHER, A_AUTO_FINISH,
                A_PILOT_EXIT, A_PROTECT, A_TEMPER -> true;
            default -> false;
        };
    }

    /** True when the data link works (the command link and the data link setting). */
    public static boolean datalink(ServerPlayer player) {
        return commander(player) && player.getData(SuitRegistry.WINGMAN_COMMAND).datalink;
    }

    /** 0.1.11.445: how {@code player} wants the squad to carry itself: -1 careful, 0 as it sees fit, 1 bold. */
    public static int temper(ServerPlayer player) { return player.getData(SuitRegistry.WINGMAN_COMMAND).temper; }

    // ------------------------------------------------------------------ orders

    /** Posts the order {@code name}; true (and the player hears it) when somebody refused it. */
    private static boolean cancelled(ServerPlayer player, String name, int units, @Nullable Vec3 point, @Nullable Entity target) {
        if (!NeoForge.EVENT_BUS.post(new ArmoryEvent.WingmanCommand(player, name, units, point, target)).isCanceled()) return false;
        refuse(player, "message.mio_icif.armory.cancelled");
        return true;
    }

    /** Handles one command of the owner (rate limited by the payload handler). */
    static void handle(ServerPlayer player, WingmanCommandPackets.Command c) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (c.action() == A_PILOT_EXIT) {   // 0.1.11.60 (P8): leaving the flight needs no link
            WingmanPilot.stop(player, Component.translatable("message.mio_icif.wingman.pilot.off"));
            return;
        }
        int link = link(player);
        if (link == LINK_NONE) {
            refuse(player, "message.mio_icif.command.no_link");
            return;
        }
        if (link < LINK_FULL && !basic(c.action())) {   // 0.1.11.310 (audit P1)
            refuse(player, "message.mio_icif.command.needs_relay");
            return;
        }
        WingmanCommandState state = player.getData(SuitRegistry.WINGMAN_COMMAND);
        switch (c.action()) {
            case A_TEMPER -> {
                state.temper = Math.max(-1, Math.min(1, c.arg()));
                player.displayClientMessage(Component.translatable("message.mio_icif.command.temper", Component.translatable("gui.mio_icif.wingman.temper." + (state.temper + 1))), true);
                player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.6F, 1 + 0.15F * state.temper);
                state.syncTimer = 100;
                return;
            }
            case A_FINISHER -> {   // 0.1.11.311 (P8)
                if (cancelled(player, "FINISHER", WingmanService.of(player).size(), null, null)) return;
                WingmanFinisher.release(player, true);
                state.syncTimer = 100;
                return;
            }
            case A_AUTO_FINISH -> {
                state.autoFinisher = c.arg() != 0;
                player.displayClientMessage(Component.translatable(state.autoFinisher ? "message.mio_icif.finisher.auto_on"
                    : "message.mio_icif.finisher.auto_off"), true);
                player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.6F, state.autoFinisher ? 1.2F : 0.8F);
                state.syncTimer = 100;
                return;
            }
            case A_DEPLOY -> {   // 0.1.11.310 (audit P2): from the Armory the remote is paired with
                deployFromRemote(player, state, c.arg() == 1);
                state.syncTimer = 100;
                return;
            }
            case A_VOLLEY -> {
                if (cancelled(player, "VOLLEY", WingmanService.of(player).size(), null, null)) return;
                QuantumActions.request(player, NanoSuit.state(player), UnitRef.of(SuitModuleType.ENTANGLEMENT_RELAY), Vec3.ZERO);
                return;
            }
            case A_DATALINK -> {
                state.datalink = c.arg() != 0;
                player.displayClientMessage(Component.translatable(state.datalink ? "message.mio_icif.command.datalink_on"
                    : "message.mio_icif.command.datalink_off"), true);
                player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.6F, state.datalink ? 1.2F : 0.8F);
                state.syncTimer = 100;
                return;
            }
            case A_QUANTUM_RECALL -> {
                quantumRecall(player);
                return;
            }
            case A_CLEAN_SLATE -> {
                // 0.1.11.59 (P7): asked twice within 3 s, every loaded Wingman bursts into a firework, the suits go home
                if (cancelled(player, "CLEAN_SLATE", WingmanService.of(player).size(), null, null)) return;
                player.displayClientMessage(WingmanCleanSlate.request(player), false);
                player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.7F, 0.8F);
                state.syncTimer = 100;
                return;
            }
            case A_EJECT -> {
                // 0.1.11.55 (P3): the worn suit flies on as a Wingman (no unit selection: it makes one)
                Component result = WingmanService.eject(player);
                player.displayClientMessage(result, false);
                player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
                state.syncTimer = 100;
                return;
            }
            default -> { }
        }
        List<WingmanEntity> units = selection(player, c.units());
        // 0.1.11.320 (review 4): "recall all" goes the console's way, so Wingmen in unloaded chunks come home too (they stayed
        // out and kept their places in the squad limit)
        if (c.action() == A_RETURN && c.units().isEmpty()) {
            if (cancelled(player, "RETURN", WingmanService.count(player), null, null)) return;
            player.displayClientMessage(WingmanService.recall(player, -1), true);
            player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
            state.syncTimer = 100;
            return;
        }
        if (units.isEmpty()) {
            refuse(player, "message.mio_icif.command.no_unit");
            return;
        }
        Vec3 point = null;
        LivingEntity focus = null;
        String name;
        switch (c.action()) {
            case A_MOVE, A_SUPPRESS -> {
                point = point(player, c.x(), c.y(), c.z());
                if (point == null) { refuse(player, "message.mio_icif.command.bad_point"); return; }
                name = c.action() == A_MOVE ? "MOVE" : "SUPPRESS";
            }
            case A_HOLD -> {
                if (c.arg() != 1) {
                    point = point(player, c.x(), c.y(), c.z());
                    if (point == null) { refuse(player, "message.mio_icif.command.bad_point"); return; }
                }
                name = "HOLD";
            }
            case A_FOCUS -> {
                Entity e = player.serverLevel().getEntity(c.target());
                if (!(e instanceof LivingEntity living) || !units.stream().anyMatch(w -> w.duty.focusValid(living, player))) {
                    refuse(player, "message.mio_icif.command.bad_target");
                    return;
                }
                focus = living;
                name = "FOCUS";
            }
            case A_PROTECT -> {
                Entity e = player.serverLevel().getEntity(c.target());
                if (!(e instanceof LivingEntity living) || !WingmanFriendly.friend(player, living)
                    || units.stream().noneMatch(w -> w.distanceToSqr(living) < QuantumConfig.focusRange() * QuantumConfig.focusRange())) {
                    refuse(player, "message.mio_icif.command.bad_friend");
                    return;
                }
                focus = living;
                name = "PROTECT";
            }
            case A_FORM_UP -> name = "FORM_UP";
            case A_MODE -> {
                if (c.arg() < 0 || c.arg() >= WingmanMode.VALUES.length) return;
                name = "MODE";
            }
            case A_STANCE -> {   // 0.1.11.227 (G3b, decision three A): auto, in the air, or on foot
                if (c.arg() < 0 || c.arg() > WingmanFooting.STANCE_GROUND) return;
                name = "STANCE";
            }
            case A_RETURN -> name = "RETURN";
            case A_CEASE -> name = c.arg() == 1 ? "CEASE_FIRE" : "FREE_FIRE";
            case A_ROLE -> {
                if (c.arg() < -2 || c.arg() >= WingmanRole.VALUES.length) return;
                name = "ROLE";
            }
            case A_PILOT -> {
                // 0.1.11.60 (P8): the owner flies one Wingman: the selected one, or with "all" the nearest
                WingmanEntity one = units.stream().min(Comparator.comparingDouble(w -> w.distanceToSqr(player))).orElse(null);
                if (cancelled(player, "PILOT", 1, null, null)) return;
                Component refused = WingmanPilot.start(player, one);
                if (refused != null) player.displayClientMessage(refused, true);
                else player.displayClientMessage(Component.translatable("message.mio_icif.wingman.pilot.on", one.getName(),
                    Component.keybind("key.mio_icif.command_wheel")), true);
                player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.7F, 1.2F);
                return;
            }
            case A_SUIT_UP -> {
                // 0.1.11.54 (P2): one Wingman swaps suits with the owner: the selected one, or with "all" the nearest
                WingmanEntity nearest = units.stream().min(Comparator.comparingDouble(w -> w.distanceToSqr(player))).orElse(null);
                units = List.of(nearest);
                name = "SUIT_UP";
            }
            default -> { return; }
        }
        if (cancelled(player, name, units.size(), point, focus)) return;
        int done = 0;
        for (WingmanEntity w : units) {
            switch (c.action()) {
                case A_MOVE -> w.duty.order(WingmanOrder.MOVE, point, null);
                case A_HOLD -> w.duty.order(WingmanOrder.HOLD, point, null);
                case A_SUPPRESS -> w.duty.order(WingmanOrder.SUPPRESS, point, null);
                case A_FOCUS -> {
                    if (!w.duty.focusValid(focus, player)) continue;
                    w.duty.order(WingmanOrder.FOCUS, null, focus);
                }
                case A_PROTECT -> w.duty.order(WingmanOrder.PROTECT, null, focus);
                case A_FORM_UP -> w.duty.clearOrder();
                case A_STANCE -> w.footing.setStance(c.arg());
                case A_MODE -> {
                    if (c.arg() == WingmanMode.CLOSE.ordinal()) w.duty.close();
                    else w.duty.free();
                }
                case A_RETURN -> w.homeward.startReturn(null);
                case A_CEASE -> w.duty.setHoldFire(c.arg() == 1);
                case A_ROLE -> {
                    if (c.arg() == -2) {
                        WingmanRole now = w.duty.cycleRoleLock();
                        player.displayClientMessage(Component.translatable("message.mio_icif.command.role", w.getName(),
                            Component.translatable(now == null ? "gui.mio_icif.wingman.role.auto" : now.key())), true);
                        player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.7F, 1.1F);
                        state.syncTimer = 100;
                        return;
                    }
                    WingmanRole r = WingmanRole.byId(c.arg());
                    if (r != null && !WingmanDuty.fits(r, w.combat.weaponKind() == WingmanCombat.WeaponKind.RANGED)) continue;
                    w.duty.setRoleLock(r);
                }
                case A_SUIT_UP -> {
                    String refused = w.swap.suitUp(player);
                    if (refused != null) { refuse(player, refused); return; }
                }
                default -> { }
            }
            done++;
        }
        // feedback: threads to the Wingmen and the marker on the owner's client, an acknowledgement chirp
        int[] ids = units.stream().mapToInt(Entity::getId).toArray();
        Vec3 at = point != null ? point : focus != null ? focus.position() : player.position();
        SuitPackets.send(player, new NanoPackets.Fx(player.getId(), QuantumPackets.FX_ORDER, (float) at.x, (float) at.y, (float) at.z,
            c.action(), c.arg(), focus == null ? -1 : focus.getId(), ids, new float[0]));
        player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
        Component what = Component.translatable("gui.mio_icif.command.action." + c.action() + ((c.action() == A_CEASE || c.action() == A_MODE) && c.arg() == 0 ? ".off" : ""));
        // 0.1.11.445: of those that were picked, some may be on the way home, out of the world or unable to do it
        int missed = Math.max(0, c.units().size() - done);
        player.displayClientMessage(missed == 0 ? Component.translatable("message.mio_icif.command.done", what, done)
            : Component.translatable("message.mio_icif.command.done_some", what, done, missed), true);
        state.syncTimer = 100;                                         // send the squad view at once
    }

    /**
     * 0.1.11.310 (audit P2): deploys from the Armory the paired remote points at: the next
     * suit that can fly, or every one of them. The message says how many went or why none could.
     */
    static void deployFromRemote(ServerPlayer player, WingmanCommandState state, boolean all) {
        mio_icif_armory armory = ArmoryRemoteService.armory(player, ArmoryRemoteService.target(player));
        if (armory == null) { refuse(player, "message.mio_icif.command.no_armory"); return; }
        int sent = 0;
        Component last = null, way = null;
        for (int set : WingmanDispatch.rows(armory)) {      // 0.1.11.450: the readiest first
            if (armory.deployed(set) || !hasArmor(armory, set)) continue;
            int before = WingmanService.count(player);
            Component result = WingmanService.call(player, armory, set);
            if (WingmanService.count(player) > before) {
                sent++;
                if (!armory.deployed(set)) way = result;      // 0.1.11.450: from far away: how long it takes
                if (!all) break;
            } else {
                last = result;
                if (WingmanService.count(player) >= WingmanConfig.maxPerPlayer()) break;
            }
        }
        if (sent > 0) {
            player.displayClientMessage(sent == 1 && way != null ? way : Component.translatable("message.mio_icif.command.deployed", sent), true);
            player.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
        } else {
            player.displayClientMessage(last != null ? last : Component.translatable("message.mio_icif.command.none_ready"), true);
            player.playNotifySound(mio_icif_sounds.NANO_DENIED.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    static boolean hasArmor(mio_icif_armory armory, int set) {
        for (ArmoryPiece p : ArmoryPiece.VALUES) if (p.isArmor() && !armory.piece(set, p).isEmpty()) return true;
        return false;
    }

    /** The owner's loaded Wingmen in the owner's dimension that can take an order: those named, or all when none is. */
    static List<WingmanEntity> selection(ServerPlayer player, List<UUID> units) {
        List<WingmanEntity> out = new ArrayList<>();
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w.level() != player.level() || w.state() != WingmanEntity.ACTIVE) continue;
            if (units.isEmpty() || units.contains(w.getUUID())) out.add(w);
        }
        return out;
    }

    /** A checked order point in the owner's dimension (finite, in the world height and the world border), or null. */
    @Nullable
    static Vec3 point(ServerPlayer player, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return null;
        ServerLevel level = player.serverLevel();
        BlockPos pos = BlockPos.containing(x, y, z);
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) return null;
        return new Vec3(x, y, z);
    }

    private static void refuse(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
        player.playNotifySound(mio_icif_sounds.NANO_DENIED.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    // ------------------------------------------------------------------ quantum recall

    /** Every Wingman of the owner returns at once (see the class comment). Returns the number of suits reached. */
    public static int quantumRecall(ServerPlayer player) {
        NanoCoreState keys = NanoSuit.state(player);
        if (keys.cooldown(RECALL_KEY) > 0) {
            refuse(player, "message.mio_icif.command.recall_cooldown");
            return 0;
        }
        QuantumCoreState s = QuantumCore.state(player);
        int cost = QuantumConfig.recallCost();
        if (s.decoherentTicks > 0 || !s.totality && !com.miophas.singularity_iteration.common.suit.rule.Overdraft.covers(s.coherence, cost)) {
            refuse(player, "message.mio_icif.command.recall_coherence");
            return 0;
        }
        List<WingmanEntity> loaded = WingmanService.of(player);
        WingmanRoster roster = WingmanRoster.get(player.server);
        List<WingmanRoster.Entry> far = roster == null || !QuantumConfig.unloadedRecall() ? List.of() : roster.of(player.getUUID());
        if (loaded.isEmpty() && far.isEmpty()) {
            refuse(player, "message.mio_icif.wingman.none");
            return 0;
        }
        if (cancelled(player, "QUANTUM_RECALL", loaded.size() + far.size(), null, null)) return 0;
        for (WingmanEntity w : loaded) dematerialize(w);
        int requested = recallUnloaded(player.server, player.getUUID(), far);
        QuantumCore.spend(player, s, cost);
        keys.cooldown.put(RECALL_KEY, SuitProfile.of(player).cooldown(QuantumConfig.recallCooldown(), player.level().getGameTime()));
        keys.dirty();
        player.playNotifySound(mio_icif_sounds.QUANTUM_RECALL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("message.mio_icif.command.recall", loaded.size() + requested, requested), true);
        player.getData(SuitRegistry.WINGMAN_COMMAND).syncTimer = 100;
        return loaded.size() + requested;
    }

    /**
     * Sends the unloaded Wingmen {@code far} home: each chunk loads for a moment with a ticket and the suit goes home as
     * soon as the entity appears (see {@link #onServerTick}). Returns the number of requests. 0.1.11.39: shared by the
     * quantum recall, the console's "recall all" and the owner's logout.
     */
    static int recallUnloaded(MinecraftServer server, UUID owner, List<WingmanRoster.Entry> far) {
        int requested = 0;
        for (WingmanRoster.Entry e : far) {
            ServerLevel level = server.getLevel(e.dimension());
            if (level == null) { lost(server, owner, e); continue; }      // 0.1.11.450: the dimension is gone
            ChunkPos chunk = new ChunkPos(BlockPos.containing(e.pos()));
            level.getChunkSource().addRegionTicket(RECALL_TICKET, chunk, 2, chunk);
            // 0.1.11.307 (audit S9): the whole ticket (15 s) for slow chunk loading; it was half of it
            PENDING.put(e.wingman(), new Pending(e.dimension(), owner, server.getTickCount() + RECALL_TICKET_TICKS, e.pos()));
            requested++;
        }
        return requested;
    }

    /**
     * 0.1.11.450: it was looked for and is not there. Its row is free again and it holds no place in the squad; before, the row was taken
     * for ever. Should it turn up after all, it has its gear and brings it home ({@link WingmanSorties.Status#LOST}).
     */
    private static void lost(MinecraftServer server, UUID owner, WingmanRoster.Entry e) {
        FAILED.remove(e.wingman());
        WingmanRoster roster = WingmanRoster.get(server);
        if (roster != null) roster.remove(e.wingman());
        WingmanSorties ledger = WingmanSorties.get(server);
        if (ledger != null) ledger.lose(e.wingman());
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.command.recall_given_up", "W" + (e.set() + 1)), false);
    }

    /** The suit of {@code w} folds into the Armory: the effect for the players near, then the items go home. */
    static void dematerialize(WingmanEntity w) {
        NanoPackets.broadcast(w, new NanoPackets.Fx(w.getId(), QuantumPackets.FX_RECALL, (float) w.getX(), (float) w.getY(), (float) w.getZ(),
            w.getBbHeight(), 0, 0, new int[0], new float[0]), 128);
        w.level().playSound(null, w.getX(), w.getY(), w.getZ(), mio_icif_sounds.QUANTUM_RECALL.get(), SoundSource.NEUTRAL, 1.0F, 1.1F);
        w.homeward.secure();
        w.discard();
    }

    /** Recalls of unloaded Wingmen: send each home when its chunk has loaded it; give up after the deadline. */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        for (Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Pending p = e.getValue();
            ServerLevel level = server.getLevel(p.dimension());
            Entity entity = level == null ? null : level.getEntity(e.getKey());
            if (entity instanceof WingmanEntity w && !w.isRemoved()) {
                dematerialize(w);
                FAILED.remove(e.getKey());
                it.remove();
            } else if (level == null || server.getTickCount() > p.deadline()) {
                it.remove();
                ServerPlayer owner = server.getPlayerList().getPlayer(p.owner());
                // 0.1.11.307 (audit S9): say where it was last seen; forget it only after a few tries (a slow server may
                // load the chunk late: dropping it at once let it slip out of the per-player limit and out of reach)
                if (owner != null) owner.displayClientMessage(Component.translatable("message.mio_icif.command.recall_lost_at",
                    (int) Math.floor(p.pos().x), (int) Math.floor(p.pos().y), (int) Math.floor(p.pos().z),
                    p.dimension().location().toString()), false);
                int tries = FAILED.merge(e.getKey(), 1, Integer::sum);
                WingmanRoster roster = WingmanRoster.get(server);
                WingmanRoster.Entry gone = roster == null ? null : roster.get(e.getKey());
                if (gone != null && entity == null && (level == null || tries >= RECALL_TRIES)) lost(server, p.owner(), gone);
            }
        }
    }

    /** 0.1.11.309 (audit U4): a Wingman of the owner shot down, until its suit's repair ends (server; for the squad view). */
    record Down(UUID wingman, int set, @Nullable GlobalPos armory, long until) { }
    private static final Map<UUID, List<Down>> DOWN = ServerState.map();

    static void noteDown(UUID owner, UUID wingman, int set, @Nullable GlobalPos armory, long until) {
        List<Down> list = DOWN.computeIfAbsent(owner, k -> new ArrayList<>());
        list.removeIf(d -> d.wingman().equals(wingman) || d.set() == set && Objects.equals(d.armory(), armory));
        list.add(new Down(wingman, set, armory, until));
        while (list.size() > WingmanCommandPackets.Squad.MAX_UNITS) list.remove(0);
    }

    /**
     * 0.1.11.320 (review 4): a card for a suit under repair that has none (after a restart): no reinforcement is scheduled,
     * the Wingman's id is made from the Armory and the row.
     */
    static void restoreDown(UUID owner, int set, GlobalPos armory, long until) {
        List<Down> list = DOWN.get(owner);
        if (list != null && list.stream().anyMatch(d -> d.set() == set && armory.equals(d.armory()))) return;
        if (list == null) DOWN.put(owner, list = new ArrayList<>());
        if (list.size() >= WingmanCommandPackets.Squad.MAX_UNITS) return;
        UUID id = UUID.nameUUIDFromBytes((armory.dimension().location() + "|" + armory.pos().asLong() + "|" + set).getBytes(StandardCharsets.UTF_8));
        list.add(new Down(id, set, armory, until));
    }

    /** 0.1.11.309 (audit U4): the suits of {@code owner} under repair now (expired ones and suits flying again dropped). */
    static List<Down> down(ServerPlayer owner, List<WingmanEntity> flying) {
        List<Down> list = DOWN.get(owner.getUUID());
        if (list == null) return List.of();
        long now = owner.server.overworld().getGameTime();
        list.removeIf(d -> d.until() <= now || flying.stream().anyMatch(w -> w.set() == d.set() && Objects.equals(w.armory(), d.armory())));
        if (list.isEmpty()) DOWN.remove(owner.getUUID());
        return list;
    }

    // ------------------------------------------------------------------ squad view

    /** Every 10 ticks while the command link works: the squad view to the owner; once (empty) when it stops. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        WingmanCommandState st = player.getData(SuitRegistry.WINGMAN_COMMAND);
        // 0.1.11.39 (G-15): the link is checked every 10 ticks, not in every tick of every player
        if (++st.syncTimer < 10) return;
        st.syncTimer = 0;
        if (link(player) == LINK_NONE) {   // 0.1.11.310 (audit P1): a paired remote keeps the squad view too
            if (st.sentActive) {
                SuitPackets.send(player, new WingmanCommandPackets.Squad(false, false, st.datalink, 0, 0, 0, 0, List.of(),
                    WingmanCommandPackets.Finisher.NONE, (byte) -1, (byte) 0));
                st.sentActive = false;
            }
            st.lastSquad = null;   // 0.1.11.320: the first view after the link comes back goes out at once
            return;
        }
        // always sent while the link works (a few bytes without Wingmen): the client takes a silent link as lost
        st.sentActive = true;
        WingmanFinisher.tickOwner(player, st);   // 0.1.11.311 (P8): the charge runs down, the next style, the automatic release
        // 0.1.11.320 (review 4): sent when it changed, else every SQUAD_HEARTBEAT checks (the client counts 3 s of silence as a
        // lost link); a squad at rest sent the same view twice a second
        WingmanCommandPackets.Squad view = squad(player, st);
        if (!view.equals(st.lastSquad) || ++st.squadQuiet >= SQUAD_HEARTBEAT) {
            SuitPackets.send(player, view);
            st.lastSquad = view;
            st.squadQuiet = 0;
        }
    }

    /** 0.1.11.320: checks (of 10 ticks) an unchanged squad view waits before it is sent again (2 s). */
    static final int SQUAD_HEARTBEAT = 4;

    /** The squad view of {@code player}: the loaded Wingmen first (in squad order), then the unloaded ones of the roster. */
    public static WingmanCommandPackets.Squad squad(ServerPlayer player, WingmanCommandState st) {
        List<WingmanCommandPackets.Unit> units = new ArrayList<>();
        List<WingmanEntity> flying = WingmanService.of(player);
        for (WingmanEntity w : flying) {
            boolean here = w.level() == player.level();
            Vec3 o = w.duty.orderPos();
            WingmanIntent does = here ? WingmanIntent.of(w, player) : WingmanIntent.FOLLOW;
            units.add(new WingmanCommandPackets.Unit(w.getUUID(), here ? w.getId() : -1, (byte) w.set(), (byte) w.mode().ordinal(), w.footing.stance(),
                (byte) w.duty.order().ordinal(), o == null ? 0 : (float) o.x, o == null ? 0 : (float) o.y, o == null ? 0 : (float) o.z,
                w.duty.orderTargetId(), w.getHealth() / Math.max(1, w.getMaxHealth()), w.upkeep.energyFraction(), w.state(), (byte) (here ? 0 : 1),
                (float) w.getX(), (float) w.getY(), (float) w.getZ(), w.upkeep.enduranceSeconds(), w.kills(),
                (byte) (Math.min(15, w.duty.interceptMax()) << 4 | Math.min(15, w.duty.interceptCharges())), (byte) (w.duty.role() == null ? -1 : w.duty.role().ordinal()),
                w.duty.commandFlags(), (byte) does.ordinal(),
                !here ? -1 : does == WingmanIntent.WARD ? w.duty.orderTargetId() : does.mates() ? w.work.forWhom(player) : w.currentTarget() != null ? w.currentTarget().getId() : -1,
                (byte) (here ? WingmanReason.of(w, does) : WingmanReason.NONE).ordinal()));
        }
        WingmanRoster roster = WingmanRoster.get(player.server);
        if (roster != null) {
            for (WingmanRoster.Entry e : roster.of(player.getUUID())) {
                if (units.size() >= WingmanCommandPackets.Squad.MAX_UNITS) break;
                // 0.1.11.309 (audit U5): unloaded here (with its last place), or in another dimension
                byte where = e.dimension() == player.level().dimension() ? WingmanCommandPackets.WHERE_UNLOADED : WingmanCommandPackets.WHERE_OTHER_DIM;
                units.add(new WingmanCommandPackets.Unit(e.wingman(), -1, (byte) e.set(), (byte) -1, (byte) 0, (byte) 0, 0, 0, 0, -1, 1, -1,
                    WingmanEntity.ACTIVE, where, (float) e.pos().x, (float) e.pos().y, (float) e.pos().z, -3, 0, (byte) 0, (byte) -1, (byte) 0, (byte) 0, -1, (byte) 0));
            }
        }
        // 0.1.11.450: the suits on their way, with the seconds until they are there
        long now = player.server.overworld().getGameTime();
        for (WingmanDispatch.Order o : WingmanDispatch.to(player)) {
            if (units.size() >= WingmanCommandPackets.Squad.MAX_UNITS) break;
            UUID id = UUID.nameUUIDFromBytes(("coming|" + o.armory().dimension().location() + "|" + o.armory().pos().asLong() + "|" + o.set()).getBytes(StandardCharsets.UTF_8));
            units.add(new WingmanCommandPackets.Unit(id, -1, (byte) o.set(), (byte) -1, (byte) 0, (byte) 0, 0, 0, 0, -1, 1, -1,
                WingmanEntity.ACTIVE, WingmanCommandPackets.WHERE_COMING, 0, 0, 0, (int) Math.max(1, (o.due() - now + 19) / 20), 0, (byte) 0, (byte) -1, (byte) 0, (byte) 0, -1, (byte) 0));
        }
        // 0.1.11.309 (audit U4): a shot-down Wingman keeps a dark card; its endurance field carries the repair seconds left
        for (Down d : down(player, flying)) {
            if (units.size() >= WingmanCommandPackets.Squad.MAX_UNITS) break;
            units.add(new WingmanCommandPackets.Unit(d.wingman(), -1, (byte) d.set(), (byte) -1, (byte) 0, (byte) 0, 0, 0, 0, -1, 0, -1,
                WingmanEntity.DOWNED, WingmanCommandPackets.WHERE_REPAIR, 0, 0, 0, (int) ((d.until() - now + 19) / 20), 0, (byte) 0, (byte) -1, (byte) 0, (byte) 0, -1, (byte) 0));
        }
        int cooldown = NanoSuit.state(player).cooldown(RECALL_KEY);
        return new WingmanCommandPackets.Squad(true, commander(player), st.datalink, cooldown, QuantumConfig.recallCooldown(), QuantumConfig.holdRadius(),
            QuantumConfig.suppressRadius(), units, finisher(player, st), WingmanSquad.of(player).posture(player.serverLevel().getGameTime()), (byte) st.temper);
    }

    /** 0.1.11.311 (P8, P9): the finisher and boss part of the squad view. */
    static WingmanCommandPackets.Finisher finisher(ServerPlayer player, WingmanCommandState st) {
        long left = st.finisherReadyAt - player.serverLevel().getGameTime();
        LivingEntity boss = WingmanBoss.near(player);
        return new WingmanCommandPackets.Finisher((byte) Math.round(st.finisherCharge), (byte) st.finisherNext,
            (int) Math.max(0, (left + 19) / 20), st.autoFinisher, boss == null ? -1 : boss.getId());
    }
}
