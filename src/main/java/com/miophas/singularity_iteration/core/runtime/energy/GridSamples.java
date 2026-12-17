// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.energy.grid.NodeStats;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import net.minecraft.core.BlockPos;

/** 0.1.11.400: the energy flow of the current tick per block, for meters and screens. Queued as it is measured, added up when read. */
final class GridSamples {
    private GridSamples() {}

    /**
     * Adds one meter sample for a position. Input and output add up over the
     * tick. Voltage keeps the highest value of the tick.
     *
     * @param input EU that entered the position
     * @param output EU that left the position
     * @param voltage EU per packet, or 0 for FE
     */
    static void sample(WorldGrid grid, BlockPos at, double input, double output, double voltage) {
        // 0.1.10.7: queued; flushSamples adds the queue in order when a meter reads
        grid.pendingSamples.add(new PendingSample(at.immutable(), null, null, input, output, voltage));
    }

    /** 0.1.10.7: the same sample for every conductor of a delivery wire (EU through: in = out = {@code amount}). */
    static void sampleWire(WorldGrid grid, BlockPos[] wire, double amount, double voltage) {
        grid.pendingWires.add(new PendingSample(null, wire, null, amount, amount, voltage));
    }

    /** 0.1.10.7: one queued meter sample: one position, or every position of a wire. */
    record PendingSample(BlockPos at, BlockPos[] wire, ConductorRegistry.Path path, double input, double output, double voltage) { }

    /**
     * 0.1.10.7: adds the queued samples to {@code samples}, in the order they were taken. 0.1.11.23: the wire samples
     * (every conductor of every delivery path) only when the position read is not an endpoint: an energy terminal reads
     * its devices every tick, and expanded every wire of the grid each time (one map write and one record per conductor
     * per delivery) to read none of them.
     */
    static void flushSamples(WorldGrid grid, BlockPos reading) {
        if (!grid.pendingSamples.isEmpty()) {
            for (var pending : grid.pendingSamples) addSample(grid, pending.at(), pending.input(), pending.output(), pending.voltage());
            grid.pendingSamples.clear();
        }
        if (grid.pendingWires.isEmpty() || grid.machines.containsKey(reading)) return;
        for (var pending : grid.pendingWires) {
            if (pending.wire() != null) {
                for (var at : pending.wire()) addSample(grid, at, pending.input(), pending.output(), pending.voltage());
                continue;
            }
            // 0.1.11.283: a delivery over a quiet island kept its path; a path whose island an edit ended has no cables to show
            try {
                pending.path().visit(p -> addSample(grid, new BlockPos(p.x(), p.y(), p.z()), pending.input(), pending.output(), pending.voltage()));
            } catch (IllegalStateException stale) { }
        }
        grid.pendingWires.clear();
    }

    static void addSample(WorldGrid grid, BlockPos at, double input, double output, double voltage) {
        var before = grid.samples.get(at);
        grid.samples.put(at, before == null ? new NodeStats(input, output, voltage)
            : new NodeStats(before.energyIn() + input, before.energyOut() + output, Math.max(before.voltage(), voltage)));
    }
}
