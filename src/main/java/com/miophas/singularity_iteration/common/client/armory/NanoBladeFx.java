// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.armory.blade.CutPlane;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The nano blade's effects. 0.1.11.240 (R2), the monomolecular fault:
 * <ul>
 *   <li>the cut: one thin crescent of light ({@link SlashLight}), and a hair of light along the whole reach;</li>
 *   <li>the stillness: only the hair is left, a glint runs along it ({@link NanoStill} drains the wielder's screen);</li>
 *   <li>the click: a glint at the sheath, the whole plane flares in streaks, and sparks fly out of every cut
 *       ({@code EntitySplits} draws the halves); the camera shakes.</li>
 * </ul>
 * And the short white slash where a powered hit lands.
 */
final class NanoBladeFx {
    private NanoBladeFx() {}

    private static final float WR = 1.00F, WG = 0.96F, WB = 0.86F;
    private static final float OR = 1.00F, OG = 0.42F, OB = 0.08F;
    private static final float[] ORANGE = {OR, OG, OB}, HOT = {1.00F, 0.86F, 0.62F};
    /** The hair goes out this long after the cut if no click ends it. */
    private static final float HOLD = CollabBlade.NANO_CLICK_TICK - CollabBlade.NANO_CUT_TICK;
    private static final float CRESCENT = 6, FLARE = 9, SPARKS = 20;
    /** The second hair runs across the cut, this far ahead: what the wielder sees of a cut made straight away from them. */
    private static final double CROSS = 5;
    private static final float[] DEEP = {0.80F, 0.24F, 0.02F}, EMBER = {1.00F, 0.55F, 0.16F};

    private record Cut(int user, CutPlane plane, float start, long seed) {}
    private record Spray(Vec3 at, float width, float start, long seed) {}
    private record Click(int user, CutPlane plane, float start, long seed, List<Spray> sprays) {}
    private record Hit(Vec3 pos, Vec3 dir, float start, float life, long seed) {}

    private static final List<Cut> CUTS = new ArrayList<>();
    private static final List<Click> CLICKS = new ArrayList<>();
    private static final List<Hit> HITS = new ArrayList<>();

    static void accept(BladeFxPacket p, float now) {
        long seed = Double.doubleToLongBits(p.x() * 31.7 + p.y() * 17.3 + p.z() * 13.1) ^ ((long) Float.floatToIntBits(now) << 17);
        Minecraft mc = Minecraft.getInstance();
        int[] ids = p.entityIds();
        int user = ids.length > 0 ? ids[0] : -1;
        switch (p.kind()) {
            case BladeFxPacket.NANO_CUT -> {
                if (p.dir().lengthSqr() < 1.0E-6) return;
                CUTS.add(new Cut(user, plane(p), now, seed));
                BladeShake.add(p.pos(), 0.5F, 3);
            }
            case BladeFxPacket.NANO_CLICK -> {
                if (p.dir().lengthSqr() < 1.0E-6 || mc.level == null) return;
                CUTS.removeIf(c -> c.user == user);
                CutPlane plane = plane(p);
                List<Spray> sprays = new ArrayList<>();
                for (int i = 1; i < ids.length; i++) {
                    Entity e = mc.level.getEntity(ids[i]);
                    if (e != null) sprays.add(new Spray(e.position().add(0, plane.heightThrough(e.position(), e.getBbHeight()), 0),
                        e.getBbWidth(), now, seed + i * 977L));
                }
                CLICKS.add(new Click(user, plane, now, seed, sprays));
                if (!sprays.isEmpty()) BladeShake.add(p.pos(), (p.flags() & BladeFxPacket.FLAG_SUPER) != 0 ? 2.2F : 1.5F, 10);
            }
            case BladeFxPacket.NANO_HIT -> HITS.add(new Hit(
                p.pos(), p.dir().lengthSqr() > 1.0E-6 ? p.dir().normalize() : new Vec3(0, 1, 0), now, 6.0F, seed));
            default -> {}
        }
    }

    private static CutPlane plane(BladeFxPacket p) {
        return CutPlane.of(p.pos(), p.dir(), CutPlane.ROLL, p.p1(), p.p2());
    }

    /** How still the own screen is (0..1): from just after the own cut to its click. */
    static float stillness(float now) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0;
        for (Cut c : CUTS) {
            float age = now - c.start;
            if (c.user == mc.player.getId() && age >= 0)
                return Mth.clamp((age - 1.5F) / 3, 0, 1) * Mth.clamp((HOLD + 2 - age) / 2, 0, 1);
        }
        return 0;
    }

    static boolean isEmpty() {
        return CUTS.isEmpty() && CLICKS.isEmpty() && HITS.isEmpty();
    }

    static void clear() {
        CUTS.clear();
        CLICKS.clear();
        HITS.clear();
    }

    static void prune(int ticks) {
        CUTS.removeIf(c -> ticks - c.start > HOLD + 3);
        CLICKS.removeIf(c -> ticks - c.start > SPARKS + 1);
        HITS.removeIf(h -> ticks - h.start > h.life + 1);
    }

    /** What the light would not show against a bright sky: a deep orange under the crescent, the hairs and the flare. */
    static void renderTranslucent(VertexConsumer vc, Matrix4f m, Vec3 cam, float now) {
        for (Cut c : CUTS) {
            float age = now - c.start;
            if (age < 0 || age > HOLD + 2) continue;
            crescent(vc, m, c, age, 0.85F, DEEP, EMBER);
            float alpha = Mth.clamp((HOLD + 2 - age) / 2, 0, 1) * 0.75F;
            hair(vc, m, cam, c.plane, reach(age), alpha, -1, false);
        }
        for (Click c : CLICKS) {
            float t = (now - c.start) / FLARE;
            if (t < 0 || t > 1) continue;
            hair(vc, m, cam, c.plane, 1, (1 - t) * (1 - t), -1, false);
            streaks(vc, m, cam, c, now - c.start, 0.8F, false);
        }
    }

    static void renderGlow(VertexConsumer vc, Matrix4f m, Vec3 cam, Vector3f camLeft, Vector3f camUp, float now, boolean reducedFlashes) {
        for (Cut c : CUTS) drawCut(vc, m, cam, c, now - c.start);
        for (Click c : CLICKS) {
            float age = now - c.start;
            if (age < 0) continue;
            drawFlare(vc, m, cam, c, age, reducedFlashes);
            drawSheath(vc, m, camLeft, camUp, c, age, reducedFlashes);
            for (Spray s : c.sprays) drawSpray(vc, m, cam, camLeft, camUp, c.plane, s, age, reducedFlashes);
        }
        for (Hit h : HITS) {
            float age = now - h.start;
            if (age < 0 || age > h.life) continue;
            drawHit(vc, m, cam, h, age, reducedFlashes);
        }
    }

    // ------------------------------------------------------------------ the cut and the hair of light

    private static void drawCut(VertexConsumer vc, Matrix4f m, Vec3 cam, Cut c, float age) {
        if (age < 0 || age > HOLD + 2) return;
        CutPlane p = c.plane;
        crescent(vc, m, c, age, 1, ORANGE, HOT);
        float light = 0.6F + 0.4F * Mth.clamp(1 - age / 3, 0, 1);
        hair(vc, m, cam, p, reach(age), light * Mth.clamp((HOLD + 2 - age) / 2, 0, 1), age > 4 ? (age - 4) / (HOLD - 5) : -1, true);
    }

    private static float reach(float age) { return Mth.clamp(age / 1.2F + 0.1F, 0, 1); }

    private static void crescent(VertexConsumer vc, Matrix4f m, Cut c, float age, float alpha, float[] rgb, float[] core) {
        if (age >= CRESCENT) return;
        CutPlane p = c.plane;
        float t = age / CRESCENT;
        SlashLight.crescent(vc, m, p.origin().subtract(p.forward().scale(0.35)), p.forward(), p.across(), -1.75F, 1.65F, 3.0F, 0.8F,
            Mth.clamp(age / 0.9F + 0.15F, 0, 1), Mth.clamp((t - 0.3F) / 0.7F, 0, 1), (1 - t * t) * alpha, rgb, core, c.seed);
    }

    /**
     * The two hairs: along the cut, and across it {@link #CROSS} blocks ahead. They are wide enough to be seen at every
     * distance and fade close to the eye. {@code glint}: where a glint is on them (0..1), or -1.
     */
    private static void hair(VertexConsumer vc, Matrix4f m, Vec3 cam, CutPlane p, float reach, float alpha, float glint, boolean glow) {
        Vec3 from = p.origin().add(p.forward().scale(1.1));
        thread(vc, m, cam, from, p.origin().add(p.forward().scale(p.length())), reach, alpha, glint, glow);
        Vec3 middle = p.origin().add(p.forward().scale(CROSS)), side = p.across().scale(p.halfWidth() * 1.5);
        float across = lengthwise(p, cam) * alpha;
        if (across <= 0.01F) return;
        thread(vc, m, cam, middle.subtract(side), middle, reach, across, glint < 0 ? -1 : glint * 2, glow);
        thread(vc, m, cam, middle.add(side), middle, reach, across, glint < 0 ? -1 : 2 - glint * 2, glow);
    }

    /** 1 for an eye that looks along the cut (the hair across it is for that eye), 0 for one that sees it from the side. */
    private static float lengthwise(CutPlane p, Vec3 cam) {
        double along = Math.abs(p.origin().add(p.forward().scale(CROSS)).subtract(cam).normalize().dot(p.forward()));
        return Mth.clamp(((float) along - 0.45F) / 0.3F, 0, 1);
    }

    /** 0 for a line that points at the eye (it would show as a stray upright mark), 1 for one seen from its side. */
    private static float broadside(Vec3 a, Vec3 b, Vec3 cam) {
        double along = Math.abs(b.subtract(a).normalize().dot(a.add(b).scale(0.5).subtract(cam).normalize()));
        return Mth.clamp((float) (1 - along) / 0.06F - 0.1F, 0, 1);
    }

    private static void thread(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 from, Vec3 to, float reach, float alpha, float glint, boolean glow) {
        int parts = 20;
        Vec3 line = to.subtract(from);
        boolean cross = line.length() < CROSS + 1;   // the half across fades outward, the long one at its far end
        for (int i = 0; i < parts * reach; i++) {
            float a = i / (float) parts, b = Math.min(reach, (i + 1) / (float) parts);
            Vec3 x = from.add(line.scale(a)), y = from.add(line.scale(b));
            float far = (float) x.add(y).scale(0.5).distanceTo(cam);
            float width = Math.max(0.006F, 0.0017F * far);
            float end = (cross ? Mth.clamp(a * 2.5F + 0.1F, 0, 1) : 1 - Mth.clamp((a - 0.8F) / 0.2F, 0, 1)) * Mth.clamp((far - 1.5F) / 2.5F, 0, 1)
                * broadside(x, y, cam);
            if (!glow) {
                FxDraw.line(vc, m, x, y, cam, width * 1.5F, EMBER[0], EMBER[1], EMBER[2], alpha * end);
                continue;
            }
            float near = glint < 0 ? 0 : (float) Math.exp(-Math.pow((a - glint) * 14, 2));
            FxDraw.line(vc, m, x, y, cam, width * (3 + 3 * near), OR, OG, OB, alpha * end * (0.25F + 0.5F * near));
            FxDraw.line(vc, m, x, y, cam, width * (1 + near), 1F, 0.7F, 0.34F, alpha * end * (0.6F + 0.4F * near));
        }
    }

    // ------------------------------------------------------------------ the click

    /** The whole plane lights up in streaks that run outward and break up. */
    private static void drawFlare(VertexConsumer vc, Matrix4f m, Vec3 cam, Click c, float age, boolean reduced) {
        if (age > FLARE) return;
        CutPlane p = c.plane;
        float t = age / FLARE, fade = (1 - t) * (1 - t), scale = reduced ? 0.5F : 1;
        hair(vc, m, cam, p, 1, fade, -1, true);
        Vec3 from = p.origin().add(p.forward().scale(2.2));
        double length = p.length() - 2.2;
        bar(vc, m, cam, from, from.add(p.forward().scale(length)), 0.16F * fade, 0.05F * fade + 0.01F, fade * scale);
        Vec3 middle = p.origin().add(p.forward().scale(CROSS)), side = p.across().scale(p.halfWidth() * 1.7);
        bar(vc, m, cam, middle.subtract(side), middle.add(side), 0.10F * fade, 0.03F * fade + 0.008F, fade * scale * lengthwise(p, cam));
        streaks(vc, m, cam, c, age, scale, true);
    }

    /** A bright line with a halo, in parts: the parts that point at the eye fade. */
    private static void bar(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 from, Vec3 to, float halo, float core, float alpha) {
        for (int i = 0; i < 12; i++) {
            Vec3 a = from.lerp(to, i / 12.0), b = from.lerp(to, (i + 1) / 12.0);
            float k = alpha * broadside(a, b, cam);
            FxDraw.line(vc, m, a, b, cam, halo, OR, OG, OB, 0.7F * k);
            FxDraw.line(vc, m, a, b, cam, core, WR, WG, WB, k);
        }
    }

    private static void streaks(VertexConsumer vc, Matrix4f m, Vec3 cam, Click c, float age, float scale, boolean glow) {
        CutPlane p = c.plane;
        Vec3 from = p.origin().add(p.forward().scale(2.2));
        double length = p.length() - 2.2;
        for (int i = 0; i < 100; i++) {
            long s = c.seed + i * 131L;
            float side = BladeFxRenderer.hash(s) * 2 - 1, at = BladeFxRenderer.hash(s + 1), size = BladeFxRenderer.hash(s + 2), late = BladeFxRenderer.hash(s + 3) * 2.5F;
            float local = age - late;
            if (local < 0) continue;
            float life = Mth.clamp(1 - local / (FLARE - late), 0, 1);
            double start = length * at * 0.9 + local * (0.3 + size * 0.5), end = Math.min(length, start + (0.8 + 2.4 * size) * (0.4 + 0.6 * life));
            if (start >= end) continue;
            // the strip opens out from the wielder
            double off = side * p.halfWidth() * Math.sqrt(Mth.clamp(start / length, 0.02, 1));
            Vec3 a = from.add(p.forward().scale(start)).add(p.across().scale(off));
            Vec3 b = from.add(p.forward().scale(end)).add(p.across().scale(off * 1.04));
            if (i % 3 == 0) {   // every third runs outward across the cut, for an eye that looks along it
                double out = off + Math.signum(side) * local * (0.12 + 0.2 * size);
                a = from.add(p.forward().scale(length * at)).add(p.across().scale(out));
                b = a.add(p.across().scale(Math.signum(side) * (0.4 + 1.1 * size) * (0.4 + 0.6 * life)));
            }
            float bright = life * life * (1 - 0.55F * Math.abs(side)) * scale;
            if (!glow) {
                FxDraw.line(vc, m, a, b, cam, 0.03F + 0.04F * size, EMBER[0], EMBER[1], EMBER[2], bright);
                continue;
            }
            FxDraw.line(vc, m, a, b, cam, 0.035F + 0.05F * size, OR, OG, OB, 0.5F * bright);
            if (size > 0.55F) FxDraw.line(vc, m, a, b, cam, 0.014F, HOT[0], HOT[1], HOT[2], bright);
        }
    }

    /** The glint at the sheath's mouth. */
    private static void drawSheath(VertexConsumer vc, Matrix4f m, Vector3f camLeft, Vector3f camUp, Click c, float age, boolean reduced) {
        Minecraft mc = Minecraft.getInstance();
        if (age > 5 || mc.level == null || !(mc.level.getEntity(c.user) instanceof LivingEntity user)
            || user == mc.player && mc.options.getCameraType().isFirstPerson()) return;
        Vec3 ahead = Vec3.directionFromRotation(0, user.yBodyRot), left = new Vec3(ahead.z, 0, -ahead.x);
        Vec3 at = user.position().add(0, user.getBbHeight() * 0.5, 0).add(ahead.scale(0.5)).add(left.scale(0.22));
        float k = 1 - age / 5;
        FxDraw.star(vc, m, at, camLeft, camUp, 0.75F * k + 0.15F, WR, WG, WB, k * (reduced ? 0.5F : 0.95F));
    }

    /** Sparks out of one cut body, mostly down the slope the upper half slides. */
    private static void drawSpray(VertexConsumer vc, Matrix4f m, Vec3 cam, Vector3f camLeft, Vector3f camUp, CutPlane p, Spray s, float age, boolean reduced) {
        if (age < 3) {
            float k = 1 - age / 3;
            FxDraw.star(vc, m, s.at, camLeft, camUp, (0.5F + s.width) * (0.6F + 0.4F * k), OR, OG, OB, k * (reduced ? 0.35F : 0.8F));
        }
        for (int i = 0; i < 46; i++) {
            long k = s.seed + i * 71L;
            float born = BladeFxRenderer.hash(k) * 3, life = 5 + BladeFxRenderer.hash(k + 1) * 14, t = age - born;
            if (t < 0 || t > life) continue;
            float angle = BladeFxRenderer.hash(k + 2) * Mth.TWO_PI, speed = 0.1F + 0.34F * BladeFxRenderer.hash(k + 3);
            Vec3 out = p.across().scale(Mth.cos(angle) + 0.7).add(p.forward().scale(Mth.sin(angle)));
            Vec3 v = out.scale(speed).add(0, 0.05 + 0.2 * BladeFxRenderer.hash(k + 4), 0);
            Vec3 from = s.at.add(out.normalize().scale(s.width * 0.45));
            float left = 1 - t / life;
            FxDraw.line(vc, m, fly(from, v, Math.max(0, t - 1)), fly(from, v, t), cam, 0.012F + 0.016F * left,
                1F, 0.45F + 0.45F * left, 0.1F + 0.5F * left * left, left);
        }
    }

    private static Vec3 fly(Vec3 from, Vec3 v, float t) {
        double drag = (1 - Math.exp(-0.12 * t)) / 0.12;
        return from.add(v.scale(drag)).add(0, -0.014 * t * t, 0);
    }

    // ------------------------------------------------------------------ a powered hit

    private static void drawHit(VertexConsumer vc, Matrix4f m, Vec3 cam, Hit h, float age, boolean reducedFlashes) {
        float tNorm = age / h.life;
        float stretch = Mth.clamp(age / 1.4F, 0F, 1F);
        float alpha = (1F - tNorm) * (1F - tNorm);
        if (alpha <= 0.02F) return;

        Vec3[] b = BladeFxRenderer.basis(h.dir);
        float tilt = (BladeFxRenderer.hash(h.seed) - 0.5F) * 1.4F;
        Vec3 axis = b[1].scale(Mth.cos(tilt)).add(b[2].scale(Mth.sin(tilt))).normalize();
        float halfLen = 1.05F * (0.45F + 0.55F * stretch);
        Vec3 p0 = h.pos.subtract(axis.scale(halfLen));
        Vec3 p1 = h.pos.add(axis.scale(halfLen));
        float width = 0.095F * (1F - 0.75F * tNorm);
        FxDraw.line(vc, m, p0, p1, cam, width * 2.2F, OR, OG, OB, alpha * 0.55F);
        FxDraw.line(vc, m, p0, p1, cam, width, WR, WG, WB, alpha * (reducedFlashes ? 0.7F : 0.95F));

        // 2 short arcs hugging the hit point
        for (int i = 0; i < 2; i++) {
            long s = h.seed + i * 29L + ((long) age) * 13L;
            Vec3 end = h.pos.add(
                (BladeFxRenderer.hash(s) - 0.5F) * 1.2F,
                (BladeFxRenderer.hash(s + 3L) - 0.5F) * 1.2F,
                (BladeFxRenderer.hash(s + 7L) - 0.5F) * 1.2F);
            BladeFxRenderer.arc(vc, m, h.pos, end, cam, 3, 0.12F, 0.024F, WR, WG, WB, alpha * 0.85F, s);
        }
    }
}
