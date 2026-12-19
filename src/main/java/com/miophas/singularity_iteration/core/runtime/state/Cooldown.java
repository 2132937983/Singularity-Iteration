// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.state;

import net.minecraft.world.entity.Entity;

/**
 * 0.1.11.417: something an entity may do once in {@code gap} ticks. A clock that is behind the last turn (another world, another
 * dimension's time) never blocks: written by hand in each place, some forgot it and refused everything in a younger world.
 */
public final class Cooldown {
    private final EntityState<Long> last = EntityState.kept();
    private final int gap;

    public Cooldown(int gap) { this.gap = gap; }

    /** Whether {@code entity} may go at {@code now}. */
    public boolean ready(Entity entity, long now) {
        Long at = last.get(entity);
        return at == null || now < at || now - at >= gap;
    }

    /** Starts the wait of {@code entity}. */
    public void start(Entity entity, long now) { last.put(entity, now); }

    /** Takes the turn when {@link #ready}; false when {@code entity} has to wait. */
    public boolean take(Entity entity, long now) {
        if (!ready(entity, now)) return false;
        start(entity, now);
        return true;
    }
}
