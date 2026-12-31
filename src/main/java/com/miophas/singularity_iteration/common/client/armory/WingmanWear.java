// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanBearing;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import com.miophas.singularity_iteration.common.armory.WingmanTension;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.450: what is broken on a Wingman, where it is broken: sparks at the part that is worn, smoke behind the thruster that cuts
 * out, in the same beat as its body jerks ({@link WingmanBearing#cough}). Before, they came from anywhere on it, whatever was broken,
 * at any distance and with {@code wingman_fx} off too. Particles of the world only.
 */
final class WingmanWear {
    private WingmanWear() {}

    /** Blocks from the eyes beyond which nothing is seen of it, and beyond which half of it is enough. */
    private static final double FAR = 48, HALF = 20;
    private static final Frame.Part[] PARTS = Frame.Part.values();

    /** One tick of a Wingman near the player. */
    static void tick(WingmanEntity w) {
        double far = w.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        if (far > FAR * FAR || w.isInvisible()) return;
        RandomSource r = w.getRandom();
        float odds = far > HALF * HALF ? 0.5F : 1;
        Vec3 v = w.getDeltaMovement();
        if (w.anim.dead()) {
            // on a line it only sputters; while it falls the server's smoke says enough
            if (w.tow.does() != 0 && r.nextFloat() < 0.12F * odds) sparks(w, core(w, 1), v, 2);
            return;
        }
        // 0.1.11.318 (T3): low on flight time, the thrusters cough smoke when they cut out
        if (w.lowPower() && !w.landed() && WingmanTension.flickerOff(w.tickCount, w.getId()) && r.nextBoolean()) puff(ParticleTypes.SMOKE, sole(w, r.nextBoolean()), v.scale(0.2).add(0, -0.04, 0));
        Frame f = w.frame.parts();
        boolean flies = !w.landed() && !w.onFoot();
        for (Frame.Part p : PARTS) {
            float worn = (float) f.wear(p);
            if (worn < 0.3F) continue;
            boolean thruster = p == Frame.Part.LEFT || p == Frame.Part.RIGHT;
            if (thruster && flies) {
                float cut = WingmanBearing.cough(w.anim.clock(1), worn);
                if (cut > 0.25F && r.nextFloat() < cut * odds) puff(worn > 0.6F ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, at(w, p, 1), v.scale(0.15).add(0, -0.05, 0));
                if (f.failed(p) && r.nextFloat() < 0.03F * odds) puff(ParticleTypes.FLAME, at(w, p, 1), v.scale(0.3).add(0, -0.05, 0));
            }
            // a hand that shakes sparks when it is used, eyes and link now and then
            float rate = p == Frame.Part.CORE ? 0.10F : p == Frame.Part.ARMS ? 0.04F + 0.25F * w.anim.recoil(1) : 0.05F;
            if (r.nextFloat() < rate * worn * odds) sparks(w, at(w, p, 1), v, p == Frame.Part.EYES || p == Frame.Part.LINK ? 1 : 3);
        }
        int level = w.anim.damageLevel();      // its health, or a piece of its armour nearly gone
        if (level > 0 && r.nextFloat() < (level == 2 ? 0.10F : 0.05F) * odds)
            sparks(w, w.position().add((r.nextDouble() - 0.5) * 0.6, 0.6 + r.nextDouble(), (r.nextDouble() - 0.5) * 0.6), v, 3);
        if (level == 2 && r.nextFloat() < 0.4F * odds) puff(ParticleTypes.SMOKE, w.position().add(-v.x * 0.5, 1.1, -v.z * 0.5), new Vec3(-v.x * 0.1, 0.03, -v.z * 0.1));
    }

    /** The middle of its chest. */
    static Vec3 core(WingmanEntity w, float partial) { return or(w, WingmanMotion.on(w, partial, WingmanRig.BODY, 0, 4, -2.4F), 1.2); }

    private static Vec3 sole(WingmanEntity w, boolean left) { return or(w, WingmanMotion.on(w, 1, left ? WingmanRig.LEFT_LEG : WingmanRig.RIGHT_LEG, 0, 12, 0), 0.1); }

    /** Where a part of its suit is, in the world. */
    static Vec3 at(WingmanEntity w, Frame.Part p, float partial) {
        return switch (p) {
            case LEFT -> sole(w, true);
            case RIGHT -> sole(w, false);
            case CORE -> core(w, partial);
            case EYES -> or(w, WingmanMotion.on(w, partial, WingmanRig.HEAD, 0, -4, -4.3F), 1.6);
            case ARMS -> or(w, WingmanMotion.on(w, partial, w.getMainArm() == HumanoidArm.LEFT ? WingmanRig.LEFT_ARM : WingmanRig.RIGHT_ARM, 0, 6, 0), 1.1);
            case LINK -> or(w, WingmanMotion.on(w, partial, WingmanRig.BODY, 3, 1, 2.6F), 1.4);
        };
    }

    private static Vec3 or(WingmanEntity w, @Nullable Vec3 at, double height) { return at == null ? w.position().add(0, height, 0) : at; }

    private static void sparks(WingmanEntity w, Vec3 at, Vec3 v, int n) {
        RandomSource r = w.getRandom();
        for (int i = 0; i < n; i++)
            puff(ParticleTypes.ELECTRIC_SPARK, at, v.scale(0.4).add((r.nextDouble() - 0.5) * 0.3, r.nextDouble() * 0.16, (r.nextDouble() - 0.5) * 0.3));
    }

    private static void puff(ParticleOptions kind, Vec3 at, Vec3 v) {
        var level = Minecraft.getInstance().level;
        if (level != null) level.addParticle(kind, at.x, at.y, at.z, v.x, v.y, v.z);
    }
}
