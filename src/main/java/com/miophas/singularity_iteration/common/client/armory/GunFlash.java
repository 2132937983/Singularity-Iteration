// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanBursts;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** The flash of a shot at the end of a barrel: torn flames in the colour of the gun, no two alike. 0.1.11.465: out of {@link WingmanBurstFx}, for the guns of players too. */
public final class GunFlash {
    private GunFlash() {}

    private static final float[] WHITE = {1, 1, 1};

    /** A colour as a flame has it: what all three parts share is taken off, so that the edges are not pale. */
    public static float[] flame(int colour) {
        float[] c = {(colour >> 16 & 255) / 255F, (colour >> 8 & 255) / 255F, (colour & 255) / 255F};
        float grey = Math.min(c[0], Math.min(c[1], c[2])) * 0.55F;
        for (int i = 0; i < 3; i++) c[i] = (c[i] - grey) / (1 - grey);
        return c;
    }

    /** The colour of a light: more than 1, the faces take only a part of it. */
    public static float[] bright(float[] rgb, float own) {
        float[] c = Pen.mix(WHITE, rgb, own);
        for (int i = 0; i < 3; i++) c[i] *= 1.7F;
        return c;
    }

    static RandomSource random(int seed) {
        RandomSource r = RandomSource.create(seed * 7919L + 13);
        r.nextFloat();
        return r;
    }

    /** Two directions across {@code d}. */
    static Vec3[] across(Vec3 d) {
        Vec3 x = new Vec3(0, 1, 0).cross(d);
        x = x.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : x.normalize();
        return new Vec3[]{x, d.cross(x).normalize()};
    }

    static Vec3 aside(Vec3 d, Vec3[] xy, double x, double y) { return d.add(xy[0].scale(x)).add(xy[1].scale(y)).normalize(); }

    /** Sparks thrown along {@code d}: slowed by the air, falling, lying on the {@code floor}. */
    static void sparks(Pen pen, Vec3 from, Vec3 d, Vec3[] xy, int n, float age, float fast, float wide, float[] rgb, int seed, float floor, float z) {
        RandomSource r = random(seed * 131 + 500);
        for (int i = 0; i < n; i++) {
            Vec3 v = d.scale(fast * (0.35 + 0.9 * r.nextFloat())).add(xy[0].scale((r.nextFloat() - 0.5) * wide)).add(xy[1].scale((r.nextFloat() - 0.5) * wide));
            float size = r.nextFloat(), u = age / (3.5F + 6 * r.nextFloat());
            if (u >= 1) continue;
            pen.line(Pen.LINE, thrown(from, v, age, floor), z * (0.006F + 0.008F * size) * (1 - u * 0.5F), Pen.heat(rgb, u * 0.9F), 1 - u * u,
                thrown(from, v, Math.max(0, age - 0.9F * (1 - u * 0.5F)), floor), 0.001F, rgb, 0, null);
        }
    }

    static Vec3 thrown(Vec3 from, Vec3 v, float t, float floor) {
        Vec3 p = from.add(v.scale((1 - Math.exp(-0.3 * t)) / 0.3));
        return new Vec3(p.x, Math.max(floor + 0.015, p.y - 0.02 * t * t), p.z);
    }

    /** The flash of a shot {@code a} ticks ago at the {@code end} of a barrel that points {@code way}; {@code z}: its size, 1 for a gun seen from beside. */
    public static void shot(Pen pen, int seed, float p, float[] rgb, float a, Vec3 end, Vec3 way, float z, boolean close) {
        if (a < 0) return;
        float stands = WingmanBursts.flame(p);
        Vec3[] xy = across(way);
        RandomSource r = random(seed);
        if (a < 1.7F) {   // the line the bolt left
            float k = 1 - a / 1.7F, l = z * (1 + 1.7F * p) * Math.min(1, 0.55F + a);
            Vec3 from = end.add(way.scale(0.9 * z * a * a)), to = end.add(way.scale(l + 0.9 * z * a)), mid = from.lerp(to, 0.45);
            pen.line(Pen.HALO | Pen.ADD, from, z * (0.1F * p * k + 0.03F), rgb, 0.65F * k, to, z * 0.01F, rgb, 0, null);
            pen.line(Pen.LINE, from, z * ((0.012F + 0.014F * p) * k + 0.003F), WHITE, Math.min(1, k * 1.6F), mid, z * ((0.008F + 0.009F * p) * k + 0.002F), Pen.mix(WHITE, rgb, 0.35F), k, null);
            pen.line(Pen.LINE, mid, z * ((0.008F + 0.009F * p) * k + 0.002F), Pen.mix(WHITE, rgb, 0.35F), k, to, 0.001F, rgb, 0, null);
        }
        if (a < stands) {
            float k = 1 - a / stands, grown = Math.min(1, 0.5F + a * 1.1F), tear = 0.02F + 0.95F * (float) Math.pow(a / stands, 1.3), turn = r.nextFloat() * Mth.TWO_PI;
            int n = WingmanBursts.tongues(p);
            Vec3 from = end.add(way.scale(z * (0.04 * a - 0.05)));
            for (int i = 0; i < n; i++) {   // the first goes straight on, the others open round it
                float round = turn + i * Mth.TWO_PI / n + (r.nextFloat() - 0.5F) * 1.3F, open = i == 0 ? 0.05F : 0.22F + 0.75F * r.nextFloat(), bend = i == 0 ? 0.12F : 0.5F,
                    l = z * grown * (i == 0 ? 0.62F + 0.5F * p : (0.34F + 0.36F * p) * (0.5F + 0.7F * r.nextFloat()) * (1 - 0.62F * open)), wide = z * (0.03F + 0.03F * p) * (1 - 0.35F * a / stands) * (i == 0 ? 1.5F : 1);
                Vec3 d = way.scale(Mth.cos(open)).add(xy[0].scale(Mth.cos(round) * Mth.sin(open))).add(xy[1].scale(Mth.sin(round) * Mth.sin(open))).normalize();
                pen.flame(from, d, l, wide, rgb, Math.min(1, k * 1.9F), tear, seed * 9 + i, xy[0].scale((r.nextFloat() - 0.5) * bend * z).add(xy[1].scale((r.nextFloat() - 0.5) * bend * z)));
                float halo = z * (0.075F + 0.06F * p) * (i == 0 ? 1.3F : 1);
                Vec3 mid = from.add(d.scale(l * 0.55));
                pen.line(Pen.HALO | Pen.ADD, from, z * (0.05F + 0.05F * p), rgb, 0.5F * k, mid, halo, rgb, 0.42F * k, null);
                pen.line(Pen.HALO | Pen.ADD, mid, halo, rgb, 0.42F * k, from.add(d.scale(l * 1.05)), z * 0.012F, rgb, 0, null);
            }
            if (WingmanBursts.vents(p)) for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 2; i++)
                pen.flame(end.add(way.scale(-0.19 * z)), xy[0].scale(side).add(way.scale(-0.55)).add(xy[1].scale(i == 0 ? 0.15 : -0.5)).normalize(), z * (0.4F + 0.2F * r.nextFloat()) * grown, z * 0.045F, rgb,
                    Math.min(1, k * 1.8F), Math.min(1, tear + 0.03F), seed * 9 + 20 + side + i, way.scale(-0.25 * z));
            pen.glow(end.subtract(end.normalize().scale(0.02)), z * (0.05F + 0.06F * p) * (1 + 0.5F * a), Pen.mix(WHITE, rgb, 0.3F), 0.85F * k * k, false);
        }
        if (close) sparks(pen, end, way, xy, Math.round(2 + 9 * p * p), a, z * (0.2F + 0.12F * p), z * 0.24F, rgb, seed, -1000, z);
    }
}
