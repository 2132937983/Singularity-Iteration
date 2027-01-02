// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.488: where a {@link LiftEntity} stops or passes, as it speaks with it on its way. */
interface LiftStop {
    /** The height of its floor. */
    int floor();
    boolean here();
    /** It goes through here now, or soon. ahead: ticks that this one wants to know it before. */
    void passes(long now);
    default int ahead() { return 14; }
    /** It is a thing that moves from now on. */
    void leaves();
    void arrives();
    /** 0.1.11.491: it is under way until then; comes: to this one. */
    void waits(long until, boolean comes);
    /** 0.1.11.491: who speaks for this stop now; null: there is none here any more. */
    @Nullable default LiftStop works() { return this; }
    /** Whoever got under the deck in spite of everything stands on it now. */
    void up();

    /** In a shaft nobody falls hard: the rails hold what moves in front of them. */
    static void soft(Level level, AABB in) { for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, in)) e.resetFallDistance(); }
}
