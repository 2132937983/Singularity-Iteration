// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import java.util.Locale;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;

/**
 * 0.1.11.311 (Wingman audit P8, decision 8): the squad finisher. The owner's squad charges it with combos, staggers and kills;
 * full, it is released by the owner (the command wheel's orders fan, or the V/B key) or, with "auto finisher" on, by itself when
 * a fitting target is near. Each release picks one of three styles that fit the fight, at random, never the same twice in a row:
 * <ul>
 *   <li>{@link Style#SYNC} (always fits; the only one against a flying target or with two Wingmen): every Wingman dives at the
 *       target at once, one shared blow ({@link #SYNC_FACTOR} each) and a shock ring that staggers the mobs round it.</li>
 *   <li>{@link Style#RING} (a crowd of {@link #RING_CROWD} or more round a target on the ground, away from the owner): the
 *       Wingmen ring the target, the ring closes and pulls the mobs in, then bursts.</li>
 *   <li>{@link Style#RELAY} (three roles or more against a strong target): each role in turn: the vanguard slams, the flanker
 *       cuts from behind, the suppressor fires on every mob near, the guard shields the owner, then the closing blow.</li>
 * </ul>
 * 0.1.11.318 (T1): every style opens with {@link WingmanTension#GATHER} ticks of gathering (a gold ring closing on the target,
 * the blades lighting up, a rising sound), and in the sync dive and the ring the Wingmen strike one after the other with
 * their role's move before the closing blow, which ends on low thunder (the same damage in all as before).
 * A boss takes half. The Wingmen on an order other than hold, cease fire or a retreat stay out of it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanFinisher {
    private WingmanFinisher() {}

    public enum Style { SYNC, RING, RELAY }

    /** Charge: per combo blow, per stagger, per kill; full at {@link #FULL}. */
    public static final float GAIN_COMBO = 4, GAIN_STAGGER = 10, GAIN_KILL = 6, FULL = 100;
    /** Ticks without a gain after which the charge runs down, and how much it loses per 10 ticks. */
    public static final int DECAY_AFTER = 400;
    public static final float DECAY_STEP = 1;
    /** Ticks before the next finisher. */
    public static final int COOLDOWN = 1200;
    /** Wingmen it needs; the reach of a Wingman to the target; the reach of the owner's target choice. */
    public static final int MIN_SQUAD = 2;
    public static final double REACH = 48, PICK = 24;
    /** Damage factors (of each Wingman's own blow), the share of the mobs round the target, and the boss factor. */
    public static final float SYNC_FACTOR = 3, RING_FACTOR = 2.5F, RELAY_SLAM = 1.5F, RELAY_CUT = 2, RELAY_FINAL = 1.5F,
        SPLASH = 0.5F, BOSS = 0.5F;
    /** Mobs round the target (within {@link #CROWD_RADIUS}) for the ring; the owner's distance it needs; the ring's radii. */
    public static final int RING_CROWD = 4;
    public static final double CROWD_RADIUS = 6, RING_OWNER_CLEAR = 8, RING_OUT = 6, RING_IN = 1.6, SHOCK = 4;
    /** Ticks of the stagger it gives. */
    public static final int STAGGER = 60;

    /** A finisher on its way, by owner. */
    private static final class Run {
        final Style style;
        final LivingEntity target;
        final List<WingmanEntity> squad;
        final float power;   // the sum of the Wingmen's blows
        int tick;
        /** 0.1.11.318 (T1): ticks of the gathering left before the style's steps begin. */
        int gather = WingmanTension.GATHER;
        Run(Style style, LivingEntity target, List<WingmanEntity> squad) {
            this.style = style;
            this.target = target;
            this.squad = squad;
            float p = 0;
            for (WingmanEntity w : squad) p += w.combat.strikePower();
            this.power = p;
        }
    }

    private static final Map<UUID, Run> RUNS = ServerState.map();

    // ------------------------------------------------------------------ charge

    /** Adds to the charge of {@code owner}'s squad (no charge while a finisher runs or cools down). */
    public static void gain(@Nullable ServerPlayer owner, float amount) {
        if (owner == null || RUNS.containsKey(owner.getUUID())) return;
        WingmanCommandState st = owner.getData(SuitRegistry.WINGMAN_COMMAND);
        long now = owner.serverLevel().getGameTime();
        if (now < st.finisherReadyAt) return;
        st.finisherCharge = Math.min(FULL, st.finisherCharge + amount);
        st.finisherGain = now;
    }

    /** True when the charge is full and the cooldown over. */
    public static boolean ready(ServerPlayer owner) {
        WingmanCommandState st = owner.getData(SuitRegistry.WINGMAN_COMMAND);
        return st.finisherCharge >= FULL && owner.serverLevel().getGameTime() >= st.finisherReadyAt && !RUNS.containsKey(owner.getUUID());
    }

    /** Every 10 ticks while the command link works: the charge runs down out of a fight; the next style; the automatic release. */
    static void tickOwner(ServerPlayer owner, WingmanCommandState st) {
        long now = owner.serverLevel().getGameTime();
        if (st.finisherCharge > 0 && now - st.finisherGain > DECAY_AFTER && st.finisherCharge < FULL)
            st.finisherCharge = Math.max(0, st.finisherCharge - DECAY_STEP);
        if (!ready(owner)) { st.finisherNext = -1; return; }
        List<WingmanEntity> squad = squad(owner, null);
        LivingEntity target = squad.size() >= MIN_SQUAD ? target(owner, squad) : null;
        if (target == null) { st.finisherNext = -1; return; }
        EnumSet<Style> fit = fitting(owner, target, squad);
        if (st.finisherNext < 0 || !fit.contains(Style.values()[st.finisherNext])) st.finisherNext = pick(fit, st.finisherLast, owner.getRandom().nextInt(64)).ordinal();
        if (st.autoFinisher && (target.getMaxHealth() >= 20 || crowd(target) >= 2)) release(owner, false);
    }

    // ------------------------------------------------------------------ release

    /** Releases the finisher; the message says why not when it cannot. {@code asked}: by the owner (tell them why not). */
    public static boolean release(ServerPlayer owner, boolean asked) {
        WingmanCommandState st = owner.getData(SuitRegistry.WINGMAN_COMMAND);
        String refusal = null;
        List<WingmanEntity> squad = List.of();
        LivingEntity target = null;
        if (RUNS.containsKey(owner.getUUID())) refusal = "message.mio_icif.finisher.running";
        else if (owner.serverLevel().getGameTime() < st.finisherReadyAt) refusal = "message.mio_icif.finisher.cooldown";
        else if (st.finisherCharge < FULL) refusal = "message.mio_icif.finisher.charging";
        else {
            squad = squad(owner, null);
            if (squad.size() < MIN_SQUAD) refusal = "message.mio_icif.finisher.few";
            else if ((target = target(owner, squad)) == null) refusal = "message.mio_icif.finisher.no_target";
        }
        if (refusal != null) {
            if (asked) {
                owner.displayClientMessage(Component.translatable(refusal, (int) st.finisherCharge,
                    Math.max(0, (st.finisherReadyAt - owner.serverLevel().getGameTime() + 19) / 20)), true);
                owner.playNotifySound(mio_icif_sounds.NANO_DENIED.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            }
            return false;
        }
        EnumSet<Style> fit = fitting(owner, target, squad);
        Style style = st.finisherNext >= 0 && fit.contains(Style.values()[st.finisherNext]) ? Style.values()[st.finisherNext]
            : pick(fit, st.finisherLast, owner.getRandom().nextInt(64));
        squad = squad(owner, target);
        if (squad.size() < MIN_SQUAD) {
            if (asked) owner.displayClientMessage(Component.translatable("message.mio_icif.finisher.few"), true);
            return false;
        }
        st.finisherCharge = 0;
        st.finisherNext = -1;
        st.finisherLast = style.ordinal();
        st.finisherReadyAt = owner.serverLevel().getGameTime() + COOLDOWN;
        st.syncTimer = 100;
        RUNS.put(owner.getUUID(), new Run(style, target, squad));
        owner.displayClientMessage(Component.translatable("message.mio_icif.finisher.go",
            Component.translatable("gui.mio_icif.finisher.style." + style.name().toLowerCase(Locale.ROOT))), true);
        // 0.1.11.318 (T1): no plain order tone any more; the gathering (step) has its own rising sound
        WingmanCallouts.say(squad.get(0), WingmanCallouts.Kind.FINISHER);
        return true;
    }

    /** The styles that fit this fight ({@link Style#SYNC} always). */
    static EnumSet<Style> fitting(ServerPlayer owner, LivingEntity target, List<WingmanEntity> squad) {
        EnumSet<Style> out = EnumSet.of(Style.SYNC);
        if (squad.size() <= MIN_SQUAD || flying(target)) return out;
        if (crowd(target) >= RING_CROWD && target.distanceTo(owner) > RING_OWNER_CLEAR) out.add(Style.RING);
        EnumSet<WingmanRole> roles = EnumSet.noneOf(WingmanRole.class);
        for (WingmanEntity w : squad) if (w.duty.role() != null) roles.add(w.duty.role());
        if (roles.size() >= 3 && (target.getMaxHealth() >= 40 || WingmanBoss.isBoss(target))) out.add(Style.RELAY);
        return out;
    }

    /** One of {@code fit} by {@code roll}, not {@code last} when another fits. */
    static Style pick(EnumSet<Style> fit, int last, int roll) {
        List<Style> options = new ArrayList<>(fit);
        if (options.size() > 1) options.removeIf(s -> s.ordinal() == last);
        return options.get(Math.floorMod(roll, options.size()));
    }

    static boolean flying(LivingEntity e) {
        return e instanceof EnderDragon || e instanceof FlyingMob
            || e instanceof WitherBoss || e instanceof AmbientCreature
            || !e.onGround() && !e.isInWater() && e.fallDistance == 0 && e.getDeltaMovement().y > -0.1 && e.isNoGravity();
    }

    /** Hostile mobs within {@link #CROWD_RADIUS} of {@code target}, the target not counted. */
    static int crowd(LivingEntity target) {
        return target.level().getEntitiesOfClass(Mob.class, target.getBoundingBox().inflate(CROWD_RADIUS),
            m -> m != target && m instanceof Enemy && m.isAlive()).size();
    }

    /**
     * The Wingmen that take part: active, with the owner, not piloted, not holding fire, falling back or badly hurt, on no order but hold,
     * within {@link #REACH} of {@code target} (any distance when null), in squad order.
     */
    static List<WingmanEntity> squad(ServerPlayer owner, @Nullable LivingEntity target) {
        List<WingmanEntity> out = new ArrayList<>();
        for (WingmanEntity w : WingmanService.of(owner)) {
            if (w.level() != owner.level() || w.state() != WingmanEntity.ACTIVE || w.special.pilot() != null || w.duty.holdFire() || w.duty.retreating() || w.duty.withdrawing()) continue;
            if (w.duty.order() != WingmanOrder.NONE && w.duty.order() != WingmanOrder.HOLD) continue;
            if (target != null && w.distanceToSqr(target) > REACH * REACH) continue;
            out.add(w);
        }
        return out;
    }

    /** The target: the owner's latest hostile hit, else the one most of the squad fight, else the strongest hostile near the owner. */
    @Nullable
    static LivingEntity target(ServerPlayer owner, List<WingmanEntity> squad) {
        LivingEntity hit = owner.getLastHurtMob();
        if (fits(owner, hit) && owner.tickCount - owner.getLastHurtMobTimestamp() <= 100) return hit;
        Map<LivingEntity, Integer> votes = new HashMap<>();
        LivingEntity best = null;
        int most = 0;
        for (WingmanEntity w : squad) {
            LivingEntity t = w.currentTarget();
            if (!fits(owner, t)) continue;
            int n = votes.merge(t, 1, Integer::sum);
            if (n > most) { most = n; best = t; }
        }
        if (best != null) return best;
        double bestScore = -1;
        for (LivingEntity e : owner.serverLevel().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(PICK / 1.5), e -> fits(owner, e))) {
            double score = e.getMaxHealth() - e.distanceTo(owner) * 0.5;
            if (score > bestScore) { bestScore = score; best = e; }
        }
        return best;
    }

    private static boolean fits(ServerPlayer owner, @Nullable LivingEntity e) {
        return e != null && e.isAlive() && !e.isRemoved() && e.level() == owner.level() && e.distanceToSqr(owner) < PICK * PICK * 4
            && (e instanceof Enemy || e instanceof Mob m && m.getTarget() == owner) && !WingmanFriendly.spares(owner.getUUID(), e)
            && !(e instanceof Warden);
    }

    // ------------------------------------------------------------------ the runs

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (RUNS.isEmpty()) return;
        RUNS.entrySet().removeIf(e -> !step(e.getValue()));
    }

    /** One tick of a run; false when it is over. */
    private static boolean step(Run r) {
        r.squad.removeIf(w -> !w.isAlive() || w.isRemoved() || w.state() != WingmanEntity.ACTIVE);
        if (r.squad.isEmpty() || !(r.target.level() instanceof ServerLevel level)) return false;
        boolean alive = r.target.isAlive() && !r.target.isRemoved();
        Vec3 c = r.target.position();
        if (r.gather > 0) {   // 0.1.11.318 (T1): the gathering
            if (!alive) return false;
            gather(r, level, c, WingmanTension.GATHER - r.gather--);
            return true;
        }
        int t = r.tick++;
        float boss = WingmanBoss.isBoss(r.target) ? BOSS : 1;
        int n = r.squad.size();
        switch (r.style) {
            case SYNC -> {
                if (t == 0) for (int i = 0; i < n; i++) r.squad.get(i).special.finisherMove(ring(c, i, n, 1.4, 0), r.target, WingmanTension.closeAt(SYNC_STRIKE, n) + 1);
                // 0.1.11.318 (T1): the Wingmen strike one after the other, then the shared blow (the same damage in all)
                if (stagedStrikes(r, t, SYNC_STRIKE, alive, boss)) {
                    if (alive) blow(r, r.squad.get(0), r.target, r.power * (SYNC_FACTOR - 1) * boss, 4);
                    shock(r, level, c, SHOCK, r.power * SPLASH);
                    return false;
                }
            }
            case RING -> {
                double radius = t < 16 ? RING_OUT : RING_OUT + (RING_IN - RING_OUT) * Math.min(1, (t - 16) / 12.0);
                for (int i = 0; i < r.squad.size(); i++) r.squad.get(i).special.finisherMove(ring(c, i, r.squad.size(), radius, t * 0.08), r.target, 2);
                if (t >= 16 && t < 28) pull(level, r.target, CROWD_RADIUS + 1, 0.3);
                if (t % 4 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 1, c.z, 6, radius * 0.5, 0.2, radius * 0.5, 0.05);
                if (stagedStrikes(r, t, RING_STRIKE, alive, boss)) {
                    if (alive) blow(r, r.squad.get(0), r.target, r.power * (RING_FACTOR - 1) * boss, 4);
                    shock(r, level, c, CROWD_RADIUS, r.power * SPLASH);
                    return false;
                }
            }
            case RELAY -> {
                ServerPlayer owner = r.squad.get(0).ownerPlayer();
                WingmanEntity v = role(r, WingmanRole.VANGUARD), f = role(r, WingmanRole.FLANKER), s = role(r, WingmanRole.SUPPRESSOR),
                    g = role(r, WingmanRole.GUARD);
                if (t == 0) {
                    if (v != null) v.special.finisherMove(c.add(r.target.getLookAngle().multiply(1, 0, 1).normalize().scale(1.4)).add(0, 0.4, 0), r.target, 9);
                    if (g != null && owner != null) g.special.finisherMove(owner.position().add(owner.getLookAngle().multiply(1, 0, 1).normalize().scale(1.2)).add(0, 0.6, 0), r.target, 26);
                }
                if (t == 8 && alive && v != null) {
                    v.special.finisherStrike(r.target);   // 0.1.11.318 (T1): each role's own move
                    blow(r, v, r.target, v.combat.strikePower() * RELAY_SLAM * boss, 3);
                    WingmanImpact.stagger(v, r.target, STAGGER);
                    WingmanImpact.send(v, r.target, WingmanImpact.SLAM, 3, c);
                    if (f != null) f.special.finisherMove(c.subtract(r.target.getLookAngle().multiply(1, 0, 1).normalize().scale(1.4)).add(0, 0.4, 0), r.target, 9);
                } else if (t == 8 && f != null) f.special.finisherMove(c.subtract(r.target.getLookAngle().multiply(1, 0, 1).normalize().scale(1.4)), r.target, 9);
                if (t == 16 - (f == null ? 0 : f.special.finisherLead()) && alive && f != null) f.special.finisherStrike(r.target);
                if (t == 16 && alive && f != null) blow(r, f, r.target, f.combat.strikePower() * RELAY_CUT * boss, 3);
                if (t == 16 && s != null) {
                    s.special.finisherStrike(r.target);
                    for (LivingEntity e : around(level, r.target, CROWD_RADIUS + 2, true)) {
                        e.invulnerableTime = 0;
                        e.hurt(s.damageSources().mobAttack(s), s.combat.strikePower() * (e == r.target ? boss : 1));
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STAGGER, 1, false, true, false));
                        WingmanImpact.send(s, e, WingmanImpact.SHOT, 0, WingmanImpact.hitPoint(e, s.position()));
                    }
                }
                if (t == 16 && g != null && owner != null) {
                    owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1, false, true, true));
                    level.sendParticles(ParticleTypes.END_ROD, owner.getX(), owner.getY() + 1, owner.getZ(), 24, 0.8, 0.8, 0.8, 0.02);
                }
                if (t == 24) {
                    if (alive) blow(r, r.squad.get(0), r.target, r.power * RELAY_FINAL * boss, 4);
                    shock(r, level, c, SHOCK, r.power * SPLASH * 0.6F);
                    return false;
                }
                if (t == 0) for (WingmanEntity w : r.squad) if (w != v && w != g && w != f) w.special.finisherMove(ring(c, r.squad.indexOf(w), r.squad.size(), 5, 0).add(0, 2, 0), r.target, 26);
            }
        }
        return t < 80;
    }

    /** 0.1.11.318 (T1): the tick (after the gathering) the staged strikes of the sync dive and of the ring begin. */
    static final int SYNC_STRIKE = 8, RING_STRIKE = 28;

    /**
     * 0.1.11.318 (T1): one tick of the gathering ({@code g} ticks in): the Wingmen hold round the target, and at its start each
     * sends the gold ring and its blade's glow to the clients, with a rising sound; a second, higher one halfway.
     */
    private static void gather(Run r, ServerLevel level, Vec3 c, int g) {
        int n = r.squad.size();
        for (int i = 0; i < n; i++)
            r.squad.get(i).special.finisherMove(ring(c, i, n, WingmanTension.GATHER_RADIUS, 0).add(0, WingmanTension.GATHER_RISE - 0.8, 0), r.target, 2);
        if (g == 0) {
            for (WingmanEntity w : r.squad) WingmanImpact.send(w, r.target, WingmanImpact.GATHER, WingmanTension.GATHER, c);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.NEUTRAL, 0.8F, 0.8F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 0.7F, 1.2F);
        } else if (g == WingmanTension.GATHER * 2 / 3) {
            level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 0.6F, 1.7F);
        }
    }

    /**
     * 0.1.11.318 (T1): from tick {@code start} each Wingman in turn strikes ({@link WingmanTension#STRIKE_GAP} apart, its own
     * blow, a short hit-stop and a flash); true at the tick of the closing blow.
     */
    private static boolean stagedStrikes(Run r, int t, int start, boolean alive, float boss) {
        int n = r.squad.size();
        for (int i = 0; i < n; i++) {
            WingmanEntity w = r.squad.get(i);
            int at = WingmanTension.strikeAt(start, i);
            if (t == at - w.special.finisherLead()) w.special.finisherStrike(r.target);
            if (t != at || !alive) continue;
            r.target.invulnerableTime = 0;
            r.target.hurt(w.damageSources().mobAttack(w), w.combat.strikePower() * boss);
            WingmanImpact.send(w, r.target, WingmanImpact.HEAVY, 2, WingmanImpact.hitPoint(r.target, w.position()));
        }
        return t >= WingmanTension.closeAt(start, n);
    }

    @Nullable
    private static WingmanEntity role(Run r, WingmanRole role) {
        for (WingmanEntity w : r.squad) if (w.duty.role() == role) return w;
        return null;
    }

    /** Point {@code i} of {@code n} on a ring of {@code radius} round {@code c}, turned by {@code turn}. */
    static Vec3 ring(Vec3 c, int i, int n, double radius, double turn) {
        double a = turn + i * Math.PI * 2 / Math.max(1, n);
        return c.add(Math.cos(a) * radius, 0.8, Math.sin(a) * radius);
    }

    /** The closing blow on the target: its damage, the impact (a white flash and a hit stop for the owner) and the sound. */
    private static void blow(Run r, WingmanEntity w, LivingEntity target, float damage, int stop) {
        target.invulnerableTime = 0;
        target.hurt(w.damageSources().mobAttack(w), damage);
        WingmanImpact.send(w, target, WingmanImpact.FINISH, stop, WingmanImpact.hitPoint(target, w.position()));
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), mio_icif_sounds.COMBAT_HEAVY.get(), SoundSource.NEUTRAL, 2.5F, stop >= 4 ? 0.88F : 1.0F);
        if (stop >= 4)   // 0.1.11.318 (T1): the closing blow ends on low thunder
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.NEUTRAL, 0.6F, 0.6F);
    }

    /** The ring after the blow: the mobs within {@code radius} take {@code damage}, are thrown back and staggered. */
    private static void shock(Run r, ServerLevel level, Vec3 c, double radius, float damage) {
        level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
        for (LivingEntity e : around(level, r.target, radius, false)) {
            e.invulnerableTime = 0;
            WingmanEntity w = r.squad.get(0);
            e.hurt(w.damageSources().mobAttack(w), damage * (WingmanBoss.isBoss(e) ? BOSS : 1));
            Vec3 away = e.position().subtract(c).multiply(1, 0, 1);
            if (away.lengthSqr() > 1.0E-4) e.push(away.normalize().x * 0.9, 0.35, away.normalize().z * 0.9);
            e.hurtMarked = true;
            WingmanImpact.stagger(w, e, STAGGER);
        }
    }

    /** Pulls the hostile mobs within {@code radius} of the target toward it. */
    private static void pull(ServerLevel level, LivingEntity target, double radius, double speed) {
        for (LivingEntity e : around(level, target, radius, false)) {
            if (FrameCores.anchored(e)) continue;
            Vec3 to = target.position().subtract(e.position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 1.5 * 1.5) continue;
            e.setDeltaMovement(e.getDeltaMovement().scale(0.5).add(to.normalize().scale(speed)));
            e.hurtMarked = true;
        }
    }

    /** The hostile mobs within {@code radius} of the target ({@code withTarget}: the target too). */
    private static List<LivingEntity> around(ServerLevel level, LivingEntity target, double radius, boolean withTarget) {
        UUID owner = null;
        return level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
            e -> (withTarget || e != target) && e.isAlive() && (e instanceof Enemy || e == target) && !(e instanceof WingmanEntity)
                && !(e instanceof Player) && e.distanceToSqr(target) <= radius * radius);
    }

    /** True while {@code owner}'s finisher runs. */
    public static boolean running(ServerPlayer owner) { return RUNS.containsKey(owner.getUUID()); }
}
