// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.242 (SlashBlade collab R4): the singularity blade's black hole in numbers (the GameTests check them). A black hole
 * glows like a body whose temperature is inversely proportional to its mass: as it evaporates it shrinks and turns from
 * dark red over orange and white to blue-white. How fast it loses its mass is slowed down so this can be seen.
 */
public final class HorizonMath {
    private HorizonMath() {}

    /** Where things circle, in blocks. */
    public static final double ORBIT = 2;
    /** The temperature (kelvin) with all its mass; the hottest that is shown. */
    public static final float KELVIN = 1000, HOTTEST = 22_000;

    /** The mass left (1 to 0), and so the radius, after {@code x} (0 to 1) of the evaporation. */
    public static float mass(float x) { return 1 - Mth.clamp(x, 0, 1); }

    /** The temperature at a mass. */
    public static float kelvin(float mass) { return Math.min(HOTTEST, KELVIN / Math.max(mass, 1.0E-4F)); }

    /** The colour (r, g, b, 0 to 1) of a body this hot: Tanner Helland's fit of the black-body colours. */
    public static float[] colour(float kelvin) {
        double t = Mth.clamp(kelvin, 1000, 40_000) / 100;
        double r = t <= 66 ? 255 : 329.698727446 * Math.pow(t - 60, -0.1332047592);
        double g = t <= 66 ? 99.4708025861 * Math.log(t) - 161.1195681661 : 288.1221695283 * Math.pow(t - 60, -0.0755148492);
        double b = t >= 66 ? 255 : t <= 19 ? 0 : 138.5177312231 * Math.log(t - 10) - 305.0447927307;
        return new float[]{(float) Mth.clamp(r / 255, 0, 1), (float) Mth.clamp(g / 255, 0, 1), (float) Mth.clamp(b / 255, 0, 1)};
    }

    /**
     * The velocity that carries a body at {@code at} into its circle about {@code hole}: inward (outward from too near), and
     * round it the more the nearer it is. {@code strength} 0 to 1; {@code resistance} is its knockback resistance.
     */
    public static Vec3 pull(Vec3 at, Vec3 hole, double strength, double resistance) {
        Vec3 to = hole.subtract(at);
        double d = to.length();
        if (d < 1.0E-3) return Vec3.ZERO;
        Vec3 in = to.scale(1 / d);
        Vec3 round = new Vec3(-in.z, 0, in.x);
        round = round.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : round.normalize();
        double inward = Mth.clamp((d - ORBIT) * 0.22, -0.3, 0.85), turn = 0.26 * Mth.clamp(1 - (d - ORBIT) / 4, 0, 1);
        return in.scale(inward).add(round.scale(turn)).scale(strength * Mth.clamp(1 - resistance, 0, 1));
    }

    /**
     * Tidal force: a point {@code r} blocks from the hole is drawn to this share of its distance. How many blocks it moves
     * falls off quickly with the distance, so the near end of a body moves much further than its far end and the body
     * becomes longer toward the hole (a share that falls off instead would only bring it nearer).
     */
    public static float tide(double r, float strength) {
        return (float) Math.max(0.12, 1 - 3 * strength * Math.exp(-r / 1.3) / Math.max(r, 0.05));
    }
}
