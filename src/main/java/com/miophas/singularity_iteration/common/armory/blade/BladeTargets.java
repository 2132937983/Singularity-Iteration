// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.243 (SlashBlade collab R5): enemies made of parts (the ender dragon) as targets of the slash arts. SlashBlade's
 * selector gives the parts, never the whole; up to 0.1.11.242 the arts left such an enemy out. An art counts it once,
 * measures to its nearest part and hits that part, so the head takes the full damage as it does from any weapon. Nothing here
 * names a SlashBlade class.
 */
public final class BladeTargets {
    private BladeTargets() {}

    /** The living thing an entity is or is a part of, or null. */
    @Nullable
    public static LivingEntity whole(Entity e) {
        Entity of = e instanceof PartEntity<?> part ? part.getParent() : e;
        return of instanceof LivingEntity living ? living : null;
    }

    /** What a hit from {@code from} lands on: the nearest part, or the enemy itself when it has none. */
    public static Entity part(LivingEntity e, Vec3 from) {
        PartEntity<?>[] parts = e.isMultipartEntity() ? e.getParts() : null;
        Entity nearest = e;
        double best = Double.MAX_VALUE;
        if (parts != null) for (PartEntity<?> p : parts) {
            double d = p.getBoundingBox().distanceToSqr(from);
            if (d < best) { best = d; nearest = p; }
        }
        return nearest;
    }

    /** Squared distance from a point to the enemy: to its position, or to the box of its nearest part. */
    public static double distanceSqr(LivingEntity e, Vec3 from) {
        Entity part = part(e, from);
        return part == e ? e.distanceToSqr(from) : part.getBoundingBox().distanceToSqr(from);
    }

    /** True when the cut goes through the enemy, or through one of its parts. */
    public static boolean crossed(LivingEntity e, CutPlane plane) {
        PartEntity<?>[] parts = e.isMultipartEntity() ? e.getParts() : null;
        if (parts == null || parts.length == 0) return plane.crosses(e.getBoundingBox());
        for (PartEntity<?> p : parts) if (plane.crosses(p.getBoundingBox())) return true;
        return false;
    }

    /** False for an enemy made of parts: it steers itself, so it is neither pulled nor thrown. */
    public static boolean movable(LivingEntity e) { return !e.isMultipartEntity(); }
}
