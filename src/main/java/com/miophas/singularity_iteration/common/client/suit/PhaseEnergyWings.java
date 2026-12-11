// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.suit.FlightVfxRules;
import com.miophas.singularity_iteration.common.suit.LightTrailRules;
import com.miophas.singularity_iteration.common.suit.PhaseWingRules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Stage 3 &amp; 4 Monumental 10-Block "Wings of Light" ({@code 命运高达式十格流光巨翼}) &amp; Singularity Event-Horizon Wing Inversion.
 *
 * <p>Stays completely folded during Hover and Stage 2 Deflection Cruise (&le; 230 km/h) so the AC6 Mach-Diamond
 * Thruster Lances shine, then violently unfurls to a 9.6-to-10.8 block total wingspan upon crossing Phase Breach!
 * In Stage 4 Metric Slipstream (634 km/h), carves a jagged pitch-black Singularity Event-Horizon Void Spine right
 * down the center of the blazing Doppler-magenta Wings of Light.
 */
public final class PhaseEnergyWings {
    private PhaseEnergyWings() {}

    private static final int SPAN_SEGMENTS = 8;

    public static void drawWings(PoseStack pose, MultiBufferSource buffers, PlayerModel<?> model,
                                 AbstractClientPlayer player, float partial) {
        if (IrisCompat.isShadowPass() || FxBudget.tier(player) == FxLodRules.FAR) return;
        float trans = ManeuverModeClient.transitionOf(player);
        if (trans <= 0.01F) return;

        // Strictly gated on Phase Breach (> 230 km/h) / Metric Slipstream per design!
        float unfurl = ManeuverModeClient.giantWingOf(player) * trans;
        if (unfurl <= 0.01F) return;

        double mach = Math.max(1.02, ManeuverModeClient.machOf(player));
        float slip = ManeuverModeClient.slipBlendOf(player);
        float sinceBreach = ManeuverModeClient.warpSince(player, partial);
        float breachSurge = (sinceBreach >= 0F && sinceBreach < 16F) ? (1.0F - sinceBreach / 16F) : 0F;

        float time = (player.tickCount + partial) * 0.05F;
        float pulse = 0.5F + 0.5F * Mth.sin(time * 9.5F);
        float alpha = Mth.clamp(PhaseWingRules.alpha(unfurl, mach, pulse) * 1.15F + 0.20F * breachSurge, 0F, 0.98F);
        if (alpha <= 0.01F) return;

        float sweepRad = (float) Math.toRadians(PhaseWingRules.sweepDeg(mach, unfurl));
        // Dramatic overshoot flare on Phase Breach opening + extra reach in 634 km/h Metric Slipstream!
        float span = (0.35F + 0.65F * unfurl) * (1.0F + 0.18F * breachSurge + 0.16F * slip);

        float effMach = Math.max((float) mach, slip > 0.25F ? 2.45F : (float) mach);
        float[] edge = LightTrailRules.playerLineColor(effMach);
        float[] mist = LightTrailRules.playerCurtainColor(effMach);
        float[] core = LightTrailRules.playerCoreColor(effMach);

        pose.pushPose();
        model.body.translateAndRotate(pose);

        // Pass 1: Wide translucent ionized plasma plume body (vivid saturation against bright daytime sky)
        VertexConsumer mistVc = SiFxBuffers.texturedMist(buffers, SiRenderTypes.PLASMA_PLUME_TEX);
        emitGiantWings(pose, mistVc, false, unfurl, span, sweepRad, time, mist, edge, alpha * 0.72F);
        if (buffers instanceof MultiBufferSource.BufferSource bs) {
            SiFxBuffers.endTexturedMist(bs, SiRenderTypes.PLASMA_PLUME_TEX);
        }

        // Pass 2: Blazing additive Wings-of-Light filaments & outward surging photon waves
        VertexConsumer glowVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.PLASMA_PLUME_TEX);
        emitGiantWings(pose, glowVc, true, unfurl, span, sweepRad, time, edge, core, Math.min(1.0F, alpha * 0.96F));
        if (buffers instanceof MultiBufferSource.BufferSource bs) {
            SiFxBuffers.endTexturedGlow(bs, SiRenderTypes.PLASMA_PLUME_TEX);
        }

        // Pass 3: Stage 4 Metric Slipstream -> Pitch-Black Singularity Void Spine ("黑芯亮边") carved ON TOP of the Giant Wings!
        float voidStr = FlightVfxRules.singularityVoidStrength(slip) * unfurl;
        if (voidStr > 0.02F) {
            VertexConsumer voidVc = SiFxBuffers.texturedMist(buffers, SiRenderTypes.SINGULARITY_RIFT_TEX);
            emitSingularityWingVoid(pose, voidVc, span, sweepRad, time, Math.min(0.99F, voidStr * 0.98F));
            if (buffers instanceof MultiBufferSource.BufferSource bs) {
                SiFxBuffers.endTexturedMist(bs, SiRenderTypes.SINGULARITY_RIFT_TEX);
            }
        }

        pose.popPose();
    }

    private static void emitGiantWings(PoseStack pose, VertexConsumer vc, boolean additive,
                                       float unfurl, float span, float sweepRad, float time,
                                       float[] outerCol, float[] innerCol, float baseAlpha) {
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(side * 0.22F, 0.16F, 0.22F);
            pose.mulPose(new Quaternionf()
                .rotateY(side * -0.18F)
                .rotateZ(side * (0.10F + sweepRad * 0.48F)));

            // 1. Primary Grand Wing-of-Light Pinion: 4.55m single-side span (~9.5m total!), 1.42m chord
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotateY(side * -0.12F).rotateX(0.30F));
            drawPlumeStreamer(vc, pose.last().pose(), side,
                0.00F, -0.04F, 0.00F,
                4.55F * span, 1.42F * (0.60F + 0.40F * unfurl), 1.18F * span, 0.62F * span,
                time, 0.0F, outerCol, innerCol, baseAlpha, additive, true);
            pose.popPose();

            // 2. Upper High-Dihedral Crown Pinion: 3.75m span angled sharply dorsally upward (iconic X-wing upper crest)
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotateY(side * -0.46F).rotateX(0.62F));
            drawPlumeStreamer(vc, pose.last().pose(), side,
                0.04F, -0.12F, 0.06F,
                3.75F * span, 0.98F * unfurl, 0.78F * span, 0.68F * span,
                time * 1.18F, 1.2F, outerCol, innerCol, baseAlpha * 0.88F, additive, true);
            pose.popPose();

            // 3. Outer Razor Overdrive Tip Streamer: extends tip-to-tip wingspan beyond 10.4 blocks!
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotateY(side * -0.06F).rotateX(0.22F));
            drawPlumeStreamer(vc, pose.last().pose(), side,
                0.15F, 0.04F, 0.03F,
                5.05F * span, 0.76F * unfurl, 1.65F * span, 0.45F * span,
                time * 1.32F, 2.1F, outerCol, innerCol, baseAlpha * 0.82F, additive, false);
            pose.popPose();

            // 4. Lower Ventral Sub-Wing Feather: 3.30m span fanning downward for full screen-commanding X-silhouette
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotateY(side * 0.18F).rotateX(-0.34F));
            drawPlumeStreamer(vc, pose.last().pose(), side,
                0.03F, 0.16F, 0.02F,
                3.30F * span, 1.05F * unfurl, 1.28F * span, 0.30F * span,
                time * 0.94F, 3.1F, outerCol, innerCol, baseAlpha * 0.78F, additive, false);
            pose.popPose();

            pose.popPose();
        }
    }

    /** Carves jagged pitch-black Event Horizon Void Spines down the 10-block X-Wings of Light in Stage 4! */
    private static void emitSingularityWingVoid(PoseStack pose, VertexConsumer voidVc,
                                                float span, float sweepRad, float time, float voidAlpha) {
        float[] abyss = {0.002F, 0.0F, 0.008F};
        float uScroll = -time * 2.8F;
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(side * 0.22F, 0.16F, 0.23F);
            pose.mulPose(new Quaternionf()
                .rotateY(side * -0.18F)
                .rotateZ(side * (0.10F + sweepRad * 0.48F)));

            // 1. Primary Grand Pinion Void Spine (centered inside the 1.42m chord so BOTH leading & trailing edges blaze neon-white/magenta!)
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotateY(side * -0.12F).rotateX(0.30F));
            emitVoidPinionSpine(voidVc, pose.last().pose(), side, 0F, 0.34F, 0.01F,
                4.15F * span, 0.46F, 1.12F * span, 0.60F * span, time, 0F, uScroll, abyss, voidAlpha);
            pose.popPose();

            // 2. Upper Crown Pinion Void Spine
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotateY(side * -0.46F).rotateX(0.62F));
            emitVoidPinionSpine(voidVc, pose.last().pose(), side, 0.04F, 0.14F, 0.06F,
                3.35F * span, 0.32F, 0.78F * span, 0.68F * span, time * 1.18F, 1.2F, uScroll + 0.35F, abyss, voidAlpha * 0.92F);
            pose.popPose();

            // 3. Lower Ventral Feather Void Spine
            pose.pushPose();
            pose.mulPose(new Quaternionf().rotateY(side * 0.18F).rotateX(-0.34F));
            emitVoidPinionSpine(voidVc, pose.last().pose(), side, 0.03F, 0.38F, 0.02F,
                2.95F * span, 0.34F, 1.28F * span, 0.30F * span, time * 0.94F, 3.1F, uScroll + 0.70F, abyss, voidAlpha * 0.90F);
            pose.popPose();

            pose.popPose();
        }
    }

    private static void emitVoidPinionSpine(VertexConsumer voidVc, Matrix4f m, int side,
                                            float ox, float oy, float oz,
                                            float len, float baseChord, float sweepY, float archZ,
                                            float time, float phase, float uScroll, float[] abyss, float voidAlpha) {
        for (int i = 0; i < SPAN_SEGMENTS; i++) {
            float t0 = (float) i / SPAN_SEGMENTS;
            float t1 = (float) (i + 1) / SPAN_SEGMENTS;
            PlumeSlice s0 = sliceAt(side, ox, oy, oz, len, baseChord, sweepY, archZ, time, phase, t0);
            PlumeSlice s1 = sliceAt(side, ox, oy, oz, len, baseChord, sweepY, archZ, time, phase, t1);
            float a0 = voidAlpha * (1.0F - 0.85F * t0 * t0);
            float a1 = voidAlpha * (1.0F - 0.85F * t1 * t1);
            float u0 = t0 * 2.4F + uScroll;
            float u1 = t1 * 2.4F + uScroll;
            emitPlumeQuad(voidVc, m,
                s0.x, s0.yLead, s0.zLead, u0, 0.03F, abyss, a0,
                s1.x, s1.yLead, s1.zLead, u1, 0.03F, abyss, a1,
                s1.x, s1.yTrail, s1.zTrail, u1, 0.97F, abyss, a1,
                s0.x, s0.yTrail, s0.zTrail, u0, 0.97F, abyss, a0,
                false);
        }
    }

    private static void drawPlumeStreamer(VertexConsumer vc, Matrix4f m, int side,
                                          float ox, float oy, float oz,
                                          float len, float chord, float sweepY, float archZ,
                                          float time, float phaseOffset,
                                          float[] outerCol, float[] innerCol,
                                          float alpha, boolean additive, boolean crossVolume) {
        if (alpha <= 0.008F || len <= 0.02F || chord <= 0.015F) return;

        for (int i = 0; i < SPAN_SEGMENTS; i++) {
            float t0 = (float) i / SPAN_SEGMENTS;
            float t1 = (float) (i + 1) / SPAN_SEGMENTS;

            PlumeSlice s0 = sliceAt(side, ox, oy, oz, len, chord, sweepY, archZ, time, phaseOffset, t0);
            PlumeSlice s1 = sliceAt(side, ox, oy, oz, len, chord, sweepY, archZ, time, phaseOffset, t1);

            float u0 = 0.02F + 0.96F * t0;
            float u1 = 0.02F + 0.96F * t1;
            float a0 = alpha * (1.0F - 0.16F * t0);
            float a1 = alpha * (1.0F - 0.16F * t1);

            emitPlumeQuad(vc, m,
                s0.x, s0.yLead, s0.zLead, u0, 0.03F, innerCol, a0,
                s1.x, s1.yLead, s1.zLead, u1, 0.03F, innerCol, a1,
                s1.x, s1.yTrail, s1.zTrail, u1, 0.97F, outerCol, a1 * 0.90F,
                s0.x, s0.yTrail, s0.zTrail, u0, 0.97F, outerCol, a0 * 0.90F,
                additive);

            if (crossVolume) {
                float cHalf0 = s0.chord * 0.34F;
                float cHalf1 = s1.chord * 0.34F;
                float yCore0 = s0.yLead + s0.chord * 0.22F;
                float yCore1 = s1.yLead + s1.chord * 0.22F;
                emitPlumeQuad(vc, m,
                    s0.x, yCore0 - cHalf0 * 0.35F, s0.zLead - cHalf0, u0, 0.04F, innerCol, a0 * 0.62F,
                    s1.x, yCore1 - cHalf1 * 0.35F, s1.zLead - cHalf1, u1, 0.04F, innerCol, a1 * 0.62F,
                    s1.x, yCore1 + cHalf1 * 0.55F, s1.zLead + cHalf1, u1, 0.96F, outerCol, a1 * 0.52F,
                    s0.x, yCore0 + cHalf0 * 0.55F, s0.zLead + cHalf0, u0, 0.96F, outerCol, a0 * 0.52F,
                    additive);
            }

            if (additive) {
                float wave0 = 0.5F + 0.5F * Mth.sin(t0 * 8.5F - time * 13.5F + phaseOffset);
                float wave1 = 0.5F + 0.5F * Mth.sin(t1 * 8.5F - time * 13.5F + phaseOffset);
                float env0 = Mth.sin(t0 * Mth.PI) * wave0 * 0.55F;
                float env1 = Mth.sin(t1 * Mth.PI) * wave1 * 0.55F;
                if (env0 > 0.02F || env1 > 0.02F) {
                    emitPlumeQuad(vc, m,
                        s0.x, s0.yLead, s0.zLead + 0.01F, u0, 0.06F, innerCol, alpha * env0,
                        s1.x, s1.yLead, s1.zLead + 0.01F, u1, 0.06F, innerCol, alpha * env1,
                        s1.x, Mth.lerp(0.70F, s1.yLead, s1.yTrail), s1.zTrail + 0.01F, u1, 0.88F, outerCol, alpha * env1,
                        s0.x, Mth.lerp(0.70F, s0.yLead, s0.yTrail), s0.zTrail + 0.01F, u0, 0.88F, outerCol, alpha * env0,
                        true);
                }
            }
        }
    }

    private record PlumeSlice(float x, float yLead, float yTrail, float zLead, float zTrail, float chord) {}

    private static PlumeSlice sliceAt(int side, float ox, float oy, float oz,
                                      float len, float baseChord, float sweepY, float archZ,
                                      float time, float phaseOffset, float t) {
        float x = side * (ox + len * t);
        float curveSweep = sweepY * (0.30F * t + 0.70F * t * t);
        float flutter = Mth.sin(time * 10.5F - t * 5.0F + phaseOffset + side * 0.7F) * 0.14F * t * t;
        float flutterY = Mth.cos(time * 8.4F - t * 3.8F + phaseOffset) * 0.075F * t * t;
        float chordScale = (0.76F + 0.48F * Mth.sin(t * Mth.PI * 0.76F)) * (1.0F - 0.34F * t * t);
        float c = baseChord * chordScale;
        float arch = archZ * Mth.sin(t * Mth.PI * 0.82F) + flutter;
        float yLead = oy + curveSweep + flutterY;
        float yTrail = yLead + c;
        float zLead = oz + arch;
        float zTrail = oz + arch + 0.12F * (0.3F + 0.7F * t) - flutter * 0.4F;
        return new PlumeSlice(x, yLead, yTrail, zLead, zTrail, c);
    }

    private static void emitPlumeQuad(VertexConsumer vc, Matrix4f m,
                                      float x0, float y0, float z0, float u0, float v0, float[] c0, float a0,
                                      float x1, float y1, float z1, float u1, float v1, float[] c1, float a1,
                                      float x2, float y2, float z2, float u2, float v2, float[] c2, float a2,
                                      float x3, float y3, float z3, float u3, float v3, float[] c3, float a3,
                                      boolean additive) {
        SiFxBuffers.uvVertex(vc, m, x0, y0, z0, u0, v0, c0[0], c0[1], c0[2], a0, additive);
        SiFxBuffers.uvVertex(vc, m, x1, y1, z1, u1, v1, c1[0], c1[1], c1[2], a1, additive);
        SiFxBuffers.uvVertex(vc, m, x2, y2, z2, u2, v2, c2[0], c2[1], c2[2], a2, additive);
        SiFxBuffers.uvVertex(vc, m, x3, y3, z3, u3, v3, c3[0], c3[1], c3[2], a3, additive);
    }

    /** Draws large 3D cupped ionized shock domes at both palms during high-speed Air-Brake Flare. */
    public static void drawBrakePalms(PoseStack pose, MultiBufferSource buffers, PlayerModel<?> model,
                                      AbstractClientPlayer player, float partial) {
        if (IrisCompat.isShadowPass() || FxBudget.tier(player) == FxLodRules.FAR) return;
        float trans = ManeuverModeClient.transitionOf(player);
        float brake = ManeuverModeClient.brakeOf(player);
        float alpha = PhaseWingRules.brakeRingAlpha(brake) * trans;
        if (alpha <= 0.01F) return;

        float phase = ((player.tickCount + partial) * 0.18F) % 1.0F;
        double mach = ManeuverModeClient.machOf(player);
        float[] tint = LightTrailRules.playerLineColor(mach);
        VertexConsumer vc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.SHOCK_HALO_TEX);

        drawPalmShockDome(pose, vc, model.rightArm, -1, alpha, phase, tint);
        drawPalmShockDome(pose, vc, model.leftArm, 1, alpha, (phase + 0.5F) % 1.0F, tint);
    }

    private static void drawPalmShockDome(PoseStack pose, VertexConsumer vc, ModelPart arm, int side,
                                          float alpha, float phase, float[] tint) {
        pose.pushPose();
        arm.translateAndRotate(pose);
        pose.translate(side * 0.06F, 0.67F, 0.0F);
        Matrix4f m = pose.last().pose();

        drawCuppedShockDish(vc, m, 0.02F, 0.38F, -0.08F, 0.86F, 0.98F, 1.0F, alpha * 0.94F, phase * Mth.TWO_PI);
        float rOuter = 0.36F + 0.58F * phase;
        float yOff = 0.06F + 0.42F * phase;
        float pulseA = alpha * (1.0F - phase) * 0.88F;
        drawCuppedShockDish(vc, m, yOff, rOuter, -0.16F * (1.0F - 0.4F * phase),
            tint[0], tint[1], tint[2], pulseA, -phase * Mth.TWO_PI);

        pose.popPose();
    }

    private static void drawCuppedShockDish(VertexConsumer vc, Matrix4f m, float yCenter, float radius, float cupDepth,
                                            float r, float g, float b, float alpha, float uvRot) {
        if (alpha <= 0.008F) return;
        int segs = 16;
        int rings = 2;
        float cr = Mth.cos(uvRot), sr = Mth.sin(uvRot);
        for (int ring = 0; ring < rings; ring++) {
            float f0 = (float) ring / rings;
            float f1 = (float) (ring + 1) / rings;
            float rad0 = radius * f0, rad1 = radius * f1;
            float y0 = yCenter + cupDepth * f0 * f0;
            float y1 = yCenter + cupDepth * f1 * f1;
            for (int i = 0; i < segs; i++) {
                float a0 = i * Mth.TWO_PI / segs;
                float a1 = (i + 1) * Mth.TWO_PI / segs;
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

                float u00 = 0.5F + 0.47F * f0 * (c0 * cr - s0 * sr);
                float v00 = 0.5F + 0.47F * f0 * (c0 * sr + s0 * cr);
                float u10 = 0.5F + 0.47F * f0 * (c1 * cr - s1 * sr);
                float v10 = 0.5F + 0.47F * f0 * (c1 * sr + s1 * cr);
                float u11 = 0.5F + 0.47F * f1 * (c1 * cr - s1 * sr);
                float v11 = 0.5F + 0.47F * f1 * (c1 * sr + s1 * cr);
                float u01 = 0.5F + 0.47F * f1 * (c0 * cr - s0 * sr);
                float v01 = 0.5F + 0.47F * f1 * (c0 * sr + s0 * cr);

                SiFxBuffers.uvVertex(vc, m, c0 * rad0, y0, s0 * rad0, u00, v00, r, g, b, alpha, true);
                SiFxBuffers.uvVertex(vc, m, c1 * rad0, y0, s1 * rad0, u10, v10, r, g, b, alpha, true);
                SiFxBuffers.uvVertex(vc, m, c1 * rad1, y1, s1 * rad1, u11, v11, r, g, b, alpha, true);
                SiFxBuffers.uvVertex(vc, m, c0 * rad1, y1, s0 * rad1, u01, v01, r, g, b, alpha, true);
            }
        }
    }
}
