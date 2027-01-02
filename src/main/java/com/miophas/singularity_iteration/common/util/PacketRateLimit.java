// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.util;

import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;

/**
 * Token-bucket rate limit for client-to-server payloads (0.1.7.36).
 *
 * <p>Why: before 0.1.7.36, {@code ManeuverInput}, {@code ArmoryConsolePacket} and
 * {@code EquipmentConsolePacket} had no limit. A modified client could send thousands per
 * second. Each {@code ManeuverInput} is relayed to every player within 160 blocks, so one client
 * could flood many others.
 *
 * <p>Contract: each (player, bucket) pair holds at most {@code burst} tokens. One token comes
 * back every {@code refillTicks} server ticks. {@link #allow} takes one token, or returns false
 * when none is left. The normal client stays far below each limit, so it never sees a drop.
 *
 * <p>Invariants: the state is touched only on the server thread (payload handlers run there).
 * A player's entries are removed at logout, so the map size is bounded by the online players
 * times the bucket count.
 */
public final class PacketRateLimit {
    private PacketRateLimit() {}

    /** A named limit: {@code burst} tokens, one token back per {@code refillTicks}. */
    public record Bucket(String name, int burst, int refillTicks) {}

    /** Throttle and stick: the client sends at most once per tick on change. */
    public static final Bucket MANEUVER_INPUT = new Bucket("maneuver_input", 10, 1);
    /** Special Maneuver V2 mode flags (slipstream, air-brake, speed lock, geodesic autopilot, graviton slam). */
    public static final Bucket MANEUVER_CONTROL = new Bucket("maneuver_control", 12, 1);
    /** Armory console: a refresh per 20 ticks plus button clicks. */
    public static final Bucket ARMORY_CONSOLE = new Bucket("armory_console", 10, 4);
    /** 0.1.11.445: the buttons of the open Armory (each one syncs the Armory to everyone near it). */
    public static final Bucket ARMORY_MENU = new Bucket("armory_menu", 16, 2);
    /** Equipment console buttons. Slider updates bypass this bucket so the last value is not lost. */
    public static final Bucket EQUIPMENT_CONSOLE = new Bucket("equipment_console", 20, 2);
    /** Smart Trajectory Guidance locks (0.1.8.0): the client sends on change, at most 5 per second. */
    public static final Bucket SMART_GUIDANCE = new Bucket("smart_guidance", 10, 4);
    /** Tactical structure scan (0.1.8.0): a scan reads up to 289 chunks, so at most one per 2 s. */
    public static final Bucket TACTICAL_SCAN = new Bucket("tactical_scan", 2, 40);
    /** Nano burst keys (0.1.8.5): key presses, about 5 per second. */
    public static final Bucket NANO_BURST = new Bucket("nano_burst", 6, 4);
    /** Nano burst key assignment from the panel (0.1.8.5). */
    public static final Bucket NANO_ASSIGN = new Bucket("nano_assign", 10, 4);
    /** 0.1.11.447: schemes, focus and reflexes of the suit, from the keys, the wheel and the console. */
    public static final Bucket SUIT_CONTROL = new Bucket("suit_control", 12, 3);
    /** Exchange panel (0.1.10.21): a view refresh per second plus clicks; actions also cost machine energy. */
    public static final Bucket EXCHANGE = new Bucket("exchange", 12, 4);
    /**
     * 0.1.10.29: the view refreshes of the exchange panel and the Trade Terminal (one a second plus one per page, market or box
     * change). Before they took tokens of {@link #EXCHANGE}, so quick page changes could leave a click without a token.
     */
    public static final Bucket EXCHANGE_VIEW = new Bucket("exchange_view", 10, 4);
    /** 0.1.10.22: protection settings and terminal actions (priority, reset). */
    public static final Bucket GRID = new Bucket("grid", 10, 4);
    /** 0.1.11.194 (T1, I-12): the G key mode switch of hand-held tools. */
    public static final Bucket TOOL_TOGGLE = new Bucket("tool_toggle", 6, 4);
    /** 0.1.11.338: the holomap detail view state (on change, and every 2 s while held). */
    public static final Bucket HOLO_VIEW = new Bucket("holo_view", 6, 8);
    /** 0.1.11.359: moving, turning, mirroring or previewing a Blueprint Builder's plan from outside its screen. */
    public static final Bucket BUILDER_ADJUST = new Bucket("builder_adjust", 10, 2);
    /** 0.1.11.383: the start of a blueprint upload: the same file again is read and parsed at once (up to 16 MB). */
    public static final Bucket BUILDER_UPLOAD = new Bucket("builder_upload", 4, 20);
    /** 0.1.11.359: armor feature toggles and mode cycles, and the jetpack mode key (each one writes and syncs the slot). */
    public static final Bucket ARMOR_FEATURE = new Bucket("armor_feature", 12, 2);

    /** 0.1.11.446: copying, pasting and undoing machine settings, and the buttons of the settings card. */
    public static final Bucket SETTINGS = new Bucket("settings", 10, 3);
    /** 0.1.11.446: what the settings card in the hand would change (asked twice a second and when the card looks at another block). */
    public static final Bucket SETTINGS_LOOK = new Bucket("settings_look", 6, 5);

    /** 0.1.11.470: the lattice view asks twice a second while it is open, and at once when the player looks at another block (0.1.11.482: with the grid in the same answer). */
    public static final Bucket LATTICE = new Bucket("lattice", 10, 4);
    /** 0.1.11.482: the clicks in it, apart from the questions: a sweep of the eyes must not cost a click. */
    public static final Bucket LATTICE_ACT = new Bucket("lattice_act", 6, 5);

    private static final class State {
        double tokens;
        long lastTick;
    }

    private static final EntityState<Map<String, State>> STATES = EntityState.kept();

    /** Takes one token of {@code bucket} for {@code player}. Returns false when the bucket is empty. */
    public static boolean allow(ServerPlayer player, Bucket bucket) {
        long now = player.server == null ? player.tickCount : player.server.getTickCount();
        State s = STATES.getOrCreate(player, () -> new HashMap<>(4))
            .computeIfAbsent(bucket.name(), k -> {
                State n = new State();
                n.tokens = bucket.burst();
                n.lastTick = now;
                return n;
            });
        long elapsed = Math.max(0, now - s.lastTick);
        s.lastTick = now;
        s.tokens = Math.min(bucket.burst(), s.tokens + elapsed / (double) Math.max(1, bucket.refillTicks()));
        if (s.tokens < 1) return false;
        s.tokens -= 1;
        return true;
    }
}
