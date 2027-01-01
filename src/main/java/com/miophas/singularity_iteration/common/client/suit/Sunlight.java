// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** How far the solar panels of a wearer are open: by day, without rain, under the open sky. They take a second to open or to shut. */
public final class Sunlight {
    private Sunlight() {}

    private static final EntityState<Panels> OF = EntityState.kept();

    /** 0 folded .. 1 open. */
    public static float open(LivingEntity entity, float partial) {
        Panels p = OF.getOrCreate(entity, Panels::new);
        if (entity.tickCount != p.tick) {
            float to = shines(entity) ? 1 : 0;
            p.before = p.tick == Integer.MIN_VALUE ? to : p.open;
            p.open = p.before + Mth.clamp(to - p.before, -0.05F, 0.05F);
            p.tick = entity.tickCount;
        }
        return Mth.lerp(partial, p.before, p.open);
    }

    private static final class Panels {
        private int tick = Integer.MIN_VALUE;
        private float open, before;
    }

    private static boolean shines(LivingEntity entity) {
        var level = entity.level();
        return level != null && level.getDayTime() % 24000L < 12500L && !level.isRaining() && level.canSeeSky(BlockPos.containing(entity.getX(), entity.getEyeY() + 0.5, entity.getZ()));
    }
}
