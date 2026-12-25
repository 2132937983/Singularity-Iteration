// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.AABB;

/**
 * 0.1.11.311 (Wingman audit P10): what the suit a Wingman wears can do by itself, paid from the suit's own energy (and the
 * sortie reserve). The chest core: the propulsion core's arc discharge on a crowd round the Wingman, the graviton core's
 * gravity well on a crowd round its target. A nano suit: the nano burst against a strong mob (its blows {@link #BURST_FACTOR}).
 * A deflector Mk II or better: a force field when its health runs low (hits do {@link #FIELD_LETS}). The solar cores give none.
 */
public final class WingmanSkills {
    private WingmanSkills() {}

    public static final int ARC_CROWD = 3, WELL_CROWD = 3;
    /** 0.1.11.312 (P6): the reach of a Wingman's jammer. */
    public static final double JAM_RADIUS = 8;
    public static final double ARC_RADIUS = 5, WELL_RADIUS = 6;
    public static final float ARC_DAMAGE = 8, BURST_FACTOR = 1.3F, FIELD_LETS = 0.25F, FIELD_BELOW = 0.4F, BURST_FROM = 40;
    public static final int ARC_COOLDOWN = 300, WELL_COOLDOWN = 400, BURST_COOLDOWN = 600, FIELD_COOLDOWN = 600;
    public static final int WELL_TICKS = 40, BURST_TICKS = 80, FIELD_TICKS = 120;
    public static final long ARC_EU = 400_000, WELL_EU = 400_000, BURST_EU = 200_000, FIELD_EU = 500_000;

    /** Per Wingman: the tick each skill may go again (arc, well, burst, field) and the tick the burst and the field end. */
    private static final class Clock {
        long arc, well, burst, field, burstUntil, fieldUntil;
    }

    private static final EntityState<Clock> CLOCKS = EntityState.perLife();

    private static Clock clock(WingmanEntity w) { return CLOCKS.getOrCreate(w, Clock::new); }

    /** True while the Wingman's nano burst lasts. */
    public static boolean bursting(WingmanEntity w) {
        Clock c = CLOCKS.get(w);
        return c != null && w.level().getGameTime() < c.burstUntil;
    }

    /** True while the Wingman's force field holds. */
    public static boolean shielded(WingmanEntity w) {
        Clock c = CLOCKS.get(w);
        return c != null && w.level().getGameTime() < c.fieldUntil;
    }

    /** Every 10 ticks of an active Wingman (server): the skills its suit gives, when their moment comes. */
    static void tick(WingmanEntity w, @Nullable LivingEntity target) {
        if (!(w.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        Clock c = clock(w);
        // the force field: a deflector Mk II or better, low health
        if (now >= c.field && w.getHealth() < w.getMaxHealth() * FIELD_BELOW && WingmanSuitSynergy.deflectorTier(w) >= 2
            && WingmanSuitSynergy.paySuitOrReserve(w, FIELD_EU)) {
            c.field = now + FIELD_COOLDOWN;
            c.fieldUntil = now + FIELD_TICKS;
            NanoPackets.broadcast(w, new NanoPackets.Fx(w.getId(), NanoPackets.FX_MESH_ON, (float) w.getX(), (float) w.getY(), (float) w.getZ(),
                FIELD_TICKS, 2, 0, new int[0], new float[0]), 64);
            level.sendParticles(ParticleTypes.END_ROD, w.getX(), w.getY() + w.getBbHeight() * 0.5, w.getZ(), 30, 0.6, 0.8, 0.6, 0.03);
            level.playSound(null, w.getX(), w.getY(), w.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 0.8F, 1.6F);
            WingmanCallouts.say(w, WingmanCallouts.Kind.FIELD);
        }
        if (shielded(w))   // 0.1.11.320 (review 4): called every 10 ticks already (a game-time check skipped most Wingmen)
            level.sendParticles(ParticleTypes.END_ROD, w.getX(), w.getY() + w.getBbHeight() * 0.5, w.getZ(), 6, 0.5, 0.7, 0.5, 0.01);
        // 0.1.11.312 (P6): the recon cloud lights its target for the owner; the jammer spoils the draw of bows near it
        if (w.modules().recon() && target != null && target.isAlive() && !w.duty.holdFire())
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false, false));
        if (w.modules().jammer() && now % 60 < 10)
            for (Mob m : level.getEntitiesOfClass(Mob.class, w.getBoundingBox().inflate(JAM_RADIUS), m -> m instanceof Enemy && m.isUsingItem()))
                m.stopUsingItem();
        if (w.duty.holdFire() || target == null || !target.isAlive()) return;
        FrameCore core = FrameCores.core(w.getItemBySlot(EquipmentSlot.CHEST));
        if (core == FrameCore.PROPULSION && now >= c.arc) {
            List<LivingEntity> near = foes(w, w.position(), ARC_RADIUS);
            if (near.size() >= ARC_CROWD && free(w, "arc", w.position(), ARC_RADIUS) && WingmanSuitSynergy.paySuitOrReserve(w, ARC_EU)) {
                turn(w, "arc", w.position(), ARC_RADIUS, ARC_TURN);
                c.arc = now + ARC_COOLDOWN;
                arc(w, level, near);
            }
        }
        if (core == FrameCore.GRAVITON && now >= c.well) {
            List<LivingEntity> near = foes(w, target.position(), WELL_RADIUS);
            if (near.size() >= WELL_CROWD && free(w, "well", target.position(), WELL_RADIUS) && WingmanSuitSynergy.paySuitOrReserve(w, WELL_EU)) {
                turn(w, "well", target.position(), WELL_RADIUS, WELL_TICKS + 20);
                c.well = now + WELL_COOLDOWN;
                well(w, level, target.position(), near);
            }
        }
        if (now >= c.burst && target.getMaxHealth() >= BURST_FROM && nano(w) && WingmanSuitSynergy.paySuitOrReserve(w, BURST_EU)) {
            c.burst = now + BURST_COOLDOWN;
            c.burstUntil = now + BURST_TICKS;
            w.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BURST_TICKS, 1, false, false, false));
            level.sendParticles(ParticleTypes.WAX_OFF, w.getX(), w.getY() + 1, w.getZ(), 20, 0.4, 0.6, 0.4, 0.2);
            level.playSound(null, w.getX(), w.getY(), w.getZ(), mio_icif_sounds.NANO_DENIED.get(), SoundSource.NEUTRAL, 0.6F, 1.8F);
        }
    }

    /** 0.1.11.445: ticks between two arcs of the same squad at the same place: what the first throws aside is not there for the next. */
    private static final int ARC_TURN = 30;

    /** Nobody else of the squad does {@code what} there now ({@link WingmanSquad}: one well pulls at a time, one arc throws). */
    private static boolean free(WingmanEntity w, String what, Vec3 at, double r) {
        WingmanSquad s = WingmanSquad.of(w);
        return s == null || !s.mind.turns.taken(what, w.getId(), WingmanGround.v3(at), r, w.level().getGameTime());
    }

    private static void turn(WingmanEntity w, String what, Vec3 at, double r, int ticks) {
        WingmanSquad s = WingmanSquad.of(w);
        if (s != null) s.mind.turns.take(what, w.getId(), WingmanGround.v3(at), r, ticks, w.level().getGameTime());
    }

    /** A nano suit: any of its pieces. */
    static boolean nano(WingmanEntity w) {
        for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            if (SuitModules.isNanoPiece(w.getItemBySlot(s))) return true;
        return false;
    }

    /** The hostile mobs within {@code r} of {@code at} that the Wingman may hit; 0.1.11.445: none at peace, none it leaves alone (one with a name, on a lead), none behind a wall. */
    static List<LivingEntity> foes(WingmanEntity w, Vec3 at, double r) {
        ServerPlayer owner = w.ownerPlayer();
        return w.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r),
            e -> e != w && e.isAlive() && e.distanceToSqr(at) <= r * r && !WingmanFriendly.spares(w.owner(), e)
                && (e instanceof Enemy || e instanceof Mob m && (m.getTarget() == w || w.owner() != null && m.getTarget() != null && w.owner().equals(m.getTarget().getUUID())))
                && !(e instanceof Warden) && (owner == null || !WingmanTactics.calm(e, owner) && WingmanTactics.meddles(e, e == w.target, e instanceof Mob m && WingmanTactics.hunts(m, owner)))
                && (e == w.target || w.helm.land.sees(WingmanGround.v3(at).add(0, 1, 0), WingmanGround.v3(e.getBoundingBox().getCenter()))));
    }

    private static void arc(WingmanEntity w, ServerLevel level, List<LivingEntity> near) {
        Vec3 c = w.position().add(0, w.getBbHeight() * 0.5, 0);
        IntArrayList ids = new IntArrayList();
        for (LivingEntity e : near) {
            e.invulnerableTime = 0;
            e.hurt(w.damageSources().mobAttack(w), ARC_DAMAGE);
            Vec3 away = e.position().subtract(w.position()).multiply(1, 0, 1);
            if (!FrameCores.anchored(e) && away.lengthSqr() > 1.0E-4) {
                Vec3 d = away.normalize();
                e.push(d.x * 1.1, 0.4, d.z * 1.1);
                e.hurtMarked = true;
            }
            if (ids.size() < NanoPackets.Fx.MAX_TARGETS) ids.add(e.getId());
        }
        NanoPackets.broadcast(w, new NanoPackets.Fx(w.getId(), NanoPackets.FX_DISCHARGE, (float) c.x, (float) c.y, (float) c.z,
            (float) ARC_RADIUS, 0, 0, ids.toIntArray(), new float[0]), 96);
        level.playSound(null, c.x, c.y, c.z, mio_icif_sounds.CORE_DISCHARGE.get(), SoundSource.NEUTRAL, 1.0F, 1.15F);
        WingmanCallouts.say(w, WingmanCallouts.Kind.ARC);
    }

    private static void well(WingmanEntity w, ServerLevel level, Vec3 at, List<LivingEntity> near) {
        for (LivingEntity e : near) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, WELL_TICKS, 2, false, true, false));
            if (FrameCores.anchored(e)) continue;
            Vec3 to = at.subtract(e.position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 1) continue;
            e.setDeltaMovement(e.getDeltaMovement().scale(0.3).add(to.normalize().scale(0.7)).add(0, 0.1, 0));
            e.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 80, WELL_RADIUS * 0.4, 0.6, WELL_RADIUS * 0.4, 0.4);
        level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1, at.z, 40, 0.3, 0.3, 0.3, 1.2);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.NEUTRAL, 0.9F, 0.7F);
        WingmanCallouts.say(w, WingmanCallouts.Kind.WELL);
    }
}
