// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import net.minecraft.world.phys.Vec3;

/** 0.1.11.461: the small sums of the turrets: curves, chance that can be asked again, lightning, and places of 3 x 4 rows as {@code RigMesh} takes them. */
final class TurretMath {
    private TurretMath() {}

    static double clamp(double v) { return Math.clamp(v, 0, 1); }

    /** How far {@code v} has come from {@code a} to {@code b}, 0..1. */
    static double span(double v, double a, double b) { return clamp((v - a) / (b - a)); }

    static double smooth(double t) { return t * t * (3 - 2 * t); }

    static double outCubic(double t) { return 1 - Math.pow(1 - t, 3); }

    /** Runs a little past its end and comes back. */
    static double outBack(double t) { return 1 + 2.7 * Math.pow(t - 1, 3) + 1.7 * Math.pow(t - 1, 2); }

    static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    /** The shortest way round from angle {@code a} to {@code b} (radians). */
    static double turn(double a, double b) { return Math.IEEEremainder(b - a, Math.TAU); }

    /** 0..1, always the same for the same three numbers. */
    static double hash(int a, int b, int c) {
        int h = a * 374761393 ^ b * 668265263 ^ c * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
    }

    /** A channel of lightning: the middle of each piece is pushed aside, {@code deep} times over; {@code rough}: how far, as a part of its length. */
    static Vec3[] bolt(Vec3 a, Vec3 b, int seed, double rough, int deep) {
        int n = 1 << deep;
        Vec3[] p = new Vec3[n + 1];
        p[0] = a;
        p[n] = b;
        double far = a.distanceTo(b) * rough;
        for (int half = n / 2, k = 0; half >= 1; half /= 2, far *= 0.52)
            for (int i = half; i < n; i += 2 * half, k++)
                p[i] = p[i - half].lerp(p[i + half], 0.5).add((hash(seed, k, 1) * 2 - 1) * far, (hash(seed, k, 2) * 2 - 1) * far, (hash(seed, k, 3) * 2 - 1) * far);
        return p;
    }

    // ---- places: 3 x 4 rows, in blocks from the corner of the block; each step is done after those before it

    static float[] place() { return new float[] {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0}; }

    static float[] move(float[] m, double x, double y, double z) {
        m[3] += (float) x;
        m[7] += (float) y;
        m[11] += (float) z;
        return m;
    }

    /** Turns about the line along {@code axis} (0 x, 1 y, 2 z) through a point. */
    static float[] turn(float[] m, int axis, double angle, double px, double py, double pz) {
        int i = (axis + 1) % 3, j = (axis + 2) % 3;
        double[] at = {px, py, pz};
        double c = Math.cos(angle), s = Math.sin(angle);
        for (int k = 0; k < 4; k++) {
            double a = m[i * 4 + k] - (k == 3 ? at[i] : 0), b = m[j * 4 + k] - (k == 3 ? at[j] : 0);
            m[i * 4 + k] = (float) (c * a - s * b + (k == 3 ? at[i] : 0));
            m[j * 4 + k] = (float) (s * a + c * b + (k == 3 ? at[j] : 0));
        }
        return m;
    }

    /** Where a point of a part (pixels) is, in blocks from the corner of the block. */
    static Vec3 at(float[] m, double px, double py, double pz) {
        double x = px / 16, y = py / 16, z = pz / 16;
        return new Vec3(m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]);
    }

    /** Takes the parts of a turret as they stand now. */
    interface Parts {
        /**
         * @param name   the part, as tools/forge/designs/turrets.py names it
         * @param place  3 x 4 rows, in blocks from the corner of the block
         * @param fixed  it belongs to the block and is turned as the block is; else {@code place} is how it stands in the world
         * @param floor  what lies below this height (blocks) is not drawn
         * @param self   its own light, 0..1
         */
        void part(String name, float[] place, boolean fixed, double floor, double red, double green, double blue, double self);

        default void part(String name, float[] place, boolean fixed) { part(name, place, fixed, -99, 1, 1, 1, 0); }
    }
}
