// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.core.runtime.state.Cooldown;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.10.32 (S-6), server side: when the electric armour of a wearer absorbs part of a hit (0.1.11.444: any electric armour, before
 * only the quantum suit), the players near it get {@link NanoPackets#FX_ARMOR_HIT} (direction of the hit, absorbed share) for
 * what runs over the armour. Works with or without the deflector. Hits without a place (fire, drowning, magic without a source) send nothing;
 * a fall comes from below. At most one message per wearer every {@link #GAP} ticks.
 */
public final class ArmorHitFx {
    private ArmorHitFx() {}

    static final int GAP = 4;
    static final double RANGE = 64;
    private static final Cooldown SHOWN = new Cooldown(GAP);

    /** Called after the electric armour absorbed {@code absorbed} of {@code damage}. */
    public static void absorbed(LivingEntity entity, DamageSource source, float damage, float absorbed) {
        if (!(absorbed > 0) || !(damage > 0) || entity.level().isClientSide) return;
        long now = entity.level().getGameTime();
        if (!SHOWN.ready(entity, now)) return;
        Vec3 dir = direction(entity, source);
        if (dir == null) return;
        SHOWN.start(entity, now);
        NanoPackets.broadcast(entity, new NanoPackets.Fx(entity.getId(), NanoPackets.FX_ARMOR_HIT, Math.min(1F, absorbed / damage), 0F, 0F,
            (float) dir.x, (float) dir.y, (float) dir.z, new int[0], new float[0]), RANGE);
    }

    /** Unit direction from the body centre to the hit, or null for a hit without a place. */
    static Vec3 direction(LivingEntity entity, DamageSource source) {
        if (source.is(DamageTypeTags.IS_FALL)) return new Vec3(0, -1, 0);
        Vec3 centre = entity.position().add(0, entity.getBbHeight() * 0.55, 0);
        Vec3 from = source.getSourcePosition();
        if (from == null && source.getDirectEntity() != null) from = source.getDirectEntity().position();
        if (from == null && source.getEntity() != null) from = source.getEntity().getEyePosition();
        if (from == null) return null;
        Vec3 dir = from.subtract(centre);
        return dir.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : dir.normalize();
    }
}
