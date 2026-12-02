// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

/** 0.1.11.288: numbers of the first-person shield effects ({@link ShieldHud}); no client classes, so tests can read them. */
public final class ShieldFxRules {
    private ShieldFxRules() {}

    /** Below this share of the pool the shield row turns red and flickers. */
    public static final float LOW = 0.3F;
    /** Deflector blue and the warning red. */
    public static final int BLUE = 0x5AB8FF, RED = 0xFF5050;
    /** Ticks of a hit patch, the break shards, the "Shield down" text and the refill sweep. */
    public static final float PATCH_TICKS = 9F, BREAK_TICKS = 16F, BREAK_TEXT_TICKS = 30F, RECHARGE_TICKS = 14F;
    /** Radius of one screen hex cell (GUI pixels). */
    public static final float CELL = 7F;
    /** 0.1.11.299: below this GUI scale the cells grow, so they keep the size they have on the screen at it. */
    public static final double CELL_SCALE = 3;

    /**
     * Where a hit came from, seen from the own view: {@code x} to the right, {@code z} ahead (both from the
     * wearer towards the source). 'F' ahead, 'B' behind, else 'L' or 'R'.
     */
    public static char side(double x, double z) {
        if (z > Math.abs(x) * 1.2) return 'F';
        if (z < -Math.abs(x) * 1.2) return 'B';
        return x >= 0 ? 'R' : 'L';
    }
}
