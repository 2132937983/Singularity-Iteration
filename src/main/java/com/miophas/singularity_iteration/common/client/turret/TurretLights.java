// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.461: the light that the turrets leave in the air, each piece for a few ticks: beams, torn flames, sparks, bolts. Drawn with the pen
 * of the Wingman's strikes ({@link WingmanStrikeFx.Pen}), in thin hot lines and torn veils; nothing is laid flat before the eye.
 */
final class TurretLights {
    private TurretLights() {}

    static final float[] WHITE = {1, 1, 1}, BLUE = {0.42F, 0.72F, 1}, ICE = {0.8F, 0.93F, 1}, HOT = {1, 0.55F, 0.18F}, VIOLET = {0.62F, 0.36F, 1},
        PALE = {0.9F, 0.82F, 1}, ARC = {0.45F, 0.5F, 1};

    /** Draws itself {@code age} ticks after it began; places are taken from the camera. */
    interface Light { void draw(Pen pen, Vec3 cam, double age); }

    private record Timed(double start, double life, Light light) { }

    private static final int MOST = 400;
    private static final List<Timed> LIGHTS = ClientState.perLevel(new ArrayList<>());

    static void add(double life, Light light) {
        if (LIGHTS.size() >= MOST) LIGHTS.remove(0);
        LIGHTS.add(new Timed(Turrets.now(), life, light));
    }

    static void tick() { LIGHTS.removeIf(l -> Turrets.now() - l.start > l.life); }

    static void draw(Pen pen, Vec3 cam, double now) {
        for (Timed l : LIGHTS) if (now >= l.start && now - l.start < l.life) l.light.draw(pen, cam, now - l.start);
    }

    /** No narrower than a thread as the eye sees it: a beam over sixty blocks must not fall apart into dots. */
    private static float wide(Vec3 at, double w) { return (float) Math.max(w, at.length() * 0.0009); }

    /** A straight ray between two places (from the camera), {@code wa} and {@code wb} half as wide at its ends. */
    static void ray(Pen pen, int kind, Vec3 a, double wa, double alphaA, Vec3 b, double wb, double alphaB, float[] c) {
        if (alphaA > 0.004 || alphaB > 0.004) pen.line(kind, a, wide(a, wa), c, (float) alphaA, b, wide(b, wb), c, (float) alphaB, null);
    }

    /** A white thread in a soft glow. */
    static void thread(Pen pen, Vec3 a, Vec3 b, double width, double alpha, double halo, double haloAlpha, float[] c) {
        ray(pen, Pen.HALO | Pen.ADD, a, halo, haloAlpha, b, halo, haloAlpha, c);
        ray(pen, Pen.LINE, a, width, alpha, b, width, alpha, WHITE);
    }

    /** The torn trace along a ray: brightest in its middle, eaten up from its rims. {@code worn} 0..1, {@code seed} (blocks) gives each its own tears. */
    static void torn(Pen pen, Vec3 a, Vec3 b, double wa, double wb, double alpha, double worn, float[] c, double seed) {
        Vec3 side = a.cross(b.subtract(a));
        if (alpha < 0.01 || side.lengthSqr() < 1.0E-10) return;
        side = side.normalize();
        // what still glows in the middle of it
        ray(pen, Pen.HALO | Pen.ADD, a, wa * 1.3, alpha * 0.55 * (1 - worn), b, wb * 1.3, alpha * 0.55 * (1 - worn), c);
        float far = (float) Math.min(24, a.distanceTo(b)), from = (float) (seed % 7), age = (float) Math.min(1, worn);
        for (int s = -1; s <= 1; s += 2)
            pen.veil(a, a.add(side.scale(s * wide(a, wa))), age, (float) alpha, from, b, b.add(side.scale(s * wide(b, wb))), age, (float) alpha, from + far, c);
    }

    /** Sparks that fly off {@code at} along {@code way}, fall, and bounce on the ground. */
    static void sparks(Level level, Vec3 at, Vec3 way, int n, double speed, double spread, float[] c, double life) {
        int tier = FxBudget.tier(at), count = tier == FxLodRules.NEAR ? n : tier == FxLodRules.MID ? n / 2 : 0;
        if (count == 0) return;
        RandomSource r = level.random;
        Vec3[] v = new Vec3[count];
        float[] lasts = new float[count];
        for (int i = 0; i < count; i++) {
            v[i] = way.add(wild(r).scale(spread)).scale(speed * (0.35 + 0.65 * r.nextDouble()));
            lasts[i] = (float) (life * (0.5 + 0.7 * r.nextDouble()));
        }
        Vec3 ground = WingmanStrikeFx.ground(level, at, 3);
        double floor = ground == null ? -99 : ground.y - at.y + 0.02;
        add(life * 1.2, (pen, cam, age) -> {
            for (int i = 0; i < v.length; i++) {
                float u = (float) age / lasts[i];
                if (u >= 1) continue;
                Vec3 p = at.add(fly(v[i], age, floor)).subtract(cam), q = at.add(fly(v[i], Math.max(0, age - 1.1), floor)).subtract(cam);
                pen.line(Pen.LINE, p, wide(p, 0.011 * (1 - 0.5 * u)), WingmanStrikeFx.heat(c, u), 1 - u * u, q, 0.002F, c, 0, null);
                if (i % 3 == 0) pen.line(Pen.HALO | Pen.ADD, p, 0.05F * (1 - u), c, 0.5F * (1 - u), q, 0.015F, c, 0, null);
            }
        });
    }

    private static Vec3 fly(Vec3 v, double t, double floor) {
        Vec3 p = v.scale((1 - Math.exp(-0.06 * t)) / 0.06);
        double y = p.y - 0.009 * t * t;
        return new Vec3(p.x, y < floor ? floor + Math.min(0.4, (floor - y) * 0.3) : y, p.z);
    }

    private static Vec3 wild(RandomSource r) { return new Vec3(r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1); }

    /** Torn tongues of flame that shoot out of {@code at} along {@code way} and are eaten up. */
    static void flames(Level level, Vec3 at, Vec3 way, int n, double length, double spread, double width, float[] c, double life) {
        RandomSource r = level.random;
        Vec3[] d = new Vec3[n];
        float[] of = new float[n * 2];
        int seed = r.nextInt(64);
        for (int i = 0; i < n; i++) {
            d[i] = way.add(wild(r).scale(spread)).normalize();
            of[i * 2] = (float) (length * (0.5 + 0.5 * r.nextDouble()));
            of[i * 2 + 1] = (float) (width * (0.7 + 0.5 * r.nextDouble()));
        }
        add(life, (pen, cam, age) -> {
            float q = (float) (age / life), grown = (float) TurretMath.outCubic(Math.min(1, q * 1.5 + 0.25));
            Vec3 p = at.subtract(cam);
            for (int i = 0; i < d.length; i++)
                pen.flame(p.add(d[i].scale(of[i * 2] * q * 0.35)), d[i], of[i * 2] * grown, of[i * 2 + 1] * (0.7F + q), c, 0.85F - q * 0.5F, 0.42F + 0.58F * q, seed + i, Vec3.ZERO);
        });
    }

    /** For two or three ticks the light falls on the ground below it and on who stands near. */
    static void flash(Level level, Vec3 at, float[] c, float power, float reach, double life) {
        WingmanStrikeFx.flash(at, power, reach, c, (float) life);
        if (FxBudget.tier(at) == FxLodRules.FAR) return;
        Vec3 ground = WingmanStrikeFx.ground(level, at, 2.5);
        if (ground == null) return;
        float near = (float) (1 - (at.y - ground.y) / 2.6);
        add(life, (pen, cam, age) -> pen.glow(ground.add(0, 0.02, 0).subtract(cam), reach * 0.9F, c, 0.22F * power * near * (float) Math.pow(1 - age / life, 2), true));
    }

    /** A bolt as thick in its middle as {@code w}, its places from the camera. {@code fade} thins it to its end. */
    static void bolt(Pen pen, Vec3[] p, Vec3 cam, double w, double alpha, float[] c, boolean fade) {
        if (alpha < 0.01) return;
        int n = p.length;
        Vec3[] q = new Vec3[n];
        float[] core = new float[n], halo = new float[n], a = new float[n], h = new float[n];
        for (int i = 0; i < n; i++) {
            q[i] = p[i].subtract(cam);
            float left = fade ? 1 - i / (float) (n - 1) : 1;
            core[i] = wide(q[i], w * (0.25 + 0.75 * left));
            halo[i] = Math.max(core[i] * 2.2F, (float) (w * 4.4 * (0.3 + 0.7 * left)));
            a[i] = (float) alpha * (fade ? Math.min(1, 1.2F * left) : 1);
            h[i] = (float) alpha * 0.55F * left * (fade ? left : 1);
        }
        pen.strip(Pen.HALO | Pen.ADD, q, halo, c, h);
        pen.strip(Pen.LINE, q, core, WHITE, a);
    }

    static Vec3[] moved(Vec3[] p, java.util.function.BiFunction<Integer, Vec3, Vec3> by) {
        Vec3[] out = new Vec3[p.length];
        for (int i = 0; i < p.length; i++) out[i] = by.apply(i, p[i]);
        return out;
    }

    /** Where a shot that went through {@code at} along {@code way} meets the next block, null when there is none within {@code far}. */
    static net.minecraft.world.phys.BlockHitResult behind(Level level, Vec3 at, Vec3 way, double far) {
        var hit = level.clip(new net.minecraft.world.level.ClipContext(at, at.add(way.scale(far)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.isInside() ? null : hit;
    }

    static float fade(double age, double life) { return Mth.clamp((float) (1 - age / life), 0, 1); }
}
