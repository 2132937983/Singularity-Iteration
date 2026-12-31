// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.rule.ShieldPool;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;

/**
 * 0.1.11.288: the shield points of the deflector.
 *
 * <p>The deflector holds a pool of shield points ({@link Figure#SHIELD_POINTS} by its level). The pool takes a hit first, before
 * the electric armour and the health (one point per point of damage, no cap per hit). Taking a hit pays nothing. The pool
 * refills {@link #DELAY_TICKS} ticks after the last hit at {@link #REGEN_PER_SECOND} points a second; each point refilled costs
 * {@link Figure#SHIELD_EU}, Energy Saving applies. Without the EU it stops.
 *
 * <p>When the deflector comes online (the chest piece goes on, a login, the unit switch) the pool charges to full in
 * {@link #BOOT_TICKS} ticks at the same price per point: the first-person suit-up shows this fill. 0.1.11.447: a pool that was
 * stowed keeps its points, and after a hit in the last {@link #DELAY_TICKS} ticks, also one that it did not see, it refills at the
 * usual pace. 0.1.11.450: the quick charge only makes up for what the pool would have regained by itself since the last hit
 * ({@link #quick}), and the pool with its last hit is saved in the {@link SuitProfile}: neither the switch, nor another chest piece,
 * nor a relog is a refill any more.
 *
 * <p>The wearer gets {@link SuitPackets.ShieldState} whenever the shown value changes (the shield row above the
 * armour bar, the break and recharge effects).
 */
public final class SuitShield {
    private SuitShield() {}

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
        /** 0.1.11.450: the last tick it was online. */
        long seen = Long.MIN_VALUE / 2;
        /** True while the first charge after coming online runs (no delay, {@link #BOOT_TICKS} to full). */
        boolean booting = true;
        /** 0.1.11.450: the points at which that charge ends. */
        float bootTo = Float.MAX_VALUE;
        /** 0.1.11.447: false while the deflector is stowed or off. The points stay, so that a switch is no refill. */
        boolean online = true;
        /** Last value sent: points × 10 rounded, and the max. */
        int sentPoints = -1, sentMax = -1;
        /**
         * 0.1.11.296: EU of the points refilled since the last payment. Paid every {@link SuitModules#DRAIN_INTERVAL}
         * ticks with the other drains, and when the pool is full: paid every tick, the armour changed every tick and was sent again to every
         * player near the wearer (up to four pieces a tick).
         */
        long owed;
    }

    private static final EntityState<State> STATES = EntityState.perLife();

    /** Shield points of a deflector that works at {@code level} (0: none). */
    public static int maxFor(int level) { return Figure.SHIELD_POINTS.i(level); }

    /** EU for one shield point at {@code level} (before Energy Saving). */
    public static long euPerPoint(int level) { return Math.round(Figure.SHIELD_EU.at(Math.max(1, level))); }

    /**
     * Points the pool gains in one tick: {@code max / BOOT_TICKS} while booting, {@code REGEN_PER_SECOND / 20} once
     * {@link #DELAY_TICKS} ticks passed since the last hit, else 0. Never more than the room left.
     */
    public static float regenStep(float points, int max, boolean booting, long sinceHit) {
        if (points >= max) return 0F;
        float step = booting ? max / (float) BOOT_TICKS : sinceHit >= DELAY_TICKS ? REGEN_PER_SECOND / 20F : 0F;
        return Math.min(step, max - points);
    }

    /** 0.1.11.450: it comes online: how far it charges at once. */
    private static void boot(State s, long now) {
        s.bootTo = ShieldPool.quick(s.points, s.max, now - s.lastHit, now - s.seen, DELAY_TICKS, REGEN_PER_SECOND / 20F);
        s.booting = s.points < s.bootTo;
    }

    /** Current shield points of {@code player} (0 without an online deflector). Server side. */
    public static float points(Player player) {
        State s = STATES.get(player);
        return s == null || !s.online ? 0F : s.points;
    }

    /** Pool size of {@code player} (0 without an online deflector). Server side. */
    public static int max(Player player) {
        State s = STATES.get(player);
        return s == null || !s.online ? 0 : s.max;
    }

    /** Test hook: sets the pool of {@code player} (the deflector must be online for the next tick to keep it). */
    public static void set(Player player, float points) {
        State s = STATES.get(player);
        if (s != null) {
            s.points = Math.max(0, Math.min(s.max, points));
            s.booting = false;
        }
    }

    /** Once a tick for each server player ({@code SuitServer.onPlayerTick}). */
    static void tick(ServerPlayer player) {
        int tier = SuitModules.level(player, SuitModuleType.DEFLECTOR);
        boolean online = tier > 0;
        State s = STATES.get(player);
        if (!online) {
            if (s != null && s.online) {
                s.online = false;
                SuitPackets.send(player, new SuitPackets.ShieldState(0F, 0, false));
            }
            return;
        }
        ItemStack piece = SuitModules.wornPieceWith(player, SuitModuleType.DEFLECTOR);
        int max = maxFor(tier);
        long now = player.serverLevel().getGameTime();
        if (s == null) {
            s = new State();
            s.max = max;
            SuitProfile saved = SuitProfile.existing(player);
            if (saved != null && saved.shieldPoints >= 0) {                                     // 0.1.11.450: as it was left
                s.points = Math.min(max, saved.shieldPoints);
                s.lastHit = Math.min(now, saved.shieldHit);
                s.seen = Math.min(now, saved.shieldSeen);
                boot(s, now);
            }
            STATES.put(player, s);
        }
        if (s.max != max) {
            s.max = max;
            s.points = Math.min(s.points, max);
        }
        if (!s.online) {
            s.online = true;
            boot(s, now);
            s.sentPoints = s.sentMax = -1;
        }
        s.seen = now;
        float step = regenStep(s.points, s.max, s.booting, now - s.lastHit);
        if (s.booting) step = Math.min(step, Math.max(0, s.bootTo - s.points));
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
        if (s.points >= s.max || s.points >= s.bootTo) s.booting = false;
        keep(player, s);
        sync(player, s, false);
    }

    /**
     * Takes up to {@code damage} from the pool of {@code player}; returns the damage taken (0 when the deflector is
     * offline or the pool is empty). Any hit, also one that finds the pool empty, restarts the refill delay.
     */
    static float absorb(ServerPlayer player, float damage) {
        State s = STATES.get(player);
        if (damage <= 0) return 0F;
        if (s == null) { missed(player); return 0F; }
        if (!s.online) {                                  // stowed or off: nothing is taken, but a restart after this hit is no quick one
            s.lastHit = player.serverLevel().getGameTime();
            keep(player, s);
            return 0F;
        }
        float taken = Math.min(damage, s.points);
        boolean had = s.points > 0.01F;
        s.points -= taken;
        if (s.points < 0.01F) s.points = 0F;
        // 0.1.11.333: the break is heard by the players near (FX_SHIELD_BREAK)
        if (had && s.points <= 0F) broken(player);
        s.lastHit = player.serverLevel().getGameTime();
        s.booting = false;
        keep(player, s);
        sync(player, s, true);
        return taken;
    }

    /** 0.1.11.450: what a save of the player takes along. The suit makes the profile when it is put on; the shield alone makes none. */
    private static void keep(ServerPlayer player, State s) {
        SuitProfile p = SuitProfile.existing(player);
        if (p == null) return;
        p.shieldPoints = s.points;
        p.shieldHit = s.lastHit;
        p.shieldSeen = s.seen;
    }

    /** A hit that the deflector had no part in, because it is stowed: a restart right after it is no quick refill. */
    static void missed(ServerPlayer player) {
        State s = STATES.get(player);
        if (s == null) {      // since the relog it was never on
            SuitProfile saved = SuitProfile.existing(player);
            if (saved != null) saved.shieldHit = player.serverLevel().getGameTime();
            return;
        }
        s.lastHit = player.serverLevel().getGameTime();
        keep(player, s);
    }

    /** 0.1.11.333: tells the players near (the wearer too) that the shield of {@code player} broke. */
    static void broken(ServerPlayer player) {
        int tier = Math.max(1, SuitModules.tier(SuitModules.wornPieceWith(player, SuitModuleType.DEFLECTOR), SuitModuleType.DEFLECTOR.id()));
        NanoPackets.broadcast(player,
            NanoPackets.Fx.simple(player,
                NanoPackets.FX_SHIELD_BREAK, tier, 0, 0), 32);
    }

    /** Share 0..1 of the pool of {@code player}. */
    static float share(Player player) {
        State s = STATES.get(player);
        return s == null || !s.online || s.max <= 0 ? 0F : s.points / s.max;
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
}
