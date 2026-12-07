// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 0.1.11.354 (bow modes): what the Nano Bow's arrows do when they land, on the server.
 *
 * <ul>
 *   <li>Rapid and frame arrows come many to the same mob, so they pass its hurt time (else most of a volley did nothing).</li>
 *   <li>The chain marks the struck mob; the mark jumps to up to {@link NanoBowMode#CHAIN_JUMPS} enemies near it, one every
 *   {@link NanoBowMode#CHAIN_JUMP_TICKS} ticks, and a beat later every mark bursts.</li>
 *   <li>The explosive arrow pulls light in for {@link NanoBowMode#BLAST_DELAY} ticks and blows up: hurts and throws the mobs
 *   near, never the shooter or its side, breaks no blocks.</li>
 *   <li>Every player's nano arrow that hits sends the gun impact ({@link GunImpact}) in its mode's colour and weight.</li>
 * </ul>
 * Later steps run from a small queue ticked with the server.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class NanoBowEffects {
    private NanoBowEffects() {}

    private record Job(ServerLevel level, long at, Runnable run) { }

    private static final List<Job> JOBS = new ArrayList<>();
    /** Persistent-data flag of a chain arrow whose mark has started (a piercing arrow starts one chain). */
    static final String CHAINED = "mio_icif_nano_chained";

    /** Runs {@code run} in {@code ticks} ticks (0: at the end of this tick). */
    public static void later(ServerLevel level, int ticks, Runnable run) {
        JOBS.add(new Job(level, level.getGameTime() + Math.max(0, ticks), run));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) return;
        List<Job> due = new ArrayList<>();
        JOBS.removeIf(j -> {
            if (j.level.getGameTime() < j.at) return false;
            due.add(j);
            return true;
        });
        for (Job j : due) j.run.run();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        JOBS.clear();
    }

    /** The mode of a nano arrow, or null for any other projectile. */
    public static NanoBowMode mode(Entity e) {
        if (!(e instanceof AbstractArrow arrow) || !arrow.getPersistentData().getBooleanOr(mio_icif_nano_bow.ARROW_TAG, false)) return null;
        return NanoBowMode.byId(arrow.getPersistentData().getByteOr(NanoBowMode.ARROW_TAG, (byte) 0));
    }

    @SubscribeEvent
    static void impact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || !(arrow.level() instanceof ServerLevel level)) return;
        NanoBowMode mode = mode(arrow);
        if (mode == null) return;
        HitResult hit = event.getRayTraceResult();
        if (mode == NanoBowMode.EXPLOSIVE && hit.getType() != HitResult.Type.MISS) {
            if (hit instanceof EntityHitResult eh && arrow.getOwner() != null && friendly(arrow.getOwner(), eh.getEntity())) return;
            event.setCanceled(true);
            blast(level, arrow, hit.getLocation());
            return;
        }
        if (mode.lightVolley() && hit instanceof EntityHitResult eh && eh.getEntity() instanceof LivingEntity victim) victim.invulnerableTime = 0;
        if (hit instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK && arrow.getOwner() instanceof Player)
            GunImpact.onBlock(arrow, bh, tier(mode, arrow), mode.color);
    }

    @SubscribeEvent
    static void damaged(LivingDamageEvent.Post event) {
        Entity direct = event.getSource().getDirectEntity();
        NanoBowMode mode = mode(direct);
        if (mode == null || !(direct.level() instanceof ServerLevel level) || !(((AbstractArrow) direct).getOwner() instanceof Player owner)) return;
        LivingEntity victim = event.getEntity();
        GunImpact.onEntity(direct, direct.position(), tier(mode, (AbstractArrow) direct), mode.color, victim);
        if (mode == NanoBowMode.CHAIN && !direct.getPersistentData().getBooleanOr(CHAINED, false)) {
            direct.getPersistentData().putBoolean(CHAINED, true);
            chain(level, owner, victim);
        }
    }

    /** Impact weight: rapid and frame light, the chain medium, the sniper heavy; the normal shot medium, heavy overcharged. */
    static int tier(NanoBowMode mode, AbstractArrow arrow) {
        return switch (mode) {
            case RAPID, FRAME -> GunImpact.LIGHT;
            case SNIPER, EXPLOSIVE -> GunImpact.HEAVY;
            case NORMAL -> arrow.getPersistentData().getBooleanOr(mio_icif_nano_bow.OVER_TAG, false) ? GunImpact.HEAVY : GunImpact.MEDIUM;
            default -> GunImpact.MEDIUM;
        };
    }

    /** A creature of the shooter's side: itself, an ally, its Wingman, a pet, a golem built by players. */
    static boolean friendly(Entity owner, Entity e) {
        if (e == owner || owner.isAlliedTo(e)) return true;
        if (e instanceof com.miophas.singularity_iteration.common.armory.WingmanEntity w) return owner.getUUID().equals(w.owner());
        if (e instanceof net.minecraft.world.entity.OwnableEntity own && owner.getUUID().equals((own.getOwnerReference() == null ? null : own.getOwnerReference().getUUID()))) return true;
        if (e instanceof net.minecraft.world.entity.animal.golem.IronGolem golem && golem.isPlayerCreated()) return true;
        return e instanceof net.minecraft.world.entity.animal.golem.SnowGolem;
    }

    /** An enemy the chain may jump to: a monster, or a mob hunting the shooter; never a player or the shooter's side. */
    static boolean chainTarget(Player owner, LivingEntity e) {
        if (!e.isAlive() || e instanceof Player || friendly(owner, e)) return false;
        return e instanceof Enemy || e instanceof Mob mob && mob.getTarget() == owner;
    }

    /** The mobs the mark reaches from {@code first}: each the nearest new enemy within range of the one before. */
    public static List<LivingEntity> chainOrder(ServerLevel level, Player owner, LivingEntity first) {
        List<LivingEntity> order = new ArrayList<>();
        order.add(first);
        LivingEntity cur = first;
        for (int j = 0; j < NanoBowMode.CHAIN_JUMPS; j++) {
            LivingEntity from = cur;
            LivingEntity next = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(NanoBowMode.CHAIN_RANGE))) {
                if (order.contains(e) || !chainTarget(owner, e)) continue;
                double d = e.distanceToSqr(from);
                if (d <= NanoBowMode.CHAIN_RANGE * NanoBowMode.CHAIN_RANGE && d < best) { best = d; next = e; }
            }
            if (next == null) break;
            order.add(next);
            cur = next;
        }
        return order;
    }

    static void chain(ServerLevel level, Player owner, LivingEntity first) {
        List<LivingEntity> order = chainOrder(level, owner, first);
        Vec3 c = first.getBoundingBox().getCenter();
        NanoBowPackets.Fx.send(level, c.x, c.y, c.z, new NanoBowPackets.Fx(NanoBowPackets.MARK, first.getId(), -1));
        for (int j = 1; j < order.size(); j++) {
            LivingEntity from = order.get(j - 1), to = order.get(j);
            later(level, NanoBowMode.CHAIN_JUMP_TICKS * j, () -> {
                if (!to.isAlive()) return;
                Vec3 at = to.getBoundingBox().getCenter();
                NanoBowPackets.Fx.send(level, at.x, at.y, at.z, new NanoBowPackets.Fx(NanoBowPackets.ARC, from.getId(), to.getId()));
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.25, 0.4, 0.25, 0.3);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.25F, 1.9F);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8F, 1.4F + 0.15F * order.indexOf(to));
            });
        }
        later(level, NanoBowMode.CHAIN_JUMP_TICKS * order.size() + NanoBowMode.CHAIN_BURST_DELAY, () -> {
            for (LivingEntity e : order) {
                NanoBowPackets.Fx.send(level, e.getX(), e.getY(), e.getZ(), new NanoBowPackets.Fx(NanoBowPackets.BURST, e.getId(), -1));
                if (!e.isAlive() || e.level() != level) continue;
                Vec3 at = e.getBoundingBox().getCenter();
                e.invulnerableTime = 0;
                e.hurt(level.damageSources().indirectMagic(owner, owner), NanoBowMode.CHAIN_BURST);
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 16, 0.2, 0.3, 0.2, 0.18);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.4);
                GunImpact.burst(level, owner, at, GunImpact.HEAVY, NanoBowMode.CHAIN.color, e);
            }
            Vec3 at = first.position();
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.2F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 0.8F, 1.3F);
        });
    }

    /** The explosive arrow: the pull, then the blast {@link NanoBowMode#BLAST_DELAY} ticks later. */
    static void blast(ServerLevel level, AbstractArrow arrow, Vec3 at) {
        Entity owner = arrow.getOwner();
        arrow.discard();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 30, 0.5, 0.5, 0.5, 0.4);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.6, 0.6, 0.6, -0.3);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.9F, 1.7F);
        later(level, NanoBowMode.BLAST_DELAY, () -> explode(level, owner, at));
    }

    /** The blast itself (also used by the tests): hurts and throws every mob but the shooter's side within the radius. */
    public static int explode(ServerLevel level, Entity owner, Vec3 at) {
        double r = NanoBowMode.BLAST_RADIUS;
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 6, 0.9, 0.6, 0.9, 0);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFFFF), at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 30, 0.4, 0.4, 0.4, 0.25);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 8, 0.4, 0.3, 0.4, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 20, 0.5, 0.8, 0.5, 0.04);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 6, 0.3, 0.2, 0.3, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 1.1F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.2F, 0.6F);
        int hurt = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r))) {
            if (owner != null && friendly(owner, e) || !e.isAlive()) continue;
            Vec3 c = e.getBoundingBox().getCenter();
            double d = c.distanceTo(at);
            if (d > r) continue;
            float k = (float) (1 - d / r);
            e.invulnerableTime = 0;
            boolean hit = e.hurtServer(level, owner != null ? level.damageSources().explosion(owner, owner) : level.damageSources().explosion(null, null),
                NanoBowMode.BLAST_DAMAGE * (0.4F + 0.6F * k));
            if (hit) hurt++;
            Vec3 push = c.subtract(at);
            push = push.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : push.normalize();
            e.push(push.x * 1.2 * k, 0.35 + 0.5 * k, push.z * 1.2 * k);
            e.hurtMarked = true;
        }
        BlockPos below = BlockPos.containing(at).below();
        GunImpact.burst(level, owner, at, GunImpact.HEAVY, NanoBowMode.EXPLOSIVE.color, null, level.getBlockState(below));
        return hurt;
    }
}
