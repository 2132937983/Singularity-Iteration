// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.grid;

import net.minecraft.core.Direction;

/** A side-aware SI output port; this interface performs no transfer. */
public interface IEnergyEmitter extends IEnergyTile {
    /**
     * @deprecated since 0.1.11.273: the independent network is the only grid and never calls this; it was part of the old
     *             packet grid. Kept so that addons that override it still compile; it will be removed later.
     */
    @Deprecated(since = "0.1.11.273", forRemoval = true)
    default boolean emitsEnergyTo(IEnergyAcceptor acceptor, Direction direction) { return false; }
}
