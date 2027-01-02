// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.fill;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.isRoutedSource;

import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteEndpoint;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RoutingView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * 0.1.11.399: the ports of the settlements of a grid with their indexes, kept from tick to tick. Until 0.1.11.398 every
 * settlement built three lists and four position maps. Now a settlement with the same endpoints in the same order and
 * roles only puts its new quotes into the lists; the maps are built again when an endpoint joins, leaves or changes its
 * role. {@link #routing} counts the changes that a route depends on, so the comparison with the routing view is made
 * only after one.
 */
final class PortTable {
    final ArrayList<Port> ports = new ArrayList<>(), sources = new ArrayList<>(), sinks = new ArrayList<>();
    private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap index = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
    /** Per port: its place in {@code sources} and {@code sinks}, or -1. */
    private int[] sourceAt = {}, sinkAt = {};
    /** Counts the changes of a routing identity (endpoints, order, roles, faces, emitters, packet counts). */
    long routing;
    /** The routing view that was compared with the lists, and {@code routing} at that time. */
    RoutingView checked;
    long checkedAt = -1;
    /**
     * The last pass gave every source its turn and moved nothing, with these ports, this topology and these modes: the
     * same pass again would move nothing either. {@code settled} is the pass's start state, {@code null} when it moved
     * something or was cut short; {@code unchanged} tells whether the last {@link FairInputs#fill} changed any offer or room.
     */
    RestState settled;
    boolean unchanged;
    /**
     * 0.1.11.438: receivers whose quote a commit of this pass made old (by their place in {@code ports}). They are read again
     * when a later window of the pass has them, which most never do: the next tick reads every port anyway.
     */
    private final java.util.BitSet stale = new java.util.BitSet();
    /** A grid-tie interface is among the ports. */
    boolean live;

    PortTable() { index.defaultReturnValue(-1); }

    /** The ports of a new settlement, or of a full re-quote. */
    void fill(List<Port> next) {
        boolean same = next.size() == ports.size(), kept = same;
        for (int i = 0; kept && i < next.size(); i++) kept = sameState(ports.get(i), next.get(i));
        unchanged = kept;
        stale.clear();
        for (int i = 0; same && i < next.size(); i++) same = sameRole(ports.get(i), next.get(i));
        if (same) {
            for (int i = 0; i < next.size(); i++) put(i, next.get(i));
            return;
        }
        routing++;
        ports.clear(); sources.clear(); sinks.clear(); index.clear(); live = false;
        ports.addAll(next);
        sourceAt = new int[next.size()]; sinkAt = new int[next.size()];
        for (int i = 0; i < next.size(); i++) {
            var port = next.get(i);
            index.put(port.position().asLong(), i);
            live |= port.tile() instanceof GridExchangePort || port.tile() instanceof GridHub;
            sourceAt[i] = isRoutedSource(port) ? sources.size() : -1;
            sinkAt[i] = port.inputs() != 0 ? sinks.size() : -1;
            if (sourceAt[i] >= 0) sources.add(port);
            if (sinkAt[i] >= 0) sinks.add(port);
        }
    }
    private static boolean sameRole(Port old, Port next) {
        return old == next || old.position().equals(next.position()) && isRoutedSource(old) == isRoutedSource(next)
            && (old.inputs() != 0) == (next.inputs() != 0);
    }
    /** Whether a route through {@code old} holds for {@code next} too (the test of {@link RouteEndpoint#matches}). */
    static boolean sameRoute(Port old, Port next) {
        return old == next || old.tile() == next.tile() && old.position().equals(next.position()) && old.inputs() == next.inputs() && old.outputs() == next.outputs()
            && old.packets() == next.packets() && (old.emitterPositions() == next.emitterPositions() || old.emitterPositions().equals(next.emitterPositions()));
    }
    /** Whether {@code next} routes, offers and takes exactly what {@code old} did. */
    private static boolean sameState(Port old, Port next) {
        return old == next || sameRoute(old, next) && old.quote().equals(next.quote()) && old.capacity() == next.capacity()
            && old.policy().equals(next.policy()) && (old.outputs() == 0 || old.offered().equals(next.offered()));
    }
    private void put(int i, Port next) {
        stale.clear(i);
        var old = ports.get(i);
        if (old == next) return;
        if (!sameRoute(old, next)) routing++;
        ports.set(i, next);
        if (sourceAt[i] >= 0) sources.set(sourceAt[i], next);
        if (sinkAt[i] >= 0) sinks.set(sinkAt[i], next);
    }
    /** The port at {@code at}, or {@code null}. */
    Port at(BlockPos at) { return at(at.asLong()); }
    Port at(long key) {
        int i = index.get(key);
        return i < 0 ? null : ports.get(i);
    }
    /** The live ports of a list of route endpoints ({@code null} for one that is gone). */
    ArrayList<Port> of(List<RouteEndpoint> endpoints) {
        var live = new ArrayList<Port>(endpoints.size());
        for (var endpoint : endpoints) live.add(at(endpoint.position()));
        return live;
    }
    void replace(Port next) { put(index.get(next.position().asLong()), next); }

    /** Notes that the balance of a port that only receives changed; false for another port, which must be read again now. */
    boolean leaveStale(BlockPos at) {
        int i = index.get(at.asLong());
        if (i < 0 || sourceAt[i] >= 0) return false;
        stale.set(i);
        return true;
    }

    /** The receivers of {@code plan} that {@link #leaveStale} left to read again. */
    List<Port> staleOf(NativeRoutePlan plan) {
        if (stale.isEmpty() || !locate(plan)) return List.of();
        List<Port> old = List.of();
        for (int i : plan.sinkPlaces) if (stale.get(i)) {
            if (old.isEmpty()) old = new ArrayList<>();
            old.add(ports.get(i));
        }
        return old;
    }

    /**
     * 0.1.11.438: finds the ports of a plan, and tells whether they still route as it knew them. The places and the answer
     * stay with the plan until something changes that a route depends on ({@link #routing}); before, every window of every
     * tick searched and compared all its ports.
     */
    boolean locate(NativeRoutePlan plan) {
        if (plan.locatedIn == this && plan.locatedAt == routing) return plan.located;
        plan.locatedIn = this;
        plan.locatedAt = routing;
        plan.located = plan.matchesSelected(of(plan.sources), of(plan.sinks));
        if (plan.located) {
            plan.sourcePlaces = places(plan.sources);
            plan.sinkPlaces = places(plan.sinks);
        }
        return plan.located;
    }
    private int[] places(List<RouteEndpoint> endpoints) {
        var places = new int[endpoints.size()];
        for (int i = 0; i < places.length; i++) places[i] = index.get(endpoints.get(i).position().asLong());
        return places;
    }
    /** The live ports at {@code places}. */
    ArrayList<Port> at(int[] places) {
        var live = new ArrayList<Port>(places.length);
        for (int i : places) live.add(ports.get(i));
        return live;
    }

    /** 0.1.11.399: what besides the ports decides that a pass moves nothing ({@link PortTable#settled}). */
    record RestState(ConductorRegistry.Snapshot graph, long edits, FairShareDistributor.LineLoss lineLoss, IndependentEnergyMode.DispatchMode dispatch, int rules) { }
}
