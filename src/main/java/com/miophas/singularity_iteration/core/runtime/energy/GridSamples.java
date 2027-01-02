// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.energy.grid.NodeStats;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.400: the energy flow of the current tick per block, for meters and screens. Queued as it is measured, added up when read. */
final class GridSamples {
    private GridSamples() {}

    /** 0.1.10.7: one delivery through every conductor of a wire (its positions, or the path of a quiet island, 0.1.11.283). */
    record PendingWire(BlockPos[] wire, ConductorRegistry.Path path, double amount, double voltage) { }

    /**
     * The sample of a position in {@code sampleTick}, or null. 0.1.11.438: an endpoint reads its {@link PortTally}. 0.1.11.23:
     * the wires (every conductor of every delivery path) are added up only when the position is not an endpoint: an energy
     * terminal reads its devices every tick, and expanded every wire of the grid each time to read none of them.
     */
    static @Nullable NodeStats read(WorldGrid grid, BlockPos at) {
        if (!grid.pendingWires.isEmpty() && !grid.machines.containsKey(at)) addWires(grid);
        var cables = grid.samples.get(at);
        if (!grid.islandFlows.isEmpty() && !grid.machines.containsKey(at)) cables = withRuns(grid, at, cables);
        var tally = grid.tallies.get(at.asLong());
        return tally == null ? cables : tally.stats(grid, cables);
    }

    /** 0.1.11.472: the large runs keep their flow as a whole ({@link GridClearing}); only the cable that is read is worked out. */
    private static @Nullable NodeStats withRuns(WorldGrid grid, BlockPos at, @Nullable NodeStats known) {
        var point = PortFacts.point(at);
        for (var run : grid.islandFlows) {
            int cable = run.cables().index(point);
            double amount = cable < 0 ? 0 : run.flow().energy(cable);
            if (amount <= 0) continue;
            double voltage = run.flow().highest(cable);
            known = known == null ? new NodeStats(amount, amount, voltage)
                : new NodeStats(known.energyIn() + amount, known.energyOut() + amount, Math.max(known.voltage(), voltage));
        }
        return known;
    }

    /**
     * 0.1.11.478: the tick of {@code grid.sampleTick} is over: what it carried goes to the view of whoever looks at the cables.
     * {@code now}: the frame that begins.
     */
    static void flows(WorldGrid grid, long now) {
        if (!grid.flows.active()) return;
        for (var pending : grid.pendingWires) flow(grid, pending);
        var cables = grid.conductors;
        grid.flows.sort(cables::islandAt, cables.revision() * 31 + cables.rebuildCount());
        for (var run : grid.islandFlows) grid.flows.take(run.cables(), run.flow());
        grid.flows.advance(now);
    }

    private static void flow(WorldGrid grid, PendingWire delivery) {
        try {
            grid.flows.way(delivery.wire() == null ? delivery.path()::visit : to -> { for (var at : delivery.wire()) to.accept(PortFacts.point(at)); }, delivery.amount());
        } catch (IllegalStateException stale) { }   // an edit ended its run
    }

    private static void addWires(WorldGrid grid) {
        boolean watched = grid.flows.active();
        for (var pending : grid.pendingWires) {
            if (watched) flow(grid, pending);   // they are gone after this
            if (pending.wire() != null) {
                for (var at : pending.wire()) add(grid, at, pending);
                continue;
            }
            // a path whose island an edit ended has no cables to show
            try {
                pending.path().visit(p -> add(grid, new BlockPos(p.x(), p.y(), p.z()), pending));
            } catch (IllegalStateException stale) { }
        }
        grid.pendingWires.clear();
    }

    private static void add(WorldGrid grid, BlockPos at, PendingWire delivery) {
        double amount = delivery.amount(), voltage = delivery.voltage();
        grid.samples.merge(at, new NodeStats(amount, amount, voltage), (before, more) ->
            new NodeStats(before.energyIn() + amount, before.energyOut() + amount, Math.max(before.voltage(), voltage)));
    }
}
