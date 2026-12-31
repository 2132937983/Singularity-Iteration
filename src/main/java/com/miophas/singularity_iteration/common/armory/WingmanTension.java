// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

/**
 * 0.1.11.318 (Wingman review 3, batch 3, demo choices A A A): the numbers of the big moments, pure so that tests can ask.
 *
 * <ul>
 *   <li><b>T1, the finisher staged.</b> Before a squad finisher strikes, {@link #GATHER} ticks of gathering: a gold ring closes
 *       on the target's feet, every blade lights up, a rising tone. Then the Wingmen strike one after the other,
 *       {@link #STRIKE_GAP} ticks apart, each with its role's move, and the closing blow lands after the last.</li>
 *   <li><b>T3, damage shows.</b> The sparks and the smoke follow the worse of the health left and the worst piece's
 *       durability; a shield (absorption) shows as a faint shell and breaks with shards; low on flight time the Wingman sags
 *       once and its thrusters flicker; a heavy blow staggers it.</li>
 *   <li><b>T6, a long fight heats up.</b> The owner's own client keeps a heat from 0 to 1: kills, combos, hits and staggers of
 *       their Wingmen warm it, it cools after a quiet spell; the lock marker and the light trails brighten with it, and the
 *       finisher charge sounds a higher note at every fifth (0.1.11.453).</li>
 * </ul>
 */
public final class WingmanTension {
    private WingmanTension() {}

    // ---- T1

    /** Ticks of the gathering before the strikes (0.6 s). */
    public static final int GATHER = 12;
    /** Ticks between two Wingmen's strikes. */
    public static final int STRIKE_GAP = 2;
    /** Radius of the gold ring at the start of the gathering, and at its end (blocks). */
    public static final float RING_FROM = 3.2F, RING_TO = 0.7F;
    /** Blocks out from the target and up where the Wingmen wait during the gathering. */
    public static final double GATHER_RADIUS = 3.0, GATHER_RISE = 1.2;

    /** The tick (after the gathering) at which Wingman {@code i} of the run strikes, the strikes starting at {@code start}. */
    public static int strikeAt(int start, int i) { return start + Math.max(0, i) * STRIKE_GAP; }

    /** The tick of the closing blow, after the {@code n} strikes from {@code start}. */
    public static int closeAt(int start, int n) { return start + Math.max(1, n) * STRIKE_GAP; }

    /** The gold ring's radius at {@code age} ticks into the gathering. */
    public static float ring(float age) {
        float k = Math.max(0, Math.min(1, age / GATHER));
        float ease = 1 - (1 - k) * (1 - k) * (1 - k);
        return RING_FROM + (RING_TO - RING_FROM) * ease;
    }

    // ---- T3

    /** Below this fraction (health or durability) a Wingman sparks; below the second it smokes and flies unsteadily. */
    public static final float SPARK_BELOW = 0.6F, SMOKE_BELOW = 0.3F;
    /** Seconds of flight left at which a Wingman sags once and its thrusters flicker; above the second it is clear again. */
    public static final int LOW_POWER_SECONDS = 15, LOW_POWER_CLEAR = 20;
    /** A blow of at least this much (and at least this share of the maximum health) staggers the Wingman. */
    public static final float HEAVY_HIT = 6, HEAVY_HIT_SHARE = 0.2F;
    /** Ticks between two staggers of one Wingman. */
    public static final int STAGGER_GAP = 40;

    /** True on the ticks a low-powered Wingman's thrusters cut out (two ticks in thirteen, and a stray one), offset per Wingman. */
    public static boolean flickerOff(int tick, int id) {
        int t = tick + id * 7;
        return Math.floorMod(t, 13) < 2 || Math.floorMod(t, 29) == 7;
    }

    /** The fraction the damage looks follow: the worse of the health left and the worst piece's durability. */
    public static float worst(float health, float durability) {
        float h = Float.isFinite(health) ? health : 1, d = Float.isFinite(durability) ? durability : 1;
        return Math.min(h, d);
    }

    /** True for a blow that staggers a Wingman of {@code maxHealth}. */
    public static boolean heavy(float amount, float maxHealth) {
        return amount >= HEAVY_HIT && amount >= maxHealth * HEAVY_HIT_SHARE;
    }

    /**
     * The low-power state after a check: {@code seconds} of flight left ({@link WingmanUpkeep#ENDURANCE_FREE} and
     * {@link WingmanUpkeep#ENDURANCE_ARMORY} are never low); it turns on at {@link #LOW_POWER_SECONDS} and off above
     * {@link #LOW_POWER_CLEAR}.
     */
    public static boolean lowPower(boolean was, int seconds) {
        if (seconds < 0) return false;
        if (seconds <= LOW_POWER_SECONDS) return true;
        return was && seconds <= LOW_POWER_CLEAR;
    }

    /** The shield in percent of its full value (0 without a shield). */
    public static int shieldPercent(float absorption, float full) {
        if (full <= 0 || !(absorption > 0)) return 0;
        return Math.max(1, Math.min(100, Math.round(absorption / full * 100)));
    }

    // ---- T6

    /** Heat a kill, a combo blow, a hit (blow or shot), a stagger and a finisher add. */
    public static final float HEAT_KILL = 0.12F, HEAT_COMBO = 0.05F, HEAT_HIT = 0.015F, HEAT_STAGGER = 0.05F, HEAT_FINISH = 0.3F;
    /** Ticks without heat after which it cools, and how much it loses per tick then (from full to cold in 20 s). */
    public static final int COOL_AFTER = 100;
    public static final float COOL_STEP = 1 / 400F;

    public static float heat(float heat, float gain) { return Math.max(0, Math.min(1, heat + gain)); }

    public static float cool(float heat, int sinceGain) {
        return sinceGain <= COOL_AFTER ? heat : Math.max(0, heat - COOL_STEP);
    }

    /** How much brighter the lock marker and the light trails are at {@code heat} (1 cold, up to 1.7). */
    public static float glow(float heat) { return 1 + 0.7F * Math.max(0, Math.min(1, heat)); }

    /** Steps of the finisher charge that are heard (0.1.11.453: five, one note each; before, 50, 75 and 100 percent). */
    public static final int LINKS = 5;

    /** The step that the finisher charge reached on its way from {@code before} to {@code now} percent: 1 to {@link #LINKS}, 0 none. */
    public static int chargeCue(int before, int now) {
        int step = Math.min(100, now) * LINKS / 100;
        return step > Math.max(0, before) * LINKS / 100 ? step : 0;
    }
}
