// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.nano;

import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.suit.Coupling;
import com.miophas.singularity_iteration.common.suit.Couplings;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.SuitReflex;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import com.miophas.singularity_iteration.common.event.mio_icif_DamageTypes;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitServer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/**
 * Server events of the nano units (0.1.8.5): damage filters (thermoregulating membrane, toxin
 * filter), HF sync armour penetration, the camouflage rules (creatures, attack and hit) and the
 * Kinetic Dash fall protection.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class NanoEvents {
    private NanoEvents() {}

    /** A creature closer than this still senses a camouflaged wearer. */
    public static final double CAMO_SENSE_RANGE = 2.5;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        DamageSource source = event.getSource();
        // ---- attacker side: HF sync armour penetration, camouflage broken by attacking
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            NanoCoreState as = attacker.getExistingDataOrNull(SuitRegistry.NANO_CORE);
            long now = attacker.level().getGameTime();
            SuitProfile ap = SuitProfile.existing(attacker);
            if (ap != null) ap.fighting(now);
            if (as != null && (as.camoActive() || now == as.ambushAt)) {
                // 0.1.11.447 coupling Ambush: the first blow out of the camouflage, on a creature that did not hunt the wearer
                if (!(victim instanceof Mob mob && mob.getTarget() == attacker) && Couplings.active(attacker, Coupling.AMBUSH)) {
                    event.setAmount(event.getAmount() * (1 + Coupling.AMBUSH_BONUS));
                    NanoBursts.coupled(attacker, Coupling.AMBUSH, Coupling.AMBUSH_BONUS * 100);
                }
                as.ambushAt = -1;
            }
            if (as != null && as.camoActive()) NanoBursts.endCamo(attacker, as, 1);
            int hf = source.getDirectEntity() == attacker ? NanoSuit.hfLevel(attacker) : 0;
            if (hf > 0 && (!(victim instanceof Player) || NanoConfig.hfVsPlayers())) {
                float keep = (float) (1.0 - NanoSuit.hfArmorPen(hf));
                event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * keep);
                if (victim.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6,
                        victim.getZ(), 5 + 3 * hf, victim.getBbWidth() * 0.3, victim.getBbHeight() * 0.25, victim.getBbWidth() * 0.3, 0.35);
                }
            }
        }
        if (!(victim instanceof ServerPlayer player)) return;
        NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        // 0.1.11.341 (N-18): the self-repair quiet starts from damage actually taken (onDamageTaken), not from a hit a shield stops
        // ---- thermoregulating membrane
        int thermo = NanoSuit.level(player, SuitModuleType.THERMOREGULATOR);
        if (thermo > 0) {
            if (source.is(DamageTypeTags.IS_FREEZING)) {
                event.setCanceled(true);
                NanoSuit.thermo(player, NanoPackets.THERMO_FROST, thermo);   // 0.1.11.344
                return;
            }
            if (source.is(DamageTypes.LAVA)) {
                event.setAmount(event.getAmount() * Figure.LAVA_CUT.keep(thermo));
                NanoSuit.thermo(player, NanoPackets.THERMO_LAVA, thermo);    // 0.1.11.344: steam off the chest
            } else if (source.is(DamageTypeTags.IS_FIRE)) {
                event.setAmount(event.getAmount() * Figure.FIRE_CUT.keep(thermo));
                NanoSuit.thermo(player, NanoPackets.THERMO_FIRE, thermo);
            }
        }
        // ---- environment seal: less radiation
        int toxin = NanoSuit.level(player, SuitModuleType.TOXIN_FILTER);
        if (toxin > 0 && source.is(mio_icif_DamageTypes.RADIATION)) {
            event.setAmount(event.getAmount() * Figure.RADIATION_CUT.keep(toxin));
            if (player instanceof ServerPlayer sp) NanoSuit.filtered(sp, NanoPackets.FILTER_RADIATION);   // 0.1.11.331
        }
        // ---- a hit ends the camouflage (0.1.11.340: a hit by something, a shot or a blast; a fall, fire or a thorn bush no longer)
        if (s != null && s.camoActive() && event.getAmount() > 0 && breaksCamo(source)) NanoBursts.endCamo(player, s, 1);
    }

    /** 0.1.11.340: damage that drops the camouflage: dealt by a creature or a shot, or a blast. */
    static boolean breaksCamo(DamageSource source) {
        return source.getEntity() != null || source.getDirectEntity() != null || source.is(DamageTypeTags.IS_EXPLOSION);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
            if (s != null && s.camoActive()) {
                s.ambushAt = player.level().getGameTime();                       // the blow itself comes right after this event
                NanoBursts.endCamo(player, s, 1);
            }
            if (s != null) s.lastHit = player.level().getGameTime();             // 0.1.11.341 (N-18): fighting is not quiet either
        }
    }

    /** 0.1.11.447: ticks between two blows that vent: a sweep is one blow. */
    private static final int VENT_GAP = 10;

    /** 0.1.11.447: a blow with a powered weapon of any mod carries heat of the nano suit into the target (thermoregulator). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlow(LivingDamageEvent.Post event) {
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer player) || event.getNewDamage() <= 0 || event.getEntity() == player) return;
        NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        long now = player.level().getGameTime();
        if (s == null || s.heat <= 0 || now >= s.ventAt && now - s.ventAt < VENT_GAP) return;
        int level = NanoSuit.level(player, SuitModuleType.THERMOREGULATOR);
        if (level == 0 || ArmoryItemEnergy.fraction(player.getMainHandItem()) <= 0) return;
        s.ventAt = now;
        s.heat = Math.max(0, s.heat - Figure.HEAT_VENT.f(level));
        s.dirty();
        NanoSuit.thermo(player, NanoPackets.THERMO_FIRE, level);
    }

    /** 0.1.11.341 (N-18): damage that got through (after shields and the deflector) resets the self-repair quiet. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamageTaken(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getNewDamage() <= 0) return;
        SuitProfile p = SuitProfile.existing(player);
        if (p != null) p.fighting(player.level().getGameTime());
        NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        if (s != null || !SuitModules.wornPieceWith(player, SuitModuleType.SELF_REPAIR).isEmpty()) {
            NanoSuit.state(player).lastHit = player.level().getGameTime();
        }
    }

    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
            if (s != null && s.camoActive()) NanoBursts.endCamo(player, s, 1);
        }
    }

    /**
     * Camouflage: creatures see the wearer only from very close. 0.1.8.6 thermal camouflage: while
     * sneaking at half the distance (Mk.II 30 %, and 75 % while walking).
     */
    @SubscribeEvent
    public static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        if (NanoSuit.camoActive(player)) {
            event.modifyVisibility(0.05);
            return;
        }
        int thermal = NanoSuit.level(player, SuitModuleType.OPTICAL_CAMO);
        if (thermal > 0) event.modifyVisibility(thermalVisibility(thermal, player.isShiftKeyDown()));
    }

    /** From what part of their range creatures notice a wearer with the camouflage unit, unseen or not. */
    public static double thermalVisibility(int level, boolean sneaking) {
        return (sneaking ? Figure.SEEN_SNEAKING : Figure.SEEN_WALKING).at(level);
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof Player player) || player.level().isClientSide) return;
        double d2 = event.getEntity().distanceToSqr(player);
        if (NanoSuit.camoActive(player) && d2 > CAMO_SENSE_RANGE * CAMO_SENSE_RANGE) {
            event.setCanceled(true);
            return;
        }
        // 0.1.8.6 jammer: hostile creatures beyond the range cannot pick the wearer
        if (event.getEntity() instanceof Enemy) {
            int jammer = NanoSuit.level(player, SuitModuleType.EMP_EMITTER);
            double range = NanoSuit.jammerRange(jammer);
            if (jammer > 0 && d2 > range * range && !NanoSuit.jammerIgnores(event.getEntity(), player)) event.setCanceled(true);
        }
    }

    /**
     * 0.1.11.347: a hostile creature picked a thermal-camouflaged player as its new target (after every other handler, so
     * not when the camouflage or the jammer stopped it): the wearer sees the moment.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSpotted(LivingChangeTargetEvent event) {
        if (event.isCanceled() || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer player)) return;
        if (!(event.getEntity() instanceof Enemy)) return;
        if (event.getEntity() instanceof Mob mob && mob.getTarget() == player) return;
        if (NanoSuit.level(player, SuitModuleType.OPTICAL_CAMO) <= 0) return;
        NanoSuit.spotted(player, event.getEntity());
    }

    // ------------------------------------------------------------------ 0.1.8.6

    /** Kinetic armor mesh: after the armour (normal priority), a further cut; total absorption stays at most 95 %. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDamageMesh(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        float current = event.getNewDamage();
        if (current <= 0) return;
        SuitReflex.beforeHit(player, current);                                   // 0.1.11.447: the mesh may harden for this very hit
        NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        if (s == null || s.meshTicks <= 0) return;
        double cut = Math.min(0.9, Figure.MESH_CUT.at(Math.max(1, NanoSuit.level(player, SuitModuleType.KINETIC_MESH))));
        float floor = event.getOriginalDamage() * 0.05F;
        float next = Math.max((float) (current * (1 - cut)), floor);
        if (next < current) {
            event.setNewDamage(next);
            boolean ready = NanoBursts.momentumReady(player, s);
            s.momentum = Math.min(Coupling.MOMENTUM_FULL, s.momentum + current - next);
            if (!ready && NanoBursts.momentumReady(player, s)) NanoBursts.coupled(player, Coupling.MOMENTUM, 0);
        }
        Vec3 dir = SuitServer.hitDirection(player, source);
        NanoPackets.broadcast(player, new NanoPackets.Fx(player.getId(), NanoPackets.FX_MESH_HIT, (float) player.getX(), (float) player.getY(),
            (float) player.getZ(), (float) dir.x, (float) dir.y, (float) dir.z, new int[0], new float[0]), 96);
        // 0.1.11.340: at most one hit sound every 4 ticks (it played only on every fourth game tick, so most single hits were silent)
        long now = player.level().getGameTime();
        if (now - s.meshSoundAt >= 4) {
            s.meshSoundAt = now;
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_MESH_HIT.get(),
                SoundSource.PLAYERS, 0.7F, 0.9F + player.getRandom().nextFloat() * 0.2F);
        }
    }

    /** 0.1.11.447: the last word before the health: a hit that would kill goes through a phase shift ({@link SuitReflex}). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeadlyDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player && SuitReflex.deadlyHit(player, event.getSource(), event.getNewDamage())) event.setNewDamage(0);
    }

    /** Shock gel: a landing from 2 blocks or more opens the rebound window (0.1.11.340: also when the nano boots cancelled the fall first). */
    @SubscribeEvent(receiveCanceled = true)
    public static void onFall(LivingFallEvent event) {
        // 0.1.11.341 (N-16): landing during a dash: only the fall from before the dash counts (a dash cancelled any fall before)
        if (event.getEntity() instanceof ServerPlayer p) {
            NanoCoreState ds = p.getExistingDataOrNull(SuitRegistry.NANO_CORE);
            if (ds != null && ds.dashTicks > 0) {
                event.setDistance(ds.dashFall);
                ds.dashFall = 0;
            }
        }
        if (event.getEntity() instanceof ServerPlayer player && event.getDistance() >= 2 && NanoSuit.level(player, SuitModuleType.SHOCK_GEL) > 0) {
            NanoSuit.state(player).landedAt = player.level().getGameTime();
            // 0.1.11.350: the gel ripple on the ground (everyone near)
            NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_GEL_LAND, NanoSuit.level(player, SuitModuleType.SHOCK_GEL),
                event.getDistance(), 0), 48);
            // 0.1.11.447 coupling Landing recovery
            if (Couplings.active(player, Coupling.LANDING_RECOVERY)) {
                long eu = NanoSuit.generated(player, NanoSuit.state(player), (long) (Math.min(Coupling.LANDING_MAX, event.getDistance()) * Coupling.LANDING_EU));
                if (eu > 0) NanoBursts.coupled(player, Coupling.LANDING_RECOVERY, eu);
            }
        }
    }

    /** Shock gel rebound (the client lifts its own jump; the server shows it to everyone). */
    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        if (s == null || player.level().getGameTime() - s.landedAt > REBOUND_WINDOW) return;
        int gel = NanoSuit.level(player, SuitModuleType.SHOCK_GEL);
        if (gel == 0) return;
        s.landedAt = -100;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_REBOUND, gel, 0, 0), 64);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_REBOUND.get(),
            SoundSource.PLAYERS, 0.8F, gel >= 2 ? 1.25F : 1.0F);   // 0.1.11.350: Mk.II higher
    }

    /** Ticks after a landing in which a jump rebounds. */
    public static final int REBOUND_WINDOW = 8;

    /** Toxin filter: poison and wither do not take hold. */
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        var effect = event.getEffectInstance().getEffect();
        boolean toxic = effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER);
        boolean mk2 = effect.is(MobEffects.HUNGER) || effect.is(MobEffects.CONFUSION);
        if (!toxic && !mk2) return;
        int toxin = NanoSuit.level(player, SuitModuleType.TOXIN_FILTER);
        if (toxin > 0 && (toxic || toxin >= 2)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            if (player instanceof ServerPlayer sp) NanoSuit.filtered(sp, NanoSuit.filterCode(effect));   // 0.1.11.331
        }
    }

    /** Hook of the radiation effect: the environment seal stops {@link Figure#RADIATION_CUT} of the radiation ticks. */
    public static boolean filtersRadiationTick(LivingEntity entity) {
        if (!(entity instanceof Player player) || player.level().isClientSide) return false;
        int toxin = NanoSuit.level(player, SuitModuleType.TOXIN_FILTER);
        boolean filtered = toxin > 0 && player.getRandom().nextFloat() < Figure.RADIATION_CUT.at(toxin);
        if (filtered && player instanceof ServerPlayer sp) NanoSuit.filtered(sp, NanoPackets.FILTER_RADIATION);   // 0.1.11.331
        return filtered;
    }
}
