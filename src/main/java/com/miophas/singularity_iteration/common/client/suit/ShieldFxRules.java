// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

/** 0.1.11.288: numbers of the shield on the visor ({@link ShieldHud}); no client classes, so tests can read them. */
public final class ShieldFxRules {
    private ShieldFxRules() {}

    /** Below this share of the pool the shield row turns red and flickers. */
    public static final float LOW = 0.3F;
    /** Deflector blue and the warning red. */
    public static final int BLUE = 0x5AB8FF, RED = 0xFF5050;
    /** Ticks of a hit patch, the break shards, the "Shield down" text and the refill sweep. */
    public static final float PATCH_TICKS = 9F, BREAK_TICKS = 16F, BREAK_TEXT_TICKS = 30F, RECHARGE_TICKS = 14F;

    /** Where a hit came from, clockwise from straight ahead (radians); {@code x} to the right, {@code z} ahead, from the wearer towards the source. */
    public static float bearing(double x, double z) { return (float) Math.atan2(x, z); }
}
