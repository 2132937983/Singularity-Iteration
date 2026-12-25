// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.energy.grid.NodeStats;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.438: what one endpoint took and gave in the tick of its grid: the part of the rated input that is used up, and the
 * numbers of a meter. Every port holds the tally of its block, so a delivery adds its numbers without a search by position
 * (it made two sample objects and three map entries before). A tally of an earlier tick counts as empty.
 */
final class PortTally {
    private long frame = Long.MIN_VALUE;
    private EnergyAmount received = EnergyAmount.ZERO;
    private double in, out, voltage;

    /** The tally of the block at {@code at}, the same one as long as the block is an endpoint. */
    static PortTally of(WorldGrid grid, BlockPos at) {
        return grid.tallies.computeIfAbsent(at.asLong(), ignored -> new PortTally());
    }

    /** The EU received in this tick, in all windows: a sink in two windows does not get its rated input twice. */
    EnergyAmount received(WorldGrid grid) { return frame == grid.tallyFrame ? received : EnergyAmount.ZERO; }

    /** 0.1.11.446: the EU given to the network in this tick. */
    double given(WorldGrid grid) { return frame == grid.tallyFrame ? out : 0; }

    /** {@code credit}: exactly what a receiver got, or zero for a source. The highest voltage of the tick is kept. */
    void add(WorldGrid grid, EnergyAmount credit, double input, double output, double packet) {
        if (frame != grid.tallyFrame) {
            frame = grid.tallyFrame;
            received = EnergyAmount.ZERO;
            in = out = 0;
            voltage = packet;
        }
        received = received.add(credit);
        in += input;
        out += output;
        voltage = Math.max(voltage, packet);
    }

    /** {@code cables}: what passed through the block as a conductor, or null; null when nothing moved in this tick. */
    @Nullable NodeStats stats(WorldGrid grid, @Nullable NodeStats cables) {
        if (frame != grid.tallyFrame) return cables;
        return cables == null ? new NodeStats(in, out, voltage)
            : new NodeStats(in + cables.energyIn(), out + cables.energyOut(), Math.max(voltage, cables.voltage()));
    }
}
