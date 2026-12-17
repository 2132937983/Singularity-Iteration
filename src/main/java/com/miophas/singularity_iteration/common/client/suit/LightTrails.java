// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.suit.FlightVfxRules;
import com.miophas.singularity_iteration.common.suit.LightTrail;
import com.miophas.singularity_iteration.common.suit.LightTrailRules;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.QuantumNozzles;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import com.miophas.singularity_iteration.common.client.armory.WingmanFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanHeat;

/**
 * 4-Stage Escalating Flight Wake &amp; Stage 4 "Singularity Event-Horizon Spacetime Rift" ({@code 黑芯亮边 · 撕裂虚空}):
 * <ul>
 *   <li><b>Stage 2..3</b>: 2.1 s (42-tick) volumetric plasma streams + 10-block outer Wing-of-Light tip vortex ribbons.</li>
 *   <li><b>Stage 4 Metric Slipstream (634 km/h)</b>: tears open a monumental 60-meter Centerline Spacetime Rift across
 *       the sky — blazing Doppler-magenta &amp; white-hot accretion lips carved down the center by a jagged pitch-black
 *       Event Horizon Void Core ({@link SiRenderTypes#SINGULARITY_RIFT_TEX}) and crackling 3D spatial fracture lightning!</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class LightTrails {
    private LightTrails() {}

    private static final class Flyer {
        final boolean wingman;
        final LightTrail[] sides;
        final LightTrail[] vortices;
        final LightTrail singularitySpine;
        float[] lineColor = LightTrailRules.CYAN_LINE;
        float[] curtainColor = LightTrailRules.CYAN_CURTAIN;
        float[] coreColor = LightTrailRules.CYAN_CORE;
        float mach;
        float slipBlend;
        double seen;

        Flyer(boolean wingman) {
            this.wingman = wingman;
            float wakeAge = wingman ? FlightVfxRules.WINGMAN_WAKE_AGE_TICKS : FlightVfxRules.PLAYER_WAKE_AGE_TICKS;
            this.sides = new LightTrail[]{new LightTrail(wakeAge), new LightTrail(wakeAge)};
            this.vortices = wingman
                ? new LightTrail[0]
                : new LightTrail[]{new LightTrail(FlightVfxRules.VORTEX_AGE_TICKS), new LightTrail(FlightVfxRules.VORTEX_AGE_TICKS)};
            this.singularitySpine = wingman ? null : new LightTrail(FlightVfxRules.PLAYER_WAKE_AGE_TICKS);
        }
    }

    private static final Int2ObjectOpenHashMap<Flyer> FLYERS = new Int2ObjectOpenHashMap<>();
    private static ClientLevel lastLevel;

    private static Flyer flyer(int id, boolean wingman) {
        return FLYERS.computeIfAbsent(id, k -> new Flyer(wingman));
    }

    public static void samplePlayer(PoseStack pose, HumanoidModel<?> model, Player player, float partial) {
        if (FxBudget.tier(player) == FxLodRules.FAR) return;
        double[] sum = new double[6];
        int[] count = new int[2];
        for (QuantumNozzles.Nozzle n : NozzleDraw.worn(player, partial)) {
            if (n.kind() != QuantumNozzles.Kind.MAIN || n.part() != QuantumNozzles.Part.BODY || !NozzleDraw.push(pose, model, n)) continue;
            Vector3f at = pose.last().pose().transformPosition(0, 0, 0, new Vector3f());
            pose.popPose();
            int side = n.x() < 0 ? 0 : 1;
            sum[side * 3] += at.x;
            sum[side * 3 + 1] += at.y;
            sum[side * 3 + 2] += at.z;
            count[side]++;
        }
        if (count[0] + count[1] == 0) return;
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 chest = player.getPosition(partial).add(0, 1, 0);
        double time = player.level().getGameTime() + partial;
        double mach = ManeuverModeClient.machOf(player);
        float slip = ManeuverModeClient.slipBlendOf(player);
        double effMach = Math.max(mach, slip > 0.25F ? 2.45 : mach);
        float level = LightTrailRules.level(effMach);
        Flyer f = null;
        Vec3[] nozzleWorlds = new Vec3[2];
        for (int side = 0; side < 2; side++) {
            if (count[side] == 0) continue;
            Vec3 world = new Vec3(sum[side * 3] / count[side], sum[side * 3 + 1] / count[side], sum[side * 3 + 2] / count[side]).add(cam);
            if (world.distanceToSqr(chest) > 9) return;
            nozzleWorlds[side] = world;
            if (f == null) {
                f = flyer(player.getId(), false);
                f.lineColor = LightTrailRules.playerLineColor(effMach);
                f.curtainColor = LightTrailRules.playerCurtainColor(effMach);
                f.coreColor = LightTrailRules.playerCoreColor(effMach);
                f.mach = (float) effMach;
                f.slipBlend = slip;
            }
            f.sides[side].sample(time, world, level);
            f.seen = time;
        }

        if (f != null && f.singularitySpine != null) {
            Vec3 centerPort = (nozzleWorlds[0] != null && nozzleWorlds[1] != null)
                ? nozzleWorlds[0].add(nozzleWorlds[1]).scale(0.5)
                : (nozzleWorlds[0] != null ? nozzleWorlds[0] : nozzleWorlds[1]);
            if (centerPort != null) {
                f.singularitySpine.sample(time, centerPort, FlightVfxRules.singularityVoidStrength(slip));
            }
        }

        // Sample outer 10-block Giant Wing-of-Light tips (or shoulder ports before breach) for sweeping vortex streamers!
        if (f != null && f.vortices.length == 2) {
            float giantWing = ManeuverModeClient.giantWingOf(player) * ManeuverModeClient.transitionOf(player);
            float vLevel = FlightVfxRules.vortexLevel(effMach, ManeuverModeClient.turnSpeedOf(player), slip);
            float span = giantWing > 0.05F ? (4.45F * (0.35F + 0.65F * giantWing)) : 0.46F;
            float aftY = giantWing > 0.05F ? (1.10F * giantWing) : 0.14F;
            float archZ = giantWing > 0.05F ? (0.26F + 0.65F * giantWing) : 0.24F;
            pose.pushPose();
            model.body.translateAndRotate(pose);
            Matrix4f bodyMat = pose.last().pose();
            for (int side = 0; side < 2; side++) {
                float sx = (side == 0 ? -1F : 1F) * (0.22F + span);
                Vector3f tipRel = bodyMat.transformPosition(sx, aftY, archZ, new Vector3f());
                Vec3 tipWorld = new Vec3(tipRel.x, tipRel.y, tipRel.z).add(cam);
                f.vortices[side].sample(time, tipWorld, vLevel);
            }
            pose.popPose();
        }
    }

    private static void sampleWingmen(Minecraft mc, float partial, double time) {
        if (!FcsClientConfig.wingmanFx() || mc.level == null || mc.player == null) return;
        for (WingmanEntity w : WingmanFx.near(mc)) {
            if (!w.isAlive() || w.landed() || FxBudget.tier(w) == FxLodRules.FAR) continue;
            double speed = w.position().subtract(w.xo, w.yo, w.zo).length();
            double mach = ManeuverMode.mach(speed);
            float level = LightTrailRules.wingmanLevel(mach);
            if (level > 0) level = Math.min(1F, level * WingmanHeat.glow(w));
            Flyer f = FLYERS.get(w.getId());
            if (level <= 0 && f == null) continue;
            double yaw = Math.toRadians(Mth.lerp(partial, w.yBodyRotO, w.yBodyRot));
            Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)), ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            double pitch = Math.toRadians(w.lean(partial)[0]);
            Vec3 bodyUp = ahead.scale(Math.sin(pitch)).add(0, Math.cos(pitch), 0);
            Vec3 back = ahead.scale(-Math.cos(pitch)).add(0, Math.sin(pitch), 0);
            Vec3 base = w.getPosition(partial).add(0, 0.9, 0).add(bodyUp.scale(LightTrailRules.WINGMAN_UP)).add(back.scale(LightTrailRules.WINGMAN_BACK));
            if (f == null) f = flyer(w.getId(), true);
            boolean living = SuitModules.hasLivingLining(w.getItemBySlot(EquipmentSlot.CHEST));
            f.lineColor = LightTrailRules.wingmanLineColor(w.mode(), living);
            f.curtainColor = LightTrailRules.wingmanCurtainColor(w.mode(), living);
            f.coreColor = LightTrailRules.wingmanCoreColor(w.mode(), living);
            f.mach = (float) mach;
            for (int side = 0; side < 2; side++) {
                f.sides[side].sample(time, base.add(right.scale(LightTrailRules.WINGMAN_SIDE * (side == 0 ? 1 : -1))), level);
            }
            f.seen = time;
        }
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (!IrisCompat.isFxStage(event)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevel) { FLYERS.clear(); lastLevel = mc.level; }
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = mc.level.getGameTime() + partial;
        float timeSec = (float) (now * 0.05);
        long boltTickSeed = mc.level.getGameTime() / 2L;
        sampleWingmen(mc, partial, now);
        if (FLYERS.isEmpty()) return;

        FLYERS.values().removeIf(f -> now - f.seen > FlightVfxRules.PLAYER_WAKE_AGE_TICKS + 14.0);
        if (FLYERS.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        Matrix4f m = pose.last().pose();

        List<BuiltStream> wakes = new ArrayList<>();
        List<BuiltStream> vortices = new ArrayList<>();
        List<BuiltStream> singularityRifts = new ArrayList<>();
        for (Flyer f : FLYERS.values()) {
            float widthScale = f.wingman ? 0.58F : 1.18F;
            float voidSuppress = f.wingman ? 0F : FlightVfxRules.singularityVoidStrength(f.slipBlend);
            for (LightTrail t : f.sides) {
                BuiltStream built = build(t.path(), t.maxAgeTicks(), now, cam, f.lineColor, f.curtainColor, f.coreColor,
                    f.mach, widthScale, 1.0F - 0.72F * voidSuppress);
                if (built != null) wakes.add(built);
            }
            for (LightTrail vt : f.vortices) {
                BuiltStream built = build(vt.path(), vt.maxAgeTicks(), now, cam, f.lineColor, f.curtainColor, f.coreColor,
                    f.mach, 0.46F, 1.0F);
                if (built != null) vortices.add(built);
            }
            if (f.singularitySpine != null) {
                BuiltStream rift = build(f.singularitySpine.path(), f.singularitySpine.maxAgeTicks(), now, cam,
                    LightTrailRules.SLIPSTREAM_LINE, LightTrailRules.VIOLET_CURTAIN, new float[]{1.0F, 0.96F, 1.0F},
                    2.6F, 1.0F, 1.0F);
                if (rift != null) singularityRifts.add(rift);
            }
        }

        if (!wakes.isEmpty() || !vortices.isEmpty() || !singularityRifts.isEmpty()) {
            // Pass 1: Translucent outer atmospheric plasma shroud
            VertexConsumer mistVc = SiFxBuffers.texturedMist(buffers, SiRenderTypes.PLASMA_STREAM_TEX);
            for (BuiltStream s : wakes) drawVolumetricMistStream(mistVc, m, s, timeSec);
            for (BuiltStream v : vortices) drawVortexStream(mistVc, m, v, timeSec, false);
            for (BuiltStream r : singularityRifts) drawSingularityOuterShroud(mistVc, m, r, timeSec);
            SiFxBuffers.endTexturedMist(buffers, SiRenderTypes.PLASMA_STREAM_TEX);

            // Pass 2: Blazing additive plasma filaments + Searing White/Magenta Accretion Horizon Lips!
            VertexConsumer glowVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.PLASMA_STREAM_TEX);
            for (BuiltStream s : wakes) drawVolumetricCoreStream(glowVc, m, s, timeSec);
            for (BuiltStream v : vortices) drawVortexStream(glowVc, m, v, timeSec, true);
            for (BuiltStream r : singularityRifts) drawSingularityAccretionCorona(glowVc, m, r, timeSec);
            SiFxBuffers.endTexturedGlow(buffers, SiRenderTypes.PLASMA_STREAM_TEX);

            // Pass 3 (Drawn AFTER additive corona!): Pitch-Black Jagged Event Horizon Void Core ("黑芯亮边 · 撕裂虚空")!
            if (!singularityRifts.isEmpty()) {
                VertexConsumer voidVc = SiFxBuffers.texturedMist(buffers, SiRenderTypes.SINGULARITY_RIFT_TEX);
                for (BuiltStream r : singularityRifts) {
                    drawSingularityBlackVoidCore(voidVc, m, r, timeSec);
                }
                SiFxBuffers.endTexturedMist(buffers, SiRenderTypes.SINGULARITY_RIFT_TEX);

                // Pass 4: Crackling soft-textured 3D Spatial Fracture Lightning snapping across the pitch-black rift!
                VertexConsumer arcVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.PLASMA_STREAM_TEX);
                for (BuiltStream r : singularityRifts) {
                    drawSpatialFractureLightning(arcVc, m, r, boltTickSeed, timeSec);
                }
                SiFxBuffers.endTexturedGlow(buffers, SiRenderTypes.PLASMA_STREAM_TEX);
            }
        }
        pose.popPose();
    }

    private record BuiltStream(Vec3[] p, Vec3[] camSide, Vec3[] orthoSide, float[] levelNear, float[] age, float[] arcDist,
                               float[] lineColor, float[] mistColor, float[] coreColor, float mach, float widthScale, float coreScale) {}

    private static BuiltStream build(double[][] path, float maxAge, double now, Vec3 cam,
                                     float[] lineColor, float[] mistColor, float[] coreColor,
                                     float mach, float widthScale, float coreScale) {
        int n = path.length;
        if (n < 2) return null;
        int sub = LightTrailRules.SUBDIVISIONS;
        int max = (n - 1) * sub + 1;
        Vec3[] p = new Vec3[max];
        float[] levelNear = new float[max];
        float[] age = new float[max];
        int k = 0;
        boolean any = false;
        for (int i = 0; i < n - 1 && k < max; i++) {
            double[] a = path[Math.max(0, i - 1)], b = path[i], c = path[i + 1], d = path[Math.min(n - 1, i + 2)];
            for (int s = 0; s < sub; s++) {
                double u = s / (double) sub;
                k = addSamplePoint(p, levelNear, age, k, spline(a, b, c, d, u),
                    b[3] + (c[3] - b[3]) * u, b[4] + (c[4] - b[4]) * u, maxAge, now, cam);
                if (levelNear[k - 1] * FlightVfxRules.wakeMistAlpha(age[k - 1]) > 0.006F) any = true;
                if (age[k - 1] >= 1F) break;
            }
            if (k > 0 && age[k - 1] >= 1F) break;
        }
        if (k > 0 && age[k - 1] < 1F) {
            double[] last = path[n - 1];
            k = addSamplePoint(p, levelNear, age, k, new Vec3(last[0], last[1], last[2]), last[3], last[4], maxAge, now, cam);
        }
        if (!any || k < 2) return null;

        Vec3[] camSide = new Vec3[k];
        Vec3[] orthoSide = new Vec3[k];
        float[] arcDist = new float[k];
        arcDist[0] = 0F;
        for (int i = 0; i < k; i++) {
            if (i > 0) arcDist[i] = arcDist[i - 1] + (float) p[i].distanceTo(p[i - 1]);
            Vec3 tangent = p[Math.min(k - 1, i + 1)].subtract(p[Math.max(0, i - 1)]);
            Vec3 tUnit = tangent.lengthSqr() < 1.0E-12 ? new Vec3(0, 0, 1) : tangent.normalize();
            Vec3 s = tUnit.cross(p[i].scale(-1));
            camSide[i] = s.lengthSqr() < 1.0E-12 ? new Vec3(1, 0, 0) : s.normalize();
            Vec3 ortho = tUnit.cross(camSide[i]);
            orthoSide[i] = ortho.lengthSqr() < 1.0E-12 ? new Vec3(0, 1, 0) : ortho.normalize();
        }
        return new BuiltStream(
            Arrays.copyOf(p, k), camSide, orthoSide,
            Arrays.copyOf(levelNear, k), Arrays.copyOf(age, k), arcDist,
            lineColor, mistColor, coreColor, mach, widthScale, coreScale
        );
    }

    private static int addSamplePoint(Vec3[] p, float[] levelNear, float[] age, int k,
                                      Vec3 worldAt, double sampleTime, double level,
                                      float maxAge, double now, Vec3 cam) {
        float normAge = (float) Mth.clamp((now - sampleTime) / maxAge, 0.0, 1.0);
        Vec3 rel = worldAt.subtract(cam);
        p[k] = rel;
        age[k] = normAge;
        float chaseNear = Mth.clamp((float) ((rel.length() - 0.55) / 1.35), 0F, 1F);
        levelNear[k] = (float) level * chaseNear;
        return k + 1;
    }

    private static Vec3 spline(double[] a, double[] b, double[] c, double[] d, double u) {
        double u2 = u * u, u3 = u2 * u;
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) {
            out[i] = 0.5 * (2 * b[i] + (c[i] - a[i]) * u
                + (2 * a[i] - 5 * b[i] + 4 * c[i] - d[i]) * u2
                + (-a[i] + 3 * b[i] - 3 * c[i] + d[i]) * u3);
        }
        return new Vec3(out[0], out[1], out[2]);
    }

    private static void drawVolumetricMistStream(VertexConsumer vc, Matrix4f m, BuiltStream s, float timeSec) {
        float uScroll = -timeSec * 1.85F;
        for (int i = 0; i + 1 < s.p.length; i++) {
            float a0 = s.levelNear[i] * FlightVfxRules.wakeMistAlpha(s.age[i]) * 0.66F;
            float a1 = s.levelNear[i + 1] * FlightVfxRules.wakeMistAlpha(s.age[i + 1]) * 0.66F;
            if (a0 <= 0.004F && a1 <= 0.004F) continue;

            float w0 = FlightVfxRules.wakeMistHalfWidth(s.age[i], s.mach) * s.widthScale;
            float w1 = FlightVfxRules.wakeMistHalfWidth(s.age[i + 1], s.mach) * s.widthScale;
            float u0 = s.arcDist[i] * 0.34F + uScroll;
            float u1 = s.arcDist[i + 1] * 0.34F + uScroll;

            float[] c0 = blend(s.lineColor, s.mistColor, Mth.clamp(s.age[i] * 1.25F, 0F, 1F));
            float[] c1 = blend(s.lineColor, s.mistColor, Mth.clamp(s.age[i + 1] * 1.25F, 0F, 1F));

            emitRibbonSegment(vc, m, s.p[i], s.p[i + 1], s.camSide[i], s.camSide[i + 1], w0, w1, u0, u1, c0, c1, a0, a1, false);
            emitRibbonSegment(vc, m, s.p[i], s.p[i + 1], s.orthoSide[i], s.orthoSide[i + 1], w0 * 0.86F, w1 * 0.86F,
                u0 + 0.37F, u1 + 0.37F, c0, c1, a0 * 0.68F, a1 * 0.68F, false);
        }
    }

    private static void drawVolumetricCoreStream(VertexConsumer vc, Matrix4f m, BuiltStream s, float timeSec) {
        float uScrollFast = -timeSec * 3.10F;
        for (int i = 0; i + 1 < s.p.length; i++) {
            float glowA0 = s.levelNear[i] * FlightVfxRules.wakeMistAlpha(s.age[i]) * 0.78F;
            float glowA1 = s.levelNear[i + 1] * FlightVfxRules.wakeMistAlpha(s.age[i + 1]) * 0.78F;
            if (glowA0 > 0.004F || glowA1 > 0.004F) {
                float gw0 = FlightVfxRules.wakeMistHalfWidth(s.age[i], s.mach) * 0.60F * s.widthScale;
                float gw1 = FlightVfxRules.wakeMistHalfWidth(s.age[i + 1], s.mach) * 0.60F * s.widthScale;
                float u0 = s.arcDist[i] * 0.46F + uScrollFast;
                float u1 = s.arcDist[i + 1] * 0.46F + uScrollFast;
                emitRibbonSegment(vc, m, s.p[i], s.p[i + 1], s.camSide[i], s.camSide[i + 1],
                    gw0, gw1, u0, u1, s.lineColor, s.lineColor, glowA0, glowA1, true);
                emitRibbonSegment(vc, m, s.p[i], s.p[i + 1], s.orthoSide[i], s.orthoSide[i + 1],
                    gw0 * 0.82F, gw1 * 0.82F, u0 + 0.5F, u1 + 0.5F, s.lineColor, s.lineColor, glowA0 * 0.55F, glowA1 * 0.55F, true);
            }

            float coreA0 = s.levelNear[i] * FlightVfxRules.wakeCoreAlpha(s.age[i]) * 0.94F * s.coreScale;
            float coreA1 = s.levelNear[i + 1] * FlightVfxRules.wakeCoreAlpha(s.age[i + 1]) * 0.94F * s.coreScale;
            if (coreA0 > 0.005F || coreA1 > 0.005F) {
                float cw0 = FlightVfxRules.wakeCoreHalfWidth(s.age[i], s.mach) * 2.3F * s.widthScale;
                float cw1 = FlightVfxRules.wakeCoreHalfWidth(s.age[i + 1], s.mach) * 2.3F * s.widthScale;
                float u0 = s.arcDist[i] * 0.72F + uScrollFast * 1.25F;
                float u1 = s.arcDist[i + 1] * 0.72F + uScrollFast * 1.25F;
                emitRibbonSegment(vc, m, s.p[i], s.p[i + 1], s.camSide[i], s.camSide[i + 1],
                    cw0, cw1, u0, u1, s.coreColor, s.coreColor, coreA0, coreA1, true);
            }
        }
    }

    private static float riftWidth(float age) {
        float billow = (float) Math.sin(Math.min(1.0, Math.pow(age, 0.50)) * Math.PI * 0.92);
        return 0.52F + 1.48F * billow;
    }

    private static void drawSingularityOuterShroud(VertexConsumer vc, Matrix4f m, BuiltStream r, float timeSec) {
        float uScroll = -timeSec * 2.2F;
        float[] deepCosmicViolet = {0.30F, 0.04F, 0.46F};
        for (int i = 0; i + 1 < r.p.length; i++) {
            float a0 = Mth.clamp(r.levelNear[i] * FlightVfxRules.wakeMistAlpha(r.age[i]) * 0.92F, 0F, 0.92F);
            float a1 = Mth.clamp(r.levelNear[i + 1] * FlightVfxRules.wakeMistAlpha(r.age[i + 1]) * 0.92F, 0F, 0.92F);
            if (a0 <= 0.005F && a1 <= 0.005F) continue;
            float w0 = riftWidth(r.age[i]) * 1.42F, w1 = riftWidth(r.age[i + 1]) * 1.42F;
            float u0 = r.arcDist[i] * 0.24F + uScroll, u1 = r.arcDist[i + 1] * 0.24F + uScroll;
            emitRibbonSegment(vc, m, r.p[i], r.p[i + 1], r.camSide[i], r.camSide[i + 1], w0, w1, u0, u1,
                deepCosmicViolet, deepCosmicViolet, a0, a1, false);
            emitRibbonSegment(vc, m, r.p[i], r.p[i + 1], r.orthoSide[i], r.orthoSide[i + 1], w0 * 0.95F, w1 * 0.95F,
                u0 + 0.37F, u1 + 0.37F, deepCosmicViolet, deepCosmicViolet, a0 * 0.76F, a1 * 0.76F, false);
        }
    }

    private static void drawSingularityAccretionCorona(VertexConsumer vc, Matrix4f m, BuiltStream r, float timeSec) {
        float uScroll = -timeSec * 3.4F;
        float[] magenta = {1.0F, 0.16F, 0.86F};
        float[] electricViolet = {0.58F, 0.28F, 1.0F};
        float[] searingWhite = {1.0F, 0.92F, 1.0F};
        for (int i = 0; i + 1 < r.p.length; i++) {
            float env0 = r.levelNear[i] * FlightVfxRules.wakeMistAlpha(r.age[i]);
            float env1 = r.levelNear[i + 1] * FlightVfxRules.wakeMistAlpha(r.age[i + 1]);
            if (env0 <= 0.005F && env1 <= 0.005F) continue;
            float rw0 = riftWidth(r.age[i]), rw1 = riftWidth(r.age[i + 1]);
            float u0 = r.arcDist[i] * 0.36F + uScroll, u1 = r.arcDist[i + 1] * 0.36F + uScroll;

            float[] outer0 = blend(magenta, electricViolet, Mth.clamp(r.age[i] * 0.85F, 0F, 1F));
            float[] outer1 = blend(magenta, electricViolet, Mth.clamp(r.age[i + 1] * 0.85F, 0F, 1F));

            // 1. Wide Doppler-magenta / electric-violet accretion corona
            emitRibbonSegment(vc, m, r.p[i], r.p[i + 1], r.camSide[i], r.camSide[i + 1],
                rw0 * 1.28F, rw1 * 1.28F, u0, u1, outer0, outer1, env0 * 0.96F, env1 * 0.96F, true);
            emitRibbonSegment(vc, m, r.p[i], r.p[i + 1], r.orthoSide[i], r.orthoSide[i + 1],
                rw0 * 1.06F, rw1 * 1.06F, u0 + 0.4F, u1 + 0.4F, outer0, outer1, env0 * 0.72F, env1 * 0.72F, true);

            // 2. Twin symmetrical Photon-Sphere Lips (+0.26*rw and -0.26*rw) so BOTH edges of the 0.25*rw black core blaze white-magenta!
            float seal0 = 1.0F - FlightVfxRules.smoothstep(0.64F, 0.95F, r.age[i]);
            float seal1 = 1.0F - FlightVfxRules.smoothstep(0.64F, 0.95F, r.age[i + 1]);
            for (int sign : new int[]{-1, 1}) {
                Vec3 lip0 = r.p[i].add(r.camSide[i].scale(sign * rw0 * 0.26F * seal0));
                Vec3 lip1 = r.p[i + 1].add(r.camSide[i + 1].scale(sign * rw1 * 0.26F * seal1));
                float uLip0 = u0 * 1.25F + (sign > 0 ? 0.33F : 0F);
                float uLip1 = u1 * 1.25F + (sign > 0 ? 0.33F : 0F);
                emitRibbonSegment(vc, m, lip0, lip1, r.camSide[i], r.camSide[i + 1],
                    rw0 * 0.48F, rw1 * 0.48F, uLip0, uLip1, magenta, magenta,
                    Math.min(1F, env0), Math.min(1F, env1), true);
                emitRibbonSegment(vc, m, lip0, lip1, r.camSide[i], r.camSide[i + 1],
                    rw0 * 0.26F, rw1 * 0.26F, uLip0 * 1.3F, uLip1 * 1.3F, searingWhite, searingWhite,
                    Math.min(1F, env0 * 1.05F), Math.min(1F, env1 * 1.05F), true);
            }
        }
    }

    /** Carves the pitch-black Event Horizon Void Fissure right down the middle between the twin photon-sphere lips! */
    private static void drawSingularityBlackVoidCore(VertexConsumer voidVc, Matrix4f m, BuiltStream r, float timeSec) {
        float uScroll = -timeSec * 2.6F;
        float[] abyss = {0.002F, 0.0F, 0.006F};
        for (int i = 0; i + 1 < r.p.length; i++) {
            float seal0 = 1.0F - FlightVfxRules.smoothstep(0.64F, 0.95F, r.age[i]);
            float seal1 = 1.0F - FlightVfxRules.smoothstep(0.64F, 0.95F, r.age[i + 1]);
            float a0 = Mth.clamp(r.levelNear[i] * seal0 * 1.05F, 0F, 0.99F);
            float a1 = Mth.clamp(r.levelNear[i + 1] * seal1 * 1.05F, 0F, 0.99F);
            if (a0 <= 0.01F && a1 <= 0.01F) continue;

            // 0.52 * rw * 0.48(solid mask) = 0.25 * rw -> sits cleanly INSIDE the +-0.26 * rw blazing white/magenta photon lips!
            float vw0 = riftWidth(r.age[i]) * 0.52F * seal0;
            float vw1 = riftWidth(r.age[i + 1]) * 0.52F * seal1;
            float u0 = r.arcDist[i] * 0.28F + uScroll;
            float u1 = r.arcDist[i + 1] * 0.28F + uScroll;

            emitRibbonSegment(voidVc, m, r.p[i], r.p[i + 1], r.camSide[i], r.camSide[i + 1],
                vw0, vw1, u0, u1, abyss, abyss, a0, a1, false);
            emitRibbonSegment(voidVc, m, r.p[i], r.p[i + 1], r.orthoSide[i], r.orthoSide[i + 1],
                vw0 * 0.85F, vw1 * 0.85F, u0 + 0.5F, u1 + 0.5F, abyss, abyss, a0 * 0.94F, a1 * 0.94F, false);
        }
    }

    /** Draws crackling soft-textured 3D spatial-tear lightning filaments arcing across the black singularity rift! */
    private static void drawSpatialFractureLightning(VertexConsumer vc, Matrix4f m, BuiltStream r, long tickSeed, float timeSec) {
        int step = 3;
        float uScroll = -timeSec * 4.5F;
        for (int i = 0; i + step < r.p.length; i += step) {
            if (r.age[i] > 0.78F) break;
            // Attenuate bolts within 4.5m of the chase camera lens so no close-up ribbon ever photobombs the screen!
            float camSafe = FlightVfxRules.smoothstep(2.6F, 5.4F, (float) r.p[i].length());
            float strength = r.levelNear[i] * camSafe * (1.0F - r.age[i] / 0.78F);
            if (strength <= 0.12F) continue;
            long h = mixHash(tickSeed * 1315423911L + i * 2654435761L);
            if ((h & 3L) == 0L) continue;

            float rw = riftWidth(r.age[i]) * 0.44F;
            boolean cyanBolt = ((h >>> 4) & 1L) == 0L;
            float[] col = cyanBolt ? new float[]{0.68F, 0.97F, 1.0F} : new float[]{1.0F, 0.52F, 0.96F};

            Vec3 prev = r.p[i].add(r.camSide[i].scale(signedRand(h, 1) * rw))
                .add(r.orthoSide[i].scale(signedRand(h, 2) * rw * 0.45F));
            int midIdx = i + step / 2;
            Vec3 mid = r.p[midIdx].add(r.camSide[midIdx].scale(-signedRand(h, 1) * rw * 1.20F))
                .add(r.orthoSide[midIdx].scale(signedRand(h, 3) * rw * 0.65F));
            Vec3 next = r.p[i + step].add(r.camSide[i + step].scale(signedRand(h, 4) * rw))
                .add(r.orthoSide[i + step].scale(signedRand(h, 5) * rw * 0.45F));

            drawSoftBoltSegment(vc, m, prev, mid, 0.075F, uScroll, col, strength * 0.95F);
            drawSoftBoltSegment(vc, m, mid, next, 0.065F, uScroll + 0.5F, col, strength * 0.88F);
        }
    }

    private static void drawSoftBoltSegment(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, float halfW, float uBase, float[] c, float alpha) {
        Vec3 dir = b.subtract(a);
        Vec3 side = dir.cross(a);
        if (side.lengthSqr() < 1.0E-10) return;
        side = side.normalize();
        emitRibbonSegment(vc, m, a, b, side, side, halfW, halfW * 0.85F, uBase, uBase + 0.65F, c, c, alpha, alpha * 0.85F, true);
    }

    private static long mixHash(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    private static float signedRand(long seed, int salt) {
        long h = mixHash(seed + salt * 0x9E3779B97F4A7C15L);
        return (((h >>> 8) & 0xFFFFL) / 32767.5F) - 1.0F;
    }

    private static void drawVortexStream(VertexConsumer vc, Matrix4f m, BuiltStream v, float timeSec, boolean additive) {
        float uScroll = -timeSec * 3.6F;
        for (int i = 0; i + 1 < v.p.length; i++) {
            float env0 = (float) Math.pow(1.0F - v.age[i], 1.45);
            float env1 = (float) Math.pow(1.0F - v.age[i + 1], 1.45);
            float a0 = v.levelNear[i] * env0 * (additive ? 0.82F : 0.48F);
            float a1 = v.levelNear[i + 1] * env1 * (additive ? 0.82F : 0.48F);
            if (a0 <= 0.005F && a1 <= 0.005F) continue;

            float w0 = (0.065F + 0.14F * v.age[i]) * (additive ? 0.78F : 1.30F);
            float w1 = (0.065F + 0.14F * v.age[i + 1]) * (additive ? 0.78F : 1.30F);
            float u0 = v.arcDist[i] * 0.55F + uScroll;
            float u1 = v.arcDist[i + 1] * 0.55F + uScroll;
            float[] col = additive ? blend(v.coreColor, v.lineColor, 0.40F) : v.lineColor;
            emitRibbonSegment(vc, m, v.p[i], v.p[i + 1], v.camSide[i], v.camSide[i + 1], w0, w1, u0, u1, col, col, a0, a1, additive);
        }
    }

    private static void emitRibbonSegment(VertexConsumer vc, Matrix4f m,
                                          Vec3 p0, Vec3 p1, Vec3 side0, Vec3 side1,
                                          float w0, float w1, float u0, float u1,
                                          float[] c0, float[] c1, float a0, float a1, boolean additive) {
        Vec3 p0A = p0.add(side0.scale(w0));
        Vec3 p1A = p1.add(side1.scale(w1));
        Vec3 p1B = p1.subtract(side1.scale(w1));
        Vec3 p0B = p0.subtract(side0.scale(w0));

        SiFxBuffers.uvVertex(vc, m, (float) p0A.x, (float) p0A.y, (float) p0A.z, u0, 0.02F, c0[0], c0[1], c0[2], a0, additive);
        SiFxBuffers.uvVertex(vc, m, (float) p1A.x, (float) p1A.y, (float) p1A.z, u1, 0.02F, c1[0], c1[1], c1[2], a1, additive);
        SiFxBuffers.uvVertex(vc, m, (float) p1B.x, (float) p1B.y, (float) p1B.z, u1, 0.98F, c1[0], c1[1], c1[2], a1, additive);
        SiFxBuffers.uvVertex(vc, m, (float) p0B.x, (float) p0B.y, (float) p0B.z, u0, 0.98F, c0[0], c0[1], c0[2], a0, additive);
    }

    private static float[] blend(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    public static String describe() {
        StringBuilder out = new StringBuilder();
        for (var e : FLYERS.int2ObjectEntrySet()) {
            out.append(" [").append(e.getIntKey()).append(String.format(Locale.ROOT, " seen %.2f", e.getValue().seen));
            for (LightTrail t : e.getValue().sides) {
                double[][] p = t.path();
                if (p.length == 0) { out.append(" -"); continue; }
                double span = Math.sqrt(Math.pow(p[0][0] - p[p.length - 1][0], 2)
                    + Math.pow(p[0][1] - p[p.length - 1][1], 2)
                    + Math.pow(p[0][2] - p[p.length - 1][2], 2));
                out.append(String.format(Locale.ROOT, " %d pts %.2f m dt %.2f lvl %.2f",
                    p.length, span, p[0][3] - p[p.length - 1][3], p[0][4]));
            }
            out.append(']');
        }
        return out.toString();
    }
}
