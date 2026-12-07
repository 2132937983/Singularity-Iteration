// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.suit.SmartGuidance;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * 0.1.11.332 (quantum module look, smart guidance, all as recommended in the demo): what a guided shot looks like in the
 * world. The HUD lock frame stays as it was ({@link SmartGuidanceClient}).
 *
 * <ul>
 *   <li>Each guided shot ({@code FX_GUIDED}, everyone within {@link SmartGuidance#MARK_RANGE} blocks) draws a thin red trail
 *   of the path it really flew, the last {@link #TRAIL_TICKS} ticks (0.6 s) fading out; a red glow at the nose; small white
 *   puffs to the side where it turns hard. Mk.II: a gold edge round the trail. The shooter's own trail is drawn at half
 *   strength for the first {@link #NEAR_TICKS} ticks in first person, so it does not cover the view. A short chirp when it
 *   leaves.</li>
 *   <li>A hit on a creature ({@code FX_GUIDE_HIT}, the shooter only): the red lock diamond closes on it and flashes, with a
 *   light "ding".</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SmartGuidanceFx {
    private SmartGuidanceFx() {}

    static final int RED = 0xFF4D6D, GOLD = 0xFFC94D;
    /** Ticks of path the trail keeps; ticks a mark waits for its projectile; first-person half strength; hit diamond. */
    static final int TRAIL_TICKS = 12, WAIT_TICKS = 40, NEAR_TICKS = 4, HIT_TICKS = 8, PUFF_TICKS = 8;
    /** Degrees of heading change in one tick that count as a hard turn (Mk.I turns at most 14). */
    static final double HARD_TURN = 9;

    /** One guided shot: where it was each tick. */
    private static final class Shot {
        final int shooter, tier;
        final long born;
        final List<Vec3> path = new ArrayList<>();
        final List<Long> at = new ArrayList<>();
        Vec3 heading;
        long gone = -1, lastPuff = Long.MIN_VALUE;
        boolean seen;

        Shot(int shooter, int tier, long born) { this.shooter = shooter; this.tier = tier; this.born = born; }
    }

    private record Puff(Vec3 at, Vec3 side, long born) { }
    private record Hit(int entity, Vec3 at, int tier, long born) { }

    private static final Int2ObjectOpenHashMap<Shot> SHOTS = new Int2ObjectOpenHashMap<>();
    private static final List<Puff> PUFFS = new ArrayList<>();
    private static final List<Hit> HITS = new ArrayList<>();
    private static ClientLevel of;

    private static boolean level(ClientLevel level) {
        if (level == null) return false;
        if (level != of) { SHOTS.clear(); PUFFS.clear(); HITS.clear(); of = level; }
        return true;
    }

    static float strength() {
        return FcsClientConfig.quantumFx();
    }

    /** {@code FX_GUIDED}: the projectile {@code fx.entityId()} is a guided shot. */
    public static void marked(NanoPackets.Fx fx) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!level(level)) return;
        if (SHOTS.size() > 256) SHOTS.clear();
        SHOTS.put(fx.entityId(), new Shot((int) fx.b(), (int) fx.a(), level.getGameTime()));
        // a short chirp: a high bit note over a faint launch hiss
        level.playLocalSound(fx.x(), fx.y(), fx.z(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.22F, 1.9F, false);
        level.playLocalSound(fx.x(), fx.y(), fx.z(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.12F, 2.0F, false);
    }

    /** {@code FX_GUIDE_HIT}: the own guided shot hit {@code fx.entityId()}. */
    public static void hit(NanoPackets.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (!level(mc.level)) return;
        if (HITS.size() > 32) HITS.remove(0);
        HITS.add(new Hit(fx.entityId(), new Vec3(fx.x(), fx.y(), fx.z()), (int) fx.a(), mc.level.getGameTime()));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.75F, 0.3F));
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level != of) return;
        long now = level.getGameTime();
        for (Iterator<Int2ObjectMap.Entry<Shot>> it = SHOTS.int2ObjectEntrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Shot s = en.getValue();
            step(level, en.getIntKey(), s, now);
            if (s.gone >= 0 ? now - s.gone > TRAIL_TICKS : !s.seen && now - s.born > WAIT_TICKS) it.remove();
        }
        PUFFS.removeIf(p -> now - p.born > PUFF_TICKS);
        HITS.removeIf(h -> now - h.born > HIT_TICKS);
    }

    /** One tick of a shot: a new path point while its projectile flies, the hard turns as puffs. */
    static void step(ClientLevel level, int id, Shot s, long now) {
        if (s.gone >= 0) return;
        Entity e = level.getEntity(id);
        if (e == null || e.isRemoved()) {
            if (s.seen) s.gone = now;
            return;
        }
        Vec3 pos = e.position();
        if (s.seen && !s.path.isEmpty() && pos.distanceToSqr(s.path.get(s.path.size() - 1)) < 1.0E-4) {
            s.gone = now;                                                   // stuck in a block or a creature
            return;
        }
        s.seen = true;
        if (!s.path.isEmpty()) {
            Vec3 d = pos.subtract(s.path.get(s.path.size() - 1));
            if (d.lengthSqr() > 1.0E-6) {
                Vec3 h = d.normalize();
                if (s.heading != null && now - s.lastPuff >= 3) {
                    double turn = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, h.dot(s.heading)))));
                    if (turn > HARD_TURN && strength() > 0) {
                        Vec3 side = h.subtract(s.heading);                 // the thrust pushes away from the turn
                        side = side.lengthSqr() < 1.0E-6 ? Vec3.ZERO : side.normalize().scale(-1);
                        PUFFS.add(new Puff(pos, side, now));
                        s.lastPuff = now;
                    }
                }
                s.heading = h;
            }
        }
        s.path.add(pos);
        s.at.add(now);
        while (!s.at.isEmpty() && now - s.at.get(0) > TRAIL_TICKS) { s.path.remove(0); s.at.remove(0); }
    }

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles)) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        float k = strength();
        if (level == null || level != of || k <= 0 || (SHOTS.isEmpty() && PUFFS.isEmpty() && HITS.isEmpty())) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        float[] red = FxDraw.rgb(RED), gold = FxDraw.rgb(GOLD);
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        boolean any = false;
        for (var en : SHOTS.int2ObjectEntrySet()) {
            Shot s = en.getValue();
            if (s.path.isEmpty()) continue;
            float own = mc.player != null && s.shooter == mc.player.getId() && firstPerson && time - s.born < NEAR_TICKS ? 0.5F : 1F;
            float kk = k * own;
            // the nose: the projectile now, else where it ended
            Entity e = s.gone < 0 ? level.getEntity(en.getIntKey()) : null;
            Vec3 nose = e != null ? e.getPosition(partial) : s.path.get(s.path.size() - 1);
            int n = s.path.size();
            for (int i = 0; i < n; i++) {
                Vec3 a = s.path.get(i), b = i + 1 < n ? s.path.get(i + 1) : nose;
                if (a.distanceToSqr(b) < 1.0E-6) continue;
                float age = (float) (time - s.at.get(i));
                float fade = Math.max(0, 1 - age / TRAIL_TICKS);
                if (fade <= 0) continue;
                Vec3 ra = a.subtract(cam), rb = b.subtract(cam);
                if (s.tier >= 2) FxDraw.line(vc, m, ra, rb, Vec3.ZERO, 0.085F, gold[0], gold[1], gold[2], 0.45F * fade * kk);
                FxDraw.line(vc, m, ra, rb, Vec3.ZERO, 0.035F, red[0], red[1], red[2], 0.85F * fade * kk);
            }
            if (s.gone < 0) {
                Vec3 rn = nose.subtract(cam);
                float flicker = 0.85F + 0.15F * (float) Math.sin(time * 1.7 + en.getIntKey());
                FxDraw.disc(vc, m, rn, rn.scale(-1), 0.16F, red[0], red[1], red[2], 0.5F * flicker * kk, 12);
                FxDraw.disc(vc, m, rn, rn.scale(-1), 0.06F, 1F, 0.92F, 0.94F, 0.9F * kk, 8);
            }
            any = true;
        }
        for (Puff p : PUFFS) {
            float u = (float) ((time - p.born) / PUFF_TICKS);
            if (u < 0 || u > 1) continue;
            Vec3 at = p.at.add(p.side.scale(0.15 + 0.35 * u)).subtract(cam);
            FxDraw.disc(vc, m, at, at.scale(-1), 0.05F + 0.14F * u, 0.95F, 0.96F, 1F, 0.5F * (1 - u) * k, 10);
            any = true;
        }
        for (Hit h : HITS) {
            float u = (float) ((time - h.born) / HIT_TICKS);
            if (u < 0 || u > 1) continue;
            Entity e = level.getEntity(h.entity);
            Vec3 c = (e != null ? e.getPosition(partial).add(0, e.getBbHeight() * 0.55, 0) : h.at).subtract(cam);
            any |= diamond(vc, m, c, u, h.tier, red, gold, k);
        }
        if (any) SiFxBuffers.endGlow(buffers);
    }

    /** The lock diamond closing on a hit creature: from 1.2 to 0.25 blocks in the first half, then a flash and gone. */
    private static boolean diamond(VertexConsumer vc, Matrix4f m, Vec3 c, float u, int tier, float[] red, float[] gold, float k) {
        Vec3 view = c.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : c.normalize();
        Vec3 right = view.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(view).normalize();
        float close = Math.min(1, u * 2);
        double r = 1.2 - 0.95 * (1 - (1 - close) * (1 - close));
        float a = (u < 0.5F ? 0.6F + 0.4F * close : 1 - (u - 0.5F) * 2) * k;
        Vec3[] corner = { c.add(up.scale(r)), c.add(right.scale(r)), c.add(up.scale(-r)), c.add(right.scale(-r)) };
        for (int i = 0; i < 4; i++) {
            Vec3 a0 = corner[i], b0 = corner[(i + 1) % 4];
            if (tier >= 2) FxDraw.line(vc, m, a0, b0, Vec3.ZERO, 0.09F, gold[0], gold[1], gold[2], 0.4F * a);
            FxDraw.line(vc, m, a0, b0, Vec3.ZERO, 0.045F, red[0], red[1], red[2], a);
        }
        if (u >= 0.45F && u < 0.75F) {
            float f = 1 - Math.abs(u - 0.55F) / 0.2F;
            FxDraw.disc(vc, m, c, view.scale(-1), 0.35F, red[0], red[1], red[2], 0.6F * Math.max(0, f) * k, 14);
        }
        return true;
    }
}
