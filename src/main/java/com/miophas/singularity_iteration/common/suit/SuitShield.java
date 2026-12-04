// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.288: the shield points of the deflector.
 *
 * <p>The deflector holds a pool of shield points: {@link #POINTS} with a Mk.I unit, {@link #POINTS_MK2} with a Mk.II
 * unit. The pool takes a hit first, before the electric armour and the health (one point per point of damage,
 * no cap per hit). Taking a hit pays nothing. The pool refills {@link #DELAY_TICKS} ticks after the last hit at
 * {@link #REGEN_PER_SECOND} points a second; each point refilled costs {@link SuitModules#DEFLECTOR_EU_PER_DAMAGE}
 * EU (Mk.II {@link SuitModules#DEFLECTOR_EU_PER_DAMAGE_MK2}), Energy Saving applies. Without the EU it stops.
 *
 * <p>When the deflector comes online (the chest piece goes on, a login, the unit switch) the pool starts empty and
 * charges to full in {@link #BOOT_TICKS} ticks at the same price per point: the first-person suit-up shows this fill.
 * The pool is not saved: a login charges it again.
 *
 * <p>The wearer gets {@link SuitPackets.ShieldState} whenever the shown value changes (the shield row above the
 * armour bar, the break and recharge effects).
 */
public final class SuitShield {
    private SuitShield() {}

    /** Shield points of a Mk.I deflector (ten hexes of two points, like the hearts). */
    public static final int POINTS = 20;
    /** Shield points of a Mk.II deflector. */
    public static final int POINTS_MK2 = 30;
    /** Ticks without a hit before the pool refills (3 s). */
    public static final int DELAY_TICKS = 60;
    /** Points refilled per second after the delay. */
    public static final float REGEN_PER_SECOND = 4F;
    /** Ticks of the charge to full when the deflector comes online. */
    public static final int BOOT_TICKS = 14;

    /** Pool of one wearer. */
    static final class State {
        float points;
        int max;
        long lastHit = Long.MIN_VALUE / 2;
        /** True while the first charge after coming online runs (no delay, {@link #BOOT_TICKS} to full). */
        boolean booting = true;
        /** Last value sent: points × 10 rounded, and the max. */
        int sentPoints = -1, sentMax = -1;
        /**
         * 0.1.11.296: EU of the points refilled since the last payment. Paid every {@link SuitModules#DRAIN_INTERVAL}
         * ticks with the other drains, and when the pool is full: paid every tick, the armour changed every tick and was sent again to every
         * player near the wearer (up to four pieces a tick).
         */
        long owed;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    /** Shield points of a deflector of {@code tier} (0: none). */
    public static int maxFor(int tier) {
        return tier <= 0 ? 0 : tier >= 2 ? POINTS_MK2 : POINTS;
    }

    /** EU for one shield point of a deflector of {@code tier} (before Energy Saving). */
    public static long euPerPoint(int tier) {
        return tier >= 2 ? SuitModules.DEFLECTOR_EU_PER_DAMAGE_MK2 : SuitModules.DEFLECTOR_EU_PER_DAMAGE;
    }

    /**
     * Points the pool gains in one tick: {@code max / BOOT_TICKS} while booting, {@code REGEN_PER_SECOND / 20} once
     * {@link #DELAY_TICKS} ticks passed since the last hit, else 0. Never more than the room left.
     */
    public static float regenStep(float points, int max, boolean booting, long sinceHit) {
        if (points >= max) return 0F;
        float step = booting ? max / (float) BOOT_TICKS : sinceHit >= DELAY_TICKS ? REGEN_PER_SECOND / 20F : 0F;
        return Math.min(step, max - points);
    }

    /** Current shield points of {@code player} (0 without an online deflector). Server side. */
    public static float points(Player player) {
        State s = STATES.get(player.getUUID());
        return s == null ? 0F : s.points;
    }

    /** Pool size of {@code player} (0 without an online deflector). Server side. */
    public static int max(Player player) {
        State s = STATES.get(player.getUUID());
        return s == null ? 0 : s.max;
    }

    /** Test hook: sets the pool of {@code player} (the deflector must be online for the next tick to keep it). */
    public static void set(Player player, float points) {
        State s = STATES.get(player.getUUID());
        if (s != null) {
            s.points = Math.max(0, Math.min(s.max, points));
            s.booting = false;
        }
    }

    /** Once a tick for each server player ({@code SuitServer.onPlayerTick}). */
    static void tick(ServerPlayer player) {
        boolean online = SuitModules.isActive(player, SuitModuleType.DEFLECTOR);
        State s = STATES.get(player.getUUID());
        if (!online) {
            if (s != null) {
                STATES.remove(player.getUUID());
                SuitPackets.send(player, new SuitPackets.ShieldState(0F, 0, false));
            }
            return;
        }
        ItemStack piece = SuitModules.wornPieceWith(player, SuitModuleType.DEFLECTOR);
        int tier = SuitModules.tier(piece, SuitModuleType.DEFLECTOR.id());
        int max = maxFor(Math.max(1, tier));
        if (s == null) {
            s = new State();
            s.max = max;
            STATES.put(player.getUUID(), s);
        }
        if (s.max != max) {
            s.max = max;
            s.points = Math.min(s.points, max);
        }
        long now = player.serverLevel().getGameTime();
        float step = regenStep(s.points, s.max, s.booting, now - s.lastHit);
        if (step > 0) {
            long cost = (long) Math.ceil(step * euPerPoint(tier));
            if (SuitModules.canPay(player, piece, s.owed + cost)) {
                s.owed += cost;
                s.points = Math.min(s.max, s.points + step);
            }
        }
        if (s.owed > 0 && (now % SuitModules.DRAIN_INTERVAL == 0 || s.points >= s.max)) {   // and when the pool is full
            SuitModules.extract(player, piece, s.owed);
            s.owed = 0;
        }
        if (s.points >= s.max) s.booting = false;
        sync(player, s, false);
    }

    /**
     * Takes up to {@code damage} from the pool of {@code player}; returns the damage taken (0 when the deflector is
     * offline or the pool is empty). Any hit, also one that finds the pool empty, restarts the refill delay.
     */
    static float absorb(ServerPlayer player, float damage) {
        State s = STATES.get(player.getUUID());
        if (s == null || damage <= 0) return 0F;
        float taken = Math.min(damage, s.points);
        boolean had = s.points > 0.01F;
        s.points -= taken;
        if (s.points < 0.01F) s.points = 0F;
        // 0.1.11.333: the break is heard by the players near (FX_SHIELD_BREAK)
        if (had && s.points <= 0F) broken(player);
        s.lastHit = player.serverLevel().getGameTime();
        s.booting = false;
        sync(player, s, true);
        return taken;
    }

    /** 0.1.11.333: tells the players near (the wearer too) that the shield of {@code player} broke. */
    static void broken(ServerPlayer player) {
        int tier = Math.max(1, SuitModules.tier(SuitModules.wornPieceWith(player, SuitModuleType.DEFLECTOR), SuitModuleType.DEFLECTOR.id()));
        com.miophas.singularity_iteration.common.suit.nano.NanoPackets.broadcast(player,
            com.miophas.singularity_iteration.common.suit.nano.NanoPackets.Fx.simple(player,
                com.miophas.singularity_iteration.common.suit.nano.NanoPackets.FX_SHIELD_BREAK, tier, 0, 0), 32);
    }

    /** Share 0..1 of the pool of {@code player}. */
    static float share(Player player) {
        State s = STATES.get(player.getUUID());
        return s == null || s.max <= 0 ? 0F : s.points / s.max;
    }

    /**
     * Sends the pool when it changed. 0.1.11.296: a refill ({@code hit} false, not booting, not full) is sent once a whole
     * point (4 times a second), not every tick.
     */
    private static void sync(ServerPlayer player, State s, boolean hit) {
        int shown = Math.round(s.points * 10);
        if (shown == s.sentPoints && s.max == s.sentMax) return;
        if (!hit && !s.booting && s.max == s.sentMax && s.points < s.max && s.sentPoints >= 0
            && Math.floorDiv(shown, 10) == Math.floorDiv(s.sentPoints, 10)) return;
        s.sentPoints = shown;
        s.sentMax = s.max;
        SuitPackets.send(player, new SuitPackets.ShieldState(s.points, s.max, s.booting));
    }

    /** Forgets {@code player} (logout, respawn). */
    static void forget(UUID id) {
        STATES.remove(id);
    }
}
