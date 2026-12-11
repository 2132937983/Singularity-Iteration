// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.suit.FlightVfxRules;
import com.miophas.singularity_iteration.common.suit.LightTrailRules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Stage 2..4 Heavy Armored Core VI / Anthem Style Dorsal Propulsion FX:
 * <ul>
 *   <li><b>Anamorphic Cross-Star Ignition &amp; Breach Flare</b> ({@link SiRenderTypes#STAR_FLARE_TEX}): dramatic
 *       Trigger/AC6 cross-star glint exploding across the dorsal ports on Boost ignition, Phase Breach, and Metric
 *       Slipstream overdrive.</li>
 *   <li><b>Heavy Mach-Diamond Plasma Thruster Lances</b> ({@link SiRenderTypes#MACH_JET_TEX}): 2.5 to 5.4 block long
 *       3D crossed plasma exhaust lances with high-frequency pulsing shock-diamond nodes.</li>
 *   <li><b>Singularity Black-Core Jet Inversion</b>: in Stage 4 Metric Slipstream, carves a pitch-black event-horizon
 *       needle right down the center of each roaring magenta-white thruster lance.</li>
 * </ul>
 */
public final class MachThrusterFx {
    private MachThrusterFx() {}

    public static void draw(PoseStack pose, MultiBufferSource buffers, PlayerModel<?> model,
                            AbstractClientPlayer player, float partial) {
        if (IrisCompat.isShadowPass() || FxBudget.tier(player) == FxLodRules.FAR) return;
        // Graviton Bulwark Core flies via pure reactionless gravity-field rings (no dorsal jet exhaust)
        if (FrameCores.core(player.getItemBySlot(EquipmentSlot.CHEST)) == FrameCore.GRAVITON) return;

        float trans = ManeuverModeClient.transitionOf(player);
        if (trans <= 0.01F) return;
        float thr = ManeuverModeClient.throttleOf(player, partial);
        float slip = ManeuverModeClient.slipBlendOf(player);
        float kick = ManeuverModeClient.boostKick(player);
        double mach = ManeuverModeClient.machOf(player);
        float brake = ManeuverModeClient.brakeOf(player);

        float lanceLen = FlightVfxRules.machLanceLength(thr, mach, kick, slip) * trans * (1.0F - 0.65F * brake);
        if (lanceLen <= 0.12F && kick <= 0.02F) return;

        float timeSec = (player.tickCount + partial) * 0.05F;
        // High-frequency 28 Hz thruster pulsation
        float pulse = 1.0F + 0.085F * Mth.sin(timeSec * 175.0F) + 0.05F * Mth.cos(timeSec * 113.0F);
        float effLen = lanceLen * pulse;
        float halfW = (0.19F + 0.14F * thr + 0.09F * slip + 0.10F * kick) * (0.94F + 0.06F * pulse);

        float[] lineCol = LightTrailRules.playerLineColor(Math.max(mach, slip > 0.2F ? 2.4 : mach));
        float[] coreCol = LightTrailRules.playerCoreColor(Math.max(mach, slip > 0.2F ? 2.4 : mach));
        float[] veilCol = LightTrailRules.playerCurtainColor(Math.max(mach, slip > 0.2F ? 2.4 : mach));
        float alpha = Mth.clamp((0.35F + 0.65F * Math.max(thr, slip)) * trans, 0F, 1F);

        pose.pushPose();
        model.body.translateAndRotate(pose);

        // Pass 1: Translucent outer plasma exhaust sheath (rich chromatic saturation against bright daytime sky)
        if (effLen > 0.12F) {
            VertexConsumer mistVc = SiFxBuffers.texturedMist(buffers, SiRenderTypes.MACH_JET_TEX);
            emitBothLances(pose, mistVc, effLen * 1.08F, halfW * 1.45F, veilCol, lineCol, alpha * 0.68F, false);
            if (buffers instanceof MultiBufferSource.BufferSource bs) {
                SiFxBuffers.endTexturedMist(bs, SiRenderTypes.MACH_JET_TEX);
            }

            // Pass 2: Additive incandescent Mach-Diamond plasma jet column (5 standing shock diamonds!)
            VertexConsumer glowVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.MACH_JET_TEX);
            emitBothLances(pose, glowVc, effLen, halfW, lineCol, coreCol, Math.min(1.0F, alpha * 0.96F), true);
            // Tight white-hot inner diamond spine
            emitBothLances(pose, glowVc, effLen * 0.76F, halfW * 0.52F, coreCol, new float[]{1F, 1F, 1F}, Math.min(1.0F, alpha), true);
            if (buffers instanceof MultiBufferSource.BufferSource bs) {
                SiFxBuffers.endTexturedGlow(bs, SiRenderTypes.MACH_JET_TEX);
            }
        }

        // Pass 3: Stage 4 Metric Slipstream -> Pitch-Black Singularity Void Core carved ON TOP of the roaring jet!
        float voidStr = FlightVfxRules.singularityVoidStrength(slip) * trans;
        if (voidStr > 0.02F && effLen > 0.25F) {
            VertexConsumer voidVc = SiFxBuffers.texturedMist(buffers, SiRenderTypes.SINGULARITY_RIFT_TEX);
            float[] abyss = {0.002F, 0.0F, 0.008F};
            emitBothVoidCores(pose, voidVc, effLen * 0.86F, halfW * 0.54F, timeSec, abyss, Math.min(0.99F, voidStr * 0.98F));
            if (buffers instanceof MultiBufferSource.BufferSource bs) {
                SiFxBuffers.endTexturedMist(bs, SiRenderTypes.SINGULARITY_RIFT_TEX);
            }
        }

        // Pass 4: AC6 / Trigger Anamorphic Cross-Star Nozzle Flare (explodes huge on Boost kick, Breach, & Slipstream!)
        float sinceBreach = ManeuverModeClient.warpSince(player, partial);
        float breachFlash = (sinceBreach >= 0F && sinceBreach < 12F) ? (1.0F - sinceBreach / 12F) : 0F;
        float starPower = Math.max(Math.max(kick, breachFlash * 1.25F), 0.28F * thr + 0.52F * slip) * trans;
        if (starPower > 0.05F) {
            VertexConsumer flareVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.STAR_FLARE_TEX);
            float starW = (0.55F + 1.85F * Math.max(kick, breachFlash) + 0.75F * slip) * pulse;
            float starH = starW * 0.48F;
            float[] starCol = slip > 0.25F ? new float[]{1.0F, 0.72F, 0.96F} : new float[]{0.82F, 0.97F, 1.0F};
            float starA = Mth.clamp(0.45F + 0.55F * starPower, 0F, 1F);
            for (int side : new int[]{-1, 1}) {
                pose.pushPose();
                pose.translate(side * 0.16F, 0.22F, 0.24F);
                Matrix4f m = pose.last().pose();
                // Dorsal-facing anamorphic star + orthogonal aft-facing star so both rear & side views catch the cross-flash!
                emitFlareQuadXY(flareVc, m, starW, starH, starCol, starA);
                emitFlareQuadXZ(flareVc, m, starW * 0.85F, starH * 1.15F, starCol, starA * 0.92F);
                pose.popPose();
            }
        }

        pose.popPose();
    }

    private static void emitBothLances(PoseStack pose, VertexConsumer vc, float len, float halfW,
                                       float[] tailCol, float[] headCol, float alpha, boolean additive) {
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            // Dorsal pod port: shoots aft (+Y in torso space) with slight dorsal & outward cant
            pose.translate(side * 0.16F, 0.22F, 0.23F);
            pose.mulPose(new Quaternionf().rotateX(0.11F).rotateZ(side * -0.05F));
            Matrix4f m = pose.last().pose();

            // Orthogonal crossed 3D quads (+X/-X plane and +Z/-Z plane) so the Mach diamonds are 3D from every angle!
            emitLanceQuad(vc, m, halfW, 0F, len, headCol, tailCol, alpha, additive);
            emitLanceQuad(vc, m, 0F, halfW, len, headCol, tailCol, alpha * 0.92F, additive);
            pose.popPose();
        }
    }

    private static void emitBothVoidCores(PoseStack pose, VertexConsumer vc, float len, float halfW,
                                          float timeSec, float[] abyss, float alpha) {
        float u0 = -timeSec * 3.8F;
        float u1 = u0 + len * 0.65F;
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(side * 0.16F, 0.24F, 0.23F);
            pose.mulPose(new Quaternionf().rotateX(0.11F).rotateZ(side * -0.05F));
            Matrix4f m = pose.last().pose();
            emitVoidQuad(vc, m, halfW, 0F, len, u0, u1, abyss, alpha);
            emitVoidQuad(vc, m, 0F, halfW, len, u0 + 0.35F, u1 + 0.35F, abyss, alpha);
            pose.popPose();
        }
    }

    private static void emitLanceQuad(VertexConsumer vc, Matrix4f m, float rx, float rz, float len,
                                      float[] headCol, float[] tailCol, float a, boolean additive) {
        SiFxBuffers.uvVertex(vc, m, -rx, 0F, -rz, 0.02F, 0.02F, headCol[0], headCol[1], headCol[2], a, additive);
        SiFxBuffers.uvVertex(vc, m, -rx * 1.25F, len, -rz * 1.25F, 0.98F, 0.02F, tailCol[0], tailCol[1], tailCol[2], a * 0.85F, additive);
        SiFxBuffers.uvVertex(vc, m, rx * 1.25F, len, rz * 1.25F, 0.98F, 0.98F, tailCol[0], tailCol[1], tailCol[2], a * 0.85F, additive);
        SiFxBuffers.uvVertex(vc, m, rx, 0F, rz, 0.02F, 0.98F, headCol[0], headCol[1], headCol[2], a, additive);
    }

    private static void emitVoidQuad(VertexConsumer vc, Matrix4f m, float rx, float rz, float len,
                                     float u0, float u1, float[] col, float a) {
        SiFxBuffers.uvVertex(vc, m, -rx, 0F, -rz, u0, 0.02F, col[0], col[1], col[2], a, false);
        SiFxBuffers.uvVertex(vc, m, -rx * 0.55F, len, -rz * 0.55F, u1, 0.02F, col[0], col[1], col[2], 0F, false);
        SiFxBuffers.uvVertex(vc, m, rx * 0.55F, len, rz * 0.55F, u1, 0.98F, col[0], col[1], col[2], 0F, false);
        SiFxBuffers.uvVertex(vc, m, rx, 0F, rz, u0, 0.98F, col[0], col[1], col[2], a, false);
    }

    private static void emitFlareQuadXY(VertexConsumer vc, Matrix4f m, float hw, float hh, float[] c, float a) {
        SiFxBuffers.uvVertex(vc, m, -hw, -hh, 0F, 0.02F, 0.02F, c[0], c[1], c[2], a, true);
        SiFxBuffers.uvVertex(vc, m, hw, -hh, 0F, 0.98F, 0.02F, c[0], c[1], c[2], a, true);
        SiFxBuffers.uvVertex(vc, m, hw, hh, 0F, 0.98F, 0.98F, c[0], c[1], c[2], a, true);
        SiFxBuffers.uvVertex(vc, m, -hw, hh, 0F, 0.02F, 0.98F, c[0], c[1], c[2], a, true);
    }

    private static void emitFlareQuadXZ(VertexConsumer vc, Matrix4f m, float hw, float hz, float[] c, float a) {
        SiFxBuffers.uvVertex(vc, m, -hw, 0.04F, -hz, 0.02F, 0.02F, c[0], c[1], c[2], a, true);
        SiFxBuffers.uvVertex(vc, m, hw, 0.04F, -hz, 0.98F, 0.02F, c[0], c[1], c[2], a, true);
        SiFxBuffers.uvVertex(vc, m, hw, 0.04F, hz, 0.98F, 0.98F, c[0], c[1], c[2], a, true);
        SiFxBuffers.uvVertex(vc, m, -hw, 0.04F, hz, 0.02F, 0.98F, c[0], c[1], c[2], a, true);
    }
}
