// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.ManeuverModeClient;
import com.miophas.singularity_iteration.common.suit.FlightVfxRules;
import com.miophas.singularity_iteration.common.suit.LightTrailRules;
import com.miophas.singularity_iteration.common.suit.PhaseRules;
import com.miophas.singularity_iteration.common.suit.WarpRules;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Volumetric 3D Parabolic Ionized Bow-Shock Envelope &amp; Trailing Turbulent Shock Halos (0.1.11.364).
 *
 * <p>Replaces the legacy untextured flat polygon rings and 12-edge rectangular hitbox wireframe afterimages with:
 * <ul>
 *   <li>A smooth 3D revolution paraboloid mapped to {@link SiRenderTypes#BOW_SHOCK_TEX} with continuous U-periodic
 *       streaming shock striations, zero-alpha feathered apex/tail borders, and view-angle Fresnel softness so front,
 *       rear, and side views all read as volumetric compressed ionized gas.</li>
 *   <li>Soft 3D cupped {@link SiRenderTypes#SHOCK_HALO_TEX} turbulent wake ripples shed into the slipstream.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class WarpFx {
    private WarpFx() {}

    private static final int CONE_SEGMENTS = 28;
    private static final int CONE_SLICES = 7;

    private record ActiveFlyer(Player player, Vec3 centre, Vec3 axis, float gather, float since,
                               double mach, float slip, float bowAlpha, boolean ownFirstPerson, float timeSec) {}

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (!IrisCompat.isFxStage(event) || FcsClientConfig.classicFlightFx()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();

        List<ActiveFlyer> flyers = new ArrayList<>();
        for (Player p : mc.level.players()) {
            if (p.distanceToSqr(cam) > 144 * 144 || !ManeuverModeClient.inManeuver(p)) continue;
            float gather = ManeuverModeClient.warpGather(p, partial);
            float since = ManeuverModeClient.warpSince(p, partial);
            double mach = ManeuverModeClient.machOf(p);
            float slip = ManeuverModeClient.slipBlendOf(p);
            float bowAlpha = FlightVfxRules.bowShockAlpha(gather, since, mach, slip);
            if (bowAlpha <= 0.01F && WarpRules.phase(since) == WarpRules.Phase.NONE) continue;

            Vec3 flow = ManeuverModeClient.flow(p);
            Vec3 axis = flow.lengthSqr() > 1.0E-4 ? flow.normalize() : p.getViewVector(partial);
            Vec3 centre = p.getPosition(partial).add(0, p.getBbHeight() * 0.52, 0).subtract(cam);
            boolean ownFp = (p == mc.player) && firstPerson;
            float timeSec = (p.tickCount + partial) * 0.05F;
            flyers.add(new ActiveFlyer(p, centre, axis, gather, since, mach, slip, bowAlpha, ownFp, timeSec));
        }
        if (flyers.isEmpty()) return;

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f id = new Matrix4f();

        // Pass 1: Translucent ionized vapor/mist parabolic bell (daytime-visible chromatic contrast, zero 0.1 discard)
        VertexConsumer mistVc = SiFxBuffers.texturedMist(buffers, SiRenderTypes.BOW_SHOCK_TEX);
        for (ActiveFlyer f : flyers) {
            if (f.bowAlpha > 0.01F) {
                drawParabolicBowShock(mistVc, id, f, false);
            }
        }
        SiFxBuffers.endTexturedMist(buffers, SiRenderTypes.BOW_SHOCK_TEX);

        // Pass 2: Additive incandescent shock collar & streaming plasma filaments (Bliss HDR bloom calibrated)
        VertexConsumer glowVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.BOW_SHOCK_TEX);
        for (ActiveFlyer f : flyers) {
            if (f.bowAlpha > 0.01F) {
                drawParabolicBowShock(glowVc, id, f, true);
            }
        }
        SiFxBuffers.endTexturedGlow(buffers, SiRenderTypes.BOW_SHOCK_TEX);

        // Pass 3: Soft 3D cupped turbulent shock halos shed into the wake during gather & Phase Breach warp
        boolean anyHalo = false;
        VertexConsumer haloVc = null;
        for (ActiveFlyer f : flyers) {
            if (f.ownFirstPerson) continue;
            if (f.gather > 0.02F) {
                if (haloVc == null) { haloVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.SHOCK_HALO_TEX); anyHalo = true; }
                float rGather = 2.8F * (1.0F - 0.65F * f.gather) + 0.65F;
                drawSoftCuppedHalo(haloVc, id, f.centre.add(f.axis.scale(0.55 - 0.35 * f.gather)), f.axis,
                    rGather, -0.28F, PhaseRules.VIOLET, (0.24F + 0.48F * f.gather), f.timeSec * 1.4F);
            }
            WarpRules.Phase phase = WarpRules.phase(f.since);
            if (phase == WarpRules.Phase.FLASH || phase == WarpRules.Phase.WARP || phase == WarpRules.Phase.DROP) {
                for (int j = 0; j < WarpRules.RIPPLES; j++) {
                    float[] r = WarpRules.ripple(j, f.since);
                    if (r == null || r[2] <= 0.01F) continue;
                    if (haloVc == null) { haloVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.SHOCK_HALO_TEX); anyHalo = true; }
                    float q = 1.0F - r[2];
                    float[] col = f.slip > 0.25F
                        ? PhaseRules.mix(LightTrailRules.SLIPSTREAM_LINE, PhaseRules.VIOLET, q)
                        : PhaseRules.mix(PhaseRules.CYAN, PhaseRules.VIOLET, q);
                    drawSoftCuppedHalo(haloVc, id, f.centre.subtract(f.axis.scale(r[0] * 1.15)), f.axis,
                        r[1] * 0.92F, -0.35F - 0.25F * q, col, r[2] * 0.42F, f.timeSec * (j % 2 == 0 ? 1.1F : -0.9F) + j);
                }
            }
        }
        if (anyHalo) {
            SiFxBuffers.endTexturedGlow(buffers, SiRenderTypes.SHOCK_HALO_TEX);
        }
    }

    /**
     * Draws a 3D parabolic revolution bow-shock envelope around the flyer with Fresnel view-angle softening
     * and scrolling U-periodic shock striations.
     */
    private static void drawParabolicBowShock(VertexConsumer vc, Matrix4f m, ActiveFlyer f, boolean additive) {
        Vec3 tAxis = FxDraw.perp(f.axis).normalize();
        Vec3 bAxis = f.axis.cross(tAxis).normalize();

        // Burst expansion right after crossing Phase Breach
        float burst = (f.since >= 0F && f.since < 24F) ? (1.0F - f.since / 24F) : 0F;
        float coneLen = (2.15F + 1.05F * (1.0F - (1.0F - burst) * (1.0F - burst)) + 0.55F * f.slip)
            * (f.gather > 0.01F && burst == 0F && f.slip < 0.05F ? (0.65F + 0.35F * f.gather) : 1.0F);
        // Nose sits just ahead of the flyer's head/shoulders in cruise pose (pushed forward in 1st person to clear camera)
        Vec3 apex = f.centre.add(f.axis.scale(f.ownFirstPerson ? 1.35 : (0.92 - 0.55 * (1.0F - burst) * (burst > 0 ? 1 : 0))));

        float[] leadCol = LightTrailRules.playerCoreColor(Math.max(f.mach, f.slip > 0.2F ? 2.2 : 1.0));
        float[] bodyCol = f.gather > 0.05F && f.mach < 0.98
            ? PhaseRules.VIOLET
            : LightTrailRules.playerLineColor(Math.max(f.mach, f.slip > 0.2F ? 2.3 : f.mach));
        float[] tailCol = LightTrailRules.playerCurtainColor(Math.max(f.mach, f.slip > 0.2F ? 2.3 : f.mach));

        float baseAlpha = f.bowAlpha * (additive ? 0.42F : 0.28F) * (f.ownFirstPerson ? 0.38F : 1.0F);
        if (baseAlpha <= 0.006F) return;

        float uScroll = f.timeSec * (0.22F + 0.18F * f.slip);

        // Two shells in additive pass (outer Prandtl-Glauert shock front + inner compressed ionized sheath) for true 3D depth!
        int shells = (!additive || f.ownFirstPerson) ? 1 : 2;
        for (int sh = 0; sh < shells; sh++) {
            float radScale = sh == 0 ? 1.0F : 0.80F;
            float shAlpha = baseAlpha * (sh == 0 ? 1.0F : 0.48F);
            float shScroll = sh == 0 ? uScroll : -uScroll * 1.3F;

            for (int r = 0; r < CONE_SLICES; r++) {
                float s0 = (float) r / CONE_SLICES;
                float s1 = (float) (r + 1) / CONE_SLICES;
                // Slightly denser slices near the curved parabolic bow crest
                float zFrac0 = (float) Math.pow(s0, 1.25);
                float zFrac1 = (float) Math.pow(s1, 1.25);

                double z0 = coneLen * zFrac0;
                double z1 = coneLen * zFrac1;
                float rad0 = FlightVfxRules.bowShockRadius(zFrac0, f.mach, 1.0F - burst * 0.35F) * radScale * (f.ownFirstPerson ? 1.45F : 1.0F);
                float rad1 = FlightVfxRules.bowShockRadius(zFrac1, f.mach, 1.0F - burst * 0.35F) * radScale * (f.ownFirstPerson ? 1.45F : 1.0F);

                // Paraboloid slope dr/dz for surface normal calculation -> view-angle Fresnel softness
                double dz = Math.max(0.02, z1 - z0);
                double slope = (rad1 - rad0) / dz;

                float v0 = 0.02F + 0.95F * s0;
                float v1 = 0.02F + 0.95F * s1;
                float[] c0 = s0 < 0.30F ? PhaseRules.mix(leadCol, bodyCol, s0 / 0.30F) : PhaseRules.mix(bodyCol, tailCol, (s0 - 0.30F) / 0.70F);
                float[] c1 = s1 < 0.30F ? PhaseRules.mix(leadCol, bodyCol, s1 / 0.30F) : PhaseRules.mix(bodyCol, tailCol, (s1 - 0.30F) / 0.70F);

                for (int i = 0; i < CONE_SEGMENTS; i++) {
                    double a0 = i * Math.PI * 2.0 / CONE_SEGMENTS;
                    double a1 = (i + 1) * Math.PI * 2.0 / CONE_SEGMENTS;
                    Vec3 radial0 = tAxis.scale(Math.cos(a0)).add(bAxis.scale(Math.sin(a0)));
                    Vec3 radial1 = tAxis.scale(Math.cos(a1)).add(bAxis.scale(Math.sin(a1)));

                    Vec3 p00 = apex.subtract(f.axis.scale(z0)).add(radial0.scale(rad0));
                    Vec3 p10 = apex.subtract(f.axis.scale(z0)).add(radial1.scale(rad0));
                    Vec3 p11 = apex.subtract(f.axis.scale(z1)).add(radial1.scale(rad1));
                    Vec3 p01 = apex.subtract(f.axis.scale(z1)).add(radial0.scale(rad1));

                    // Outward surface normal on revolution paraboloid: normalize(radial + slope * axis)
                    Vec3 n0 = radial0.add(f.axis.scale(slope)).normalize();
                    Vec3 n1 = radial1.add(f.axis.scale(slope)).normalize();

                    float fres00 = viewFresnel(p00, n0, f.axis, f.ownFirstPerson);
                    float fres10 = viewFresnel(p10, n1, f.axis, f.ownFirstPerson);
                    float fres11 = viewFresnel(p11, n1, f.axis, f.ownFirstPerson);
                    float fres01 = viewFresnel(p01, n0, f.axis, f.ownFirstPerson);

                    float u0 = (float) i / CONE_SEGMENTS + shScroll + zFrac0 * 0.12F;
                    float u1 = (float) (i + 1) / CONE_SEGMENTS + shScroll + zFrac0 * 0.12F;
                    float u1b = (float) (i + 1) / CONE_SEGMENTS + shScroll + zFrac1 * 0.12F;
                    float u0b = (float) i / CONE_SEGMENTS + shScroll + zFrac1 * 0.12F;

                    SiFxBuffers.uvVertex(vc, m, (float) p00.x, (float) p00.y, (float) p00.z, u0, v0, c0[0], c0[1], c0[2], shAlpha * fres00, additive);
                    SiFxBuffers.uvVertex(vc, m, (float) p10.x, (float) p10.y, (float) p10.z, u1, v0, c0[0], c0[1], c0[2], shAlpha * fres10, additive);
                    SiFxBuffers.uvVertex(vc, m, (float) p11.x, (float) p11.y, (float) p11.z, u1b, v1, c1[0], c1[1], c1[2], shAlpha * fres11, additive);
                    SiFxBuffers.uvVertex(vc, m, (float) p01.x, (float) p01.y, (float) p01.z, u0b, v1, c1[0], c1[1], c1[2], shAlpha * fres01, additive);
                }
            }
        }
    }

    private static float viewFresnel(Vec3 camRelPos, Vec3 normal, Vec3 flightAxis, boolean ownFirstPerson) {
        double distSq = camRelPos.lengthSqr();
        if (distSq < 1.0E-4) return 0F;
        double dist = Math.sqrt(distSq);
        float nearFade = Mth.clamp((float) ((dist - (ownFirstPerson ? 1.15 : 0.65)) / 1.45), 0F, 1F);
        if (nearFade <= 0.001F) return 0F;
        Vec3 viewDir = camRelPos.scale(1.0 / dist);
        // Prevent 7 axial cone rings from stacking into an over-bright glare disc when viewed straight down the flight axis!
        float coaxial = 1.0F - 0.76F * (float) Math.pow(Math.abs(viewDir.dot(flightAxis)), 2.4);
        return nearFade * coaxial * FlightVfxRules.fresnelSoftness(Math.abs(viewDir.dot(normal)));
    }

    /**
     * Draws a soft 3D cupped turbulent ionized halo mapped to {@link SiRenderTypes#SHOCK_HALO_TEX} (zero hard polygon edge).
     */
    public static void drawSoftCuppedHalo(VertexConsumer vc, Matrix4f m, Vec3 centre, Vec3 axis,
                                          float radius, float cupDepth, float[] rgb, float alpha, float uvRot) {
        if (radius <= 0.05F || alpha <= 0.006F) return;
        Vec3 n = axis.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : axis.normalize();
        Vec3 t = FxDraw.perp(n).normalize();
        Vec3 b = n.cross(t).normalize();

        int segs = 24;
        int rings = 3;
        float cr = Mth.cos(uvRot), sr = Mth.sin(uvRot);
        for (int ring = 0; ring < rings; ring++) {
            float f0 = (float) ring / rings;
            float f1 = (float) (ring + 1) / rings;
            float rad0 = radius * f0, rad1 = radius * f1;
            double zOff0 = cupDepth * f0 * f0;
            double zOff1 = cupDepth * f1 * f1;
            for (int i = 0; i < segs; i++) {
                float a0 = i * Mth.TWO_PI / segs;
                float a1 = (i + 1) * Mth.TWO_PI / segs;
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

                Vec3 d0 = t.scale(c0).add(b.scale(s0));
                Vec3 d1 = t.scale(c1).add(b.scale(s1));

                Vec3 p00 = centre.add(d0.scale(rad0)).add(n.scale(zOff0));
                Vec3 p10 = centre.add(d1.scale(rad0)).add(n.scale(zOff0));
                Vec3 p11 = centre.add(d1.scale(rad1)).add(n.scale(zOff1));
                Vec3 p01 = centre.add(d0.scale(rad1)).add(n.scale(zOff1));

                float u00 = 0.5F + 0.47F * f0 * (c0 * cr - s0 * sr);
                float v00 = 0.5F + 0.47F * f0 * (c0 * sr + s0 * cr);
                float u10 = 0.5F + 0.47F * f0 * (c1 * cr - s1 * sr);
                float v10 = 0.5F + 0.47F * f0 * (c1 * sr + s1 * cr);
                float u11 = 0.5F + 0.47F * f1 * (c1 * cr - s1 * sr);
                float v11 = 0.5F + 0.47F * f1 * (c1 * sr + s1 * cr);
                float u01 = 0.5F + 0.47F * f1 * (c0 * cr - s0 * sr);
                float v01 = 0.5F + 0.47F * f1 * (c0 * sr + s0 * cr);

                SiFxBuffers.uvVertex(vc, m, (float) p00.x, (float) p00.y, (float) p00.z, u00, v00, rgb[0], rgb[1], rgb[2], alpha, true);
                SiFxBuffers.uvVertex(vc, m, (float) p10.x, (float) p10.y, (float) p10.z, u10, v10, rgb[0], rgb[1], rgb[2], alpha, true);
                SiFxBuffers.uvVertex(vc, m, (float) p11.x, (float) p11.y, (float) p11.z, u11, v11, rgb[0], rgb[1], rgb[2], alpha, true);
                SiFxBuffers.uvVertex(vc, m, (float) p01.x, (float) p01.y, (float) p01.z, u01, v01, rgb[0], rgb[1], rgb[2], alpha, true);
            }
        }
    }
}
