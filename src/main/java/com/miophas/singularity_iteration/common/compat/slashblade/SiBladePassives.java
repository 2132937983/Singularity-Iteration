// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.armory.blade.BladeCore;
import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.armory.blade.BladeResources;
import com.miophas.singularity_iteration.common.armory.blade.BladeTargets;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import mods.flammpfeil.slashblade.capability.slashblade.BladeStateAccess;
import mods.flammpfeil.slashblade.entity.IShootable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.238 (SlashBlade collab R0): the one passive of each collab blade, on damage dealt with the blade in the main hand
 * (its cuts, and SlashBlade's own slash and sword entities). Each scales with the damage of the hit, so SlashBlade's
 * refining, enchantments and combos count, and each takes a little EU ({@link CollabBlade#hitEu}); without EU the hit is an
 * ordinary one.
 *
 * <ul>
 *   <li>Nano: the cut ignores armour and deals {@link CollabBlade#NANO_DAMAGE} times the damage.</li>
 *   <li>Quantum: {@link CollabBlade#ECHO_DELAY} ticks later a phantom cut deals {@link CollabBlade#ECHO_SHARE} of the damage
 *       the hit dealt.</li>
 *   <li>Singularity: the enemies around the target are pulled to it and take {@link CollabBlade#TIDE_SHARE} of the damage the
 *       hit dealt; {@link CollabBlade#TIDE_DELAY} ticks later the target takes it too (0.1.11.248; not from the burst of the
 *       event horizon). Once a tick for each wielder: a sweep through a crowd does not multiply itself.</li>
 * </ul>
 * The damage added here is magic with the wielder as its source, which {@link #blade} does not take for a hit of the blade:
 * a passive never sets off another one.
 */
final class SiBladePassives {
    private SiBladePassives() {}

    /** Damage still to come: a quantum echo, or ({@code tide}) the target of a tide torn by it. */
    private record Echo(LivingEntity user, LivingEntity target, float damage, int at, boolean tide) {}

    private static final List<Echo> ECHOES = new ArrayList<>();
    /** Server tick of each wielder's last tide. */
    private static final Map<LivingEntity, Integer> TIDES = new WeakHashMap<>();

    /** While the event horizon bursts: it pulls in the others, but does not tear the one it hits as well (the art is for crowds). */
    static boolean bursting;

    /** The powered collab blade this damage was dealt with, or an empty stack. */
    private static ItemStack blade(DamageSource source, LivingEntity victim) {
        if (victim.level().isClientSide || !(source.getEntity() instanceof LivingEntity user) || user == victim) return ItemStack.EMPTY;
        boolean melee = source.getDirectEntity() == user && (source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK));
        if (!melee && !(source.getDirectEntity() instanceof IShootable)) return ItemStack.EMPTY;
        ItemStack stack = user.getMainHandItem();
        CollabBlade kind = CollabBlade.of(stack);
        if (kind == null || !BladeResources.powered(CollabBlade.core(stack), kind)) return ItemStack.EMPTY;
        ResourceLocation id = switch (kind) {
            case NANO -> SiSlashBladeContent.PIEZO_EDGE.getId();
            case QUANTUM -> SiSlashBladeContent.ENTANGLE.getId();
            case SINGULARITY -> SiSlashBladeContent.TIDAL_SHEAR.getId();
        };
        return BladeStateAccess.of(stack).filter(s -> !s.isBroken() && s.hasSpecialEffect(id)).isPresent() ? stack : ItemStack.EMPTY;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onIncoming(LivingIncomingDamageEvent event) {
        ItemStack stack = blade(event.getSource(), event.getEntity());
        if (stack.isEmpty() || CollabBlade.of(stack) != CollabBlade.NANO) return;
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0F);
        event.setAmount(event.getAmount() * CollabBlade.NANO_DAMAGE);
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        float dealt = event.getNewDamage();
        if (dealt <= 0 || !(event.getEntity().level() instanceof ServerLevel level)) return;
        LivingEntity target = event.getEntity();
        ItemStack stack = blade(event.getSource(), target);
        if (stack.isEmpty()) return;
        LivingEntity user = (LivingEntity) event.getSource().getEntity();
        CollabBlade kind = CollabBlade.of(stack);
        int now = level.getServer().getTickCount();
        switch (kind) {
            case NANO -> {
                Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
                send(level, at, BladeFxPacket.of(BladeFxPacket.NANO_HIT, at, user.getLookAngle(), 0F, 0F, 0));
            }
            case QUANTUM -> {
                if (target.isDeadOrDying()) return;
                ECHOES.add(new Echo(user, target, dealt * CollabBlade.ECHO_SHARE, now + CollabBlade.ECHO_DELAY, false));
            }
            case SINGULARITY -> {
                Integer last = TIDES.get(user);
                if (last != null && last == now) return;
                List<LivingEntity> pulled = around(user, target);
                boolean torn = !bursting && !target.isDeadOrDying();
                if (pulled.isEmpty() && !torn) return;
                TIDES.put(user, now);
                // not at once: the target is still in the middle of the hit
                if (torn) ECHOES.add(new Echo(user, target, dealt * CollabBlade.TIDE_SHARE, now + CollabBlade.TIDE_DELAY, true));
                tide(level, user, target, pulled, dealt * CollabBlade.TIDE_SHARE);
            }
        }
        BladeCore paid = BladeResources.passive(CollabBlade.core(stack), kind);
        if (paid != null) CollabBlade.set(stack, paid);
    }

    /** The nearest enemies around the target that the wielder may hit. */
    private static List<LivingEntity> around(LivingEntity user, LivingEntity target) {
        List<LivingEntity> found = new ArrayList<>();
        for (LivingEntity e : SiSlashBladeContent.targets(user, target.position(), CollabBlade.TIDE_RANGE))
            if (e != target && e.distanceToSqr(target) <= CollabBlade.TIDE_RANGE * CollabBlade.TIDE_RANGE) found.add(e);
        found.sort(Comparator.comparingDouble(e -> e.distanceToSqr(target)));
        return found.size() > CollabBlade.TIDE_MAX ? found.subList(0, CollabBlade.TIDE_MAX) : found;
    }

    private static void tide(ServerLevel level, LivingEntity user, LivingEntity target, List<LivingEntity> pulled, float damage) {
        for (LivingEntity e : pulled) {
            Vec3 to = target.position().subtract(e.position());
            double d = to.length();
            extra(user, e, damage);
            if (d < 0.5 || !BladeTargets.movable(e)) continue;
            double s = Math.min(0.9, 0.25 * d) * (1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (s > 0) {
                e.setDeltaMovement(e.getDeltaMovement().scale(0.3).add(to.scale(s / d)).add(0, 0.08 * s, 0));
                e.hurtMarked = true;
            }
            Vec3 at = e.position().add(0, e.getBbHeight() * 0.5, 0);
            send(level, at, BladeFxPacket.of(BladeFxPacket.SINGULARITY_TIDAL, at, to.scale(1 / d), 0F, 0F, 0));
        }
    }

    /** Damage added by a passive: it ignores armour and the hurt cooldown, and leaves the cooldown as it was. */
    private static void extra(LivingEntity user, LivingEntity target, float damage) {
        int cooldown = target.invulnerableTime;
        target.invulnerableTime = 0;
        DamageSource source = user.damageSources().indirectMagic(user, user);
        // the hit it comes from has been weakened by the dragon's body already: not a second time
        if (target instanceof EnderDragon dragon) dragon.hurt(dragon.head, source, damage);
        else target.hurt(source, damage);
        target.invulnerableTime = cooldown;
    }

    private static void send(ServerLevel level, Vec3 at, BladeFxPacket packet) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 48, packet);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (ECHOES.isEmpty()) return;
        int now = event.getServer().getTickCount();
        List<Echo> due = new ArrayList<>();
        ECHOES.removeIf(e -> e.at <= now && due.add(e));
        List<LivingEntity> heard = new ArrayList<>();
        for (Echo e : due) {
            if (e.user.isRemoved() || e.target.isRemoved() || e.target.isDeadOrDying() || e.user.level() != e.target.level()
                || !(e.target.level() instanceof ServerLevel level)) continue;
            extra(e.user, e.target, e.damage);
            Vec3 at = e.target.position().add(0, e.target.getBbHeight() * 0.55, 0);
            if (e.tide) {
                for (int way : new int[]{1, -1})     // along the line to the wielder, both ways
                    send(level, at, BladeFxPacket.of(BladeFxPacket.SINGULARITY_TIDAL, at, e.user.position().subtract(e.target.position()).normalize().scale(way), 0F, 0F, 0));
                continue;
            }
            send(level, at, BladeFxPacket.of(BladeFxPacket.QUANTUM_ECHO, at, Vec3.ZERO, 0F, 0F, 0));
            // the quantum art leaves nine echoes in one tick: one sound for each wielder
            if (!heard.contains(e.user)) {
                heard.add(e.user);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.5F, 1.8F);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ECHOES.clear();
        TIDES.clear();
    }
}
