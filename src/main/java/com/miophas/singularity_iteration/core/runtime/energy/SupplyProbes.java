// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.ratedInput;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.isStorage;

import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import java.util.List;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;

/** 0.1.11.400: the notes for "why no power" ({@link SupplyProbe}) that a settlement takes for the watched endpoints. */
final class SupplyProbes {
    private SupplyProbes() {}

    /** 0.1.11.277: at most this many left-out endpoints are remembered for the readout. */
    static final int DROPPED_KEPT = 4096;

    /** 0.1.11.277: closes the probes' tick ({@code grid.sampleTick}) before frame {@code frame} starts; drops unread ones. */
    static void closeProbes(WorldGrid grid, long frame) {
        var it = grid.probes.long2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            var e = it.next();
            var probe = e.getValue();
            if (frame - probe.readAt > SupplyProbe.EXPIRY) { it.remove(); continue; }
            var tally = grid.tallies.get(e.getLongKey());
            probe.close(grid.sampleTick, tally == null ? 0 : tally.received(grid).toDouble(),
                tally == null ? 0 : tally.given(grid), grid.cutAt == grid.sampleTick);
        }
    }

    /** 0.1.11.277: the probed sinks of a window: what each could take, and whether a load of a higher priority shares it. */
    static void noteProbes(WorldGrid grid, List<Port> sinks, List<EnergyAmount> room) {
        int best = Integer.MAX_VALUE;
        for (int r = 0; r < sinks.size(); r++)
            if (!room.get(r).isZero() && isLoad(sinks.get(r))) best = Math.min(best, loadTier(sinks.get(r)));
        for (int r = 0; r < sinks.size(); r++) {
            var sink = sinks.get(r);
            var probe = grid.probes.get(sink.position().asLong());
            if (probe == null) continue;
            var want = room.get(r);
            var rated = sink.foreign() == null ? ratedInput(grid, sink) : null;
            if (rated != null) want = want.min(rated);
            probe.window(grid.sampleTick, want.toDouble(), isLoad(sink) && best < loadTier(sink));
        }
    }

    static boolean isLoad(Port sink) {
        return sink.foreign() == null ? sink.transformer() == null && !(sink.tile() instanceof GridExchangePort) && !(sink.tile() instanceof GridHub) && !isStorage(sink) : sink.foreign().role == null;
    }

    static int loadTier(Port sink) {
        return sink.foreign() == null && sink.transformer() == null
            && sink.tile() instanceof ILoadPriority prioritized
            ? prioritized.loadPriority().ordinal() : FairShareDistributor.NORMAL_TIER;
    }
}
