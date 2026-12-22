// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.432: the stance of what cannot be thrown (a boss, a mob of 100 health and more: {@link WingmanImpact#unshaken}). Every
 * blow of the squad wears it down, one from another side than the last more, the owner's blows and the shots too; left alone it
 * comes back. When it breaks, the mob reels for {@link #BROKEN} ticks, cannot strike, and the squad goes in as one
 * ({@link WingmanRelay}). Off with the stagger option.
 */
final class WingmanStance {
    private WingmanStance() {}

    /** Wear that breaks it; ticks it is broken; ticks without a blow after which it comes back, and the wear it loses a tick then. */
    static final float HOLDS = 28, BACK = 0.2F;
    static final int BROKEN = 40, REST = 60;
    /** Wear of a cut, more for a blow that ends a combo, more from another side; of a blow of the owner; of a shot. */
    static final float CUT = 1, HARD = 1, SIDE = 0.5F, OWNER = 2, SHOT = 0.5F;

    private static final class Stance {
        float wear;
        long last, brokenUntil;
        Vec3 side = Vec3.ZERO;
    }

    private static final EntityState<Stance> STANCES = EntityState.perLife();
    private static final Map<UUID, LivingEntity> RUSHED = ServerState.byPlayer();

    /** What the squad of {@code owner} broke last, while it is broken; else null. */
    @Nullable
    static LivingEntity rushed(ServerPlayer owner) {
        LivingEntity mob = RUSHED.get(owner.getUUID());
        if (mob == null) return null;
        if (mob.isAlive() && mob.level() == owner.level() && broken(mob)) return mob;
        RUSHED.remove(owner.getUUID());
        return null;
    }

    static boolean broken(LivingEntity mob) {
        Stance s = STANCES.get(mob);
        return s != null && mob.level().getGameTime() < s.brokenUntil;
    }

    /** The wear, 0..1. */
    static float worn(LivingEntity mob) {
        Stance s = STANCES.get(mob);
        return s == null ? 0 : Math.max(0, s.wear - BACK * Math.max(0, mob.level().getGameTime() - s.last - REST)) / HOLDS;
    }

    /** A melee blow of {@code w}: true when the stance breaks under it. */
    static boolean blow(WingmanEntity w, LivingEntity mob, WingmanStrikes.Action a) {
        Vec3 side = w.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
        Stance s = STANCES.getOrCreate(mob, Stance::new);
        float more = CUT + (a.move != null && a.move.weight > 1 ? HARD : 0) + (side.dot(s.side) < 0 && s.side != Vec3.ZERO ? SIDE : 0);
        s.side = side;
        return wear(w, mob, more);
    }

    /** {@code more} wear on {@code mob}, by the squad of {@code w}: true when the stance breaks under it. */
    static boolean wear(WingmanEntity w, LivingEntity mob, float more) {
        if (!(mob instanceof Mob) || !mob.isAlive() || !WingmanImpact.unshaken(mob) || !WingmanConfig.stagger() || !(mob.level() instanceof ServerLevel level)) return false;
        long now = level.getGameTime();
        Stance s = STANCES.getOrCreate(mob, Stance::new);
        if (now < s.brokenUntil) return false;
        s.wear = worn(mob) * HOLDS + more;
        s.last = now;
        if (s.wear < HOLDS) {
            WingmanImpact.send(w, mob, WingmanImpact.STANCE, Math.min(99, (int) (100 * s.wear / HOLDS)), mob.position());
            return false;
        }
        s.wear = 0;
        s.brokenUntil = now + BROKEN;
        if (w.ownerPlayer() != null) RUSHED.put(w.ownerPlayer().getUUID(), mob);
        WingmanImpact.reel(mob, BROKEN);
        WingmanImpact.send(w, mob, WingmanImpact.STANCE, 100, mob.position());
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.SHIELD_BREAK, SoundSource.NEUTRAL, 1.2F, 0.6F);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.NEUTRAL, 0.5F, 0.7F);
        WingmanFinisher.gain(w.ownerPlayer(), WingmanFinisher.GAIN_STAGGER * w.modules().charge());
        return true;
    }
}
