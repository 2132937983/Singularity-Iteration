// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

/**
 * The gathering before the sound barrier (0.1.11.72): from {@link #GATHER_FROM} of the barrier speed on the way up the waves pile
 * up before the flyer; full after {@link #GATHER_FULL} ticks. It is called off below {@link #GATHER_CANCEL} or after
 * {@link #GATHER_MAX} ticks without a crossing. Times are ticks; the crossing itself is {@link ManeuverRules#breached}.
 */
public final class WarpRules {
    private WarpRules() {}

    /** 0.1.11.73: from 0.65 (was 0.8: the climb from 0.8 to the barrier took only a few ticks, too short to gather). */
    public static final float GATHER_FROM = 0.65F, GATHER_CANCEL = 0.58F;
    public static final int GATHER_FULL = 12, GATHER_MAX = 60;

    /** True when the gather starts: the Mach number passes {@link #GATHER_FROM} on the way up. */
    public static boolean gatherStarts(double prevMach, double mach) {
        return Double.isFinite(prevMach) && Double.isFinite(mach) && prevMach < GATHER_FROM && mach >= GATHER_FROM;
    }

    /** True when a gather of {@code ticks} is called off at a Mach number. */
    public static boolean gatherCancels(double mach, int ticks) {
        return !Double.isFinite(mach) || mach < GATHER_CANCEL || ticks > GATHER_MAX;
    }

    /** The strength of a gather {@code ticks} old, 0..1 (eased in). */
    public static float gather(float ticks) {
        float k = clamp(ticks / GATHER_FULL);
        return 1 - (1 - k) * (1 - k);
    }

    private static float clamp(float v) { return Float.isFinite(v) ? Math.max(0F, Math.min(1F, v)) : 0F; }
}
