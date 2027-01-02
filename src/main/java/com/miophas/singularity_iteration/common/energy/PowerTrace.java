// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.grid.GridReading;
import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRelation;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.482: where the power of a block comes from, for the eyes: the way from the block over every transformer to the place where it stops, or to the source that gives most; who else lacks
 * power on the same cables; and how full what it passes is. It uses the runs that {@link PowerDiagnosis} has read already and measures nothing of its own. Server thread only.
 */
public final class PowerTrace {
    private PowerTrace() { }

    /** More machines than this that lack power are only counted. */
    private static final int STARVED = 12;
    /** From this share of what it can pass on, a transformer is said to become the next narrow place. */
    public static final double NEAR = 0.85;

    /**
     * @param way from the block outwards
     * @param starved machines on the same cables whose lamp says that they lack power, without the block itself
     * @param run the cables it hangs on, or null
     * @param narrow a transformer on the way that is almost full, or null; {@code load} of it
     */
    public record Trace(List<LatticeRelation> way, List<BlockPos> starved, @Nullable GridReading run, @Nullable BlockPos narrow, double load) { }

    /** For a block that takes power. {@code why} may be null. */
    public static Trace of(ServerLevel level, BlockPos at, PowerDiagnosis.@Nullable Result why) {
        var lines = new SupplyLines(level, IndependentSiEnergy.current(level.getServer()));
        int faces = lines.inputFaces(at);
        boolean known = why != null && why.missing() && !why.at().equals(at);
        var hops = lines.way(at, faces, known ? why.at().asLong() : SupplyChain.NOWHERE);
        var way = new ArrayList<LatticeRelation>();
        BlockPos narrow = null;
        double most = NEAR;
        for (var hop : hops) {
            var b = hop.block();
            double load = b == null || b.limit() <= 0 ? -1 : b.sent() / b.limit();
            boolean end = known && hop.to() == why.at().asLong();
            way.add(new LatticeRelation(LatticeRelation.Kind.FED_BY, LatticeRelation.Medium.ENERGY, BlockPos.of(hop.to()), Component.empty(), load, end, lines.corners(hop.run(), hop.from(), hop.to())));
            if (b != null && b.type() == SupplyChain.Type.TRANSFORMER && load > most && !end) { most = load; narrow = BlockPos.of(hop.to()); }
        }
        var starved = new ArrayList<>(lines.starved(at, faces, STARVED + 1));
        starved.remove(at);
        return new Trace(way, starved, run(level, lines.cable(at, faces)), narrow, narrow == null ? -1 : most);
    }

    /** What waits behind a transformer that passes all it can: the machines at its output side that lack power. */
    public static List<BlockPos> waiting(ServerLevel level, BlockPos transformer) {
        var lines = new SupplyLines(level, IndependentSiEnergy.current(level.getServer()));
        return lines.starved(transformer, lines.outputFaces(transformer), STARVED);
    }

    private static @Nullable GridReading run(ServerLevel level, @Nullable BlockPos cable) {
        return cable == null ? null : MioIcifAPI.instance().getEnergyNetAPI().readGrid(level, cable).orElse(null);
    }

    /** How the reason was found: read off a block or counted by the grid, concluded from that, or beyond what is loaded. */
    public static Certainty certainty(PowerDiagnosis.Reason reason) {
        return switch (reason) {
            case UNLOADED, MEASURING -> Certainty.UNKNOWN;
            case TRANSFORMER_FULL, STORAGE_RATE, TRANSFORMER_TURNED, RESERVED, SOURCES_IDLE -> Certainty.INFERRED;
            default -> Certainty.CONFIRMED;
        };
    }
}
