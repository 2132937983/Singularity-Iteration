// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/** The heat of the nano suit (0.1.11.447): one reading for all bursts, and an excited band below the limit. */
public final class CriticalHeat {
    private CriticalHeat() {}

    /** From this part of the cap up to the overheat the lattice is excited: {@link #BONUS} on sprint, attack and mining speed. */
    public static final float BAND = 0.6F;
    public static final double BONUS = 0.10;

    public static boolean excited(float heat, float cap, boolean overheated) { return !overheated && cap > 0 && heat >= cap * BAND; }

    /** True when {@code more} heat still leaves the suit below its limit. */
    public static boolean room(float heat, float cap, float more) { return heat + more < cap; }

    /** What the public API calls the reserve: the free part of the cap, 0..100. */
    public static float reserve(float heat, float cap, boolean overheated) {
        return overheated || cap <= 0 ? 0 : Math.max(0, Math.min(100, (cap - heat) / cap * 100F));
    }

    /** The heat of {@code points} reserve points of the public API. */
    public static float heatOf(float points, float cap) { return points * cap / 100F; }
}
