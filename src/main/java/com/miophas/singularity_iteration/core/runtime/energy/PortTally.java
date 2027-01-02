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
    /** 0.1.11.474: the same since the block joined, and what its energy lost on the way; a screen reads the change of a second. */
    private double allIn, allOut, allLost;
    /** The highest packet of this and of the last span of {@link #SPAN} ticks. */
    private double peak, peakBefore;
    private long span = Long.MIN_VALUE;
    private static final int SPAN = 32;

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
        received = received.addCapped(credit);
        in += input;
        out += output;
        voltage = Math.max(voltage, packet);
        allIn += input;
        allOut += output;
        long now = Math.floorDiv(grid.tallyFrame, (long) SPAN);
        if (now != span) { peakBefore = span != Long.MIN_VALUE && now - span == 1 ? peak : 0; peak = 0; span = now; }
        peak = Math.max(peak, packet);
    }

    /** 0.1.11.474: what the energy of this source lost in the cables of a delivery. */
    void lose(double eu) { allLost += eu; }

    /**
     * 0.1.11.474: what the block took, gave and lost on the way since it joined, and the highest packet of the last one to
     * three seconds.
     */
    PortTotals totals(WorldGrid grid) {
        long now = Math.floorDiv(grid.tallyFrame, (long) SPAN);
        double high = now == span ? Math.max(peak, peakBefore) : span != Long.MIN_VALUE && now - span == 1 ? peak : 0;
        return new PortTotals(allIn, allOut, allLost, high);
    }

    /** {@code cables}: what passed through the block as a conductor, or null; null when nothing moved in this tick. */
    @Nullable NodeStats stats(WorldGrid grid, @Nullable NodeStats cables) {
        if (frame != grid.tallyFrame) return cables;
        return cables == null ? new NodeStats(in, out, voltage)
            : new NodeStats(in + cables.energyIn(), out + cables.energyOut(), Math.max(voltage, cables.voltage()));
    }
}
