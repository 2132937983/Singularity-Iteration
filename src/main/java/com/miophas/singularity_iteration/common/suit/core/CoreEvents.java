// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.core;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoCoreState;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumSynergies;

/**
 * Events and the burst of the frame cores (0.1.9.0): the gravity anchor of the Graviton Bulwark
 * core (no fall damage, no knockback of any kind) and the arc discharge of the Advanced
 * Propulsion core (core burst key).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class CoreEvents {
    private CoreEvents() {}

    /** Cooldown key of the arc discharge in the suit state. */
    public static final String DISCHARGE_KEY = "core_discharge";
    /** Refusal reasons sent with {@code NanoPackets.FX_CORE_DENIED}. */
    public static final int DENY_NO_CORE = 0, DENY_COOLDOWN = 1, DENY_ENERGY = 2;

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!event.getEntity().level().isClientSide && FrameCores.anchored(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (FrameCores.anchored(event.getEntity())) event.setCanceled(true);
    }

    /**
     * Server: the core action of the chestplate (0.1.11.447). The propulsion core discharges, the graviton core opens a gravity
     * well; both share one cooldown, so changing the core does not skip it.
     */
    public static void act(ServerPlayer player) {
        if (FrameCores.active(player, FrameCore.GRAVITON)) GravityWell.open(player);
        else discharge(player);
    }

    /** Pays for a core action: true when the cooldown is over and the suit has the energy; else the wearer hears why not. */
    static boolean pay(ServerPlayer player, FrameCore core, long cost, int cooldown) {
        if (player.isSpectator() || !player.isAlive()) return false;
        if (!FrameCores.active(player, core)) { deny(player, DENY_NO_CORE); return false; }
        NanoCoreState s = NanoSuit.state(player);
        if (s.cooldown(DISCHARGE_KEY) > 0) { deny(player, DENY_COOLDOWN); return false; }
        var chest = FrameCores.wornWith(player, core);
        if (!SuitModules.canPay(player, chest, cost)) { deny(player, DENY_ENERGY); return false; }
        SuitModules.extract(player, chest, cost);
        if (cooldown > 0) s.cooldown.put(DISCHARGE_KEY, SuitProfile.of(player).cooldown(cooldown, player.level().getGameTime()));
        return true;
    }

    /**
     * Server: the core burst key. The Advanced Propulsion core releases a high-voltage arc discharge:
     * each creature in range takes an arc and is thrown outwards by the shock wave; projectiles in
     * range are turned away. Paid from the suit energy pool; cooldown from the config.
     */
    public static void discharge(ServerPlayer player) {
        if (!pay(player, FrameCore.PROPULSION, CoreConfig.dischargeEu(), CoreConfig.dischargeCooldown())) return;
        ServerLevel level = player.serverLevel();
        float kinetic = ManeuverMode.consumeKineticDischarge(player);
        Vec3 look = player.getViewVector(1.0F);
        double r = CoreConfig.dischargeRadius();
        double coneR = kinetic > 0F ? r * (1.55 + 0.35 * kinetic) : r;
        Vec3 c = player.position().add(0, player.getBbHeight() * 0.5, 0);
        AABB box = new AABB(c, c).inflate(coneR);
        boolean pvp = CoreConfig.dischargeVsPlayers() && player.server.isPvpAllowed();
        float damage = (float) CoreConfig.dischargeDamage();
        double push = CoreConfig.dischargePush();
        IntArrayList targets = new IntArrayList();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive() && !e.isSpectator())) {
            double distSq = e.distanceToSqr(c);
            Vec3 toCenter = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(c);
            boolean inCone = kinetic > 0F && distSq <= coneR * coneR
                && toCenter.lengthSqr() > 1.0E-4 && toCenter.normalize().dot(look) >= 0.42;
            if (distSq > r * r && !inCone) continue;
            if (player.isAlliedTo(e)) continue;
            if (e instanceof OwnableEntity own && player.getUUID().equals(own.getOwnerUUID())) continue;
            if (e instanceof WingmanEntity w && player.getUUID().equals(w.owner())) continue;
            if (e instanceof Player other && (!pvp || other.isCreative())) continue;
            Vec3 away = e.position().subtract(player.position());
            Vec3 flat = new Vec3(away.x, 0, away.z);
            double d = Math.max(0.5, flat.length());
            double effR = inCone ? coneR : r;
            double falloff = 1.0 - Math.min(1.0, d / (effR + 1));
            float dmgBoost = inCone ? (1.0F + 0.45F * kinetic) : 1.0F;
            if (damage > 0) e.hurt(player.damageSources().playerAttack(player), damage * dmgBoost * (float) (0.6 + 0.4 * falloff));
            Vec3 baseDir = flat.lengthSqr() < 1.0E-4 ? look.multiply(1, 0, 1) : flat.scale(1 / d);
            Vec3 dir = inCone ? baseDir.add(new Vec3(look.x, 0, look.z)).normalize() : baseDir;
            double pushBoost = inCone ? (1.0 + 0.70 * kinetic) : 1.0;
            if (!FrameCores.anchored(e)) {
                e.push(dir.x * push * pushBoost * (0.4 + 0.6 * falloff),
                    (0.35 + 0.25 * falloff) * (inCone ? 1.2 : 1.0),
                    dir.z * push * pushBoost * (0.4 + 0.6 * falloff));
                e.hurtMarked = true;
            }
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 12, 0.3, 0.4, 0.3, 0.4);
            if (targets.size() < NanoPackets.Fx.MAX_TARGETS) targets.add(e.getId());
        }
        for (Projectile p : level.getEntitiesOfClass(Projectile.class, box, p -> p.isAlive() && p.getOwner() != player)) {
            if (p.getOwner() instanceof Player && !pvp) continue;
            Vec3 away = p.position().subtract(c);
            if (away.lengthSqr() < 1.0E-4) continue;
            boolean inCone = kinetic > 0F && away.normalize().dot(look) >= 0.35;
            if (away.lengthSqr() > r * r && !inCone) continue;
            Vec3 repel = inCone ? look : away.normalize();
            p.setDeltaMovement(repel.scale(Math.max(inCone ? 1.2 : 0.6, p.getDeltaMovement().length() * (inCone ? 1.5 : 1.0))));
            p.hurtMarked = true;
        }
        if (kinetic > 0F) {
            QuantumSynergies.combo(
                player, QuantumSynergies.COMBO_KINETIC_DISCHARGE);
        }
        NanoPackets.broadcast(player, new NanoPackets.Fx(player.getId(), NanoPackets.FX_DISCHARGE, (float) c.x, (float) c.y, (float) c.z,
            (float) coneR, 0, 0, targets.toIntArray(), new float[0]), 96);
        level.playSound(null, c.x, c.y, c.z, mio_icif_sounds.CORE_DISCHARGE.get(), SoundSource.PLAYERS, 1.3F, kinetic > 0F ? 1.18F : 1.0F);
    }

    private static void deny(ServerPlayer player, int reason) {
        SuitPackets.send(player, NanoPackets.Fx.simple(player, NanoPackets.FX_CORE_DENIED, reason, 0, 0));
    }
}
