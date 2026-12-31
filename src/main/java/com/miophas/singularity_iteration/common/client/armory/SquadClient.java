// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets.Unit;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.client.suit.SuitKeyframes;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * Client view of the quantum command (0.1.10.2): the last squad payload of the server, the
 * selection shared by the command wheel, the holo table and the squad HUD, and the order sender.
 */
public final class SquadClient {
    private SquadClient() {}

    @Nullable private static WingmanCommandPackets.Squad squad;
    private static int receivedAt = -1000;

    /** 0.1.11.309 (audit U10): the client tick the last squad view came. */
    static int receivedAt() { return receivedAt; }
    /** Client ticks (counted by {@link CommandWheelClient}). */
    static int ticks;
    /** 0.1.11.445: the Wingmen picked, any number of them; none: the whole squad. */
    private static final Set<UUID> PICKED = ClientState.perSession(new LinkedHashSet<>());

    static void accept(WingmanCommandPackets.Squad s) {
        squad = s;
        receivedAt = ticks;
        PICKED.removeIf(id -> unit(id) == null);
    }

    static {
        ClientState.onSessionEnd(SquadClient::clear);
    }

    private static void clear() { squad = null; }

    /** True while the command link works (a squad payload with the link on, less than 3 s old). */
    public static boolean commander() {
        WingmanCommandPackets.Squad s = squad;
        return s != null && s.commander() && ticks - receivedAt < 60;
    }

    /** 0.1.11.310 (audit P1, D4): true with the full command of the relay (false: a paired remote's basic orders only). */
    public static boolean full() {
        WingmanCommandPackets.Squad s = squad;
        return commander() && s.full();
    }

    /** 0.1.11.311 (P8, P9): the finisher and boss part of the last squad view. */
    public static WingmanCommandPackets.Finisher finisher() {
        WingmanCommandPackets.Squad s = squad;
        return s == null || !commander() ? WingmanCommandPackets.Finisher.NONE : s.finisher();
    }

    /** 0.1.11.445: how the squad carries itself ({@link WingmanCommandPackets.Squad#posture}), -1 unknown. */
    public static int posture() {
        WingmanCommandPackets.Squad s = squad;
        return s == null || !commander() ? -1 : s.posture();
    }

    /** 0.1.11.445: how it is told to: -1 careful, 0 as it sees fit, 1 bold. */
    public static int temper() {
        WingmanCommandPackets.Squad s = squad;
        return s == null || !commander() ? 0 : Math.max(-1, Math.min(1, s.temper()));
    }

    public static boolean datalink() {
        WingmanCommandPackets.Squad s = squad;
        return s != null && s.datalink();
    }

    public static int holdRadius() {
        WingmanCommandPackets.Squad s = squad;
        return s == null || s.holdRadius() <= 0 ? 10 : s.holdRadius();
    }

    public static int suppressRadius() {
        WingmanCommandPackets.Squad s = squad;
        return s == null || s.suppressRadius() <= 0 ? 14 : s.suppressRadius();
    }

    /** 0.1.11.40 (U-8): the server's quantum recall cooldown (config), for the sweep of the recall sector. */
    public static int recallCooldownMax() {
        WingmanCommandPackets.Squad s = squad;
        return s == null || s.recallCooldownMax() <= 0 ? 600 : s.recallCooldownMax();
    }

    /** Ticks until the next quantum recall (counts down between payloads). */
    public static int recallCooldown() {
        WingmanCommandPackets.Squad s = squad;
        return s == null ? 0 : Math.max(0, s.recallCooldown() - (ticks - receivedAt));
    }

    /** All Wingmen of the squad view (loaded ones first, then the unloaded ones). */
    public static List<Unit> units() {
        WingmanCommandPackets.Squad s = squad;
        return s == null || !commander() ? List.of() : s.units();
    }

    /** The Wingmen that can take an order now: with the owner and active. */
    public static List<Unit> orderable() {
        List<Unit> out = new ArrayList<>();
        for (Unit u : units()) if (u.where() == 0 && u.state() == WingmanEntity.ACTIVE) out.add(u);
        return out;
    }

    @Nullable
    public static Unit unit(UUID id) {
        for (Unit u : units()) if (u.id().equals(id)) return u;
        return null;
    }

    /** The Wingmen picked, as an order names them: none for the whole squad. */
    public static List<UUID> selection() { return List.copyOf(PICKED); }

    /** True for a picked Wingman, and for {@link WingmanCommandPackets#ALL} while none is. */
    public static boolean selected(UUID id) { return PICKED.isEmpty() ? WingmanCommandPackets.ALL.equals(id) : PICKED.contains(id); }

    /** The one selected Wingman, or null for more than one or the whole squad. */
    @Nullable
    public static Unit selectedUnit() { return PICKED.size() == 1 ? unit(PICKED.iterator().next()) : null; }

    /** "W2", "W1 W3", or null for the whole squad. */
    @Nullable
    public static String selectedLabel() {
        if (PICKED.isEmpty()) return null;
        StringBuilder out = new StringBuilder();
        for (Unit u : units()) if (PICKED.contains(u.id())) out.append(out.isEmpty() ? "" : " ").append(label(u));
        return out.toString();
    }

    /**
     * Picks {@code id}. Alone: that one only, and again the whole squad. With {@code more}: into the selection, or out of it.
     * When the last one is in, that is the whole squad.
     */
    public static void select(UUID id, boolean more) {
        if (id == null || WingmanCommandPackets.ALL.equals(id)) { PICKED.clear(); return; }
        if (more) {
            if (!PICKED.remove(id)) PICKED.add(id);
            if (orderable().size() > 1 && orderable().stream().allMatch(u -> PICKED.contains(u.id()))) PICKED.clear();
            return;
        }
        boolean only = PICKED.size() == 1 && PICKED.contains(id);
        PICKED.clear();
        if (!only) PICKED.add(id);
    }

    /** Steps the selection through "all" and the orderable Wingmen, one at a time. */
    public static void cycle(int direction) {
        List<UUID> options = new ArrayList<>();
        options.add(WingmanCommandPackets.ALL);
        for (Unit u : orderable()) options.add(u.id());
        int i = PICKED.isEmpty() ? 0 : Math.max(0, options.indexOf(PICKED.iterator().next()));
        UUID next = options.get(Math.floorMod(i + direction, options.size()));
        PICKED.clear();
        if (!WingmanCommandPackets.ALL.equals(next)) PICKED.add(next);
    }

    /** Display index (0-based) of a Wingman in the squad view, or -1. */
    public static int index(Unit u) {
        List<Unit> list = units();
        for (int i = 0; i < list.size(); i++) if (list.get(i).id().equals(u.id())) return i;
        return -1;
    }

    /**
     * 0.1.11.40 (U-5): the number of a Wingman: its Armory suit (1..6). It stays the same while Wingmen deploy, return,
     * load or unload (before: the place in the list, so W2 could become W3). The table digits and the 1..9 keys use it.
     */
    public static int number(Unit u) {
        return Math.floorMod(u.set(), 32) + 1;
    }

    /** Short name: "W1" ..; two Wingmen of the same suit number (two Armories) get a letter: "W1", "W1b". */
    public static String label(Unit u) {
        String name = "W" + number(u);
        int same = 0;
        for (Unit other : units()) {
            if (other.id().equals(u.id())) break;
            if (number(other) == number(u)) same++;
        }
        return same == 0 ? name : name + (char) ('a' + same);
    }

    /** 0.1.11.40: the orderable Wingman with number {@code n} (a 1..9 key), or null. */
    @Nullable
    public static Unit byNumber(int n) {
        for (Unit u : orderable()) if (number(u) == n) return u;
        return null;
    }

    /** 0.1.11.40 (U-4): "unloaded" / "other dimension" for a Wingman that cannot take orders. */
    public static String whereText(Unit u) {
        // 0.1.11.309 (audit U4): a shot-down Wingman's card shows its repair time left (its endurance field carries it)
        if (u.where() == WingmanCommandPackets.WHERE_REPAIR)
            return Component.translatable("gui.mio_icif.command.where.repair", Quantity.duration(Math.max(0, u.endurance()))).getString();
        if (u.where() == WingmanCommandPackets.WHERE_COMING) return Component.translatable("gui.mio_icif.command.where.coming", Math.max(1, u.endurance())).getString();
        return Component.translatable(u.where() == WingmanCommandPackets.WHERE_UNLOADED ? "gui.mio_icif.command.where.unloaded"
            : "gui.mio_icif.command.where.other_dim").getString();
    }

    /**
     * 0.1.11.309 (audit U5): "namespace:path x y z" (the console's place of an unloaded Wingman) as "Unloaded · The Nether 120
     * 64 -30": a known dimension by its name, another by its id.
     */
    public static String lastSeenText(String where) {
        int space = where.indexOf(' ');
        String dim = space < 0 ? where : where.substring(0, space), at = space < 0 ? "" : where.substring(space + 1);
        String key = "gui.mio_icif.dimension." + dim.replace(':', '.');
        String name = I18n.exists(key) ? I18n.get(key) : dim;
        return Component.translatable("gui.mio_icif.command.where.last_seen", name, at).getString();
    }

    /**
     * 0.1.11.41 (decision 1 C): the flight time a Wingman has left from its suit charge and its upkeep reserve: "m:ss", "∞"
     * (no upkeep), the Armory paying, or "" (unknown: an unloaded Wingman).
     */
    public static String enduranceText(int seconds) {
        if (seconds == -1) return "∞";
        if (seconds == -2) return Component.translatable("gui.mio_icif.wingman.endurance.armory").getString();
        if (seconds < 0) return "";
        return Quantity.duration(seconds);
    }

    /** 0.1.11.41: the colour of {@link #enduranceText}: red under one minute, amber under three. */
    public static int enduranceColor(int seconds) {
        if (seconds < 0) return 0x9FDFFF;
        return seconds < 60 ? 0xFF5A4C : seconds < 180 ? 0xFFB333 : 0x9FDFFF;
    }

    /** 0.1.11.40 (U-4): the language key of the short order tag (chips). */
    public static String orderShortKey(WingmanOrder o) {
        return "gui.mio_icif.wingman.order_short." + o.name().toLowerCase(Locale.ROOT);
    }

    public static WingmanOrder order(Unit u) {
        return WingmanOrder.byId(u.order());
    }

    /** Position of a Wingman: the interpolated entity when the client has it, else the last payload position. */
    public static Vec3 position(Unit u, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && u.entityId() >= 0) {
            Entity e = mc.level.getEntity(u.entityId());
            if (e instanceof WingmanEntity) return e.getPosition(partial);
        }
        return new Vec3(u.x(), u.y(), u.z());
    }

    /** The order point of a Wingman with an anchored order, else null. */
    @Nullable
    public static Vec3 orderPoint(Unit u) {
        return order(u).anchored() ? new Vec3(u.ox(), u.oy(), u.oz()) : null;
    }

    /** Sends a command to the picked Wingmen. */
    public static void send(byte action, int arg, @Nullable Vec3 point, int target) { send(action, selection(), (byte) arg, point, target); }

    /** Sends a command that is for the squad as a whole. */
    public static void send(byte action, int arg) { send(action, List.of(), (byte) arg, null, -1); }

    /** Sends one command (nothing when the server does not have the channel). */
    private static void send(byte action, List<UUID> units, byte arg, @Nullable Vec3 point, int target) {
        // 0.1.11.229 (AN1 part 3): the own suit points an order, waves the squad back, suits up or sends the suit off
        var me = Minecraft.getInstance().player;
        switch (action) {
            case WingmanCommands.A_MOVE, WingmanCommands.A_HOLD, WingmanCommands.A_SUPPRESS, WingmanCommands.A_FOCUS, WingmanCommands.A_PROTECT ->
                SuitKeyframes.mark(me, SuitKeyframes.Kind.POINT);
            case WingmanCommands.A_FORM_UP, WingmanCommands.A_MODE, WingmanCommands.A_RETURN, WingmanCommands.A_QUANTUM_RECALL ->
                SuitKeyframes.mark(me, SuitKeyframes.Kind.RECALL);
            case WingmanCommands.A_SUIT_UP ->
                SuitKeyframes.mark(me, SuitKeyframes.Kind.SUIT_UP);
            case WingmanCommands.A_EJECT ->
                SuitKeyframes.mark(me, SuitKeyframes.Kind.EJECT);
            default -> { }
        }
        var connection = Minecraft.getInstance().getConnection();
        Vec3 p = point == null ? Vec3.ZERO : point;
        var payload = new WingmanCommandPackets.Command(action, units, arg, p.x, p.y, p.z, target);
        if (connection != null && connection.hasChannel(payload.type())) PacketDistributor.sendToServer(payload);
    }
}
