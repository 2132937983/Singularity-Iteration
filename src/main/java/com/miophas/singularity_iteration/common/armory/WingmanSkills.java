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
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitSchemes;
import com.miophas.singularity_iteration.common.suit.core.GravityWell;
import com.miophas.singularity_iteration.common.suit.nano.NanoPart;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
    public static final float FIELD_RADIUS = 1.7F, TOTALITY_FROM = 100;
    /** The core's skill must be at least this many ticks away: a totality that starts next to a ready skill wins nothing. */
    private static final int TOTALITY_WAIT = 60;
    public static final long ARC_EU = 400_000, WELL_EU = 400_000, BURST_EU = 200_000, FIELD_EU = 500_000;

    /** Per Wingman: the tick each skill may go again (arc, well, burst, field) and the tick the burst and the field end. */
    private static final class Clock {
        long arc, well, burst, field, burstUntil, fieldUntil;
        final Totality totality = new Totality();

        /** The wait after a skill; in the totality every skill comes back in half the time. */
        long after(long now, int ticks) { return now + (totality.running(now) ? Totality.cooldown(ticks) : ticks); }
    }

    /** 0.1.11.450: how many times {@link #clocks(WingmanEntity)} gives. */
    static final int CLOCKED = 6;

    /** When each skill may go again, and the last totality: what its suit takes home, so a recall does not make them ready. */
    static long[] clocks(WingmanEntity w) {
        Clock c = CLOCKS.get(w);
        return c == null ? new long[CLOCKED] : new long[] {c.arc, c.well, c.burst, c.field, c.totality.start(), c.totality.end()};
    }

    /** The clocks of the suit it has put on. */
    static void clocks(WingmanEntity w, long[] at, long now) {
        Clock c = clock(w);
        c.arc = at[0];
        c.well = at[1];
        c.burst = at[2];
        c.field = at[3];
        c.totality.restore(at[4], at[5]);
        c.totality.check(now);
        c.totality.stop(now);      // it does not go on over a landing: the dark after it does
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
        if (c.totality.running(now) && !FrameCores.eclipse(w)) c.totality.stop(now);
        if (c.totality.dark(now)) return;
        // the force field: a deflector Mk II or better, low health
        if (now >= c.field && w.getHealth() < w.getMaxHealth() * FIELD_BELOW && WingmanSuitSynergy.deflectorTier(w) >= 2
            && WingmanSuitSynergy.paySuitOrReserve(w, FIELD_EU)) {
            c.field = c.after(now, FIELD_COOLDOWN);
            c.fieldUntil = now + FIELD_TICKS;
            // 0.1.11.447: the field a player raises, drawn by the same code
            NanoPackets.broadcast(w, NanoPackets.Fx.simple(w, QuantumPackets.FX_FIELD_ON, FIELD_RADIUS, 2, 0), 128);
            level.playSound(null, w.getX(), w.getY(), w.getZ(), mio_icif_sounds.FIELD_ON.get(), SoundSource.NEUTRAL, 0.8F, 1.1F);
            WingmanCallouts.say(w, WingmanCallouts.Kind.FIELD);
        } else if (shielded(w)) NanoPackets.broadcast(w, NanoPackets.Fx.simple(w, QuantumPackets.FX_FIELD_KEEP, FIELD_RADIUS, 2, 0), 128);
        else if (c.fieldUntil > 0) {
            c.fieldUntil = 0;
            NanoPackets.broadcast(w, NanoPackets.Fx.simple(w, QuantumPackets.FX_FIELD_OFF, 0, 0, 0), 128);
        }
        // 0.1.11.312 (P6): the recon cloud lights its target for the owner; the jammer spoils the draw of bows near it
        if (w.modules().recon() && target != null && target.isAlive() && !w.duty.holdFire())
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false, false));
        if (w.modules().jammer() && NanoPart.JAMMER.enabled() && now % 60 < 10)
            for (Mob m : level.getEntitiesOfClass(Mob.class, w.getBoundingBox().inflate(JAM_RADIUS), m -> m instanceof Enemy && m.isUsingItem()))
                m.stopUsingItem();
        if (w.duty.holdFire() || target == null || !target.isAlive()) return;
        FrameCore core = FrameCores.core(w.getItemBySlot(EquipmentSlot.CHEST));
        totality(w, level, target, c, core, now);
        if (core == FrameCore.PROPULSION && now >= c.arc) {
            List<LivingEntity> near = foes(w, w.position(), ARC_RADIUS);
            if (near.size() >= ARC_CROWD && free(w, "arc", w.position(), ARC_RADIUS) && WingmanSuitSynergy.paySuitOrReserve(w, ARC_EU)) {
                turn(w, "arc", w.position(), ARC_RADIUS, ARC_TURN);
                c.arc = c.after(now, ARC_COOLDOWN);
                arc(w, level, near);
            }
        }
        if (core == FrameCore.GRAVITON && now >= c.well) {
            List<LivingEntity> near = foes(w, target.position(), WELL_RADIUS);
            if (near.size() >= WELL_CROWD && free(w, "well", target.position(), WELL_RADIUS) && WingmanSuitSynergy.paySuitOrReserve(w, WELL_EU)) {
                turn(w, "well", target.position(), WELL_RADIUS, WELL_TICKS + 20);
                c.well = c.after(now, WELL_COOLDOWN);
                well(w, level, target.position(), near);
            }
        }
        if (now >= c.burst && target.getMaxHealth() >= BURST_FROM && nano(w) && WingmanSuitSynergy.paySuitOrReserve(w, BURST_EU)) {
            c.burst = now + BURST_COOLDOWN;
            c.burstUntil = now + BURST_TICKS;
            w.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BURST_TICKS, 1, false, false, false));
            // 0.1.11.447: the lattice wakes cell by cell (it played the sound of a refused action)
            NanoPackets.broadcast(w, NanoPackets.Fx.simple(w, NanoPackets.FX_FOCUS, 0, 0, 0), 64);
            level.playSound(null, w.getX(), w.getY(), w.getZ(), mio_icif_sounds.NANO_HF_SYNC.get(), SoundSource.NEUTRAL, 0.6F, 1.2F);
        }
    }

    /**
     * 0.1.11.447: a Wingman in the eclipse suit goes into the totality of its wearer's kind when the fight is hard and the skill
     * of its core is not back yet: the skills return at once and come twice as fast, then the suit is dark ({@link Totality}).
     */
    private static void totality(WingmanEntity w, ServerLevel level, LivingEntity target, Clock c, @Nullable FrameCore core, long now) {
        if (!c.totality.ready(now) || !FrameCores.eclipse(w)) return;
        boolean hard = w.getHealth() < w.getMaxHealth() * 0.5F || target.getMaxHealth() >= TOTALITY_FROM;
        if (!hard || (core == FrameCore.GRAVITON ? c.well : c.arc) - now < TOTALITY_WAIT || !c.totality.begin(now)) return;
        c.arc = c.well = c.field = now;
        NanoPackets.broadcast(w, NanoPackets.Fx.simple(w, NanoPackets.FX_TOTALITY, Totality.LENGTH, 0, 0), 128);
        level.playSound(null, w.getX(), w.getY(), w.getZ(), mio_icif_sounds.TOTALITY_ON.get(), SoundSource.NEUTRAL, 0.8F, 1.1F);
        WingmanCallouts.say(w, WingmanCallouts.Kind.TOTALITY);
    }

    /**
     * 0.1.11.447: the pieces run what the job needs, by the schemes a player has: stealth while it holds its fire, else combat.
     * The choices of the player stay on the pieces; their own scheme is back when they put the suit on ({@link SuitSchemes}).
     */
    static void scheme(WingmanEntity w) {
        Scheme wanted = w.duty.holdFire() ? Scheme.STEALTH : Scheme.COMBAT;
        boolean changed = false;
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = w.getItemBySlot(slot);
            if (!SuitModules.isSuitPiece(piece) || SuitSchemes.book(piece).scheme() == wanted) continue;
            changed |= !SuitSchemes.apply(piece, wanted).isEmpty();
        }
        if (changed) NanoPackets.broadcast(w, NanoPackets.Fx.simple(w, NanoPackets.FX_SCHEME, wanted.ordinal(), 0, 0), 64);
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
        // 0.1.11.447: the well of the graviton core itself; it draws those the Wingman may hit, nobody else and no item
        for (LivingEntity e : near) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, WELL_TICKS, 2, false, true, false));
        GravityWell.open(w, at.add(0, 1, 0), (float) WELL_RADIUS, WELL_TICKS, e -> e instanceof LivingEntity m && near.contains(m) && !FrameCores.anchored(m));
        WingmanCallouts.say(w, WingmanCallouts.Kind.WELL);
    }
}
