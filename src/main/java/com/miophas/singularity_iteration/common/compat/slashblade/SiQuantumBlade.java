// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.armory.blade.BladeTargets;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.armory.blade.PathShare;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Timeline;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Variant;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.split.EntityShatterPacket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import mods.flammpfeil.slashblade.ability.StunManager;
import mods.flammpfeil.slashblade.event.handler.FallHandler;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.241 (SlashBlade collab R3): the quantum blade's slash art, the cut of all paths (registered as
 * {@code mio_icif:collapse_cut} since 0.1.11.235, so the blades already made keep it).
 *
 * <p>The blade takes every path to its targets at once: eight echoes of the wielder open out round the nearest enemies in
 * sight, which are held. On tick {@link CollabBlade#PATHS_CUT_TICK} all nine cut, but the cuts are only possibilities: their
 * waves add up at the targets and cancel between them. The echoes run back into the wielder, and on the click, tick {@link
 * CollabBlade#PATHS_CLICK_TICK} ({@link SiArtClock}), all nine cuts are real. They are shared evenly ({@link PathShare}):
 * the fewer the enemies, the harder each is hit, and the cuts of one that has died go to the others. No lock or mark is
 * needed. Normal, just and super differ in reach and damage only.
 */
final class SiQuantumBlade {
    private SiQuantumBlade() {}

    /** The motion ({@code tools/models/quantum_sa_motion.py}): the blade's file and the body's, 63 frames (42 ticks). */
    static final ResourceLocation BLADE_MOTION = SiSlashBladeContent.id("combostate/quantum_paths.vmd"),
        BODY_MOTION = SiSlashBladeContent.id("combostate/quantum_paths_pl.vmd");
    static final int MOTION_FRAMES = 63;
    private static final int CYAN = 0x4DE6FF;
    private static final double LOSE = 64;

    static ComboState allPaths(Variant v) {
        Timeline t = new Timeline();
        t.put(CollabBlade.PATHS_OPEN_TICK, user -> open(user, v));
        t.put(CollabBlade.PATHS_CUT_TICK, user -> {
            if (!(user.level() instanceof ServerLevel level)) return;
            SiNanoBlade.play(level, user.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.7F);
            SiNanoBlade.play(level, user.position(), SoundEvents.AMETHYST_CLUSTER_HIT, 1.0F, 1.6F);
        });
        return ComboState.Builder.newInstance().startAndEnd(0, MOTION_FRAMES).priority(50).motionLoc(BLADE_MOTION)
            // clicks do nothing until the blade is sheathed (frame 39 is just after tick 25)
            .next(ComboState.TimeoutNext.buildFromFrame(39, user -> SiSlashBladeContent.sb("none")))
            .nextOfTimeout(user -> SiSlashBladeContent.sb("none"))
            .addClickAction(SiSlashBladeServer::pay)
            .addTickAction(t.build())
            .addTickAction(FallHandler::fallDecrease)
            .build();
    }

    private static void open(LivingEntity user, Variant v) {
        if (!(user.level() instanceof ServerLevel level)) return;
        List<LivingEntity> targets = choose(user, CollabBlade.PATHS_RANGE[v.ordinal()]);
        int wait = CollabBlade.PATHS_CLICK_TICK - CollabBlade.PATHS_OPEN_TICK;
        for (LivingEntity e : targets) StunManager.setStun(e, wait + 2L);
        SiArtClock.after(wait, user, level, CollabBlade.QUANTUM, () -> click(user, level, v, targets));
        send(level, user, BladeFxPacket.QUANTUM_CAST, v, targets);
        SiNanoBlade.play(level, user.position(), mio_icif_sounds.PHASE_ON.get(), 0.8F, 1.4F);
        SiNanoBlade.play(level, user.position(), SoundEvents.BEACON_ACTIVATE, 0.5F, 1.9F);
    }

    /** The nearest enemies in sight, one for each cut at most. */
    private static List<LivingEntity> choose(LivingEntity user, double range) {
        List<LivingEntity> near = SiSlashBladeContent.targets(user, user.position(), range);
        near.removeIf(e -> BladeTargets.distanceSqr(e, user.position()) > range * range || !user.hasLineOfSight(e));
        near.sort(Comparator.comparingDouble(e -> BladeTargets.distanceSqr(e, user.position())));
        return new ArrayList<>(near.subList(0, Math.min(near.size(), PathShare.CUTS)));
    }

    private static void click(LivingEntity user, ServerLevel level, Variant v, List<LivingEntity> chosen) {
        SiNanoBlade.sheathe(level, user.position());
        List<LivingEntity> targets = new ArrayList<>(chosen);
        targets.removeIf(e -> e.isRemoved() || !e.isAlive() || e.level() != level || e.distanceToSqr(user) > LOSE * LOSE);
        int n = targets.size();
        boolean[] alive = new boolean[n];
        Arrays.fill(alive, true);
        int[] taken = new int[n];
        Vec3[] motion = new Vec3[n];
        for (int i = 0; i < n; i++) motion[i] = targets.get(i).getDeltaMovement();
        List<LivingEntity> cut = new ArrayList<>();
        for (int c = 0; c < PathShare.CUTS; c++) {
            int i = PathShare.next(alive, taken);
            if (i < 0) break;
            LivingEntity e = targets.get(i);
            SiSlashBladeContent.strike(user, e, user.getEyePosition(), CollabBlade.PATHS_DAMAGE[v.ordinal()]);
            taken[i]++;
            cut.add(e);
            alive[i] = !e.isDeadOrDying() && !e.isRemoved();
        }
        List<Integer> killed = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            LivingEntity e = targets.get(i);
            // nine knockbacks in one tick would throw it out of sight
            if (BladeTargets.movable(e)) {
                e.setDeltaMovement(motion[i].scale(0.5).add(0, 0.12, 0));
                e.hurtMarked = true;
            }
            if (!alive[i]) killed.add(e.getId());
        }
        send(level, user, BladeFxPacket.QUANTUM_CLICK, v, cut);
        if (!killed.isEmpty())
            PacketDistributor.sendToPlayersNear(level, null, user.getX(), user.getY(), user.getZ(), 96,
                new EntityShatterPacket(killed.stream().mapToInt(Integer::intValue).toArray(), CYAN));
        if (cut.isEmpty()) return;
        Vec3 at = cut.get(0).position();
        SiNanoBlade.play(level, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4F, 0.7F);
        SiNanoBlade.play(level, at, mio_icif_sounds.RESONANCE_BURST.get(), 0.8F, 1.2F);
        SiNanoBlade.play(level, at, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.6F);
    }

    private static void send(ServerLevel level, LivingEntity user, byte kind, Variant v, List<LivingEntity> targets) {
        int[] ids = new int[targets.size() + 1];
        ids[0] = user.getId();
        for (int i = 0; i < targets.size(); i++) ids[i + 1] = targets.get(i).getId();
        int flags = v == Variant.SUPER ? BladeFxPacket.FLAG_SUPER : v == Variant.JUST ? BladeFxPacket.FLAG_JUST : BladeFxPacket.FLAG_NORMAL;
        PacketDistributor.sendToPlayersNear(level, null, user.getX(), user.getY(), user.getZ(), 64,
            BladeFxPacket.of(kind, user.position(), user.getLookAngle(), 0F, 0F, flags, ids));
    }
}
