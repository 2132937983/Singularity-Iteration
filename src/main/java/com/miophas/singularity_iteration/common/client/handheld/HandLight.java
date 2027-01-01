// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_plasma_air_cannon;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** 0.1.11.465: how the light of {@link HandFx} is drawn: each from what it is given, in ticks and blocks, its places seen from the eye. The lab of {@code tools/advent} draws with it too. */
public final class HandLight {
    private HandLight() {}

    static final float[] STEEL = {1, 0.58F, 0.2F}, AIR = {0.86F, 0.93F, 1}, SMOKE = {0.62F, 0.62F, 0.64F};

    /** The tail of a rocket: torn flames that change from moment to moment; the end of a fuse: a few sparks. */
    public static void burning(Pen pen, Vec3 at, @Nullable Vec3 back, int seed, float now) {
        int beat = Mth.floor(now * 1.5F);
        RandomSource r = RandomSource.create(beat * 7919L + seed * 31L);
        r.nextFloat();
        if (back == null) {
            for (int i = 0; i < 4; i++) {
                float u = (now * 0.45F + i * 0.25F) % 1;
                RandomSource q = RandomSource.create(Mth.floor(now * 0.45F + i * 0.25F) * 977L + i + seed);
                q.nextFloat();
                Vec3 d = new Vec3(q.nextFloat() - 0.5, 0.25 + 0.5 * q.nextFloat(), q.nextFloat() - 0.5).scale(0.32);
                pen.line(Pen.LINE, at.add(d.scale(u)).add(0, -0.12 * u * u, 0), 0.008F * (1 - u), Pen.heat(STEEL, u), 1 - u, at.add(d.scale(Math.max(0, u - 0.3))), 0.001F, STEEL, 0, null);
            }
            pen.glow(at, 0.06F + 0.02F * r.nextFloat(), STEEL, 0.7F, false);
            return;
        }
        for (int i = 0; i < 4; i++) {
            Vec3 d = back.add((r.nextFloat() - 0.5) * 0.28, (r.nextFloat() - 0.5) * 0.28, (r.nextFloat() - 0.5) * 0.28).normalize();
            pen.flame(at, d, (i == 0 ? 1.5F : 0.7F) * (0.75F + 0.5F * r.nextFloat()), i == 0 ? 0.075F : 0.05F, STEEL, 0.95F, 0.08F + 0.2F * r.nextFloat(), beat + i * 3 + seed, Vec3.ZERO);
        }
        pen.line(Pen.HALO | Pen.ADD, at, 0.13F, STEEL, 0.55F, at.add(back.scale(1.6)), 0.03F, STEEL, 0, null);
        pen.glow(at, 0.13F, STEEL, 0.6F, false);
    }

    /** What a launcher blows out of its back: a flame, and smoke that stays a while. */
    public static void exhaust(Pen pen, int seed, float[] rgb, float age, Vec3 at, Vec3 back) {
        if (age < 3.5F) {
            float k = 1 - age / 3.5F;
            RandomSource r = RandomSource.create(seed * 7919L);
            for (int i = 0; i < 5; i++) {
                Vec3 d = back.add((r.nextFloat() - 0.5) * 0.5, (r.nextFloat() - 0.5) * 0.5, (r.nextFloat() - 0.5) * 0.5).normalize();
                pen.flame(at, d, (0.7F + 0.7F * r.nextFloat()) * Math.min(1, 0.5F + age), 0.1F * (0.6F + 0.4F * k), rgb, Math.min(1, k * 1.8F), 0.05F + 0.9F * age / 3.5F, seed * 5 + i, Vec3.ZERO);
            }
            pen.glow(at, 0.28F * k, rgb, 0.7F * k, false);
        }
        if (!pen.plain()) for (int i = 0; i < 7; i++) {
            RandomSource r = RandomSource.create(seed * 131L + i);
            float born = i * 0.25F, u = (age - born) / (13 + 8 * r.nextFloat());
            if (u <= 0 || u >= 1) continue;
            Vec3 d = back.scale(0.5 + 1.9 * (1 - Math.exp(-3.2 * u)) * (0.5 + 0.6 * r.nextFloat())).add((r.nextFloat() - 0.5) * 0.5, (r.nextFloat() - 0.4) * 0.4 + 0.5 * u, (r.nextFloat() - 0.5) * 0.5);
            pen.dust(at.add(d), 0.16F + 0.4F * u, SMOKE, SMOKE, 0.5F * (1 - u) * Math.min(1, u * 8), 0.1F + 0.85F * u, i * 3 + seed, (float) at.y - 2);
        }
    }

    /**
     * Pressed air: fronts that run down the cone in which the cannon hits ({@code mio_icif_plasma_air_cannon.inCone}) and end where it
     * ends. Each is a torn ring, as wide as the cone is there.
     */
    public static void blast(Pen pen, Vec3 from, Vec3 way, float reach, int seed, float age) {
        double slope = Math.tan(Math.toRadians(mio_icif_plasma_air_cannon.CONE_HALF_ANGLE));
        Vec3 x = way.cross(new Vec3(0, 1, 0));
        x = x.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : x.normalize();
        Vec3 y = x.cross(way);
        for (int k = 0; k < 3; k++) {
            float u = (age - k * 1.1F) / 8;
            if (u <= 0 || u >= 1) continue;
            float far = reach * (1 - (1 - u) * (1 - u)), wide = (float) (far * slope + Math.min(1, far * 0.3)), a = (1 - u) * (1 - u) * (k == 0 ? 0.85F : 0.4F) / (1 + far / 40);
            int n = 28;
            Vec3[] ring = new Vec3[n + 1];
            float[] w = new float[n + 1], s = new float[n + 1];
            RandomSource r = RandomSource.create(seed * 31L + k);
            r.nextFloat();
            float[] rough = new float[n];
            for (int i = 0; i < n; i++) rough[i] = r.nextFloat();
            for (int i = 0; i <= n; i++) {
                double at = i % n * Math.PI * 2 / n;
                float q = rough[i % n];
                ring[i] = from.add(way.scale(far - 0.5 * q * wide * slope)).add(x.scale(Math.cos(at) * wide * (1 - 0.08 * q))).add(y.scale(Math.sin(at) * wide * (1 - 0.08 * q)));
                w[i] = (0.03F + 0.03F * wide) * (0.4F + 0.6F * q);
                s[i] = a * (0.25F + 0.75F * q);
            }
            pen.strip(Pen.HALO, ring, w, AIR, s);
            for (int i = 0; i <= n; i++) { w[i] *= 0.16F; s[i] *= 0.9F; }
            pen.strip(Pen.LINE, ring, w, AIR, s);
        }
        // what it tears along between the fronts
        for (int i = 0; i < 16; i++) {
            RandomSource r = RandomSource.create(seed * 977L + i);
            r.nextFloat();
            float u = (age - 2.5F * r.nextFloat()) / 7;
            if (u <= 0 || u >= 1) continue;
            double at = r.nextFloat() * Math.PI * 2, out = Math.sqrt(r.nextFloat()) * 0.85;
            float far = reach * (1 - (1 - u) * (1 - u)), tail = Math.max(0.3F, far - reach * 0.22F * (1 - u));
            Vec3 d = x.scale(Math.cos(at) * out).add(y.scale(Math.sin(at) * out));
            pen.line(Pen.LINE, from.add(way.scale(far)).add(d.scale(far * slope + Math.min(1, far * 0.3))), 0.012F + 0.01F * far * 0.05F, AIR, 0.5F * (1 - u),
                from.add(way.scale(tail)).add(d.scale(tail * slope + Math.min(1, tail * 0.3))), 0.002F, AIR, 0, null);
        }
    }

    /** Steel in rock: sparks fly back from the bit, a few at a time, {@code since} it went in {@code until} it came out. */
    public static void grind(Pen pen, Vec3 from, Vec3 way, float since, float until, int seed, float now, float z) {
        float gap = 0.55F;
        Vec3 x = way.cross(new Vec3(0, 1, 0));
        x = x.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : x.normalize();
        Vec3 y = x.cross(way);
        for (int i = 0, slot = Mth.floor(now / gap); i < 12; i++, slot--) {
            float born = slot * gap, age = now - born;
            if (born < since || born > until + gap) continue;
            RandomSource r = RandomSource.create(slot * 7919L + seed);
            for (int k = 0; k < 3; k++) {
                float u = age / (2 + 4 * r.nextFloat()), fast = z * (0.07F + 0.17F * r.nextFloat());
                double round = r.nextFloat() * Math.PI * 2;
                if (u >= 1) continue;
                Vec3 v = way.scale(-0.35 * fast).add(x.scale(Math.cos(round) * fast)).add(y.scale(Math.sin(round) * fast)), p = fall(from, v, age), q = fall(from, v, Math.max(0, age - 0.9F));
                pen.line(Pen.LINE, p, z * 0.013F * (1 - u * 0.5F), Pen.heat(STEEL, u * 0.9F), 1 - u * u, q, 0.001F, STEEL, 0, null);
                if (k == 0) pen.line(Pen.HALO | Pen.ADD, p, z * 0.05F * (1 - u), STEEL, 0.4F * (1 - u), q, 0.01F, STEEL, 0, null);
            }
        }
    }

    private static Vec3 fall(Vec3 from, Vec3 v, float t) { return from.add(v.scale((1 - Math.exp(-0.3 * t)) / 0.3)).add(0, -0.014 * t * t, 0); }
}
