// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.render.WarpFx;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClient;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FlightImpactClient;
import com.miophas.singularity_iteration.common.client.suit.FlightParticles;
import com.miophas.singularity_iteration.common.client.suit.ManeuverChaseCam;
import com.miophas.singularity_iteration.common.suit.FlightPoseRules;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The moments the sky shows (0.1.11.421): a flyer breaks the barrier (a boom), and what the server tells within 512 blocks, such as
 * another flyer's slipstream, collapse or slam (a transit); their thunder follows with the speed of sound.
 */
@SuppressWarnings("null")
public final class BreachFx {
    private BreachFx() {}

    /** Life of a boom in this style, in milliseconds. */
    private static final long BOOM_MS = 1150;

    /** A barrier crossing: the body centre there, the flight direction (unit), the wall-clock time, the flyer. */
    record Boom(Vec3 pos, Vec3 axis, long start, boolean own, int entity) {
        float age(long now, long life) { return (now - start) / (float) life; }
    }

    /** A cue of the server ({@code ManeuverRules.CUE_}). */
    private record Transit(Vec3 pos, Vec3 axis, byte kind, long start, boolean own) {
        boolean slam() { return kind == ManeuverRules.CUE_GRAVITON_SLAM; }
        float age(long now) { return (now - start) / (slam() ? 950F : 1150F); }
    }

    private record Thunder(long due, Vec3 pos, byte kind, double distance) { }

    private static final List<Boom> BOOMS = ClientState.perLevel(new ArrayList<>());
    private static final List<Transit> TRANSITS = ClientState.perLevel(new ArrayList<>());
    private static final List<Thunder> THUNDERS = ClientState.perLevel(new ArrayList<>());

    private static <T> void add(List<T> list, T next, int most) {
        list.add(next);
        if (list.size() > most) list.remove(0);
    }

    // ------------------------------------------------------------------ what happens

    /** A flyer crosses the barrier. @param moved its move in the last tick */
    static void boom(Player player, Vec3 moved, boolean local) {
        Vec3 axis = moved.lengthSqr() > 1.0E-4 ? moved.normalize() : player.getViewVector(1.0F), centre = Flyers.centre(player);
        add(BOOMS, new Boom(centre, axis, System.currentTimeMillis(), local, player.getId()), 8);
        if (local) {
            FlightHud.flashBreach();
            ManeuverChaseCam.kickDistance(3.45F);
        }
        boolean ownView = local && LocalFlight.firstPerson();
        if (!FcsClientConfig.classicFlightFx()) {
            if (player.level() instanceof ClientLevel level) FlightParticles.spawnBreachCloudRing(level, centre, axis, local && LocalFlight.isSlipstream(), ownView);
            sound(player.level(), player.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, local ? 1.0F : 1.6F, 0.6F);
            FlightImpactClient.jump(player);
        } else if (FcsClientConfig.vaporEffects() && !ownView) {
            ClassicVapourFx.burst(player, centre, axis);
        }
        // above 1 the volume only carries further
        sound(player.level(), player.position(), mio_icif_sounds.MANEUVER_BOOM.get(), local ? 1.0F : 2.0F, 0.95F + player.level().random.nextFloat() * 0.1F);
    }

    static void onCue(SuitPackets.PhaseTransitCue cue) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) return;
        Vec3 pos = new Vec3(cue.x(), cue.y(), cue.z()), axis = new Vec3(cue.dx(), cue.dy(), cue.dz());
        axis = axis.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : axis.normalize();
        boolean own = cue.entityId() == me.getId(), slam = cue.kind() == ManeuverRules.CUE_GRAVITON_SLAM;
        boolean breach = cue.kind() == ManeuverRules.CUE_PHASE_BREACH, slipstream = cue.kind() == ManeuverRules.CUE_SLIPSTREAM_IGNITE;
        if (slam) {
            FlyerState s = Flyers.track(cue.entityId());
            s.slamLandTimer = FlightPoseRules.SLAM_LAND_SECONDS;
            s.wasSlamming = false;
            s.slamDiveSec = 0F;
        }
        if (!own || !breach) add(TRANSITS, new Transit(pos, axis, cue.kind(), System.currentTimeMillis(), own), 16);
        if (!FcsClientConfig.classicFlightFx() && me.position().distanceToSqr(pos) <= 128 * 128) {
            if (slam) FlightParticles.spawnGravitonSlamCloud(mc.level, pos);
            else if (!own && (breach || slipstream)) FlightParticles.spawnBreachCloudRing(mc.level, pos, axis, slipstream, false);
        }
        if (own) {
            if (cue.kind() != ManeuverRules.CUE_DECOHERENCE_COLLAPSE) return;
            LocalFlight.FLIGHT.endSlipstream();
            FlightImpactClient.brake(me, 0.85F);
            LocalFlight.play(me, mio_icif_sounds.MANEUVER_BOOM, 0.9F, 0.55F);
            return;
        }
        double distance = me.getEyePosition().distanceTo(pos);
        if (distance <= ManeuverRules.TRANSIT_SYNC_RANGE)
            add(THUNDERS, new Thunder(mc.level.getGameTime() + ManeuverRules.soundDelayTicks(distance), pos, cue.kind(), distance), 24);
    }

    /** The thunder that has arrived; far ones sound from 12 blocks away in their direction. */
    static void thunder(LocalPlayer me) {
        if (THUNDERS.isEmpty()) return;
        long tick = me.level().getGameTime();
        Vec3 eye = me.getEyePosition();
        THUNDERS.removeIf(t -> {
            if (tick < t.due) return false;
            float volume = ManeuverRules.distantThunderVolume(t.distance);
            if (volume <= 0.02F) return true;
            Vec3 to = t.pos.subtract(eye), from = to.lengthSqr() > 1.0 ? eye.add(to.normalize().scale(Math.min(12.0, t.distance))) : t.pos;
            var sound = t.kind == ManeuverRules.CUE_GRAVITON_SLAM ? mio_icif_sounds.RESONANCE_BURST : mio_icif_sounds.MANEUVER_BOOM;
            sound(me.level(), from, sound.get(), volume, ManeuverRules.distantThunderPitch(t.distance));
            return true;
        });
    }

    private static void sound(Level level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    // ------------------------------------------------------------------ once a frame

    /** Opacity of the flight effects in this frame (client option). */
    private static float opacity = 1.0F;

    /** Adds a vertex at a world point. */
    static void put(VertexConsumer vc, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, Math.max(0, Math.min(1, a * opacity)));
    }

    /** {@code FcsClient} calls it at {@link WorldFxEvent}, over the particles. */
    public static void render(WorldFxEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        boolean classic = ClassicVapourFx.enabled();
        if (!classic && BOOMS.isEmpty() && TRANSITS.isEmpty()) return;
        long now = System.currentTimeMillis();
        BOOMS.removeIf(b -> b.age(now, classic ? ClassicVapourFx.DISC_MS : BOOM_MS) >= 1);
        TRANSITS.removeIf(t -> t.age(now) >= 1);
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();
        opacity = FcsClientConfig.vaporIntensity();
        boolean firstPerson = LocalFlight.firstPerson();
        // the own ones cover the view in first person; the HUD flashes instead. The slam is at the feet
        List<Transit> transits = TRANSITS.stream().filter(t -> !t.own || !firstPerson || t.slam()).toList();
        List<Boom> booms = classic ? List.of() : BOOMS.stream().filter(b -> !b.own || !firstPerson).toList();
        if (!transits.isEmpty() || !booms.isEmpty()) {
            VertexConsumer halo = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.SHOCK_HALO_TEX);
            for (Transit t : transits) renderTransitHalo(halo, m, t, t.age(now));
            for (Boom b : booms) phaseBoom(halo, m, b, b.age(now, BOOM_MS), b.pos.add(b.axis.scale(0.55 * b.age(now, BOOM_MS))));
            SiFxBuffers.endTexturedGlow(buffers, SiRenderTypes.SHOCK_HALO_TEX);
        }
        if (!transits.isEmpty()) {
            VertexConsumer stream = SiFxBuffers.texturedGlow(buffers, SiRenderTypes.PLASMA_STREAM_TEX);
            for (Transit t : transits) renderTransitStream(stream, m, t, t.age(now), (now % 100_000L) * 0.001F);
            SiFxBuffers.endTexturedGlow(buffers, SiRenderTypes.PLASMA_STREAM_TEX);
            VertexConsumer black = SiFxBuffers.translucent(buffers);   // after the light, or it would not be black
            for (Transit t : transits)
                if (t.slam() || t.kind == ManeuverRules.CUE_SLIPSTREAM_IGNITE) renderSingularityVoidSphere(black, m, t, t.age(now), cam);
            SiFxBuffers.endTranslucent(buffers);
        }
        if (classic) ClassicVapourFx.render(mc, buffers, m, cam, event.getPartialTick().getGameTimeDeltaPartialTick(false), now, BOOMS);
        pose.popPose();
    }

    /**
     * World-anchored 3D Cupped Ionized Phase Breach Shock Bell (0.1.11.364): pairs with {@link FlightParticles#spawnBreachCloudRing}
     * to leave an expanding multi-layered cyan -> electric violet cupped FBM shockwave halo in the sky where the flyer crossed.
     */
    private static void phaseBoom(VertexConsumer haloVc, Matrix4f m, Boom b, float age, Vec3 c) {
        float ease = 1F - (1F - age) * (1F - age) * (1F - age);
        float fade = (float) Math.pow(1F - age, 1.65) * opacity;
        float rot = ((b.start % 3600L) * 0.0017F) + age * 0.85F;

        // 1. Man of Steel scale Monumental Cupped Shock Bells (expanding out to 10.6m and 14.8m radius!)
        float rPrimary = 1.45F + 9.20F * ease;
        WarpFx.drawSoftCuppedHalo(
            haloVc, m, c, b.axis, rPrimary, -0.85F - 1.15F * ease,
            new float[]{0.32F, 0.92F, 1.0F}, fade * 0.88F, rot);

        // 2. Colossal Outer Electric-Violet Decompression Wall expanding to 14.8m radius (nearly 30 blocks across!)
        float outerAge = Mth.clamp((age - 0.03F) / 0.97F, 0F, 1F);
        if (outerAge > 0F) {
            float oEase = 1F - (1F - outerAge) * (1F - outerAge);
            float oFade = (float) Math.pow(1F - outerAge, 1.65) * opacity;
            Vec3 cOuter = c.subtract(b.axis.scale(0.55 + 1.25 * outerAge));
            WarpFx.drawSoftCuppedHalo(
                haloVc, m, cOuter, b.axis, 2.05F + 12.75F * oEase, -1.15F - 1.45F * oEase,
                new float[]{0.64F, 0.36F, 1.0F}, oFade * 0.78F, -rot * 0.8F);
        }
    }

    /**
     * Long-range (up to 512 blocks) soft-textured 3D cupped shock halos for Phase Transit &amp; Graviton Collapse Slam.
     */
    private static void renderTransitHalo(VertexConsumer haloVc, Matrix4f m, Transit tf, float age) {
        float ease = 1F - (1F - age) * (1F - age);
        float fade = (float) Math.pow(1F - age, 1.6) * opacity;
        float rot = ((tf.start % 3600L) * 0.0018F) + age * 0.9F;
        if (tf.kind == ManeuverRules.CUE_GRAVITON_SLAM) {
            Vec3 up = new Vec3(0, 1, 0);
            float r = 1.6F + 8.8F * ease;
            WarpFx.drawSoftCuppedHalo(
                haloVc, m, tf.pos.add(0, 0.14, 0), up, r, 0.35F * ease,
                new float[]{1.0F, 0.80F, 0.42F}, fade * 0.90F, rot);
            WarpFx.drawSoftCuppedHalo(
                haloVc, m, tf.pos.add(0, 0.42 + 0.75 * ease, 0), up, r * 0.65F, 0.55F * ease,
                new float[]{0.68F, 0.38F, 1.0F}, fade * 0.75F, -rot);
            return;
        }
        if (tf.kind == ManeuverRules.CUE_DECOHERENCE_COLLAPSE) {
            float r = 5.2F * (1F - ease) + 0.55F;
            WarpFx.drawSoftCuppedHalo(
                haloVc, m, tf.pos, tf.axis, r, 0.45F * (1F - ease),
                new float[]{1.0F, 0.24F, 0.52F}, fade * 0.88F, -rot * 1.4F);
            return;
        }
        boolean slip = tf.kind == ManeuverRules.CUE_SLIPSTREAM_IGNITE;
        float rRing = (slip ? 2.2F : 1.55F) + (slip ? 10.5F : 8.2F) * ease;
        float[] col = slip ? new float[]{1.0F, 0.30F, 0.88F} : new float[]{0.28F, 0.92F, 1.0F};
        WarpFx.drawSoftCuppedHalo(
            haloVc, m, tf.pos, tf.axis, rRing, -0.85F - 1.15F * ease, col, fade * 0.92F, rot);
    }

    /** Draws a camera-facing pitch-black Singularity Event Horizon Void Disc inside Slipstream Ignition &amp; Graviton Slam. */
    private static void renderSingularityVoidSphere(VertexConsumer voidVc, Matrix4f m, Transit tf, float age, Vec3 cam) {
        if (age >= 0.78F) return;
        float norm = age / 0.78F;
        float pop = norm < 0.12F ? (norm / 0.12F) : (1.0F - (norm - 0.12F) / 0.88F);
        float radius = (tf.kind == ManeuverRules.CUE_GRAVITON_SLAM ? 2.85F : 2.35F) * (float) Math.sqrt(Math.max(0F, pop));
        float alpha = 0.95F * pop * opacity;
        if (radius <= 0.08F || alpha <= 0.02F) return;

        Vec3 center = tf.kind == ManeuverRules.CUE_GRAVITON_SLAM ? tf.pos.add(0, 0.55, 0) : tf.pos;
        Vec3 toCam = cam.subtract(center);
        Vec3 normal = toCam.lengthSqr() > 1.0E-4 ? toCam.normalize() : new Vec3(0, 0, 1);
        Vec3 u = FxDraw.perp(normal).scale(radius);
        Vec3 v = normal.cross(u).normalize().scale(radius);
        int segs = 20;
        for (int i = 0; i < segs; i++) {
            double a0 = i * Math.PI * 2.0 / segs, a1 = (i + 1) * Math.PI * 2.0 / segs;
            Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            // Dense pitch-black event horizon inner 78% -> smooth feather out to 100%
            Vec3 i0 = center.add(d0.scale(0.78)), i1 = center.add(d1.scale(0.78));
            put(voidVc, m, center, 0.008F, 0.002F, 0.018F, alpha);
            put(voidVc, m, i0, 0.012F, 0.004F, 0.028F, alpha * 0.94F);
            put(voidVc, m, i1, 0.012F, 0.004F, 0.028F, alpha * 0.94F);
            put(voidVc, m, center, 0.008F, 0.002F, 0.018F, alpha);

            put(voidVc, m, i0, 0.012F, 0.004F, 0.028F, alpha * 0.94F);
            put(voidVc, m, center.add(d0), 0.02F, 0.005F, 0.05F, 0F);
            put(voidVc, m, center.add(d1), 0.02F, 0.005F, 0.05F, 0F);
            put(voidVc, m, i1, 0.012F, 0.004F, 0.028F, alpha * 0.94F);
        }
    }

    /**
     * Volumetric crossed {@link SiRenderTypes#PLASMA_STREAM_TEX} axial Doppler plumes &amp; Graviton collapse pillars.
     */
    private static void renderTransitStream(VertexConsumer streamVc, Matrix4f m, Transit tf, float age, float timeSec) {
        if (tf.kind == ManeuverRules.CUE_DECOHERENCE_COLLAPSE) return;
        float ease = 1F - (1F - age) * (1F - age);
        float fade = (float) Math.pow(1F - age, 1.65) * opacity;
        if (fade <= 0.008F) return;

        if (tf.kind == ManeuverRules.CUE_GRAVITON_SLAM) {
            Vec3 up = new Vec3(0, 1, 0), hx = new Vec3(1, 0, 0), hz = new Vec3(0, 0, 1);
            float pillarH = 7.5F * (1F - age * 0.35F);
            float pw = 0.65F * (1F - 0.55F * age);
            float u0 = -timeSec * 2.2F, u1 = u0 + 1.8F;
            for (Vec3 s : new Vec3[]{hx.scale(pw), hz.scale(pw)}) {
                emitTexturedQuad(streamVc, m,
                    tf.pos.subtract(s), tf.pos.add(up.scale(pillarH)).subtract(s),
                    tf.pos.add(up.scale(pillarH)).add(s), tf.pos.add(s),
                    u0, u1, new float[]{1.0F, 0.86F, 0.48F}, new float[]{0.68F, 0.36F, 1.0F}, fade * 0.82F, 0F);
            }
            return;
        }

        Vec3 t = FxDraw.perp(tf.axis), bn = tf.axis.cross(t).normalize();
        boolean slip = tf.kind == ManeuverRules.CUE_SLIPSTREAM_IGNITE;
        double len = (slip ? 24.0 : 15.0) * (0.45 + 0.55 * ease);
        double width = (slip ? 0.68 : 0.48) * (1.0 - 0.45 * age);
        Vec3 tail = tf.pos.subtract(tf.axis.scale(len * 0.35));
        Vec3 head = tf.pos.add(tf.axis.scale(len * 0.65));
        float[] midCol = slip ? new float[]{1.0F, 0.42F, 0.90F} : new float[]{0.36F, 0.94F, 1.0F};
        float[] endCol = new float[]{0.52F, 0.30F, 1.0F};
        float uBase = -timeSec * 3.0F;
        for (Vec3 s : new Vec3[]{t.scale(width), bn.scale(width)}) {
            emitTexturedQuad(streamVc, m, tail.subtract(s), tf.pos.subtract(s), tf.pos.add(s), tail.add(s),
                uBase, uBase + 1.4F, endCol, midCol, 0F, fade * 0.86F);
            emitTexturedQuad(streamVc, m, tf.pos.subtract(s), head.subtract(s), head.add(s), tf.pos.add(s),
                uBase + 1.4F, uBase + 3.2F, midCol, new float[]{1.0F, 0.96F, 1.0F}, fade * 0.86F, 0F);
        }
    }

    private static void emitTexturedQuad(VertexConsumer vc, Matrix4f m,
                                         Vec3 p0L, Vec3 p1L, Vec3 p1R, Vec3 p0R,
                                         float u0, float u1, float[] c0, float[] c1, float a0, float a1) {
        SiFxBuffers.uvVertex(
            vc, m, (float) p0L.x, (float) p0L.y, (float) p0L.z, u0, 0.02F, c0[0], c0[1], c0[2], a0, true);
        SiFxBuffers.uvVertex(
            vc, m, (float) p1L.x, (float) p1L.y, (float) p1L.z, u1, 0.02F, c1[0], c1[1], c1[2], a1, true);
        SiFxBuffers.uvVertex(
            vc, m, (float) p1R.x, (float) p1R.y, (float) p1R.z, u1, 0.98F, c1[0], c1[1], c1[2], a1, true);
        SiFxBuffers.uvVertex(
            vc, m, (float) p0R.x, (float) p0R.y, (float) p0R.z, u0, 0.98F, c0[0], c0[1], c0[2], a0, true);
    }
}
