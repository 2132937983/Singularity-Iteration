// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.item;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.BeamFx;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.tools.NanoBowMode;
import com.miophas.singularity_iteration.common.item.tools.NanoBowPackets;
import com.miophas.singularity_iteration.common.item.tools.NanoEnergyArrow;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nano_bow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix4f;

/**
 * 0.1.11.328 (bow audit, batch C): how the Nano Bow feels and looks on the client.
 *
 * <ul>
 *   <li><b>Draw.</b> The first-person pull follows the bow's own 5-tick draw (B-03: it used the vanilla 20-tick curve, so the
 *   shot was full while the arms were a quarter back); held overcharged the bow trembles.</li>
 *   <li><b>Zoom.</b> The view narrows as the string comes back, as with a vanilla bow (B-04), a little more overcharged.</li>
 *   <li><b>Hard light.</b> A nano arrow draws a straight cyan bar of hard light behind it, wider and whiter overcharged
 *   (B-09: a vanilla crit trail, dotted at 15 blocks a tick); the energy arrow is that light alone. The trail fades when the
 *   arrow stops.</li>
 * </ul>
 * 0.1.11.354 (bow modes): every mode in its colour. The draw follows the mode's own length (the sniper's 1.5 s zooms in to a
 * scope); rapid fire shakes the bow harder as it spins up. Rapid arrows are short streaks, the sniper's leaves its whole path
 * glowing for a second, the explosive arrow's head blinks red and trails smoke, the chain arrow crackles. The chain's marks
 * are hexagons turning round the marked mobs, and each jump a jagged arc from one to the next.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class NanoBowClient implements IClientItemExtensions {
    public static final NanoBowClient INSTANCE = new NanoBowClient();

    private NanoBowClient() {}

    /** Nano cyan. */
    public static final int CYAN = 0x4FF3FF;
    /** Trail length behind the head (blocks), overcharged; ticks it takes to fade once the arrow stops. */
    static final float TRAIL = 5F, TRAIL_OVER = 8F;
    static final int FADE = 10;
    /** 0.1.11.354: the sniper's path stays this many ticks; an arc shows this long; a mark at most this long. */
    static final int SNIPER_FADE = 24, ARC_TICKS = 12, MARK_TICKS = 60;

    private record Trail(Vec3 start, Vec3 last, long stillSince) { }
    private record Mark(boolean over, NanoBowMode mode) { }
    private record Arc(int from, int to, long at) { }

    private static final Map<Integer, Mark> MARKS = new HashMap<>();
    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    private static final List<Arc> ARCS = new ArrayList<>();
    private static final Map<Integer, Long> CHAIN_MARKS = new HashMap<>();
    private static ClientLevel marksOf;

    private static void check(ClientLevel level) {
        if (level != marksOf) { MARKS.clear(); TRAILS.clear(); ARCS.clear(); CHAIN_MARKS.clear(); marksOf = level; }
    }

    /** A nano arrow came into view ({@code NanoArrowMark}). */
    public static void mark(int entity, boolean over, byte mode) {
        check(Minecraft.getInstance().level);
        MARKS.put(entity, new Mark(over, NanoBowMode.byId(mode)));
    }

    /** 0.1.11.354: a chain mark ({@link NanoBowPackets.Fx}). */
    public static void fx(byte kind, int a, int b) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        check(level);
        long now = level.getGameTime();
        switch (kind) {
            case NanoBowPackets.ARC -> { ARCS.add(new Arc(a, b, now)); CHAIN_MARKS.put(b, now); }
            case NanoBowPackets.MARK -> CHAIN_MARKS.put(a, now);
            case NanoBowPackets.BURST -> CHAIN_MARKS.remove(a);
            default -> { }
        }
    }

    /** The draw 0..1 of a bow held {@code ticks} (fractional) ticks, by the arrow speed as the shot. */
    static float pull(float ticks) {
        if (ticks <= 0) return 0;
        float v = (ticks * ticks + ticks * 2) / 5F;
        return Math.min(v, mio_icif_nano_bow.MAX_VELOCITY) / mio_icif_nano_bow.MAX_VELOCITY;
    }

    /** 0.1.11.354: the draw 0..1 in {@code mode}: the long draws ease out over their own length; rapid fire half drawn. */
    static float pull(float ticks, NanoBowMode mode) {
        if (mode == NanoBowMode.RAPID) return ticks > 0 ? 0.4F : 0;
        if (mode.fullTicks <= mio_icif_nano_bow.FULL_TICKS) return pull(ticks);
        float t = Mth.clamp(ticks / mode.fullTicks, 0, 1);
        return 1 - (1 - t) * (1 - t);
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick,
                                           float equipProcess, float swingProcess) {
        if (!player.isUsingItem() || player.getUseItemRemainingTicks() <= 0) return false;
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (player.getUsedItemHand() != hand || player.getUseItem() != stack) return false;
        NanoBowMode mode = NanoBowMode.of(stack);
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        // vanilla ItemInHandRenderer, the bow case, with the nano bow's draw
        pose.translate(i * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
        pose.translate(i * -0.2785682F, 0.18344387F, 0.15731531F);
        pose.mulPose(Axis.XP.rotationDegrees(-13.935F));
        pose.mulPose(Axis.YP.rotationDegrees(i * 35.3F));
        pose.mulPose(Axis.ZP.rotationDegrees(i * -9.785F));
        float held = player.getTicksUsingItem() + partialTick;
        float f = pull(held, mode);
        if (f > 0.1F) {
            float tremble = Mth.sin((held - 0.1F) * 1.3F) * (f - 0.1F) * 0.004F;
            if (mode == NanoBowMode.NORMAL && mio_icif_nano_bow.overcharged((int) held)) tremble += Mth.sin(held * 7.3F) * 0.006F;
            // 0.1.11.354: rapid fire shakes as it spins up; the explosive core hums at the full draw
            if (mode == NanoBowMode.RAPID) tremble += Mth.sin(held * 11.7F) * 0.008F * Math.min(1, held / 12F);
            if (mode == NanoBowMode.EXPLOSIVE && f >= 1) tremble += Mth.sin(held * 5.1F) * 0.004F;
            pose.translate(0, tremble, 0);
        }
        pose.translate(0, 0, f * 0.04F);
        pose.scale(1.0F, 1.0F, 1.0F + f * 0.2F);
        pose.mulPose(Axis.YN.rotationDegrees(i * 45.0F));
        return true;
    }

    @SubscribeEvent
    static void fov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof mio_icif_nano_bow)) return;
        NanoBowMode mode = NanoBowMode.of(player.getUseItem());
        float held = player.getTicksUsingItem() + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        float f = pull(held, mode);
        float zoom = switch (mode) {
            case SNIPER -> 1 - 0.55F * f;   // 0.1.11.354: the scope
            case RAPID -> 0.97F;
            default -> 1 - 0.15F * f * f - (mode == NanoBowMode.NORMAL && mio_icif_nano_bow.overcharged((int) held) ? 0.03F : 0);
        };
        event.setNewFovModifier(event.getNewFovModifier() * Mth.lerp(Minecraft.getInstance().options.fovEffectScale().get().floatValue(), 1.0F, zoom));
    }

    /** 0.1.11.354: smoke behind the explosive arrow, sparks off the chain arrow, while they fly. */
    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || MARKS.isEmpty()) return;
        for (var e : MARKS.entrySet()) {
            NanoBowMode mode = e.getValue().mode();
            if (mode != NanoBowMode.EXPLOSIVE && mode != NanoBowMode.CHAIN) continue;
            Entity arrow = level.getEntity(e.getKey());
            if (arrow == null || arrow.position().distanceToSqr(arrow.xo, arrow.yo, arrow.zo) < 1.0E-4) continue;
            Vec3 p = arrow.position();
            if (mode == NanoBowMode.EXPLOSIVE) level.addParticle(ParticleTypes.SMOKE, p.x, p.y, p.z, 0, 0.02, 0);
            else if (level.getRandom().nextInt(2) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 0, 0, 0);
        }
    }

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles)) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        check(level);
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = null;
        long time = level.getGameTime();
        float scale = FcsClientConfig.flashScale();
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof AbstractArrow arrow)) continue;
            boolean energy = arrow instanceof NanoEnergyArrow;
            Mark mark = MARKS.get(arrow.getId());
            if (!energy && mark == null) continue;
            NanoBowMode mode = mark != null ? mark.mode() : NanoBowMode.NORMAL;
            boolean strong = mark != null ? mark.over() : arrow.getPierceLevel() > 0;
            Trail tr = TRAILS.get(arrow.getId());
            Vec3 pos = arrow.position();
            if (tr == null) tr = new Trail(new Vec3(arrow.xo, arrow.yo, arrow.zo), pos, -1);
            if (pos.distanceToSqr(tr.last) > 1.0E-6) tr = new Trail(tr.start, pos, -1);
            else if (tr.stillSince < 0 && arrow.tickCount > 1) tr = new Trail(tr.start, pos, time);
            TRAILS.put(arrow.getId(), tr);
            int fadeTicks = mode == NanoBowMode.SNIPER ? SNIPER_FADE : FADE;
            float fade = tr.stillSince < 0 ? 1 : 1 - (time - tr.stillSince + partial) / fadeTicks;
            if (fade <= 0 && !energy) continue;
            Vec3 head = arrow.getPosition(partial);
            Vec3 v = arrow.getDeltaMovement();
            Vec3 dir = v.lengthSqr() > 1.0E-6 ? v.normalize() : head.subtract(tr.start).normalize();
            if (dir.lengthSqr() < 1.0E-6) continue;
            float length = switch (mode) {
                case RAPID -> 2.5F;
                case FRAME -> 4F;
                case SNIPER -> 160F;   // the whole path
                default -> strong ? TRAIL_OVER : TRAIL;
            };
            double back = Math.min(length, head.distanceTo(tr.start));
            Vec3 tail = head.subtract(dir.scale(back));
            Vec3 toCam = cam.subtract(head);
            toCam = toCam.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : toCam.normalize();
            if (vc == null) vc = buffers.getBuffer(SiRenderTypes.ENERGY_BEAM);
            float width = switch (mode) {
                case RAPID -> 0.014F;
                case SNIPER -> 0.045F;
                case FRAME -> 0.018F;
                default -> strong ? 0.035F : 0.022F;
            } * (energy ? 1.3F : 1F);
            int color = mode.color;
            if (mode == NanoBowMode.EXPLOSIVE && (time / 2) % 2 == 0) color = 0xFFD0C8;
            if (fade > 0) {
                BeamFx.bolt(vc, m, head.subtract(cam), tail.subtract(cam), toCam, color, width, Math.min(1, fade) * scale);
                if (mode == NanoBowMode.SNIPER)   // the white core of the path
                    BeamFx.bolt(vc, m, head.subtract(cam), tail.subtract(cam), toCam, 0xFFFFFF, width * 0.35F, Math.min(1, fade) * scale);
            }
            // the energy arrow is the light alone: a bright head where the shaft would be
            if (energy) BeamFx.bolt(vc, m, head.subtract(cam), head.subtract(dir.scale(mode == NanoBowMode.RAPID ? 0.4 : 0.7)).subtract(cam), toCam,
                strong ? 0xBFFBFF : color, width * 1.8F, scale);
        }
        vc = chainFx(level, m, cam, buffers, vc, time, partial, scale);
        if (vc != null) buffers.endBatch(SiRenderTypes.ENERGY_BEAM);
        if (TRAILS.size() > 256) TRAILS.keySet().removeIf(id -> level.getEntity(id) == null);
        if (MARKS.size() > 256) MARKS.keySet().removeIf(id -> level.getEntity(id) == null);
    }

    /** 0.1.11.354: the chain's arcs and the hexagons round the marked mobs. */
    private static VertexConsumer chainFx(ClientLevel level, Matrix4f m, Vec3 cam, MultiBufferSource.BufferSource buffers, VertexConsumer vc,
                                          long time, float partial, float scale) {
        ARCS.removeIf(a -> time - a.at > ARC_TICKS);
        CHAIN_MARKS.values().removeIf(at -> time - at > MARK_TICKS);
        if (ARCS.isEmpty() && CHAIN_MARKS.isEmpty()) return vc;
        if (vc == null) vc = buffers.getBuffer(SiRenderTypes.ENERGY_BEAM);
        int violet = NanoBowMode.CHAIN.color;
        java.util.Random rnd = new java.util.Random(time * 31);
        for (Arc arc : ARCS) {
            Entity a = level.getEntity(arc.from), b = level.getEntity(arc.to);
            if (a == null || b == null) continue;
            Vec3 p0 = a.getPosition(partial).add(0, a.getBbHeight() * 0.55, 0), p1 = b.getPosition(partial).add(0, b.getBbHeight() * 0.55, 0);
            float alpha = (1 - (time - arc.at + partial) / ARC_TICKS) * scale;
            if (alpha <= 0) continue;
            Vec3 prev = p0;
            double lift = p0.distanceTo(p1) * 0.18;
            for (int i = 1; i <= 8; i++) {
                double f = i / 8.0;
                Vec3 next = p0.lerp(p1, f).add(0, Math.sin(f * Math.PI) * lift, 0);
                if (i < 8) next = next.add(rnd.nextGaussian() * 0.12, rnd.nextGaussian() * 0.12, rnd.nextGaussian() * 0.12);
                Vec3 toCam = cam.subtract(next).normalize();
                BeamFx.bolt(vc, m, next.subtract(cam), prev.subtract(cam), toCam, violet, 0.06F, alpha * 0.8F);
                BeamFx.bolt(vc, m, next.subtract(cam), prev.subtract(cam), toCam, 0xFFFFFF, 0.018F, alpha);
                prev = next;
            }
        }
        for (var e : CHAIN_MARKS.entrySet()) {
            Entity mob = level.getEntity(e.getKey());
            if (mob == null) continue;
            float age = time - e.getValue() + partial;
            Vec3 c = mob.getPosition(partial).add(0, mob.getBbHeight() * 0.5, 0);
            double r = mob.getBbWidth() * 0.9 + 0.25 + 0.05 * Mth.sin(age * 0.9F);
            float turn = age * 0.12F;
            for (int i = 0; i < 6; i++) {
                double t0 = turn + i * Math.PI / 3, t1 = turn + (i + 1) * Math.PI / 3;
                Vec3 q0 = c.add(Math.cos(t0) * r, 0, Math.sin(t0) * r), q1 = c.add(Math.cos(t1) * r, 0, Math.sin(t1) * r);
                Vec3 toCam = cam.subtract(q0).normalize();
                BeamFx.bolt(vc, m, q1.subtract(cam), q0.subtract(cam), toCam, violet, 0.035F, 0.9F * scale);
            }
        }
        return vc;
    }
}
