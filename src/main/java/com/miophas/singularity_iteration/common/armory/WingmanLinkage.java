// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.Cooldown;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;

/**
 * 0.1.11.311 (Wingman audit P11): the squad answers what its owner does. A mob the owner's landing shockwave or nano EMP hit is
 * marked for {@link #MARK_TICKS}: the squad takes it as the owner's target and its stagger lasts half again as long. When the
 * owner blocks a blow with a shield, a guard or escort Wingman near shoves the attacker {@link #SHOVE} blocks back and staggers
 * it (once per {@link #SHOVE_GAP} ticks per Wingman).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanLinkage {
    private WingmanLinkage() {}

    public static final int MARK_TICKS = 100, SHOVE_GAP = 40, SHOVE_STAGGER = 40;
    public static final double SHOVE = 3, SHOVE_REACH = 16;

    private record Mark(UUID owner, long until) {}

    private static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();
    private static final Cooldown SHOVED = new Cooldown(SHOVE_GAP);

    /** {@code owner}'s shockwave or EMP hit {@code e}. */
    public static void mark(ServerPlayer owner, LivingEntity e) {
        if (e instanceof Player || e instanceof WingmanEntity || WingmanFriendly.spares(owner.getUUID(), e)) return;
        MARKS.put(e, new Mark(owner.getUUID(), e.level().getGameTime() + MARK_TICKS));
    }

    /** True while {@code e} is marked. */
    public static boolean marked(LivingEntity e) {
        Mark m = MARKS.get(e);
        return m != null && e.level().getGameTime() < m.until;
    }

    /** The nearest live mob {@code owner} marked, within {@code range}; null when none. */
    @Nullable
    public static LivingEntity focus(ServerPlayer owner, double range) {
        if (MARKS.isEmpty()) return null;
        long now = owner.serverLevel().getGameTime();
        LivingEntity best = null;
        double bestD = range * range;
        for (Map.Entry<LivingEntity, Mark> e : MARKS.entrySet()) {
            LivingEntity mob = e.getKey();
            if (!e.getValue().owner.equals(owner.getUUID()) || now >= e.getValue().until || !mob.isAlive() || mob.level() != owner.level()) continue;
            double d = mob.distanceToSqr(owner);
            if (d < bestD) { bestD = d; best = mob; }
        }
        return best;
    }

    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked() || !(event.getEntity() instanceof ServerPlayer owner)) return;
        if (!(event.getDamageSource().getEntity() instanceof LivingEntity attacker) || attacker instanceof Player
            || WingmanFriendly.spares(owner.getUUID(), attacker)) return;
        long now = owner.serverLevel().getGameTime();
        WingmanEntity best = null;
        double bestD = SHOVE_REACH * SHOVE_REACH;
        for (WingmanEntity w : WingmanService.of(owner)) {
            if (w.level() != owner.level() || w.state() != WingmanEntity.ACTIVE || w.special.pilot() != null || w.duty.holdFire()) continue;
            if (w.duty.role() != WingmanRole.GUARD && w.mode() != WingmanMode.ESCORT) continue;
            if (!SHOVED.ready(w, now)) continue;
            double d = w.distanceToSqr(attacker);
            if (d < bestD) { bestD = d; best = w; }
        }
        if (best != null) shove(best, owner, attacker, now);
    }

    /** {@code w} throws {@code attacker} off {@code owner}: a dash to it, a shove of {@link #SHOVE} blocks, a stagger. */
    static void shove(WingmanEntity w, ServerPlayer owner, LivingEntity attacker, long now) {
        SHOVED.start(w, now);
        Vec3 away = attacker.position().subtract(owner.position()).multiply(1, 0, 1);
        Vec3 dir = away.lengthSqr() < 1.0E-4 ? owner.getLookAngle().multiply(1, 0, 1).normalize() : away.normalize();
        w.special.finisherMove(owner.position().add(dir.scale(1.2)).add(0, 0.6, 0), attacker, 6);
        if (!FrameCores.anchored(attacker)) {
            attacker.setDeltaMovement(dir.x * SHOVE * 0.4, 0.35, dir.z * SHOVE * 0.4);
            attacker.hurtMarked = true;
        }
        WingmanImpact.stagger(w, attacker, SHOVE_STAGGER);
        WingmanImpact.send(w, attacker, WingmanImpact.HEAVY, 2, WingmanImpact.hitPoint(attacker, owner.position()));
        if (attacker.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.CRIT, attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.6, attacker.getZ(), 10, 0.3, 0.3, 0.3, 0.3);
        attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 1.0F, 0.7F);
    }
}
