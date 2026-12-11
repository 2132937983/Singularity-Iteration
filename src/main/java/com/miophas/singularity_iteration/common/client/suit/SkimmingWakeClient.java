// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.suit.FlightVfxRules;
import com.miophas.singularity_iteration.common.suit.LightTrailRules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Low-Altitude Ocean &amp; Terrain Skimming Shock Wake Renderer ({@code 超低空掠海 / 掠地激波尾流}, 0.1.11.364).
 *
 * <p>When a maneuver flyer screams within {@link FlightVfxRules#SKIM_MAX_ALTITUDE} blocks above water or solid ground
 * at high speed:
 * <ul>
 *   <li>Carves a persistent 1.4-second V-shaped Kelvin/Mach ionized surface shock wake across the water or terrain
 *       using {@link SiRenderTypes#PLASMA_STREAM_TEX} (reflected natively on water surfaces in Bliss Shaders!).</li>
 *   <li>Sweeps a glowing {@link SiRenderTypes#SHOCK_HALO_TEX} aerodynamic ground/water pressure depression directly
 *       beneath the flyer.</li>
 *   <li>Erupts twin outward-roaring walls of ionized water spray &amp; droplets (over water) or outward-rolling ionized
 *       pressure mist (over ground) via {@link FlightParticles}.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SkimmingWakeClient {
    private SkimmingWakeClient() {}

    private static final float WAKE_LIFE_TICKS = 28.0F;
    private static final int MAX_NODES = 34;

    private record SkimNode(Vec3 surfacePos, Vec3 right, double tickTime, float intensity,
                            float spreadPerTick, boolean water, float mach, float arcDist) {}

    private static final class SkimTrack {
        final ArrayDeque<SkimNode> nodes = new ArrayDeque<>();
        Vec3 activeSurfacePos;
        Vec3 activeDir = new Vec3(0, 0, 1);
        float activeIntensity;
        boolean activeWater;
        float activeMach;
        double lastSeenTick;
        float cumulativeDist;
    }

    private static final Int2ObjectOpenHashMap<SkimTrack> TRACKS = new Int2ObjectOpenHashMap<>();
    private static ClientLevel lastLevel;

    public static void clear() {
        TRACKS.clear();
    }

    /** Current skimming shock intensity (0..1) of the local player for chase-camera aerodynamic buffet. */
    public static float localIntensity() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0F;
        SkimTrack tr = TRACKS.get(mc.player.getId());
        return tr == null ? 0F : tr.activeIntensity;
    }

    /** Ticked once per client tick for each active maneuver flyer from {@link ManeuverModeClient#onPlayerTick}. */
    public static void tickPlayer(Player player, Vec3 moved, double mach) {
        if (!(player.level() instanceof ClientLevel level) || FxBudget.tier(player) == FxLodRules.FAR) return;
        double speed = moved.length();
        double nowTick = level.getGameTime();
        SkimTrack track = TRACKS.get(player.getId());

        if (speed < FlightVfxRules.SKIM_MIN_SPEED) {
            if (track != null) track.activeIntensity = 0F;
            return;
        }

        Vec3 rayStart = player.position().add(0, 0.35, 0);
        Vec3 rayEnd = player.position().add(0, -(FlightVfxRules.SKIM_MAX_ALTITUDE + 1.5), 0);
        BlockHitResult hit = level.clip(new ClipContext(
            rayStart, rayEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        if (hit.getType() == HitResult.Type.MISS) {
            if (track != null) track.activeIntensity = 0F;
            return;
        }

        BlockPos hitPos = hit.getBlockPos();
        FluidState fluid = level.getFluidState(hitPos);
        if (fluid.isEmpty()) {
            FluidState ProbeBelow = level.getFluidState(BlockPos.containing(hit.getLocation().subtract(0, 0.06, 0)));
            if (!ProbeBelow.isEmpty()) {
                hitPos = BlockPos.containing(hit.getLocation().subtract(0, 0.06, 0));
                fluid = ProbeBelow;
            }
        }

        boolean overWater = fluid.is(FluidTags.WATER);
        double surfaceY = overWater
            ? (hitPos.getY() + Math.max(0.85F, fluid.getHeight(level, hitPos)))
            : hit.getLocation().y;
        double altitude = player.getY() - surfaceY;
        float intensity = FlightVfxRules.skimIntensity(speed, altitude);
        if (intensity <= 0.02F) {
            if (track != null) track.activeIntensity = 0F;
            return;
        }

        Vec3 horiz = new Vec3(moved.x, 0, moved.z);
        if (horiz.lengthSqr() < 1.0E-4) {
            Vec3 look = player.getViewVector(1.0F);
            horiz = new Vec3(look.x, 0, look.z);
        }
        Vec3 horizDir = horiz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : horiz.normalize();
        Vec3 horizRight = new Vec3(-horizDir.z, 0, horizDir.x);
        Vec3 surfacePt = new Vec3(player.getX(), surfaceY + (overWater ? 0.045 : 0.055), player.getZ());

        if (track == null) {
            track = new SkimTrack();
            TRACKS.put(player.getId(), track);
        }
        if (!track.nodes.isEmpty()) {
            SkimNode prev = track.nodes.peekLast();
            double step = prev.surfacePos.distanceTo(surfacePt);
            // Break continuity cleanly if teleported / blinked across a huge gap
            if (step > 24.0) {
                track.nodes.clear();
                track.cumulativeDist = 0F;
            } else {
                track.cumulativeDist += (float) step;
            }
        }

        float halfAngle = FlightVfxRules.skimWakeHalfAngleRad(mach);
        float spreadPerTick = Mth.clamp((float) (speed * Math.tan(halfAngle) * 0.52), 0.22F, 0.82F);

        track.nodes.addLast(new SkimNode(surfacePt, horizRight, nowTick, intensity,
            spreadPerTick, overWater, (float) mach, track.cumulativeDist));
        while (track.nodes.size() > MAX_NODES) track.nodes.removeFirst();

        track.activeSurfacePos = surfacePt;
        track.activeDir = horizDir;
        track.activeIntensity = intensity;
        track.activeWater = overWater;
        track.activeMach = (float) mach;
        track.lastSeenTick = nowTick;

        if (overWater) {
            FlightParticles.spawnWaterSkimSpray(level, surfacePt, horizDir, horizRight, speed, mach, intensity);
        } else {
            FlightParticles.spawnGroundSkimWave(level, surfacePt, horizDir, horizRight, speed, mach, intensity);
        }
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (!IrisCompat.isFxStage(event) || FcsClientConfig.classicFlightFx()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevel) { TRACKS.clear(); lastLevel = mc.level; }
        if (mc.level == null || TRACKS.isEmpty()) return;

        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = mc.level.getGameTime() + partial;
        float timeSec = (float) (now * 0.05);
        TRACKS.values().removeIf(tr -> {
            while (!tr.nodes.isEmpty() && now - tr.nodes.peekFirst().tickTime > WAKE_LIFE_TICKS + 2.0) {
                tr.nodes.removeFirst();
            }
            return tr.nodes.isEmpty() && now - tr.lastSeenTick > WAKE_LIFE_TICKS + 4.0;
        });
        if (TRACKS.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        Matrix4f m = pose.last().pose();

        List<SkimTrack> renderable = new ArrayList<>();
        for (SkimTrack tr : TRACKS.values()) {
            if (!tr.nodes.isEmpty()) renderable.add(tr);
        }
        if (renderable.isEmpty()) {
            pose.popPose();
            return;
        }

        // Pass 1: Translucent ionized foam / mist V-wake arms across the water/ground plane
        VertexConsumer mistVc = SiFxBuffers.texturedMist(buffers, SiRenderTypes.PLASMA_STREAM_TEX);
        for (SkimTrack tr : renderable) {
            drawSurfaceVWake(mistVc, m, tr, now, cam, timeSec, false);
        }
        SiFxBuffers.endTexturedMist(buffers, SiRenderTypes.PLASMA_STREAM_TEX);

        // Pass 2: Additive incandescent Kelvin shock crests along the V-arms & central trough
        VertexConsumer glowVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.PLASMA_STREAM_TEX);
        for (SkimTrack tr : renderable) {
            drawSurfaceVWake(glowVc, m, tr, now, cam, timeSec, true);
        }
        SiFxBuffers.endTexturedGlow(buffers, SiRenderTypes.PLASMA_STREAM_TEX);

        // Pass 3: Live aerodynamic pressure depression halo directly beneath active low-skimming flyers
        VertexConsumer haloVc = null;
        for (SkimTrack tr : renderable) {
            if (tr.activeIntensity <= 0.04F || tr.activeSurfacePos == null || now - tr.lastSeenTick > 2.0) continue;
            if (haloVc == null) haloVc = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.SHOCK_HALO_TEX);
            float[] col = LightTrailRules.playerLineColor(tr.activeMach);
            float radius = (1.35F + 1.85F * tr.activeIntensity) * (tr.activeWater ? 1.15F : 1.0F);
            drawHorizontalSurfaceHalo(haloVc, m, tr.activeSurfacePos.subtract(cam), radius,
                col, tr.activeIntensity * 0.72F, timeSec * 1.8F);
        }
        if (haloVc != null) {
            SiFxBuffers.endTexturedGlow(buffers, SiRenderTypes.SHOCK_HALO_TEX);
        }

        pose.popPose();
    }

    private static void drawSurfaceVWake(VertexConsumer vc, Matrix4f m, SkimTrack tr,
                                         double now, Vec3 cam, float timeSec, boolean additive) {
        SkimNode[] arr = tr.nodes.toArray(new SkimNode[0]);
        if (arr.length < 2) return;
        float uScroll = -timeSec * (additive ? 2.6F : 1.7F);

        for (int i = 0; i + 1 < arr.length; i++) {
            SkimNode n0 = arr[i];
            SkimNode n1 = arr[i + 1];
            float dt0 = (float) Math.max(0.0, now - n0.tickTime);
            float dt1 = (float) Math.max(0.0, now - n1.tickTime);
            float age0 = Mth.clamp(dt0 / WAKE_LIFE_TICKS, 0F, 1F);
            float age1 = Mth.clamp(dt1 / WAKE_LIFE_TICKS, 0F, 1F);
            if (age0 >= 1F && age1 >= 1F) continue;

            float env0 = n0.intensity * (float) Math.pow(1.0F - age0, additive ? 1.55 : 1.20);
            float env1 = n1.intensity * (float) Math.pow(1.0F - age1, additive ? 1.55 : 1.20);
            if (env0 <= 0.005F && env1 <= 0.005F) continue;

            // Lateral V-expansion from the flyer's track across the water/ground surface
            float spread0 = 0.36F + n0.spreadPerTick * dt0;
            float spread1 = 0.36F + n1.spreadPerTick * dt1;
            float armHalfW0 = (0.32F + 0.68F * age0) * (additive ? 0.62F : 1.15F);
            float armHalfW1 = (0.32F + 0.68F * age1) * (additive ? 0.62F : 1.15F);

            float[] line0 = LightTrailRules.playerLineColor(n0.mach);
            float[] line1 = LightTrailRules.playerLineColor(n1.mach);
            float[] core0 = LightTrailRules.playerCoreColor(n0.mach);
            float[] core1 = LightTrailRules.playerCoreColor(n1.mach);

            // Water wake carries crisp white-cyan seafoam highlight mixed with the suit's electromagnetic palette
            float foamMix = n0.water ? (additive ? 0.48F : 0.30F) : 0.12F;
            float[] c0 = mix(line0, core0, foamMix);
            float[] c1 = mix(line1, core1, foamMix);

            float a0 = env0 * (n0.water ? (additive ? 0.84F : 0.64F) : (additive ? 0.65F : 0.46F));
            float a1 = env1 * (n1.water ? (additive ? 0.84F : 0.64F) : (additive ? 0.65F : 0.46F));

            float u0 = n0.arcDist * 0.28F + uScroll;
            float u1 = n1.arcDist * 0.28F + uScroll;

            Vec3 base0 = n0.surfacePos.subtract(cam);
            Vec3 base1 = n1.surfacePos.subtract(cam);

            // Left & Right diverging Kelvin/Mach V-shock arms lying flush on the water/ground plane
            for (int side : new int[]{-1, 1}) {
                Vec3 cArm0 = base0.add(n0.right.scale(side * spread0));
                Vec3 cArm1 = base1.add(n1.right.scale(side * spread1));
                emitFlatSurfaceRibbon(vc, m, cArm0, cArm1, n0.right, n1.right,
                    armHalfW0, armHalfW1, u0, u1, c0, c1, a0, a1, additive);
            }

            // Central ionized water-parting trough (over water or intense ground skim)
            if (n0.water || n0.intensity > 0.45F) {
                float troughW0 = (0.26F + 0.35F * age0) * (additive ? 0.55F : 1.0F);
                float troughW1 = (0.26F + 0.35F * age1) * (additive ? 0.55F : 1.0F);
                emitFlatSurfaceRibbon(vc, m, base0, base1, n0.right, n1.right,
                    troughW0, troughW1, u0 * 1.25F, u1 * 1.25F, line0, line1, a0 * 0.58F, a1 * 0.58F, additive);
            }
        }
    }

    private static void emitFlatSurfaceRibbon(VertexConsumer vc, Matrix4f m,
                                              Vec3 p0, Vec3 p1, Vec3 right0, Vec3 right1,
                                              float w0, float w1, float u0, float u1,
                                              float[] c0, float[] c1, float a0, float a1, boolean additive) {
        Vec3 p0L = p0.subtract(right0.scale(w0));
        Vec3 p0R = p0.add(right0.scale(w0));
        Vec3 p1R = p1.add(right1.scale(w1));
        Vec3 p1L = p1.subtract(right1.scale(w1));

        SiFxBuffers.uvVertex(vc, m, (float) p0L.x, (float) p0L.y, (float) p0L.z, u0, 0.02F, c0[0], c0[1], c0[2], a0, additive);
        SiFxBuffers.uvVertex(vc, m, (float) p1L.x, (float) p1L.y, (float) p1L.z, u1, 0.02F, c1[0], c1[1], c1[2], a1, additive);
        SiFxBuffers.uvVertex(vc, m, (float) p1R.x, (float) p1R.y, (float) p1R.z, u1, 0.98F, c1[0], c1[1], c1[2], a1, additive);
        SiFxBuffers.uvVertex(vc, m, (float) p0R.x, (float) p0R.y, (float) p0R.z, u0, 0.98F, c0[0], c0[1], c0[2], a0, additive);
    }

    private static void drawHorizontalSurfaceHalo(VertexConsumer vc, Matrix4f m, Vec3 c, float radius,
                                                  float[] col, float alpha, float rot) {
        float cr = Mth.cos(rot) * 0.47F, sr = Mth.sin(rot) * 0.47F;
        // Single flat quad with zero-border-alpha 128x128 SHOCK_HALO_TEX: zero hard edges, ultra-fast!
        SiFxBuffers.uvVertex(vc, m, (float) (c.x - radius), (float) c.y, (float) (c.z - radius),
            0.5F - cr + sr, 0.5F - sr - cr, col[0], col[1], col[2], alpha, true);
        SiFxBuffers.uvVertex(vc, m, (float) (c.x + radius), (float) c.y, (float) (c.z - radius),
            0.5F + cr + sr, 0.5F + sr - cr, col[0], col[1], col[2], alpha, true);
        SiFxBuffers.uvVertex(vc, m, (float) (c.x + radius), (float) c.y, (float) (c.z + radius),
            0.5F + cr - sr, 0.5F + sr + cr, col[0], col[1], col[2], alpha, true);
        SiFxBuffers.uvVertex(vc, m, (float) (c.x - radius), (float) c.y, (float) (c.z + radius),
            0.5F - cr - sr, 0.5F - sr + cr, col[0], col[1], col[2], alpha, true);
    }

    private static float[] mix(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }
}
