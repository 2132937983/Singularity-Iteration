// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/** 0.1.11.450: how the pool of the deflector comes back. */
public final class ShieldPool {
    private ShieldPool() {}

    /**
     * The points up to which a pool with {@code points} left charges at once when the deflector comes online: only what it would have
     * regained by itself since the last hit. So the switch, another chest piece and a relog are no refill in the middle of a fight,
     * and whoever had a rest finds the shield full.
     *
     * @param sinceHit ticks since the last hit
     * @param delay    ticks after a hit in which nothing comes back
     * @param perTick  points a tick after that
     */
    public static float quick(float points, int max, long sinceHit, int delay, float perTick) {
        return Math.min(max, points + Math.max(0L, sinceHit - delay) * perTick);
    }
}
