// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.nano;

import com.miophas.singularity_iteration.common.suit.Coupling;
import com.miophas.singularity_iteration.common.suit.Couplings;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.SuitReflex;
import com.miophas.singularity_iteration.common.suit.rule.CriticalHeat;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.Overdraft;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.core.api.suit.SuitBurstSpec;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleRegistry;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanLinkage;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCore;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.FishingHook;

/**
 * Burst abilities of the nano units (0.1.8.5): Kinetic Dash (nano myofiber), EMP pulse (EMP
 * emitter) and optical camouflage, plus addon bursts of the public API. The server checks and pays;
 * the clients draw the effects ({@link NanoPackets.Fx}).
 */
public final class NanoBursts {
    private NanoBursts() {}

    /** Creatures that an EMP stuns for the full time (mechanical or energy-bound). */
    public static final TagKey<EntityType<?>> EMP_SENSITIVE = TagKey.create(Registries.ENTITY_TYPE,
        ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "emp_sensitive"));

    /** Denied reasons (sent to the wearer for the HUD and the buzzer). POWER: the suit has not the EU of the burst. */
    public static final int DENY_NONE = 0, DENY_OFF = 1, DENY_OVERHEAT = 2, DENY_COOLDOWN = 3, DENY_POWER = 4, DENY_CONFLICT = 5;
    /** 0.1.11.447: the action does not fit the heat or the coherence that is left; the same key again within a second forces it. */
    public static final int DENY_OVERDRAFT = 12;
    /** 0.1.11.447: too hot for the camouflage, which cannot be forced (it would end at once). */
    public static final int DENY_HOT = 13;
    /** 0.1.11.340: the Kinetic Dash does not work while riding or gliding (the press said nothing before). */
    public static final int DENY_MOUNTED = 11;
    /** Dash length in ticks (the client drives the motion). */
    public static final int DASH_TICKS = 6;

    /** Server: an action was asked for: burst key {@code slot}, or with slot 2 the unit {@code key} ({@link NanoPackets.BurstRequest}). */
    static void request(ServerPlayer player, int slot, String key, boolean force, float forward, float strafe) {
        if (player.isSpectator() || !player.isAlive()) return;
        NanoCoreState s = NanoSuit.state(player);
        UnitRef unit = null;
        if (slot < 2) unit = NanoSuit.effectiveBurst(player, s.primary, s.secondary, slot);
        else for (UnitRef u : NanoSuit.availableBursts(player)) if (u.key().equals(key)) unit = u;
        if (unit == null) { deny(player, DENY_NONE); return; }
        if (slot == 2 && force) SuitProfile.of(player).overdraft.arm(unit.key(), player.level().getGameTime());
        // 0.1.10.0: a quantum action unit on the key: the quantum core checks and pays (coherence)
        if (QuantumActions.isAction(unit)) {
            QuantumActions.request(player, s, unit, input(player, forward, strafe));
            return;
        }
        fire(player, s, unit, input(player, forward, strafe), false);
    }

    /**
     * Checks, fires and pays a burst. {@code reflex}: the suit does it by itself; then nothing is said when it cannot, and it
     * never overdraws.
     */
    static boolean fire(ServerPlayer player, NanoCoreState s, UnitRef unit, Vec3 input, boolean reflex) {
        SuitModuleType builtin = unit.builtin();
        // a second press ends a running camouflage, whatever its state
        if (builtin == SuitModuleType.OPTICAL_CAMO && s.camoActive()) { endCamo(player, s, 0); return true; }
        ItemStack piece = SuitModules.wornPieceWith(player, unit);
        boolean lined = SuitModules.hasLivingLining(piece);
        SuitBurstSpec spec = NanoSuit.burstSpec(unit);
        SuitProfile profile = SuitProfile.of(player);
        long now = player.level().getGameTime();
        int refused = piece.isEmpty() || !SuitModules.isNanoPiece(piece) && !lined || !SuitModules.isActive(player, unit) ? DENY_OFF
            : spec == null ? DENY_NONE
            : s.cooldown(unit.key()) > 0 ? DENY_COOLDOWN
            // 0.1.8.6: the kinetic armor mesh and the optical camouflage never run together
            : builtin == SuitModuleType.OPTICAL_CAMO && s.meshTicks > 0 || builtin == SuitModuleType.KINETIC_MESH && s.camoActive() ? DENY_CONFLICT : -1;
        if (refused >= 0) return no(player, refused, reflex);
        // 0.1.11.447 coupling Momentum: the damage in the mesh pays for the heat of the dash
        boolean charged = builtin == SuitModuleType.MYOFIBER && momentumReady(player, s);
        float cap = NanoSuit.heatCap(player), heat = charged ? 0 : spec.heat(), coherence = charged ? 0 : linedCost(spec);
        long eu = NanoConfig.burstEu(spec);
        boolean overdraw = false;
        if (lined) {
            // Living Nano Lining on quantum armour: paid in coherence, without heat, by the rules of the quantum actions
            var qs = QuantumCore.state(player);
            if (qs.decoherentTicks > 0) return no(player, QuantumActions.DENY_DECOHERENT, reflex);
            boolean covered = qs.totality || Overdraft.covers(qs.coherence, coherence);
            if (spec.sustained() || reflex) {
                if (!covered) return no(player, QuantumActions.DENY_COHERENCE, reflex);
            } else {
                var verdict = profile.overdraft.press(unit.key(), covered, true, now);
                if (verdict == Overdraft.Verdict.WARN) return no(player, DENY_OVERDRAFT, false);
                overdraw = verdict == Overdraft.Verdict.OVERDRAW;
            }
        } else {
            if (s.overheated) return no(player, DENY_OVERHEAT, reflex);
            if (eu > 0 && !SuitModules.canPay(player, piece, eu)) return no(player, DENY_POWER, reflex);
            if (spec.sustained()) {
                // at least two seconds of it
                if (!CriticalHeat.room(s.heat, cap * Reflex.COOL_AT, heat + 2 * camoHeat(player))) return no(player, DENY_HOT, reflex);
            } else if (reflex) {
                if (!CriticalHeat.room(s.heat, cap, heat)) return false;
            } else {
                var verdict = profile.overdraft.press(unit.key(), CriticalHeat.room(s.heat, cap, heat), true, now);
                if (verdict == Overdraft.Verdict.WARN) return no(player, DENY_OVERDRAFT, false);
                overdraw = verdict == Overdraft.Verdict.OVERDRAW;
            }
        }
        boolean fired = false;
        try {
            if (builtin != null) {
                fired = builtin.burstAction() != null && builtin.burstAction().fire(player, piece, input);
            } else {
                var entry = SuitModuleRegistry.get(unit.key());
                fired = entry != null && entry.burst() != null && entry.burst().fire(player, piece, input);
            }
        } catch (RuntimeException e) {
            Singularity_Iteration.LOGGER.error("Burst {} failed", unit.key(), e);
        }
        if (!fired) {
            if (builtin == SuitModuleType.MYOFIBER && (player.isPassenger() || player.isFallFlying())) return no(player, DENY_MOUNTED, reflex);
            return false;
        }
        if (charged) s.momentum = 0;
        if (lined) {
            var qs = QuantumCore.state(player);
            if (overdraw) QuantumCore.overdraw(player, qs, profile, coherence - qs.coherence, now);
            else if (coherence > 0) QuantumCore.spend(player, qs, coherence);
        } else {
            if (eu > 0) SuitModules.extract(player, piece, eu);
            if (heat > 0) NanoSuit.addHeat(player, s, overdraw ? cap : heat);
        }
        if (!spec.sustained() && spec.cooldownTicks() > 0) {
            s.cooldown.put(unit.key(), profile.totality.running(now) ? Totality.cooldown(spec.cooldownTicks()) : spec.cooldownTicks());
        }
        s.sentHash = 0;
        return true;
    }

    private static boolean no(ServerPlayer player, int reason, boolean quiet) {
        if (!quiet) deny(player, reason);
        return false;
    }

    /** Coherence of a burst that runs in a Living Nano Lining. */
    public static float linedCost(SuitBurstSpec spec) { return Math.max(8F, Math.round(spec.reserveCost() * LINED_FACTOR)); }

    /** 0.1.11.447: the mesh took enough for a charged dash. */
    static boolean momentumReady(Player player, NanoCoreState s) {
        return s.momentum >= Coupling.MOMENTUM_FULL && Couplings.active(player, Coupling.MOMENTUM);
    }

    private static void deny(ServerPlayer player, int reason) {
        SuitPackets.send(player,
            NanoPackets.Fx.simple(player, NanoPackets.FX_DENIED, reason, 0, 0));
    }

    /** Movement input in world space (horizontal, length 0..1). */
    static Vec3 input(Player player, float forward, float strafe) {
        Vec3 in = new Vec3(strafe, 0, forward);
        if (in.lengthSqr() < 1.0E-4) return Vec3.ZERO;
        if (in.lengthSqr() > 1) in = in.normalize();
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        return new Vec3(in.x * cos - in.z * sin, 0, in.z * cos + in.x * sin);
    }

    // ------------------------------------------------------------------ Kinetic Dash

    public static boolean dash(ServerPlayer player, ItemStack piece, Vec3 input) {
        if (player.isPassenger() || player.isFallFlying()) return false;
        NanoCoreState s = NanoSuit.state(player);
        int tier = Math.max(1, NanoSuit.level(player, SuitModuleType.MYOFIBER));
        boolean charged = momentumReady(player, s);
        Vec3 dir = input.lengthSqr() > 0.01 ? input.normalize() : horizontalLook(player);
        if (dir.lengthSqr() < 1.0E-4) return false;
        if (s.dashTicks <= 0) s.dashFall = player.fallDistance;
        s.dashTicks = DASH_TICKS + 4;
        player.fallDistance = 0;
        int distance = Figure.DASH.i(tier) + (charged ? Coupling.MOMENTUM_BLOCKS : 0);
        NanoPackets.broadcast(player, new NanoPackets.Fx(player.getId(), NanoPackets.FX_DASH, (float) player.getX(), (float) player.getY(),
            (float) player.getZ(), (float) dir.x, (float) dir.z, distance, new int[]{tier}, new float[0]), 96);
        if (charged) coupled(player, Coupling.MOMENTUM, Coupling.MOMENTUM_BLOCKS);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_DASH.get(), SoundSource.PLAYERS, 0.9F,
            0.95F + player.getRandom().nextFloat() * 0.1F);
        return true;
    }

    /** Tells the wearer that a coupling paid out (a flash at its HUD mark). */
    static void coupled(ServerPlayer player, Coupling coupling, float amount) {
        SuitPackets.send(player, NanoPackets.Fx.simple(player, NanoPackets.FX_COUPLING, coupling.ordinal(), amount, 0));
    }

    static Vec3 horizontalLook(Player player) {
        Vec3 look = player.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, 0, look.z);
        return flat.lengthSqr() < 1.0E-4 ? Vec3.ZERO : flat.normalize();
    }

    // ------------------------------------------------------------------ EMP

    public static boolean emp(ServerPlayer player, ItemStack piece) {
        NanoCoreState s = NanoSuit.state(player);
        int tier = Math.max(1, NanoSuit.level(player, SuitModuleType.EMP_EMITTER));
        ServerLevel level = player.serverLevel();
        double r = Figure.EMP_RADIUS.at(tier);
        // 0.1.11.447 coupling Noise print: creatures that the recon cloud showed answer from farther away
        boolean print = s.scoutedUntil > level.getGameTime() && !s.scouted.isEmpty() && Couplings.active(player, Coupling.NOISE_PRINT);
        double far = print ? r * Coupling.NOISE_REACH : r;
        Vec3 c = player.position().add(0, player.getBbHeight() * 0.5, 0);
        AABB box = new AABB(c, c).inflate(r);
        boolean pvp = NanoConfig.empVsPlayers() && player.server.isPvpAllowed();
        FloatArrayList points = new FloatArrayList();
        for (Projectile p : level.getEntitiesOfClass(Projectile.class, box, e -> e.isAlive() && e.distanceToSqr(c) <= r * r)) {
            if (empSpares(player, p, pvp)) continue;
            if (points.size() < NanoPackets.Fx.MAX_POINTS) { points.add((float) p.getX()); points.add((float) p.getY()); points.add((float) p.getZ()); }
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(), p.getZ(), 8, 0.15, 0.15, 0.15, 0.3);
            if (p instanceof ThrownTrident) {
                p.setDeltaMovement(p.getDeltaMovement().scale(-0.1));   // a trident drops (its owner picks it up)
            } else {
                p.discard();
            }
        }
        IntArrayList targets = new IntArrayList();
        int stun = Figure.EMP_STUN.ticks(tier), printed = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(far), e -> e != player && e.isAlive()
                && e.distanceToSqr(c) <= (print && s.scouted.contains(e.getId()) ? far * far : r * r))) {
            boolean hit = false;
            if (friendly(player, e)) continue;                                     // 0.1.11.341 (Q7): own and allied creatures
            if (e instanceof Creeper creeper) {
                creeper.setSwellDir(-1);
                hit = true;
            }
            if (e.getType().is(EMP_SENSITIVE) || e instanceof Creeper) {
                if (stun > 0) e.addEffect(new MobEffectInstance(SuitRegistry.EMP_STUN, stun, 0, false, true), player);
                if (e instanceof Mob mob && mob.getTarget() == player) mob.setTarget(null);
                hit = true;
            }
            if (e instanceof ServerPlayer other && pvp && !other.isCreative() && !player.isAlliedTo(other)) {   // 0.1.11.340: not team mates
                NanoCoreState os = other.getExistingDataOrNull(SuitRegistry.NANO_CORE);
                if (os != null && os.camoActive()) endCamo(other, os, 1);
                NanoSuit.state(other).guidanceJamUntil = level.getGameTime() + 60;
                hit = true;
            }
            if (hit && targets.size() < NanoPackets.Fx.MAX_TARGETS) targets.add(e.getId());
            if (hit && e.distanceToSqr(c) > r * r) printed++;
            if (hit || e instanceof Enemy)
                WingmanLinkage.mark(player, e);   // 0.1.11.311 (P11)
        }
        if (printed > 0) coupled(player, Coupling.NOISE_PRINT, printed);
        // own camouflage drops; locks on the wearer break for 3 s
        if (s.camoActive()) endCamo(player, s, 1);
        s.lockJamUntil = level.getGameTime() + 60;
        NanoPackets.broadcast(player, new NanoPackets.Fx(player.getId(), NanoPackets.FX_EMP, (float) c.x, (float) c.y, (float) c.z,
            (float) r, tier, stun, targets.toIntArray(), points.toFloatArray()), 96);   // 0.1.11.340: c = stun ticks
        level.playSound(null, c.x, c.y, c.z, mio_icif_sounds.NANO_EMP.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
        return true;
    }

    /**
     * 0.1.11.341 (nano audit Q7): the projectiles an EMP leaves alone: the wearer's own, those of its Wingmen and allies, other
     * players' when PvP is off or they are allies, a fishing hook, and a shot that lies still (an arrow stuck in the ground).
     */
    static boolean empSpares(ServerPlayer player, Projectile p, boolean pvp) {
        if (p instanceof FishingHook) return true;
        if (p.getDeltaMovement().lengthSqr() < 1.0E-4) return true;
        Entity owner = p.getOwner();
        if (owner == null) return false;
        if (owner == player) return true;
        if (owner instanceof Player other) return !pvp || player.isAlliedTo(other);
        return friendly(player, owner);
    }

    /** 0.1.11.341 (Q7): a creature of the wearer's side: its Wingman, a pet, an ally, a golem built by players. */
    static boolean friendly(ServerPlayer player, Entity e) {
        if (player.isAlliedTo(e)) return true;
        if (e instanceof WingmanEntity w) return player.getUUID().equals(w.owner());
        if (e instanceof OwnableEntity own && player.getUUID().equals(own.getOwnerUUID())) return true;
        if (e instanceof IronGolem golem && golem.isPlayerCreated()) return true;
        return e instanceof SnowGolem;
    }

    // ------------------------------------------------------------------ optical camouflage

    public static boolean startCamo(ServerPlayer player, ItemStack piece) {
        NanoCoreState s = NanoSuit.state(player);
        s.camoTicks = 1;
        s.camoLined = SuitModules.hasLivingLining(piece);
        // creatures that hunt the wearer lose it unless they are right next to it
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48), m -> m.getTarget() == player)) {
            if (mob.distanceToSqr(player) > NanoEvents.CAMO_SENSE_RANGE * NanoEvents.CAMO_SENSE_RANGE) mob.setTarget(null);
        }
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_CAMO_ON, NanoConfig.camoVsPlayers() ? 1 : 0, 0, 0), 128);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_CAMO_ON.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
        return true;
    }

    /** Server, each tick while the camouflage runs: it heats the suit (in a lining: it takes coherence) until it ends; refresh for late viewers. */
    static void tickCamo(ServerPlayer player, NanoCoreState s) {
        s.camoTicks++;
        float perSecond = camoHeat(player);
        if (s.camoLined) {
            // 0.1.11.340: a camouflage on a Living-Nano-lined quantum piece is paid in coherence
            var qs = QuantumCore.state(player);
            float cost = perSecond * LINED_FACTOR / 20F;
            if (qs.decoherentTicks > 0 || !qs.totality && !Overdraft.covers(qs.coherence, cost)) { endCamo(player, s, 2); return; }
            QuantumCore.spend(player, qs, cost);
        } else {
            NanoSuit.addHeat(player, s, perSecond / 20F);
            if (!s.camoActive()) return;                                       // it ran into the overheat
            if (SuitReflex.coolDown(player, s.heat, NanoSuit.heatCap(player))) { endCamo(player, s, 2); return; }
        }
        if (!NanoSuit.active(player, SuitModuleType.OPTICAL_CAMO) || s.overheated || player.isSpectator()) { endCamo(player, s, 1); return; }
        // 0.1.11.340: creatures that still hunt the wearer from beyond the sense range lose it (only at the start before)
        if (s.camoTicks % 10 == 0) {
            for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48), m -> m.getTarget() == player)) {
                if (mob.distanceToSqr(player) > NanoEvents.CAMO_SENSE_RANGE * NanoEvents.CAMO_SENSE_RANGE) mob.setTarget(null);
            }
        }
        if (s.camoTicks % 20 == 0) {
            NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_CAMO_KEEP, NanoConfig.camoVsPlayers() ? 1 : 0, 0, 0), 128);
        }
    }

    // ------------------------------------------------------------------ nano recon cloud (0.1.8.6)

    /**
     * Glows the creatures in range for the wearer: at level 1 in a 90 degree cone ahead, from level 2 all around
     * ({@link Figure#RECON_RANGE}, {@link Figure#RECON_TIME}). Other players glow only when the PvP switch allows.
     */
    public static boolean recon(ServerPlayer player, ItemStack piece) {
        NanoCoreState s = NanoSuit.state(player);
        int tier = Math.max(1, NanoSuit.level(player, SuitModuleType.RECON_CLOUD));
        ServerLevel level = player.serverLevel();
        double range = Figure.RECON_RANGE.at(tier);
        boolean sphere = tier >= 2;
        int ticks = Figure.RECON_TIME.ticks(tier);
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1.0F);
        boolean players = NanoConfig.reconVsPlayers() && player.server.isPvpAllowed();
        IntArrayList targets = new IntArrayList();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                e -> e != player && e.isAlive() && !e.isSpectator())) {
            if (e instanceof Player && !players) continue;
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d > range || d < 1.0E-3) continue;
            if (!sphere && look.dot(to.scale(1 / d)) < 0.707) continue;
            targets.add(e.getId());
            if (targets.size() >= NanoPackets.Fx.MAX_TARGETS) break;
        }
        s.scouted.clear();
        for (int id : targets) s.scouted.add(id);
        s.scoutedUntil = level.getGameTime() + ticks;
        s.reconTicks = ticks;
        s.reconMax = ticks;
        SuitPackets.send(player, new NanoPackets.Fx(player.getId(), NanoPackets.FX_RECON,
            (float) eye.x, (float) eye.y, (float) eye.z, ticks, tier, 0, targets.toIntArray(), new float[0]));
        NanoPackets.broadcast(player, new NanoPackets.Fx(player.getId(), NanoPackets.FX_RECON_CLOUD, (float) eye.x, (float) eye.y, (float) eye.z,
            (float) look.x, (float) look.y, (float) look.z, new int[]{(int) Math.round(range), sphere ? 1 : 0}, new float[0]), 96);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_RECON.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        return true;
    }

    // ------------------------------------------------------------------ kinetic armor mesh (0.1.8.6)

    /** Hardens the nano weave for {@link Figure#MESH_TIME}: a further damage cut ({@code NanoEvents.onDamageMesh}). */
    public static boolean startMesh(ServerPlayer player, ItemStack piece) {
        NanoCoreState s = NanoSuit.state(player);
        int tier = Math.max(1, NanoSuit.level(player, SuitModuleType.KINETIC_MESH));
        int ticks = Figure.MESH_TIME.ticks(tier);
        s.meshTicks = ticks;
        s.meshMax = ticks;
        s.sentHash = 0;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_MESH_ON, ticks, tier, 0), 128);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_MESH_ON.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
        return true;
    }

    /** The mesh run ends (time is up). */
    static void endMesh(ServerPlayer player, NanoCoreState s) {
        s.meshTicks = 0;
        s.sentHash = 0;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_MESH_OFF, 0, 0, 0), 128);
    }

    /** Coherence for one point of the energy price of a burst in a Living Nano Lining. */
    static final float LINED_FACTOR = 0.8F;

    /** Heat of a running camouflage per second; 0.1.11.447 coupling Cold radiation: less with a working heat regulation. */
    static float camoHeat(Player player) {
        return Figure.CAMO_HEAT.f(Math.max(1, NanoSuit.level(player, SuitModuleType.OPTICAL_CAMO)))
            * (Couplings.active(player, Coupling.COLD_RADIATION) ? Coupling.COLD_FACTOR : 1F);
    }

    /** The camouflage tick at which the run ends at the latest: at the heat limit, or when the coherence is used up (HUD countdown). */
    public static int camoEnd(Player player, NanoCoreState s) {
        float perTick = camoHeat(player) / 20F;
        if (perTick <= 0) return Integer.MAX_VALUE / 2;
        float left = s.camoLined ? QuantumCore.state(player).coherence / LINED_FACTOR : NanoSuit.heatCap(player) * Reflex.COOL_AT - s.heat;
        return (int) Math.min(72_000, s.camoTicks + (long) Math.floor(Math.max(0, left) / perTick));
    }

    /** Ends the camouflage. {@code reason}: 0 manual, 1 broken (attack, hit, EMP, overheat), 2 depleted. */
    public static void endCamo(ServerPlayer player, NanoCoreState s, int reason) {
        if (!s.camoActive()) return;
        s.camoTicks = 0;
        SuitBurstSpec spec = NanoConfig.burst(SuitModuleType.OPTICAL_CAMO);
        if (spec != null && spec.cooldownTicks() > 0)
            s.cooldown.put(SuitModuleType.OPTICAL_CAMO.id(), SuitProfile.of(player).cooldown(spec.cooldownTicks(), player.level().getGameTime()));
        s.sentHash = 0;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_CAMO_OFF, reason, 0, 0), 128);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_CAMO_OFF.get(), SoundSource.PLAYERS,
            0.7F, reason == 1 ? 0.8F : 1.0F);
    }
}
