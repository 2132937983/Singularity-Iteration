// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;

import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

/**
 * 0.1.11.455: the dispatch orders that energy terminals set for their networks in one level. An order names one conductor of each
 * network it covers, so it follows a network that grows or splits. When two terminals sit on one network the newer order counts;
 * a network without one uses the server's ({@code EnergyNet.dispatchMode}).
 */
public final class DispatchRules {
    /** What a terminal chose: the rule, or null for the server's, and when. */
    public record Order(DispatchRule rule, long stamp) { }

    private record Set(List<BlockPos> conductors, Order order) { }

    private final Map<BlockPos, Set> sets = new HashMap<>();
    private int revision;
    private Object view;
    private int viewRevision = -1;
    private final Int2ObjectOpenHashMap<Order> byRun = new Int2ObjectOpenHashMap<>();
    private final Map<Outlet, DispatchRule> bySource = new HashMap<>();

    private record Outlet(long at, int faces) { }

    void set(BlockPos owner, List<BlockPos> conductors, Order order) {
        var next = new Set(List.copyOf(conductors), order);
        if (next.equals(sets.put(owner.immutable(), next))) return;
        revision++;
    }

    void remove(BlockPos owner) { if (sets.remove(owner) != null) revision++; }

    /** Changes with every order: part of what decides that a network rests. */
    int revision() { return revision; }

    /**
     * A network at rest wakes when a port changes; under these rules the class of a generator matters too, so it never rests. Only
     * the orders that count in {@code grid} are asked: an older one under a newer, or one without a network, kept the level awake.
     */
    boolean restless(WorldGrid grid) {
        if (IndependentEnergyMode.dispatchRule().restless()) return true;
        if (sets.isEmpty()) return false;
        if (grid.routingView != null) read(grid.routingView.graph());
        else return true;
        for (var order : byRun.values()) if (order.rule() != null && order.rule().restless()) return true;
        return false;
    }

    /** The order of the network of {@code at}, or null. */
    Order at(ConductorRegistry.Snapshot graph, BlockPos at) {
        var place = point(at);
        if (sets.isEmpty() || !graph.contains(place)) return null;
        read(graph);
        return byRun.get(graph.componentOf(place));
    }

    /** The rule for one source: the newest order of the networks at its output faces, else {@code server}. */
    DispatchRule of(WorldGrid grid, Port source, DispatchRule server) {
        if (sets.isEmpty() || grid.routingView == null) return server;
        var graph = grid.routingView.graph();
        read(graph);
        // a turned generator has other output faces: they are part of the key
        var at = new Outlet(source.position().asLong(), source.outputs());
        if (bySource.containsKey(at)) return bySource.get(at) == null ? server : bySource.get(at);
        var runs = new IntOpenHashSet();
        FairInputs.collectRuns(graph, source.position(), source.outputs(), 0, runs, runs);
        Order best = null;
        for (int run : runs) {
            var order = byRun.get(run);
            if (order != null && (best == null || order.stamp() > best.stamp())) best = order;
        }
        var rule = best == null ? null : best.rule();
        bySource.put(at, rule);
        return rule == null ? server : rule;
    }

    private void read(ConductorRegistry.Snapshot graph) {
        if (view == graph && viewRevision == revision) return;
        view = graph; viewRevision = revision;
        byRun.clear(); bySource.clear();
        for (var set : sets.values()) for (var at : set.conductors) {
            var place = point(at);
            if (!graph.contains(place)) continue;
            byRun.merge(graph.componentOf(place), set.order, (a, b) -> b.stamp() > a.stamp() ? b : a);
        }
    }
}
