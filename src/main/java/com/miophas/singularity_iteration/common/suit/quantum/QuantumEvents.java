// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.quantum;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Server events of the quantum actions (0.1.10.0): the phase shift rules (creature, projectile
 * and blast damage pass through; projectiles fly through; no knockback; no attacks, shots or
 * mining while out of phase), the fall protection after a blink, the volley clock, and the clean-up
 * when a player leaves, dies or changes dimension (the field drops its projectiles, the dilation
 * takes its modifiers back, a real slow motion ends).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class QuantumEvents {
    private QuantumEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        QuantumCoreState s = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        if (s == null) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;           // void and /kill always apply
        if (s.blinkSafeTicks > 0 && source.is(DamageTypeTags.IS_FALL)) { event.setCanceled(true); return; }
        if (s.phased() && passesThrough(source)) {
            QuantumSynergies.absorbed(player, s, event.getAmount());      // 0.1.10.1 Phase Counter synergy
            event.setCanceled(true);
            net.minecraft.world.phys.Vec3 from = source.getSourcePosition();
            if (from == null && source.getDirectEntity() != null) from = source.getDirectEntity().position();
            passed(player, s, from, source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile p ? p : null);
        }
    }

    /** 0.1.10.1 Afterimage Decoy: a creature drawn by the decoy cannot take the wearer while it lasts. */
    @SubscribeEvent
    public static void onChangeTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player && event.getEntity() instanceof net.minecraft.world.entity.Mob mob
                && QuantumSynergies.drawnByDecoy(mob, player)) {
            event.setCanceled(true);
        }
    }

    /** 0.1.11.334: ticks between two pass-through events of one wearer. */
    public static final int PASS_GAP = 4;

    /**
     * 0.1.11.334: a blow or a projectile passed through the phased {@code player}: the players near see a ripple where it
     * crossed ({@code FX_PHASE_PASS}). {@code from}: where it came from (null: straight ahead). At most one every
     * {@link #PASS_GAP} ticks; returns true when it was sent.
     */
    static boolean passed(ServerPlayer player, QuantumCoreState s, @org.jetbrains.annotations.Nullable net.minecraft.world.phys.Vec3 from,
                          @org.jetbrains.annotations.Nullable net.minecraft.world.entity.projectile.Projectile projectile) {
        long now = player.level().getGameTime();
        if (now - s.passFxAt < PASS_GAP && now >= s.passFxAt) return false;
        s.passFxAt = now;
        net.minecraft.world.phys.Vec3 c = player.position().add(0, player.getBbHeight() * 0.55, 0);
        net.minecraft.world.phys.Vec3 dir = from == null ? player.getLookAngle() : from.subtract(c);
        if (projectile != null) c = new net.minecraft.world.phys.Vec3(c.x, net.minecraft.util.Mth.clamp(projectile.getY(), player.getY() + 0.2,
            player.getY() + player.getBbHeight() - 0.1), c.z);
        dir = dir.lengthSqr() < 1.0E-6 ? new net.minecraft.world.phys.Vec3(0, 0, 1) : dir.normalize();
        net.minecraft.world.phys.Vec3 at = c.add(dir.x * 0.3, 0, dir.z * 0.3);
        com.miophas.singularity_iteration.common.suit.nano.NanoPackets.broadcast(player, new com.miophas.singularity_iteration.common.suit.nano.NanoPackets.Fx(
            player.getId(), QuantumPackets.FX_PHASE_PASS, (float) at.x, (float) at.y, (float) at.z, (float) dir.x, (float) dir.y, (float) dir.z,
            projectile == null ? new int[0] : new int[] {projectile.getId()}, new float[0]), 64);
        return true;
    }

    /** Out of phase: anything a creature or a projectile does, and blasts. Lava, fire, drowning, starving and falling still apply. */
    static boolean passesThrough(DamageSource source) {
        return source.getEntity() != null || source.getDirectEntity() != null || source.is(DamageTypeTags.IS_PROJECTILE)
            || source.is(DamageTypeTags.IS_EXPLOSION);
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof Player player
                && !player.level().isClientSide && QuantumCore.phased(player)) {
            event.setCanceled(true);                                            // it flies on through the body
            if (player instanceof ServerPlayer sp) {
                QuantumCoreState s = sp.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
                var proj = event.getProjectile();
                if (s != null) passed(sp, s, proj.position().subtract(proj.getDeltaMovement().scale(4)), proj);
            }
        }
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && QuantumCore.phased(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && QuantumCore.phased(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && QuantumCore.phased(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && QuantumCore.phased(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getEntity() instanceof ServerPlayer player && QuantumCore.phased(player)) event.setNewSpeed(0);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        QuantumVolley.tick(event.getServer());
    }

    // ------------------------------------------------------------------ clean-up

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            settle(player);
            QuantumVolley.forget(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) settle(player);
    }

    /**
     * 0.1.11.3: settles before the player leaves, while {@code player.serverLevel()} is still the level that holds the
     * frozen projectiles and the slowed mobs. After the change (the event below) they were looked up in the new level,
     * not found, and forgotten: projectiles kept NoGravity in mid-air for good, mobs kept the slow modifiers.
     * Lowest priority, so a travel another mod cancels does not end the field.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onTravelToDimension(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) settle(player);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) settle(player);   // a travel without the event above
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        QuantumDilation.restoreTickRate(event.getServer());
        QuantumVolley.clear();
    }

    /** Ends every running action of the player and undoes its changes in the world. */
    static void settle(ServerPlayer player) {
        QuantumCoreState s = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        if (s == null) return;
        if (s.fieldOn) QuantumField.stop(player, s, 1);
        else if (!s.frozen.isEmpty()) QuantumField.release(player, s);
        if (s.dilationTicks > 0 || !s.slowed.isEmpty() || !s.projectileSpeed.isEmpty() || s.realSlow) QuantumDilation.end(player, s, false);
        if (!s.addonKey.isEmpty()) QuantumActions.endAddon(player, s, false);
        s.phaseTicks = 0;
        s.blinkSafeTicks = 0;
        s.phaseAbsorbed = 0;
        QuantumSynergies.releaseDecoy(player, s);               // 0.1.10.1
        s.markedTarget = -1;
    }
}
