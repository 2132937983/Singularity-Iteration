// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.armory.blade.CutPlane;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Timeline;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Variant;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.split.EntitySplitPacket;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import mods.flammpfeil.slashblade.ability.StunManager;
import mods.flammpfeil.slashblade.event.handler.FallHandler;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.AttackManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.240 (SlashBlade collab R2): the nano blade's slash art, the monomolecular fault (registered as
 * {@code mio_icif:piezo_cleave} since 0.1.11.234, so the blades already made keep it).
 *
 * <p>The nanobots draw a single carbon nanotube out of the tip, so the cut reaches far. On tick {@link
 * CollabBlade#NANO_CUT_TICK} a hair of light crosses the field ({@link CutPlane}); every enemy on it is cut, and held, but
 * nothing shows. The blade is sheathed slowly, and on the click, tick {@link CollabBlade#NANO_CLICK_TICK}, all of them take
 * the damage at once: the killed fall apart along the cut, on the others it glows ({@link EntitySplitPacket}).
 *
 * <p>The click comes from the server's tick, not from the combo: once the cut is made, another click of the mouse does not
 * undo it. It is lost only when the wielder is gone, dead, or no longer holds the blade. A cut enemy is hit wherever it has
 * been moved to since, up to {@link #LOSE} blocks from the wielder. Normal, just and super differ in reach and damage only.
 */
final class SiNanoBlade {
    private SiNanoBlade() {}

    /** The motion ({@code tools/models/nano_sa_motion.py}): the blade's file and the body's, 63 frames (42 ticks). */
    static final ResourceLocation BLADE_MOTION = SiSlashBladeContent.id("combostate/nano_cut.vmd"),
        BODY_MOTION = SiSlashBladeContent.id("combostate/nano_cut_pl.vmd");
    static final int MOTION_FRAMES = 63;
    private static final double LOSE = 64;

    /** A cut enemy, and how high over its feet the cut goes through it. */
    private record Marked(LivingEntity entity, double height) {}

    /** A cut that waits for the click. */
    private record Pending(LivingEntity user, ServerLevel level, CutPlane plane, Variant variant, List<Marked> marked, int at) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    static ComboState nanoCut(Variant v) {
        Timeline t = new Timeline();
        t.put(1, user -> SiSlashBladeContent.sound(user, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.5F, 1.7F));
        t.put(CollabBlade.NANO_CUT_TICK, user -> cut(user, v));
        return ComboState.Builder.newInstance().startAndEnd(0, MOTION_FRAMES).priority(50).motionLoc(BLADE_MOTION)
            // clicks do nothing until the blade is sheathed, so the motion is not cut short (frame 37 is just after tick 24)
            .next(ComboState.TimeoutNext.buildFromFrame(37, user -> SiSlashBladeContent.sb("none")))
            .nextOfTimeout(user -> SiSlashBladeContent.sb("none"))
            .addTickAction(t.build())
            .addTickAction(FallHandler::fallDecrease)
            .build();
    }

    private static void cut(LivingEntity user, Variant v) {
        if (!(user.level() instanceof ServerLevel level)) return;
        int i = v.ordinal();
        CutPlane plane = CutPlane.of(user.getEyePosition().add(0, -0.4, 0), CutPlane.aim(user.getXRot(), user.getYRot()),
            CutPlane.ROLL, CollabBlade.NANO_CUT_LENGTH[i], CollabBlade.NANO_CUT_HALF_WIDTH[i]);
        List<LivingEntity> found = SiSlashBladeContent.targets(user, plane.origin().add(plane.forward().scale(plane.length() / 2)),
            plane.length() / 2 + plane.halfWidth());
        found.removeIf(e -> !plane.crosses(e.getBoundingBox()) || !user.hasLineOfSight(e));
        found.sort(Comparator.comparingDouble(e -> e.distanceToSqr(user)));
        List<Marked> marked = new ArrayList<>();
        for (LivingEntity e : found) {
            if (marked.size() >= CollabBlade.NANO_CUT_MAX) break;
            marked.add(new Marked(e, plane.heightThrough(e.position(), e.getBbHeight())));
            StunManager.setStun(e, CollabBlade.NANO_CLICK_TICK - CollabBlade.NANO_CUT_TICK + 2L);
        }
        PENDING.add(new Pending(user, level, plane, v, marked,
            level.getServer().getTickCount() + CollabBlade.NANO_CLICK_TICK - CollabBlade.NANO_CUT_TICK));
        send(level, plane, BladeFxPacket.NANO_CUT, v, new int[]{user.getId()});
        play(level, user.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.9F);
        play(level, user.position(), SoundEvents.TRIDENT_THROW.value(), 0.6F, 1.8F);
        play(level, user.position(), mio_icif_sounds.NANO_HF_SYNC.get(), 0.5F, 1.5F);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        int now = event.getServer().getTickCount();
        List<Pending> due = new ArrayList<>();
        PENDING.removeIf(p -> p.at <= now && due.add(p));
        for (Pending p : due)
            if (p.user.isAlive() && !p.user.isRemoved() && p.user.level() == p.level
                && CollabBlade.of(p.user.getMainHandItem()) == CollabBlade.NANO) click(p);
    }

    private static void click(Pending p) {
        ServerLevel level = p.level;
        Vec3 here = p.user.position();
        play(level, here, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.6F, 2.0F);
        play(level, here, mio_icif_sounds.ARMORY_LATCH.get(), 0.9F, 1.6F);
        play(level, here, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.9F);
        List<Marked> hit = new ArrayList<>(p.marked);
        hit.removeIf(m -> m.entity.isRemoved() || !m.entity.isAlive() || m.entity.level() != level
            || m.entity.distanceToSqr(p.user) > LOSE * LOSE);
        int[] ids = new int[hit.size() + 1];
        ids[0] = p.user.getId();
        for (int i = 0; i < hit.size(); i++) ids[i + 1] = hit.get(i).entity.getId();
        send(level, p.plane, BladeFxPacket.NANO_CLICK, p.variant, ids);
        for (Marked m : hit) {
            LivingEntity e = m.entity;
            Vec3 through = e.position().add(0, m.height, 0);
            AttackManager.doMeleeAttack(p.user, e, true, true, CollabBlade.NANO_CUT_DAMAGE[p.variant.ordinal()]);
            int[] one = {e.getId()}, none = {};
            boolean killed = e.isDeadOrDying();
            PacketDistributor.sendToPlayersNear(level, null, through.x, through.y, through.z, 96,
                new EntitySplitPacket(through, p.plane.normal(), killed ? one : none, killed ? none : one));
            play(level, e.position(), SoundEvents.PLAYER_ATTACK_CRIT, 0.8F, 0.7F);
        }
        if (!hit.isEmpty()) {
            Vec3 at = hit.get(0).entity.position();
            play(level, at, mio_icif_sounds.NANO_REBOUND.get(), 0.8F, 0.8F);
            play(level, at, SoundEvents.TRIDENT_HIT_GROUND, 1.0F, 0.6F);
        }
    }

    private static void send(ServerLevel level, CutPlane plane, byte kind, Variant v, int[] ids) {
        int flags = v == Variant.SUPER ? BladeFxPacket.FLAG_SUPER : v == Variant.JUST ? BladeFxPacket.FLAG_JUST : BladeFxPacket.FLAG_NORMAL;
        Vec3 o = plane.origin();
        PacketDistributor.sendToPlayersNear(level, null, o.x, o.y, o.z, 64,
            BladeFxPacket.of(kind, o, plane.forward(), (float) plane.length(), (float) plane.halfWidth(), flags, ids));
    }

    private static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }
}
