// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.machine;

/**
 * 0.1.11.455 (PROJECT DYNAMO): what a machine keeps from running on: a hot chamber, a turning rotor, a charged accumulator. It
 * rises while the machine works and fades while it stands, 0 to 1. A cold machine runs at its rated speed; the momentum only
 * adds to it ({@link #MAX_BONUS}), at the same power, so running on makes more of every EU and stopping costs nothing.
 *
 * <p>It follows the game time and needs no ticks: an idle or sleeping machine and an unloaded chunk cost nothing.
 */
public final class Momentum {
    /** More work at the same power with full momentum: +25 %. */
    public static final double MAX_BONUS = 0.25;
    /** Time constants in ticks: about 95 % after 45 s of work, half of it gone after 83 s of standing. */
    public static final double RISE = 300, FADE = 2400;
    private static final double SETTLED = 1e-3;

    private double value;
    private long at = Long.MIN_VALUE;

    /** 0..1 at game time {@code now}. */
    public double at(long now) {
        if (at != Long.MIN_VALUE && now - 1 > at) {   // not at + 1: the time of a damaged save may be the largest number
            value *= Math.exp(-(now - at - 1) / FADE);
            if (value < SETTLED) value = 0;
            at = now - 1;
        }
        return value;
    }

    /** One tick of work at {@code share} (0..1) of the full power. */
    public void work(long now, double share) {
        double v = at(now);
        value = Math.min(1, v + (Math.clamp(share, 0, 1) - v) / RISE);
        if (value > 1 - SETTLED) value = 1;
        at = now;
    }

    /** The extra work at {@code now}, 0..{@link #MAX_BONUS}. */
    public double bonus(long now) { return at(now) * MAX_BONUS; }

    /** For the save file: the value and the time it was true. */
    public double value() { return value; }
    public long time() { return at; }

    public void restore(double value, long time) {
        this.value = Double.isFinite(value) ? Math.clamp(value, 0, 1) : 0;
        this.at = this.value == 0 ? Long.MIN_VALUE : time;
    }
}
