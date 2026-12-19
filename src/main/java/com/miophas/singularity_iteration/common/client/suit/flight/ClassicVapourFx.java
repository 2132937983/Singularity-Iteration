// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The classic look of the flight, an option: condensation (wake ribbons, the vapour cone and the disc of a boom) and the shock shell.
 * Both styles take their booms from {@link BreachFx}.
 */
@SuppressWarnings("null")
final class ClassicVapourFx {
    private ClassicVapourFx() {}

    /** Life of the vapour cone and of the disc of a boom, in milliseconds. */
    private static final long CONE_MS = 650;
    static final long DISC_MS = 700;

    static boolean enabled() { return FcsClientConfig.classicFlightFx() && FcsClientConfig.vaporEffects(); }

    // ------------------------------------------------------------------ once a tick

    static void tick(Player p, FlyerState s, Vec3 moved, float throttle) {
        recordTrail(p, s, moved, throttle);
        if (coneAge(s, System.currentTimeMillis()) < 0.45F) puffs(p, moved);
    }

    /** Age of the vapour cone, 0..1; 1 for none. */
    private static float coneAge(FlyerState s, long now) {
        float age = s.coneAt == 0 ? 1F : (now - s.coneAt) / (float) CONE_MS;
        return age < 0 ? 1F : Math.min(1F, age);
    }

    /**
     * Adds one trail entry: 4 emitter points (right hand, left hand, right foot, left foot) in world
     * blocks. The points are fixed offsets in a frame aligned with the flight direction. They do not
     * come from the rendered limb pose. Below throttle 0.45, the method removes the oldest entry
     * per tick, so the trail shrinks from its tail. The trail holds at most 28 entries (1.4 s).
     */
    private static void recordTrail(Player p, FlyerState vis, Vec3 v, float thr) {
        if (thr < 0.45F) {
            if (!vis.trail.isEmpty()) vis.trail.removeFirst();
            return;
        }
        Vec3 axis = v.lengthSqr() > 1.0E-4 ? v.normalize() : p.getViewVector(1.0F);
        Vec3 side = FxDraw.perp(axis);
        Vec3 up = axis.cross(side).normalize();
        Vec3 centre = p.position().add(0, p.getBbHeight() * 0.5, 0);
        // a flyer lies along the path: hands forward and out, feet behind
        Vec3[] pts = {
            centre.add(side.scale(0.42)).add(axis.scale(0.15)),
            centre.add(side.scale(-0.42)).add(axis.scale(0.15)),
            centre.add(side.scale(0.13)).subtract(axis.scale(0.95)).add(up.scale(-0.05)),
            centre.add(side.scale(-0.13)).subtract(axis.scale(0.95)).add(up.scale(-0.05))};
        vis.trail.addLast(pts);
        while (vis.trail.size() > 28) vis.trail.removeFirst();
    }

    /** Puffs off the edge of the cone: two in 70 % of the ticks, from half a block per tick. */
    private static void puffs(Player p, Vec3 v) {
        var level = p.level();
        if (v.lengthSqr() < 0.25) return;
        Vec3 axis = v.normalize();
        Vec3 t = FxDraw.perp(axis), b = axis.cross(t).normalize();
        if (level.random.nextFloat() > 0.7F) return;
        for (int i = 0; i < 2; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            double r = 0.9 + level.random.nextDouble() * 0.4;
            Vec3 at = p.position().add(0, p.getBbHeight() * 0.55, 0).subtract(axis.scale(0.8)).add(t.scale(Math.cos(a) * r)).add(b.scale(Math.sin(a) * r));
            level.addParticle(ParticleTypes.POOF, at.x, at.y, at.z, v.x * 0.1, v.y * 0.1, v.z * 0.1);
        }
    }

    /** The burst of condensation at a crossing, thrown outward and left behind. */
    static void burst(Player player, Vec3 centre, Vec3 axis) {
        var level = player.level();
        Vec3 t = FxDraw.perp(axis), b = axis.cross(t).normalize();
        int n = 14;
        for (int i = 0; i < n; i++) {
            double a = (i + level.random.nextDouble() * 0.6) * Math.PI * 2 / n;
            Vec3 radial = t.scale(Math.cos(a)).add(b.scale(Math.sin(a)));
            Vec3 at = centre.subtract(axis.scale(0.6)).add(radial.scale(0.9 + level.random.nextDouble() * 0.3));
            Vec3 vel = radial.scale(0.22 + level.random.nextDouble() * 0.12).subtract(axis.scale(0.08));
            level.addParticle(i % 3 == 0 ? ParticleTypes.POOF : ParticleTypes.CLOUD, at.x, at.y, at.z, vel.x, vel.y, vel.z);
        }
    }

    // ------------------------------------------------------------------ once a frame

    /** Over the particles; the own cone, shell and disc are not drawn in first person, where they would cover the view. */
    static void render(Minecraft mc, MultiBufferSource.BufferSource buffers, Matrix4f m, Vec3 cam, float partial, long now, List<BreachFx.Boom> booms) {
        boolean firstPerson = LocalFlight.firstPerson();
        VertexConsumer veil = SiFxBuffers.translucent(buffers);
        for (Player p : mc.level.players()) {
            FlyerState s = Flyers.find(p);
            if (s != null && !s.trail.isEmpty() && FxBudget.tier(p) != FxLodRules.FAR) wake(veil, m, s, cam);
        }
        for (Player p : mc.level.players()) {
            FlyerState s = p == mc.player && firstPerson ? null : Flyers.find(p);
            float age = s == null ? 1F : coneAge(s, now);
            if (age < 1F) cone(veil, m, p, age, partial, now);
        }
        for (BreachFx.Boom b : booms) if (!b.own() || !firstPerson) shockRing(veil, m, b, b.age(now, DISC_MS), boomCentre(mc, b, b.age(now, DISC_MS), partial));
        SiFxBuffers.endTranslucent(buffers);
        VertexConsumer glow = SiFxBuffers.glow(buffers);
        for (Player p : mc.level.players())
            if (!(p == mc.player && firstPerson) && Flyers.supersonic(p)) machShell(glow, m, p, Flyers.machOf(p), partial, now);
        for (BreachFx.Boom b : booms) if (!b.own() || !firstPerson) shockFront(glow, m, b, b.age(now, DISC_MS), boomCentre(mc, b, b.age(now, DISC_MS), partial));
        SiFxBuffers.endGlow(buffers);
    }

    /**
     * Wake trails: ribbons that face the camera. A ribbon gets wider and fainter with age. The
     * half width is 0.028 blocks (hands) or 0.02 blocks (feet) at the newest point. It grows by
     * 0.09 blocks at the oldest point. The alpha is {@code (1 - age)^2 x 0.18}. The side vector is
     * {@code segment x toCamera}, so the ribbon is flat to the view.
     */
    private static void wake(VertexConsumer vc, Matrix4f m, FlyerState vis, Vec3 cam) {
        Vec3[][] pts = vis.trail.toArray(new Vec3[0][]);
        int n = pts.length;
        for (int e = 0; e < 4; e++) {
            float width0 = e < 2 ? 0.028F : 0.02F;
            for (int i = 1; i < n; i++) {
                Vec3 a = pts[i - 1][e], b = pts[i][e];
                float ageA = (n - i) / (float) n, ageB = (n - 1 - i) / (float) n;
                Vec3 dir = b.subtract(a);
                if (dir.lengthSqr() < 1.0E-6) continue;
                Vec3 toCam = cam.subtract(a).normalize();
                Vec3 side = dir.cross(toCam).normalize();
                float wa = width0 + ageA * 0.09F, wb = width0 + ageB * 0.09F;
                float aa = (1 - ageA) * (1 - ageA) * 0.30F, ab = (1 - ageB) * (1 - ageB) * 0.30F;
                // fade out near the camera (from 7.5 blocks to 1.5 blocks), where the ribbon would cover the view
                aa *= (float) Mth.clamp((a.distanceTo(cam) - 1.5) / 6.0, 0, 1);
                ab *= (float) Mth.clamp((b.distanceTo(cam) - 1.5) / 6.0, 0, 1);
                BreachFx.put(vc, m, a.add(side.scale(wa)), 0.95F, 0.97F, 1F, aa * 0.6F);
                BreachFx.put(vc, m, a.subtract(side.scale(wa)), 0.95F, 0.97F, 1F, aa * 0.6F);
                BreachFx.put(vc, m, b.subtract(side.scale(wb)), 0.95F, 0.97F, 1F, ab * 0.6F);
                BreachFx.put(vc, m, b.add(side.scale(wb)), 0.95F, 0.97F, 1F, ab * 0.6F);
            }
        }
    }

    /**
     * Vapour cone (0.1.8.3 redesign): a condensation bell behind a bright collar.
     *
     * <p>0.1.8.0 drew a noisy veil of even density: it read as a grey lump. The cone now has
     * the structure of a real Prandtl-Glauert cloud:
     * <ul>
     *   <li>Collar: the densest part is the leading edge just behind the apex,
     *       {@code exp(-z / 0.22)}; the shell then thins out toward the tail,
     *       {@code 0.32 (1 - z / L)^1.6}.</li>
     *   <li>Shape: radius {@code 0.18 + 1.1 (1 - exp(-2.4 z))}, so the bell opens quickly and then
     *       runs almost parallel. Length L = 2.2 blocks, 10 rings (denser at the front), 40 segments.</li>
     *   <li>Striations: fine bright streaks run back along the shell
     *       ({@code cos(14 a + drift)}), broken up by the slow noise of {@link #soft}.</li>
     *   <li>Two shells: the outer one white, an inner one at 0.82 of the radius with a third of the
     *       alpha and a cold blue tint, which gives the cloud depth.</li>
     * </ul>
     *
     * <p>Strength (0.1.10.4): a burst of {@link #CONE_MS} at the barrier crossing. It snaps
     * in over the first 10 % of its life, then fades with {@code (1 - t)^1.8} while the bell opens
     * 50 % wider and 60 % longer and drifts back along the path, so the cloud is torn off behind the
     * flyer. Up to 0.1.10.3 the cone peaked at throttle 0.66 and kept a thin veil at any higher
     * throttle: at cruise it hung in front of the view all the time. The axis is the movement from
     * the last tick position to the interpolated position, or the view vector below 0.2 blocks of
     * movement.
     *
     * @param age    age of the burst, 0..1
     */
    private static void cone(VertexConsumer vc, Matrix4f m, Player p, float age, float partial, long now) {
        Vec3 v = p.getPosition(partial).subtract(p.xo, p.yo, p.zo);
        Vec3 axis = v.lengthSqr() > 0.04 ? v.normalize() : p.getViewVector(partial);
        Vec3 t = FxDraw.perp(axis), b = axis.cross(t).normalize();
        float open = 1 - (float) Math.pow(1 - age, 2);
        Vec3 apex = p.getPosition(partial).add(0, p.getBbHeight() * 0.55, 0).add(axis.scale(0.5 - 1.6 * open));
        float strength = age < 0.1F ? age / 0.1F : (float) Math.pow(1 - (age - 0.1F) / 0.9F, 1.8);
        if (strength <= 0.01F) return;
        int seg = 40, rings = 10;
        double length = 2.2 * (1 + 0.6 * open);
        double widen = 1 + 0.5 * open;
        // wrap the clock to 600 s: noise() floors its input to int, and epoch seconds x 2 overflow it
        double time = (now % 600_000L) / 1000.0;
        for (int shell = 0; shell < 2; shell++) {
            double scaleR = (shell == 0 ? 1.0 : 0.82) * widen;
            float shellAlpha = shell == 0 ? 1.0F : 0.34F;
            float cr = shell == 0 ? 1.0F : 0.82F, cg = shell == 0 ? 1.0F : 0.92F;
            for (int r = 0; r < rings; r++) {
                double z0 = length * Math.pow(r / (double) rings, 1.5), z1 = length * Math.pow((r + 1) / (double) rings, 1.5);
                double rad0 = scaleR * (0.18 + 1.1 * (1 - Math.exp(-2.4 * z0))), rad1 = scaleR * (0.18 + 1.1 * (1 - Math.exp(-2.4 * z1)));
                float den0 = coneDensity(z0, length), den1 = coneDensity(z1, length);
                for (int s = 0; s < seg; s++) {
                    double a0 = s * Math.PI * 2 / seg, a1 = (s + 1) * Math.PI * 2 / seg;
                    Vec3 d0 = t.scale(Math.cos(a0)).add(b.scale(Math.sin(a0))), d1 = t.scale(Math.cos(a1)).add(b.scale(Math.sin(a1)));
                    Vec3 p0 = apex.subtract(axis.scale(z0)).add(d0.scale(rad0)), p1 = apex.subtract(axis.scale(z0)).add(d1.scale(rad0));
                    Vec3 p2 = apex.subtract(axis.scale(z1)).add(d1.scale(rad1)), p3 = apex.subtract(axis.scale(z1)).add(d0.scale(rad1));
                    float base = 0.5F * strength * shellAlpha;
                    BreachFx.put(vc, m, p0, cr, cg, 1, base * den0 * streak(a0, z0, time));
                    BreachFx.put(vc, m, p1, cr, cg, 1, base * den0 * streak(a1, z0, time));
                    BreachFx.put(vc, m, p2, cr, cg, 1, base * den1 * streak(a1, z1, time));
                    BreachFx.put(vc, m, p3, cr, cg, 1, base * den1 * streak(a0, z1, time));
                }
            }
        }
    }

    /** Density along the cone: a bright collar right behind the apex, then a thin, fading veil. */
    private static float coneDensity(double z, double length) {
        double collar = Math.exp(-z / 0.22);
        double veil = 0.32 * Math.pow(Math.max(0, 1 - z / length), 1.6);
        double lead = Mth.clamp(z / 0.05, 0, 1);   // the apex itself is open
        return (float) Math.min(1.0, (collar + veil) * lead);
    }

    /** Streaks that run back along the shell, broken up by the slow noise. Range about 0.25..1. */
    private static float streak(double angle, double z, double time) {
        double lines = 0.5 + 0.5 * Math.cos(angle * 14 + time * 0.8 + z * 1.4);
        return (float) (0.25 + 0.75 * (0.55 * lines + 0.45 * soft(angle, z, time)));
    }

    /**
     * Supersonic shock shell: a thin additive cone that starts at the nose and opens backwards. Its half angle follows
     * the Mach angle {@code asin(1 / M)}. 0.1.11.5: M is the measured Mach number; the shell fades in over the first
     * M 0.15 past the barrier; the bands drift back slowly (0.8 cycles a second instead of a flicker at 14 rad/s).
     */
    private static void machShell(VertexConsumer vc, Matrix4f m, Player p, double machNow, float partial, long now) {
        Vec3 v = p.getPosition(partial).subtract(p.xo, p.yo, p.zo);
        if (v.lengthSqr() < 0.25) return;
        Vec3 axis = v.normalize();
        Vec3 t = FxDraw.perp(axis), b = axis.cross(t).normalize();
        double mach = Math.max(1.02, machNow);
        double half = Math.asin(1.0 / mach);
        double length = 2.4, radiusEnd = Math.min(Math.tan(half) * length, 2.8);
        Vec3 nose = p.getPosition(partial).add(0, p.getBbHeight() * 0.55, 0).add(axis.scale(0.95));
        float strength = 0.11F * Mth.clamp((float) (machNow - 1.0) / 0.15F, 0, 1);
        if (strength <= 0.005F) return;
        double time = (now % 600_000L) / 1000.0;
        int seg = 28, rings = 6;
        for (int r = 0; r < rings; r++) {
            double z0 = length * r / rings, z1 = length * (r + 1) / rings;
            double r0 = radiusEnd * z0 / length, r1 = radiusEnd * z1 / length;
            float band0 = 0.6F + 0.4F * (float) (0.5 + 0.5 * Math.cos(z0 * 2.6 - time * 5.0));
            float band1 = 0.6F + 0.4F * (float) (0.5 + 0.5 * Math.cos(z1 * 2.6 - time * 5.0));
            float fade0 = (float) Math.pow(1 - z0 / length, 1.4), fade1 = (float) Math.pow(1 - z1 / length, 1.4);
            for (int s = 0; s < seg; s++) {
                double a0 = s * Math.PI * 2 / seg, a1 = (s + 1) * Math.PI * 2 / seg;
                Vec3 d0 = t.scale(Math.cos(a0)).add(b.scale(Math.sin(a0))), d1 = t.scale(Math.cos(a1)).add(b.scale(Math.sin(a1)));
                BreachFx.put(vc, m, nose.subtract(axis.scale(z0)).add(d0.scale(r0)), 0.8F, 0.92F, 1, strength * fade0 * band0);
                BreachFx.put(vc, m, nose.subtract(axis.scale(z0)).add(d1.scale(r0)), 0.8F, 0.92F, 1, strength * fade0 * band0);
                BreachFx.put(vc, m, nose.subtract(axis.scale(z1)).add(d1.scale(r1)), 0.8F, 0.92F, 1, strength * fade1 * band1);
                BreachFx.put(vc, m, nose.subtract(axis.scale(z1)).add(d0.scale(r1)), 0.8F, 0.92F, 1, strength * fade1 * band1);
            }
        }
    }

    /**
     * Cone density at an angle and a distance along the axis. The value is smooth and moves
     * slowly. It is in the range 0.35..1, so the cone is never fully empty.
     */
    private static float soft(double angle, double z, double time) {
        // sample the noise on a circle, so the value at angle 0 and at angle 2 pi is the same (no seam)
        double cx = Math.cos(angle) * 1.6, cy = Math.sin(angle) * 1.6;
        float n = noise(cx + z * 1.3 - time * 2.2, cy + 7.1) * 0.6F + noise(cy * 2 + 3.3, cx * 2 - time * 3.1 + z) * 0.4F;
        return 0.35F + 0.65F * n;
    }

    /**
     * Smooth 2D value noise in 0..1. The same inputs always give the same value. It interpolates the
     * hash values of the 4 grid corners with the smoothstep curve {@code 3t^2 - 2t^3}.
     */
    private static float noise(double x, double y) {
        int xi = Mth.floor(x), yi = Mth.floor(y);
        double fx = x - xi, fy = y - yi;
        double u = fx * fx * (3 - 2 * fx), w = fy * fy * (3 - 2 * fy);
        double a = hash(xi, yi), b = hash(xi + 1, yi), c = hash(xi, yi + 1), d = hash(xi + 1, yi + 1);
        return (float) Mth.clamp(a + (b - a) * u + (c - a) * w + (a - b - c + d) * u * w, 0, 1);
    }

    /** Integer hash of a grid corner, in 0..1. */
    private static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }

    /**
     * 0.1.11.5: centre of a boom at {@code age}. The disc rides on the body of the flyer and slips back along the axis
     * (0.6 blocks behind the body centre, up to 2.4 at the end); a disc left at the crossing point fell behind a
     * third-person camera within two ticks. Without the flyer the crossing point.
     */
    private static Vec3 boomCentre(Minecraft mc, BreachFx.Boom b, float age, float partial) {
        Entity e = mc.level.getEntity(b.entity());
        Vec3 body = e != null ? e.getPosition(partial).add(0, e.getBbHeight() * 0.5, 0) : b.pos();
        return body.subtract(b.axis().scale(0.6 + 1.8 * age));
    }

    /**
     * Condensation disc of a boom (0.1.11.5 redesign): a tight, slightly cupped disc of vapour around the body where the
     * flyer crossed the barrier. The outer radius eases out from 1.2 to 3 blocks ({@code 1 - (1 - age)^2.2}); the flyer
     * leaves it behind. Across the disc the alpha is 0 at the rim, peaks at 0.82 of the radius and falls to 0 at 0.5, so
     * there is no hard edge; noise along the ring breaks it up. Alpha {@code (1 - age)^1.5 x 0.5}. Up to 0.1.11.5 a
     * 9-block torus, a 16-block cyan front and a flash disc stacked up into one large circle across the view.
     */
    private static void shockRing(VertexConsumer vc, Matrix4f m, BreachFx.Boom b, float age, Vec3 c) {
        Vec3 t = FxDraw.perp(b.axis()), bn = b.axis().cross(t).normalize();
        float ease = 1 - (float) Math.pow(1 - age, 2.2);
        float rOut = 1.2F + 1.8F * ease;
        float[] radius = {rOut, rOut * 0.82F, rOut * 0.66F, rOut * 0.5F};
        float[] weight = {0F, 1F, 0.5F, 0F};
        float[] cup = {0F, 0.16F, 0.28F, 0.34F};        // the inner part trails behind: a shallow cup
        float alpha = (float) Math.pow(1 - age, 1.5) * 0.5F;
        int steps = 56;
        for (int i = 0; i < steps; i++) {
            double a0 = i * Math.PI * 2 / steps, a1 = (i + 1) * Math.PI * 2 / steps;
            Vec3 d0 = t.scale(Math.cos(a0)).add(bn.scale(Math.sin(a0))), d1 = t.scale(Math.cos(a1)).add(bn.scale(Math.sin(a1)));
            float n0 = 0.5F + 0.5F * noise(a0 * 3.2 + 11, age * 5), n1 = 0.5F + 0.5F * noise(a1 * 3.2 + 11, age * 5);
            for (int k = 0; k < 3; k++) {
                Vec3 o0 = c.add(d0.scale(radius[k])).add(b.axis().scale(cup[k])), o1 = c.add(d1.scale(radius[k])).add(b.axis().scale(cup[k]));
                Vec3 i1 = c.add(d1.scale(radius[k + 1])).add(b.axis().scale(cup[k + 1])), i0 = c.add(d0.scale(radius[k + 1])).add(b.axis().scale(cup[k + 1]));
                BreachFx.put(vc, m, o0, 1, 1, 1, alpha * weight[k] * n0);
                BreachFx.put(vc, m, o1, 1, 1, 1, alpha * weight[k] * n1);
                BreachFx.put(vc, m, i1, 0.92F, 0.96F, 1, alpha * weight[k + 1] * n1);
                BreachFx.put(vc, m, i0, 0.92F, 0.96F, 1, alpha * weight[k + 1] * n0);
            }
        }
    }

    /**
     * Pressure wave of a boom (0.1.11.5, additive): one thin pale ring that runs out ahead of the disc, from 1.5 to
     * 7 blocks over the first half of the life, with a soft inner edge. No flash disc.
     */
    private static void shockFront(VertexConsumer vc, Matrix4f m, BreachFx.Boom b, float age, Vec3 c) {
        if (age >= 0.5F) return;
        Vec3 t = FxDraw.perp(b.axis()), bn = b.axis().cross(t).normalize();
        float f = age / 0.5F;
        float ease = 1 - (1 - f) * (1 - f) * (1 - f);
        float r = 1.5F + 5.5F * ease, w = 0.06F + 0.2F * f;
        float a = (1 - f) * (1 - f) * 0.32F;
        int steps = 64;
        for (int i = 0; i < steps; i++) {
            double a0 = i * Math.PI * 2 / steps, a1 = (i + 1) * Math.PI * 2 / steps;
            Vec3 d0 = t.scale(Math.cos(a0)).add(bn.scale(Math.sin(a0))), d1 = t.scale(Math.cos(a1)).add(bn.scale(Math.sin(a1)));
            BreachFx.put(vc, m, c.add(d0.scale(r - w)), 0.7F, 0.85F, 1, 0);
            BreachFx.put(vc, m, c.add(d1.scale(r - w)), 0.7F, 0.85F, 1, 0);
            BreachFx.put(vc, m, c.add(d1.scale(r)), 0.9F, 0.97F, 1, a);
            BreachFx.put(vc, m, c.add(d0.scale(r)), 0.9F, 0.97F, 1, a);
            BreachFx.put(vc, m, c.add(d0.scale(r)), 0.9F, 0.97F, 1, a);
            BreachFx.put(vc, m, c.add(d1.scale(r)), 0.9F, 0.97F, 1, a);
            BreachFx.put(vc, m, c.add(d1.scale(r + 0.04F)), 1, 1, 1, 0);
            BreachFx.put(vc, m, c.add(d0.scale(r + 0.04F)), 1, 1, 1, 0);
        }
    }
}
