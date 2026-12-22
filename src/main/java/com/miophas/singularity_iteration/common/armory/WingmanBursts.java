// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.item.tools.GunImpact;
import net.minecraft.util.Mth;

/**
 * 0.1.11.436: the rules of the light of a Wingman's shots and boosts ({@code WingmanBurstFx} draws it). Pure numbers, for the client
 * and the tests.
 */
public final class WingmanBursts {
    private WingmanBursts() {}

    /** Ticks in which the ports of a boost leave a line, ticks in which a point of it cools, and ticks in which the ground is lit. */
    public static final float PATH = 5, COOLS = 8.5F, LIT = 7;

    /** Only a gun has a flash at its muzzle: a bow, a crossbow and a trident burn nothing. */
    public static boolean flashes(WingmanHold hold) { return hold == WingmanHold.RANGED; }

    /** Ticks the flame of a shot of {@code power} (0..1) stands, and how many tongues it has. */
    public static float flame(float power) { return 1.9F + 1.1F * Mth.clamp(power, 0, 1); }

    public static int tongues(float power) { return 5 + Math.round(4 * Mth.clamp(power, 0, 1)); }

    /** A heavy gun also vents to its sides. */
    public static boolean vents(float power) { return GunImpact.tier(power) == GunImpact.HEAVY; }

    /**
     * The barrel of one gun: how hot it is, and which shots have been drawn. The server tells of a shot twice, by the gun's own message
     * (with its colour and power, together with the bolt) and by the counter of the Wingman a tick later; some shots only by the
     * counter. Each is one flash.
     */
    public static final class Barrel {
        /** Ticks after which the counter no longer means the shot the message told of. */
        private static final float SAME = 6;
        private float heat, at, power, toldAt = Float.NEGATIVE_INFINITY;
        private int told;

        /** A shot of {@code power} at {@code now} heats it. */
        public void fired(float now, float power) {
            heat = Math.min(2, raw(now) + 0.13F + 0.3F * power * power);
            at = now;
            this.power = power;
        }

        /** 0..1: how hot it is at {@code now}: glowing under sustained fire, cold a few seconds after it. */
        public float heat(float now) { return Math.min(1, raw(now)); }

        private float raw(float now) { return heat * (float) Math.exp(-Math.max(0, now - at) / (13 + 7 * power)); }

        /** The gun's message about a shot came. */
        public void told(float now) {
            told = now - toldAt > SAME ? 1 : told + 1;
            toldAt = now;
        }

        /** The counter went up by {@code more}: how many of those shots nobody told of. */
        public int untold(float now, int more) {
            if (now - toldAt > SAME) told = 0;
            int known = Math.min(told, more);
            told -= known;
            return more - known;
        }
    }
}
