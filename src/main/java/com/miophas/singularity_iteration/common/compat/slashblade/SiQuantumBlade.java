// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Timeline;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Variant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import mods.flammpfeil.slashblade.RegistryEvents;
import mods.flammpfeil.slashblade.entity.EntityJudgementCut;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.util.AttackManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.235 (SlashBlade collab B3): the quantum blade's slash art.
 *
 * <p><b>Collapse cut</b> ({@code mio_icif:collapse_cut}): the blade is in superposition over the nearest enemies (0.1.11.238:
 * at most {@link CollabBlade#COLLAPSE_MAX} within {@link CollabBlade#COLLAPSE_RANGE} blocks, no locks or marks needed). A
 * probability cloud opens on each target, interference fringes ring out from the wielder and close in, and on tick 10 a cyan
 * judgement cut falls on every target at once, with a hit of the blade. Just: the cuts are critical. Super: it collapses
 * twice. Its EU is paid in {@link SiSlashBladeServer#onSlashArt}; the passive is in {@link SiBladePassives}.
 */
final class SiQuantumBlade {
    private SiQuantumBlade() {}

    static final int CYAN = 0x4DE6FF, CORE = 0xC8FAFF, VIOLET = 0x9B7CFF, DARK = 0x2B3440;
    /** The targets chosen on the first tick, by wielder, until the collapse. */
    private static final Map<UUID, List<Integer>> PENDING = new ConcurrentHashMap<>();

    static ComboState collapseCut(Variant v) {
        Timeline t = new Timeline();
        t.put(1, user -> {
            if (!(user.level() instanceof ServerLevel level)) return;
            List<LivingEntity> targets = choose(user, level);
            List<Integer> ids = new ArrayList<>();
            int[] packed = new int[targets.size() + 1];
            packed[0] = user.getId();
            for (int i = 0; i < targets.size(); i++) {
                int id = targets.get(i).getId();
                ids.add(id);
                packed[i + 1] = id;
            }
            PENDING.put(user.getUUID(), ids);
            int flags = v == Variant.SUPER ? BladeFxPacket.FLAG_SUPER : v == Variant.JUST ? BladeFxPacket.FLAG_JUST : BladeFxPacket.FLAG_NORMAL;
            PacketDistributor.sendToPlayersNear(level, null, user.getX(), user.getY(), user.getZ(), 64,
                BladeFxPacket.of(BladeFxPacket.QUANTUM_CAST, user.position(), user.getLookAngle(), 3.6F, 9F, flags, packed));
            com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.debug("collapse cut: {} targets", ids.size());
            SiSlashBladeContent.sound(user, SoundEvents.BEACON_ACTIVATE, 0.8F, 1.9F);
        });
        t.put(10, user -> collapse(user, v == Variant.JUST));
        if (v == Variant.SUPER) {
            t.put(18, user -> collapse(user, true));
        }
        t.put(v == Variant.SUPER ? 19 : 11, user -> PENDING.remove(user.getUUID()));
        return SiSlashBladeContent.state(1900, 1923, t, "judgement_cut_slash_just_sheath");
    }

    /** The nearest enemies, at most {@link CollabBlade#COLLAPSE_MAX}. */
    static List<LivingEntity> choose(LivingEntity user, ServerLevel level) {
        double r = CollabBlade.COLLAPSE_RANGE;
        List<LivingEntity> near = SiSlashBladeContent.targets(user, user.position(), r);
        near.removeIf(e -> e.distanceToSqr(user) > r * r);
        near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(user)));
        return near.size() > CollabBlade.COLLAPSE_MAX ? new ArrayList<>(near.subList(0, CollabBlade.COLLAPSE_MAX)) : near;
    }

    private static List<LivingEntity> pending(LivingEntity user, ServerLevel level) {
        List<LivingEntity> out = new ArrayList<>();
        for (int id : PENDING.getOrDefault(user.getUUID(), List.of()))
            if (level.getEntity(id) instanceof LivingEntity living && living.isAlive()) out.add(living);
        return out;
    }

    /** The collapse: a cyan judgement cut, a blade hit, and razor-sharp client 3D space slices on every pending target. */
    static void collapse(LivingEntity user, boolean critical) {
        if (!(user.level() instanceof ServerLevel level)) return;
        List<LivingEntity> targets = pending(user, level);
        int[] ids = new int[targets.size()];
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity e = targets.get(i);
            ids[i] = e.getId();
            Vec3 at = e.position().add(0, e.getBbHeight() * 0.5, 0);
            EntityJudgementCut cut = new EntityJudgementCut(RegistryEvents.JudgementCut, level);
            cut.setPos(at.x, at.y, at.z);
            cut.setOwner(user);
            cut.setColor(CYAN);
            cut.setIsCritical(critical);
            level.addFreshEntity(cut);
            AttackManager.doMeleeAttack(user, e, true, true, 1.0F);
        }
        if (ids.length > 0) {
            int flags = critical ? BladeFxPacket.FLAG_CRITICAL : 0;
            PacketDistributor.sendToPlayersNear(level, null, user.getX(), user.getY(), user.getZ(), 64,
                BladeFxPacket.of(BladeFxPacket.QUANTUM_COLLAPSE, user.position(), user.getLookAngle(), 0F, 0F, flags, ids));
        }
        SiSlashBladeContent.sound(user, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2F, 0.6F);
        SiSlashBladeContent.sound(user, SoundEvents.ENDERMAN_TELEPORT, 0.5F, 1.8F);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }
}
