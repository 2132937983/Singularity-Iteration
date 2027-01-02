// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.Settlement.PROPORTIONAL_WINDOW_DELIVERIES;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.MAX_NATIVE_PATH_VISITS_PER_TICK;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.MAX_PLAN_RECEIVERS;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.MAX_PLAN_ROUTE_VERTICES;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.MAX_PLAN_SOURCES;

import com.miophas.singularity_iteration.core.runtime.energy.Routing.IslandStamp;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.NativeOrigin;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteBuildBudget;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteEndpoint;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RoutingView;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.SteadyRound;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.WindowDomains;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ReceiverContacts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.BitSet;

final class NativeRoutePlan {
    /**
     * 0.1.10.20 (G2): most rounds kept per plan (one per rotation start of the source classes). 0.1.11.283: a window of n
     * sources of one class comes back to a start after n ticks, so 32 generators rarely find their round; keeping 32
     * rounds was measured on the 5,000-cable bench base: 43 MB more heap, no measurable time (the replay saves only the
     * allocation, the commit and its effects run anyway), so it stays 8.
     */
    static final int STEADY_ROUNDS = 8;
    /** 0.1.10.20 (G2): the last fair rounds of this window by rotation key, newest last. */
    final LinkedHashMap<Long, SteadyRound> steady = new LinkedHashMap<>(4, .75f, true);
    /** 0.1.11.399: the last domains of the finished plan ({@link Routing#domains}). */
    WindowDomains domains;
    void rememberSteady(long key, SteadyRound round) {
        steady.put(key, round);
        while (steady.size() > STEADY_ROUNDS) {
            var eldest = steady.entrySet().iterator();
            eldest.next();
            eldest.remove();
        }
    }
    /** The conductor snapshot that this plan was built for, or (0.1.11.0) a later one it was bound to ({@link #rebase}). */
    ConductorRegistry.Snapshot graph;
    /** 0.1.11.285: {@code grid.sizing} when the window was sized. */
    final int sizing;
    /** {@code allSources}, {@code allSinks}: the full lists of the routing view. {@code sources}, {@code sinks}: this window. */
    final List<RouteEndpoint> allSources, allSinks, sources, sinks;
    /** All search start points of the window sources, in source order. */
    final List<NativeOrigin> origins = new ArrayList<>();
    /** Sink contact index for the window sinks only. Sink indexes are window indexes. */
    ReceiverContacts contacts;
    /** 0.1.11.0 (P-3): the island at each origin when the plan was built. */
    final IslandStamp stamp;
    /** Route table: domain key, then entry key, then (losses, paths) per window sink. */
    final LinkedHashMap<Long, LinkedHashMap<Long, Map.Entry<long[], ConductorRegistry.Path[]>>> grouped = new LinkedHashMap<>();
    /**
     * Window bounds and cursor values for the next window. {@code nextSource}
     * and {@code nextReceiver} are 0 after the last element.
     * {@code packetLimit}: packets per source in this window ({@code >= 1}).
     */
    final int firstSource, nextSource, firstReceiver, nextReceiver, packetLimit;
    /** The places of the window's sources in {@code allSources}, ascending. */
    final int[] sourceIndexes;
    /** The routing generation that this plan was built for. */
    final long portsGeneration;
    /**
     * 0.1.10.8: the number of sinks reachable from the window sources (the modulus of
     * {@code firstReceiver}), and the search weight of all origins (the routes that the plan keeps).
     * 0.1.11.0: no endpoint edit count; the initial generator contacts of the origins change only with
     * a conductor at an origin, which {@link #stamp} sees.
     */
    final int receiverCount;
    final long routeVertices;
    /** 0.1.10.8: {@code arrayCells} when the plan entered the plan cache. */
    long cachedCells;
    /** 0.1.11.0: the settlement tick when the plan last entered the plan cache. */
    long cachedAt;
    /** Index of the origin in progress. {@code origins.size()} means complete. */
    int originIndex;
    /** Route array cells this plan allocated (one per window sink per new entry). */
    long arrayCells;
    /** Sink candidates of the current origin, or {@code null} before the first candidate. */
    ReceiverContacts.Candidates candidates;
    /** Search result from the current origin, or {@code null} when not searched yet. */
    ConductorRegistry.RouteIndex paths;
    /** True when {@code candidates} points at a candidate that is not recorded yet. */
    boolean candidateReady;

    /**
     * Builds a window that starts at source index {@code first}. It does no
     * route search. Call {@link #advance} for that.
     *
     * @param first a source index in {@code [0, sourcePorts.size())}
     * @throws IllegalStateException when one source alone exceeds the effect bound
     */
    NativeRoutePlan(ConductorRegistry.Snapshot graph, List<Port> sourcePorts, List<Port> sinkPorts,
            int first, WorldGrid grid) {
        this.graph = graph;
        var view = grid.routingView;
        // settle validates graph and endpoint identities before constructing
        // a window. Keep the shape guard here as well: a stale list after
        // removal must never produce an out-of-bounds window slice.
        if (view != null && view.isCurrent(graph, grid.portsGeneration)
                && view.sources().size() == sourcePorts.size()
                && view.sinks().size() == sinkPorts.size()) {
            // O(1) generation check passed — reuse existing view
        } else {
            var sourceIds = sourcePorts.stream().map(RouteEndpoint::of).toList();
            var sinkIds = sinkPorts.stream().map(RouteEndpoint::of).toList();
            var contactIndex = new ReceiverContacts(graph, sinkIds.stream()
                .map(p -> new ReceiverContacts.Endpoint(point(p.position()), p.inputs())).toList());
            grid.routingView = view = new RoutingView(graph, sourceIds, sinkIds, contactIndex, grid.portsGeneration);
        }
        allSources = view.sources(); allSinks = view.sinks();
        firstSource = first;
        portsGeneration = grid.portsGeneration;
        int end = first; long vertices = 0, effectVertices = 0, largestComponent = 1;
        // 0.1.11.472: the sources of the runs that are settled as a whole are in no window
        var taken = GridClearing.taken(grid);
        var members = new it.unimi.dsi.fastutil.ints.IntArrayList(MAX_PLAN_SOURCES);
        while (end < allSources.size() && members.size() < MAX_PLAN_SOURCES) {
            if (taken.get(end)) { end++; continue; }
            var next = origins(allSources.get(end), members.size(), graph, grid);
            long weight = 0, effectWeight = 0;
            var entries = new HashSet<Map.Entry<Integer, Long>>();
            for (var origin : next) if (origin.component() >= 0) {
                // Search admission uses the compressed search size. Effect
                // path visits stay bounded by physical conductor count.
                weight += graph.searchWeight(origin.position());
                if (entries.add(Map.entry(origin.component(), origin.emitter()))) effectWeight += graph.componentSize(origin.position());
                largestComponent = Math.max(largestComponent, graph.componentSize(origin.position()));
            }
            // Always admit one source, including a multi-block reactor.
            // Its finite contact set can then be searched over several ticks.
            if (!members.isEmpty() && (vertices + weight > MAX_PLAN_ROUTE_VERTICES
                    || (effectVertices + effectWeight) * 2 > MAX_NATIVE_PATH_VISITS_PER_TICK)) break;
            vertices += weight; effectVertices += effectWeight; origins.addAll(next); members.add(end++);
        }
        routeVertices = vertices;
        members.trim();
        sourceIndexes = members.toIntArray();
        var chosen = new ArrayList<RouteEndpoint>(sourceIndexes.length);
        for (int index : sourceIndexes) chosen.add(allSources.get(index));
        sources = List.copyOf(chosen);
        int declaredPackets = sources.stream().mapToInt(p -> p.packets().packetCount()).max().orElse(1);
        // Math.max(1, ...) avoids a division by 0 for a window with no wired origin.
        packetLimit = (int) Math.min(declaredPackets, MAX_NATIVE_PATH_VISITS_PER_TICK / Math.max(1, effectVertices * 2));
        if (packetLimit < 1) throw new IllegalStateException("Single packet path exceeds its bound");
        // Wrap to 0 after the last source, so nativeCursor stays in [0, size).
        nextSource = end == allSources.size() ? 0 : end;
        // Mark every sink that one origin touches directly or shares a component with.
        var globalContacts = view.contacts();
        var reachable = new BitSet(allSinks.size());
        var components = new HashSet<Integer>();
        for (var origin : origins) {
            for (int receiver : globalContacts.at(origin.position())) reachable.set(receiver);
            if (components.add(origin.component()))
                for (var contact : globalContacts.inComponent(origin.component())) reachable.set(contact.receiver());
        }
        int count = reachable.cardinality();
        receiverCount = count;
        // The stored cursor can be from an older, larger sink set. floorMod brings it
        // into [0, count). The count == 0 test avoids floorMod by 0.
        firstReceiver = count == 0 ? 0 : Math.floorMod(grid.receiverCursors.getOrDefault(sources.getFirst().position(), 0), count);
        // 0.1.11.282 (P2 of the grid performance plan): the receivers of a window by the work its deliveries do. A round
        // makes one delivery per (source, receiver) pair it pays, and since 0.1.11.281 the sources of a class pool, so a
        // round makes about S + R deliveries (two pools: generators and storage, S + 2R), each visiting its path (at most
        // the largest island an origin is in) twice. Until 0.1.11.281 the limit assumed every source sends to every
        // receiver over the whole island: on a 5,000-cable base a window took 6 receivers. A window whose round still
        // does not fit a fresh tick halves the budget of the next windows (grid.windowShrink, see SettlementWindow). With
        // proportional line loss each pool member pays its own route, so a round makes about S x R deliveries.
        // 0.1.11.285: on quiet islands (every origin's island plain, and the largest packet of the window at or below its
        // limits) a delivery visits nothing (0.1.11.283), so it costs 1 instead of its path twice. With proportional line
        // loss the windows were 5 receivers on a 5,000-cable base: a rotation needed about 1,000 plans, more than the
        // cache holds, and the route records of the rebuilt plans used up the budget every tick.
        sizing = grid.sizing;
        long maxPacket = sources.stream().mapToLong(p -> p.packets().packetSize()).max().orElse(0);
        boolean shocks = IndependentEnergyMode.enetShockDamage(), quiet = true;
        for (var origin : origins) {
            if (origin.component() < 0) continue;
            var facts = grid.islandFacts.get(graph.island(origin.position()));
            if (facts == null || !facts.plain() || maxPacket > facts.weakest() || shocks && maxPacket > facts.minAbsorption()) { quiet = false; break; }
        }
        long deliveryCost = quiet ? 1 : 2L * largestComponent;
        long deliveryBudget = MAX_NATIVE_PATH_VISITS_PER_TICK / Math.max(1, grid.windowShrink) / deliveryCost;
        long perReceiver = IndependentEnergyMode.lineLoss() == FairShareDistributor.LineLoss.PROPORTIONAL ? Math.max(2, sources.size()) : 2;
        int receiverLimit = (int) Math.max(1, Math.min(MAX_PLAN_RECEIVERS, (deliveryBudget - sources.size()) / perReceiver));
        // 0.1.11.285: with proportional line loss a round splits each source's packet over every receiver of the window
        // (S x R deliveries, each with its bookkeeping): at most PROPORTIONAL_WINDOW_DELIVERIES per window
        if (perReceiver > 2) receiverLimit = (int) Math.max(1, Math.min(receiverLimit, PROPORTIONAL_WINDOW_DELIVERIES / Math.max(1, sources.size())));
        // Take reachable sinks in index order, skip the first firstReceiver of them,
        // and stop at receiverLimit. The selection does not wrap to the start.
        var selected = new ArrayList<RouteEndpoint>(); int ordinal = 0;
        for (int receiver = reachable.nextSetBit(0); receiver >= 0; receiver = reachable.nextSetBit(receiver + 1)) {
            if (ordinal++ < firstReceiver) continue;
            selected.add(allSinks.get(receiver));
            if (selected.size() == receiverLimit) break;
        }
        sinks = List.copyOf(selected);
        nextReceiver = firstReceiver + sinks.size() == count ? 0 : firstReceiver + sinks.size();
        contacts = new ReceiverContacts(graph, sinks.stream()
            .map(p -> new ReceiverContacts.Endpoint(point(p.position()), p.inputs())).toList());
        stamp = IslandStamp.of(graph, origins);
    }

    /**
     * 0.1.11.0 (P-3): binds a finished plan to a later snapshot when the island at each origin is unchanged. The
     * window, its routes and its contacts are then those that a new plan would get: they read only the islands of
     * the origins and the endpoint lists of the generation. A plan with origins left is not bound (its search state
     * belongs to its snapshot).
     *
     * @return {@code true} when the plan belongs to {@code snapshot} now; {@code false}: build it again
     */
    boolean rebase(ConductorRegistry.Snapshot snapshot) {
        if (graph == snapshot) return true;
        if (originIndex < origins.size() || !stamp.holds(snapshot)) return false;
        graph = snapshot; contacts = contacts.rebase(snapshot);
        return true;
    }

    /**
     * Returns the search start points of one source: one per (emitter, open
     * output face), except faces that point into another emitter of the same
     * source.
     *
     * <p>Normally all origins of a source share entry slot 6. A single-block
     * generator gets one separate slot per face (slot = face ordinal) only
     * when it has exactly two wired output faces, both are its initial
     * contacts, and both are in the same component. The two contacts then
     * act as two separate outputs.
     *
     * @param id the source index in the window
     */
    static List<NativeOrigin> origins(RouteEndpoint source, int id,
            ConductorRegistry.Snapshot graph, WorldGrid grid) {
        var initial = grid.initialGeneratorContacts.getOrDefault(source.position(), Set.of());
        int count = 0, component = -1; boolean same = true;
        for (var side : Direction.values()) {
            if ((source.outputs() & (1 << side.ordinal())) == 0) continue;
            var at = source.position().relative(side); var point = point(at);
            if (!graph.contains(point) || !graph.permits(point, side.getOpposite().ordinal())) continue;
            count++; if (!initial.contains(at)) same = false;
            int found = graph.componentOf(point);
            if (component < 0) component = found; else if (component != found) same = false;
        }
        boolean separate = source.emitters().size() == 1 && initial.size() == 2 && count == 2 && same;
        var result = new ArrayList<NativeOrigin>();
        for (var emitter : source.emitters()) for (var output : Direction.values()) {
            if ((source.outputs() & (1 << output.ordinal())) == 0) continue;
            var at = emitter.relative(output);
            if (source.emitters().contains(at)) continue;
            var position = point(at);
            boolean wired = graph.contains(position) && graph.permits(position, output.getOpposite().ordinal());
            result.add(new NativeOrigin(id, output.ordinal(), position, wired ? graph.componentOf(position) : -1,
                7L * id + (separate ? output.ordinal() : 6)));
        }
        return result;
    }
    /** Adds the window's sources to the finished sources of a settlement. */
    void visit(Set<BlockPos> visited) { for (var source : sources) visited.add(source.position()); }
    /** Whether a source of the window is finished already. */
    boolean anyIn(Set<BlockPos> visited) {
        for (var source : sources) if (visited.contains(source.position())) return true;
        return false;
    }
    /** Element-wise routing identity check of two lists of the same order. A {@code null} port does not match. */
    static boolean sameEndpoints(List<RouteEndpoint> saved, List<Port> current) {
        if (saved.size() != current.size()) return false;
        for (int i = 0; i < saved.size(); i++) if (!saved.get(i).matches(current.get(i))) return false;
        return true;
    }
    /** Checks the snapshot and the full lists. */
    boolean matches(ConductorRegistry.Snapshot snapshot, List<Port> sourcePorts, List<Port> sinkPorts) {
        return graph == snapshot && sameEndpoints(allSources, sourcePorts) && sameEndpoints(allSinks, sinkPorts);
    }
    /** 0.1.11.438: where the ports of this plan are in a table, and since which state of it ({@link PortTable#locate}). */
    PortTable locatedIn;
    long locatedAt;
    boolean located;
    int[] sourcePlaces, sinkPlaces;

    /** Checks the window lists only. {@link SettlementWindow} uses it before a transfer. */
    boolean matchesSelected(List<Port> sourcePorts, List<Port> sinkPorts) {
        return sameEndpoints(sources, sourcePorts) && sameEndpoints(sinks, sinkPorts);
    }
    /** Returns the array cells that a first record of (domain, entry) would allocate: window sink count, or 0 when the entry exists. */
    private int newCells(long domain, long emitter) {
        var entries = grouped.get(domain);
        return entries == null || !entries.containsKey(emitter) ? sinks.size() : 0;
    }
    /**
     * Records one route. The first record of an entry allocates its arrays
     * (all losses -1). A later record replaces a slot only with a lower loss.
     * The caller must reserve {@link #newCells} first.
     */
    private void record(long domain, long emitter, int receiver, long loss, ConductorRegistry.Path path) {
        var entries = grouped.computeIfAbsent(domain, ignored -> new LinkedHashMap<>());
        var entry = entries.get(emitter);
        if (entry == null) {
            long[] losses = new long[sinks.size()]; Arrays.fill(losses, -1);
            entry = Map.entry(losses, new ConductorRegistry.Path[sinks.size()]);
            entries.put(emitter, entry); arrayCells += sinks.size();
        }
        if (entry.getKey()[receiver] < 0 || loss < entry.getKey()[receiver]) {
            entry.getKey()[receiver] = loss; entry.getValue()[receiver] = path;
        }
    }
    /**
     * Continues the route search of this window.
     *
     * <p>For each origin and each candidate sink of that origin: search once
     * from the origin (lazily), select the reachable sink contact with the
     * lowest loss, and record it. A direct face contact (the sink is the
     * block in front of the output face, and its opposite face accepts) also
     * gets a record in its own direct domain with loss 0.
     *
     * @return {@code true} when all origins are done. {@code false} when the
     *         search budget or the record budget is empty. The state then
     *         stays at the same candidate.
     */
    boolean advance(ConductorRegistry.SearchBudget searches, RouteBuildBudget budget) {
        while (originIndex < origins.size()) {
            var origin = origins.get(originIndex);
            if (candidates == null) candidates = contacts.candidates(origin.position(), origin.component());
            if (!candidateReady) {
                if (!candidates.next()) { originIndex++; candidates = null; paths = null; continue; }
                candidateReady = true;
            }
            int receiver = candidates.receiver(); var sink = sinks.get(receiver);
            // A port never routes energy to itself.
            boolean distinct = sources.get(origin.source()).tile() != sink.tile();
            // Direction ordinals come in opposite pairs (0/1, 2/3, 4/5), so
            // output ^ 1 is the opposite face: the sink face that touches the source.
            boolean direct = distinct && candidates.direct() && (sink.inputs() & (1 << (origin.output() ^ 1))) != 0;
            if (distinct && candidates.contactCount() > 0 && paths == null) {
                paths = graph.routesFrom(origin.position(), searches);
                if (paths == null) return false;
            }
            long bestLoss = Long.MAX_VALUE; int bestVertex = -1;
            if (distinct) for (int i = 0; i < candidates.contactCount(); i++) {
                int vertex = candidates.contact(i).vertex();
                if (paths.reaches(vertex) && (bestVertex < 0 || paths.lossMilliTo(vertex) < bestLoss)) {
                    bestLoss = paths.lossMilliTo(vertex); bestVertex = vertex;
                }
            }
            // Direct domain keys are negative and unique per (source, sink):
            // -1 - source * sinkCount - receiver, with receiver < sinkCount.
            // Component keys are >= 0, so the two key ranges never overlap.
            long directDomain = -1L - (long) origin.source() * sinks.size() - receiver;
            int cells = (direct ? newCells(directDomain, 7L * origin.source() + 6) : 0)
                + (bestVertex >= 0 ? newCells(origin.component(), origin.emitter()) : 0);
            // Reserve before recording. On failure nothing was recorded, and
            // candidateReady stays true, so the next call retries this candidate.
            if (!budget.consumeRecord(cells)) return false;
            if (direct) record(directDomain, 7L * origin.source() + 6, receiver, 0, null);
            // All faces of this receiver are considered before yielding.
            // Later origins can still improve it before the plan is ready.
            if (bestVertex >= 0) record(origin.component(), origin.emitter(), receiver, bestLoss, paths.path(bestVertex));
            candidateReady = false;
        }
        return true;
    }
}
