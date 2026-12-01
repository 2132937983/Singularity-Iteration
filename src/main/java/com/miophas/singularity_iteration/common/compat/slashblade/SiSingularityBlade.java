// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.armory.blade.BladeTargets;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.armory.blade.CutPlane;
import com.miophas.singularity_iteration.common.armory.blade.HorizonMath;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Timeline;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Variant;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.split.EntityShatterPacket;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import mods.flammpfeil.slashblade.ability.StunManager;
import mods.flammpfeil.slashblade.event.handler.FallHandler;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.242 (SlashBlade collab R4): the singularity blade's slash art, the event horizon ({@code mio_icif:event_horizon}).
 *
 * <p>The containment opens along the edge for a moment: the cut, on tick {@link CollabBlade#HORIZON_CUT_TICK}, leaves a black
 * slit ahead of the wielder, which closes to a point, a small black hole. The enemies in reach and sight are held and drawn
 * into a circle round it ({@link HorizonMath#pull}); tidal force stretches them. On the click, tick {@link
 * CollabBlade#HORIZON_CLICK_TICK}, it begins to evaporate: the smaller it is, the hotter. It goes dark, and on tick {@link
 * CollabBlade#HORIZON_BURST_TICK} it bursts: one hit of the blade on everything near, thrown outward. All of it comes from
 * {@link SiArtClock}; when the wielder is gone or puts the blade away the hole closes and there is no burst. Normal, just
 * and super differ in reach and damage only.
 */
final class SiSingularityBlade {
    private SiSingularityBlade() {}

    /** The motion ({@code tools/models/singularity_sa_motion.py}): the blade's file and the body's, 78 frames (52 ticks). */
    static final ResourceLocation BLADE_MOTION = SiSlashBladeContent.id("combostate/singularity_horizon.vmd"),
        BODY_MOTION = SiSlashBladeContent.id("combostate/singularity_horizon_pl.vmd");
    static final int MOTION_FRAMES = 78;
    private static final int BLUE_WHITE = 0xBFE0FF;
    private static final float[] RADIUS = {0.42F, 0.46F, 0.6F};
    /** How high the hole is over the ground, at least. */
    private static final double HEIGHT = 1.9;

    static ComboState eventHorizon(Variant v) {
        Timeline t = new Timeline();
        t.put(1, user -> SiSlashBladeContent.sound(user, SoundEvents.WARDEN_SONIC_CHARGE, 0.7F, 1.3F));
        t.put(CollabBlade.HORIZON_CUT_TICK, user -> cut(user, v));
        return ComboState.Builder.newInstance().startAndEnd(0, MOTION_FRAMES).priority(50).motionLoc(BLADE_MOTION)
            // clicks do nothing until the burst (frame 60 is just after tick 39)
            .next(ComboState.TimeoutNext.buildFromFrame(60, user -> SiSlashBladeContent.sb("none")))
            .nextOfTimeout(user -> SiSlashBladeContent.sb("none"))
            .addClickAction(SiSlashBladeServer::pay)
            .addTickAction(t.build())
            .addTickAction(FallHandler::fallDecrease)
            .build();
    }

    private static void cut(LivingEntity user, Variant v) {
        if (!(user.level() instanceof ServerLevel level)) return;
        int i = v.ordinal();
        Vec3 hole = place(user, level);
        double reach = CollabBlade.HORIZON_PULL[i];
        List<LivingEntity> drawn = SiSlashBladeContent.targets(user, hole, reach);
        drawn.removeIf(e -> BladeTargets.distanceSqr(e, hole) > reach * reach || !sees(level, hole, e));
        drawn.sort(Comparator.comparingDouble(e -> BladeTargets.distanceSqr(e, hole)));
        List<LivingEntity> held = new ArrayList<>(drawn.subList(0, Math.min(drawn.size(), CollabBlade.HORIZON_MAX)));
        int burst = CollabBlade.HORIZON_BURST_TICK - CollabBlade.HORIZON_CUT_TICK;
        for (LivingEntity e : held) StunManager.setStun(e, burst + 2L);
        int[] ids = new int[held.size() + 1];
        ids[0] = user.getId();
        for (int k = 0; k < held.size(); k++) ids[k + 1] = held.get(k).getId();
        send(level, hole, user.getLookAngle(), BladeFxPacket.SINGULARITY_CUT, RADIUS[i], v, ids);
        for (int tick = CollabBlade.HORIZON_POINT_TICK; tick < CollabBlade.HORIZON_BURST_TICK; tick++) {
            double strength = Math.min(1, (tick - CollabBlade.HORIZON_POINT_TICK + 1) / 6.0);
            after(tick, user, level, () -> pull(level, hole, held, strength));
        }
        int[] own = {user.getId()};
        after(CollabBlade.HORIZON_POINT_TICK, user, level, () -> {
            SiNanoBlade.play(level, hole, SoundEvents.BEACON_DEACTIVATE, 1.2F, 0.5F);
            SiNanoBlade.play(level, hole, mio_icif_sounds.FIELD_ON.get(), 0.8F, 0.5F);
        });
        after(CollabBlade.HORIZON_CLICK_TICK, user, level, () -> {
            SiNanoBlade.sheathe(level, user.position());
            SiNanoBlade.play(level, hole, SoundEvents.BEACON_POWER_SELECT, 1.2F, 0.6F);
            SiNanoBlade.play(level, hole, mio_icif_sounds.DECOHERENCE.get(), 0.6F, 1.3F);
            send(level, hole, Vec3.ZERO, BladeFxPacket.SINGULARITY_CLICK, 0, v, own);
        });
        after(CollabBlade.HORIZON_BURST_TICK, user, level, () -> burst(user, level, hole, v, held));
        SiNanoBlade.play(level, user.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.2F);
        SiNanoBlade.play(level, user.position(), SoundEvents.TRIDENT_THROW.value(), 0.8F, 0.7F);
        SiNanoBlade.play(level, hole, mio_icif_sounds.PHASE_OFF.get(), 0.9F, 0.6F);
    }

    /** Runs {@code action} on a tick of the motion, counted from the cut. */
    private static void after(int tick, LivingEntity user, ServerLevel level, Runnable action) {
        SiArtClock.after(tick - CollabBlade.HORIZON_CUT_TICK, user, level, CollabBlade.SINGULARITY, action);
    }

    /** Ahead of the wielder, in front of a wall, and clear of the ground. */
    private static Vec3 place(LivingEntity user, ServerLevel level) {
        Vec3 eye = user.getEyePosition(), aim = CutPlane.aim(user.getXRot(), user.getYRot());
        var wall = level.clip(new ClipContext(eye, eye.add(aim.scale(CollabBlade.HORIZON_DISTANCE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, user));
        Vec3 at = wall.getType() == HitResult.Type.MISS ? wall.getLocation() : wall.getLocation().subtract(aim.scale(0.8));
        var ground = level.clip(new ClipContext(at, at.add(0, -HEIGHT, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, user));
        if (ground.getType() == HitResult.Type.MISS) return at;
        Vec3 up = new Vec3(at.x, ground.getLocation().y + HEIGHT, at.z);
        var ceiling = level.clip(new ClipContext(at, up, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, user));
        return ceiling.getType() == HitResult.Type.MISS ? up : at;
    }

    private static boolean sees(ServerLevel level, Vec3 hole, LivingEntity e) {
        for (double h : new double[]{0.5, 0.9})
            if (level.clip(new ClipContext(hole, e.position().add(0, e.getBbHeight() * h, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e))
                .getType() == HitResult.Type.MISS) return true;
        return false;
    }

    private static void pull(ServerLevel level, Vec3 hole, List<LivingEntity> held, double strength) {
        for (LivingEntity e : held) {
            if (!e.isAlive() || e.isRemoved() || e.level() != level || !BladeTargets.movable(e)) continue;
            double resistance = e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            if (resistance >= 1) continue;
            Vec3 v = HorizonMath.pull(e.position().add(0, e.getBbHeight() * 0.5, 0), hole, strength, resistance);
            e.setDeltaMovement(v.add(0, e.isNoGravity() ? 0 : e.getGravity(), 0));
            e.fallDistance = 0;
            e.hurtMarked = true;
        }
    }

    private static void burst(LivingEntity user, ServerLevel level, Vec3 hole, Variant v, List<LivingEntity> held) {
        int i = v.ordinal();
        double reach = CollabBlade.HORIZON_BURST[i];
        List<LivingEntity> hit = SiSlashBladeContent.targets(user, hole, reach);
        hit.removeIf(e -> !held.contains(e) && !sees(level, hole, e));
        send(level, hole, Vec3.ZERO, BladeFxPacket.SINGULARITY_BURST, (float) reach, v, new int[]{user.getId()});
        List<Integer> killed = new ArrayList<>();
        for (LivingEntity e : hit) {
            if (e.isAlive()) {
                SiBladePassives.bursting = true;
                try {
                    SiSlashBladeContent.strike(user, e, hole, CollabBlade.HORIZON_DAMAGE[i]);
                } finally {
                    SiBladePassives.bursting = false;
                }
            }
            Vec3 out = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(hole);
            double keep = 1 - Math.min(1, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (BladeTargets.movable(e)) e.setDeltaMovement((out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize()).scale(1.1 * keep).add(0, 0.4 * keep, 0));
            e.hurtMarked = true;
            if (e.isDeadOrDying()) killed.add(e.getId());
        }
        if (!killed.isEmpty())
            PacketDistributor.sendToPlayersNear(level, null, hole.x, hole.y, hole.z, 96,
                new EntityShatterPacket(killed.stream().mapToInt(Integer::intValue).toArray(), BLUE_WHITE));
        SiNanoBlade.play(level, hole, SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.7F);
        SiNanoBlade.play(level, hole, SoundEvents.WARDEN_SONIC_BOOM, 0.9F, 1.3F);
        SiNanoBlade.play(level, hole, mio_icif_sounds.RESONANCE_BURST.get(), 1.0F, 0.6F);
    }

    private static void send(ServerLevel level, Vec3 hole, Vec3 look, byte kind, float p1, Variant v, int[] ids) {
        int flags = v == Variant.SUPER ? BladeFxPacket.FLAG_SUPER : v == Variant.JUST ? BladeFxPacket.FLAG_JUST : BladeFxPacket.FLAG_NORMAL;
        PacketDistributor.sendToPlayersNear(level, null, hole.x, hole.y, hole.z, 96, BladeFxPacket.of(kind, hole, look, p1, 0F, flags, ids));
    }
}
