// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DomainDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ReceiverContacts;
import com.miophas.singularity_iteration.core.runtime.energy.engine.RouteCosts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 0.1.11.400: the routing state of one grid: the endpoints and components as the route builder sees them, the plans kept for
 * them, and the limits of the route work of one tick. {@link NativeRoutePlan} is one plan.
 */
final class Routing {
    private Routing() {}

    /**
     * Route construction is a server tick operation.  A dense component can
     * otherwise produce a source × receiver × contact cross product and spend
     * seconds in HashMap updates before the distributor ever runs.
     * The limits below bound that work.
     *
     * <p>This constant: maximum route records ({@code NativeRoutePlan.record}
     * calls) per grid per tick.
     */
    static final int MAX_ROUTE_RECORDS_PER_TICK = 16_384;

    /** Maximum route array cells (one {@code long} loss and one path slot each) per grid per tick. */
    static final long MAX_ROUTE_ARRAY_CELLS_PER_TICK = 2_000_000L;

    /** Maximum sources and maximum sinks in one native window. */
    static final int MAX_PLAN_SOURCES = 32, MAX_PLAN_RECEIVERS = 128;

    /** Maximum sum of search weights of all origins of one native plan. */
    static final long MAX_PLAN_ROUTE_VERTICES = 800_000;

    /**
     * 0.1.10.8: bounds of the plan cache of one grid: plans, route array cells, and the search
     * weights of the routes that the cached plans keep (2 full plans). 0.1.11.282: 256 plans, 8,000,000 cells and
     * 32,000,000 route vertices (40 full plans), so the whole rotation of a large base stays cached once its windows take up
     * to 128 receivers (a 5,000-cable base: about 77 windows of 32 sources, each counted 161,000 vertices; the plans of one
     * source group share its routes, so the memory is far below the count).
     */
    static final int PLAN_CACHE_PLANS = 256;

    static final long PLAN_CACHE_CELLS = 8_000_000L, PLAN_CACHE_ROUTE_VERTICES = 40 * MAX_PLAN_ROUTE_VERTICES;

    /**
     * Maximum conductor visits per grid per tick for native world effects. One
     * delivery visits its path twice (effect scan and meter samples), so the
     * code multiplies vertex counts by 2 before it compares them with this value.
     */
    static final long MAX_NATIVE_PATH_VISITS_PER_TICK = 2_000_000;

    /**
     * Identifies one native window inside one settlement. The native pass
     * settles each window at most once per settlement. A repeat key means that
     * the cursors went around once, so the pass stops the loop for that source.
     */
    record NativeWindowKey(long generation, BlockEntity source, int firstReceiver) { }

    /** 0.1.10.20 (G2): the inputs and the result of one fair round of a window, for the steady-window replay. */
    record SteadyRound(FairShareDistributor.LineLoss lineLoss, List<FairShareDistributor.Source> sources,
            List<FairShareDistributor.Receiver> receivers, List<DomainDistributor.SharedStorage> shared, int[] places,
            List<List<ConductorRegistry.Path[]>> effectPaths, FairShareDistributor.Round round) {
        boolean matches(FairShareDistributor.LineLoss loss, List<FairShareDistributor.Source> fairSources,
                List<FairShareDistributor.Receiver> fairReceivers, List<DomainDistributor.SharedStorage> sharedStorage) {
            return lineLoss == loss && sources.equals(fairSources) && receivers.equals(fairReceivers) && shared.equals(sharedStorage);
        }
    }

    /**
     * Converts the route table of a finished plan into distributor domains.
     *
     * <p>A <b>domain</b> is one group of routes that share energy. There is one
     * domain per conductor component (key {@code >= 0}), and one domain per
     * direct face contact (key {@code < 0}, see {@code NativeRoutePlan.advance}).
     *
     * <p>Each domain entry is one (source, emitter group). Its key is
     * {@code 7 * source + slot}. {@code key / 7} is the source index in the
     * window. {@code key % 7} is a face ordinal (0..5) for a separate contact
     * of a two-contact generator, or 6 for all faces of the source together.
     *
     * <p>For each entry the method builds the loss to each sink ({@link RouteCosts}).
     * <p>Entries of sources with a zero window offer are left out. 0.1.11.399: the result depends only on the finished plan
     * and on which sources offer, so the plan keeps the last one.
     */
    static WindowDomains domains(NativeRoutePlan plan, List<EnergyAmount> budgets) {
        long offering = 0;   // a window has at most MAX_PLAN_SOURCES (32) sources
        for (int i = 0; i < budgets.size(); i++) if (!budgets.get(i).isZero()) offering |= 1L << i;
        if (plan.domains != null && plan.domains.offering() == offering) return plan.domains;
        var effectPaths = new ArrayList<List<ConductorRegistry.Path[]>>();
        var result = new ArrayList<DomainDistributor.Domain>();
        for (var domainItem : plan.grouped.entrySet()) {
            var domain = new LinkedHashMap<Long, Map.Entry<long[], ConductorRegistry.Path[]>>();
            for (var entry : domainItem.getValue().entrySet()) {
                int source = (int) (entry.getKey() / 7);
                if (!budgets.get(source).isZero())
                    domain.put(entry.getKey(), entry.getValue());
            }
            if (domain.isEmpty()) continue;
            var selectedPaths = new ArrayList<ConductorRegistry.Path[]>();
            int[] ids = new int[domain.size()];
            var routes = new ArrayList<RouteCosts>(); int index = 0;
            for (var entry : domain.entrySet()) {
                long[] losses = entry.getValue().getKey();
                selectedPaths.add(entry.getValue().getValue());
                // losses[i] == -1 means "sink i not reachable" (see NativeRoutePlan.record).
                routes.add(new RouteCosts() {
                    @Override public boolean reaches(int contact) { return losses[contact] >= 0; }
                    @Override public long lossMilliTo(int contact) {
                        if (!reaches(contact)) throw new IllegalArgumentException("Unreachable endpoint");
                        return losses[contact];
                    }
                });
                ids[index++] = (int) (entry.getKey() / 7);
            }
            result.add(new DomainDistributor.Domain(ids, routes));
            effectPaths.add(selectedPaths);
        }
        return plan.domains = new WindowDomains(offering, result, effectPaths);
    }

    /**
     * The distributor domains of a window for one set of offering sources (bit i = source i), and per domain the path arrays
     * of its entries in the same order ({@link SettlementWindow} finds the path of each delivery there).
     */
    record WindowDomains(long offering, List<DomainDistributor.Domain> domains, List<List<ConductorRegistry.Path[]>> paths) { }

    /**
     * Only topology identity is retained between ticks, never a mutable energy quote.
     * A plan or a routing view stores these records, never a {@code Port}.
     */
    record RouteEndpoint(BlockPos position, BlockEntity tile, int inputs, int outputs,
            List<BlockPos> emitters, EnergyPacketPolicy packets) {
        static RouteEndpoint of(Port port) {
            return new RouteEndpoint(port.position(), port.tile(), port.inputs(), port.outputs(), List.copyOf(port.emitterPositions()), port.policy());
        }
        /*
         * Routing identity: what the route plan depends on. Packet size and the
         * partial-packet flag are allocation inputs, read live from the Port at
         * settlement. Dynamic-tier generators (kinetic, steam, ...) change packet
         * size almost every tick. Including it here rebuilt the global routing
         * view and discarded every in-progress plan each tick, so large networks
         * never finished a plan and stopped charging. Packet count still sizes
         * the window's effect bound, so it stays part of the identity.
         */
        boolean matches(Port port) {
            return port != null && tile == port.tile() && position.equals(port.position())
                && inputs == port.inputs() && outputs == port.outputs() && (emitters == port.emitterPositions() || emitters.equals(port.emitterPositions()))
                && packets.packetCount() == port.packets();
        }
    }

    /**
     * One start point of a native route search: the block in front of one open
     * output face of one emitter of a source.
     * {@code source}: source index in the window. {@code output}: face ordinal.
     * {@code position}: the block in front of the face. {@code component}: its
     * conductor component, or -1 when it is not a usable conductor.
     * {@code emitter}: the entry key {@code 7 * source + slot} (see {@code domains}).
     */
    record NativeOrigin(int source, int output, ConductorRegistry.Position position, int component, long emitter) { }

    /**
     * The routing identities of all sources and all sinks of a grid, for one
     * conductor snapshot and one routing generation. {@code contacts} indexes
     * which sinks touch which conductor and component. Plans of the same
     * generation share this view, so a new window does not rebuild the index.
     */
    record RoutingView(ConductorRegistry.Snapshot graph, List<RouteEndpoint> sources,
            List<RouteEndpoint> sinks, ReceiverContacts contacts, long portsGeneration) {
        /** O(1) check: same snapshot object and same generation. */
        boolean isCurrent(ConductorRegistry.Snapshot snapshot, long generation) {
            return graph == snapshot && portsGeneration == generation;
        }
        /** O(ports) check: same snapshot and the same routing identity for each list element. */
        boolean matches(ConductorRegistry.Snapshot snapshot, List<Port> sourcePorts, List<Port> sinkPorts) {
            return graph == snapshot && sameEndpoints(sourcePorts, sinkPorts);
        }
        /** 0.1.11.0: O(ports) check of the routing identities alone. */
        boolean sameEndpoints(List<Port> sourcePorts, List<Port> sinkPorts) {
            return NativeRoutePlan.sameEndpoints(sources, sourcePorts) && NativeRoutePlan.sameEndpoints(sinks, sinkPorts);
        }
        /**
         * 0.1.11.0 (P-3): the view on a later snapshot: the same endpoint lists (by identity) and generation, the contact
         * index built again (contacts of edited islands change).
         */
        RoutingView rebase(ConductorRegistry.Snapshot snapshot) {
            var contacts = new ReceiverContacts(snapshot, sinks.stream()
                .map(p -> new ReceiverContacts.Endpoint(point(p.position), p.inputs)).toList());
            return new RoutingView(snapshot, sources, sinks, contacts, portsGeneration);
        }
    }

    /**
     * 0.1.11.0 (P-3): the islands that a kept routing result read: the island at each origin position ({@code null}: no
     * conductor there). The result holds on a later snapshot when each position still has the same island. An edit of
     * one of them, or a conductor placed at an empty origin, puts another island there.
     */
    record IslandStamp(ConductorRegistry.Position[] positions, Object[] islands) {
        static IslandStamp of(ConductorRegistry.Snapshot graph, List<NativeOrigin> origins) {
            var positions = new ConductorRegistry.Position[origins.size()];
            var islands = new Object[positions.length];
            for (int i = 0; i < positions.length; i++) { positions[i] = origins.get(i).position(); islands[i] = graph.island(positions[i]); }
            return new IslandStamp(positions, islands);
        }
        boolean holds(ConductorRegistry.Snapshot graph) {
            for (int i = 0; i < positions.length; i++) if (graph.island(positions[i]) != islands[i]) return false;
            return true;
        }
    }

    /**
     * 0.1.11.0 (P-3): the routing caches of a grid, set aside while a scoped settlement (the END pause near an edit or the
     * START catch-up) runs on its own, empty caches. The routing generation of the full settlement is restored too; the
     * scoped settlement's plans are dropped. A full settlement plan with origins left is dropped as before (a scoped
     * settlement used to start a new generation).
     */
    static final class RoutingCaches {
        RoutingView view; long generation; NativeRoutePlan nativePlan;
        HashMap<Long, NativeRoutePlan> planCache; HashMap<Integer, Integer> planCacheCounts;
        List<RouteEndpoint> planCacheSources; long planCacheGeneration, planCacheCells, planCacheVertices;
        HashMap<Integer, long[]> idleRuns; ConductorRegistry.Snapshot idleSnapshot; long idleGeneration; int idleSources;
        ArrayList<IslandStamp> idleStamps;
        it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Boolean> relayFeeds; Object relayFeedsView;
        PortTable portTable;
        ClearingTable clearing;

        static RoutingCaches setAside(WorldGrid grid) {
            var saved = new RoutingCaches();
            saved.view = grid.routingView; saved.generation = grid.portsGeneration; saved.nativePlan = grid.nativePlan;
            saved.planCache = grid.planCache; saved.planCacheCounts = grid.planCacheCounts; saved.planCacheSources = grid.planCacheSources;
            saved.planCacheGeneration = grid.planCacheGeneration; saved.planCacheCells = grid.planCacheCells; saved.planCacheVertices = grid.planCacheVertices;
            saved.idleRuns = grid.idleRuns; saved.idleSnapshot = grid.idleSnapshot; saved.idleGeneration = grid.idleGeneration;
            saved.idleSources = grid.idleSources; saved.idleStamps = grid.idleStamps;
            saved.relayFeeds = grid.relayFeeds; saved.relayFeedsView = grid.relayFeedsView;
            saved.portTable = grid.portTable; grid.portTable = new PortTable();
            saved.clearing = grid.clearing; grid.clearing = null;
            grid.routingView = null; grid.nativePlan = null;
            grid.planCache = new LinkedHashMap<>(); grid.planCacheCounts = new HashMap<>(); grid.planCacheSources = null;
            grid.planCacheGeneration = -1; grid.planCacheCells = 0; grid.planCacheVertices = 0;
            grid.idleRuns = new HashMap<>(); grid.idleSnapshot = null; grid.idleGeneration = Long.MIN_VALUE; grid.idleSources = -1;
            grid.idleStamps = new ArrayList<>();
            grid.relayFeeds = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>(); grid.relayFeedsView = null;
            return saved;
        }

        void restore(WorldGrid grid) {
            grid.routingView = view; grid.portsGeneration = generation;
            grid.nativePlan = nativePlan != null && nativePlan.originIndex < nativePlan.origins.size() ? null : nativePlan;
            grid.planCache = planCache; grid.planCacheCounts = planCacheCounts; grid.planCacheSources = planCacheSources;
            grid.planCacheGeneration = planCacheGeneration; grid.planCacheCells = planCacheCells; grid.planCacheVertices = planCacheVertices;
            grid.idleRuns = idleRuns; grid.idleSnapshot = idleSnapshot; grid.idleGeneration = idleGeneration;
            grid.idleSources = idleSources; grid.idleStamps = idleStamps;
            grid.relayFeeds = relayFeeds; grid.relayFeedsView = relayFeedsView;
            grid.portTable = portTable;
            grid.clearing = clearing;
        }
    }

    /** 0.1.10.8: the plan cache key of a window: first source, first receiver. */
    static long planKey(int firstSource, int firstReceiver) {
        return ((long) firstSource << 32) | (firstReceiver & 0xFFFF_FFFFL);
    }

    /**
     * True when the plan cache of {@code grid} belongs to the current routing view lists and generation. 0.1.11.0 (P-3):
     * not to one snapshot and endpoint edit count; each plan is checked against its islands ({@link NativeRoutePlan#rebase}).
     */
    static boolean planCacheCurrent(WorldGrid grid) {
        var view = grid.routingView;
        return view != null && grid.planCacheSources == view.sources && grid.planCacheGeneration == grid.portsGeneration;
    }

    static void clearPlanCache(WorldGrid grid) {
        grid.planCache.clear(); grid.planCacheCounts.clear();
        grid.planCacheCells = 0; grid.planCacheVertices = 0;
        grid.planCacheSources = null; grid.planCacheGeneration = -1;
    }

    /**
     * 0.1.11.0 (P-3): after a snapshot change, drops the cached plans whose islands an edit ended (they would hold their
     * keys and the cache room until looked up), and counts the reachable sinks of the remaining plans again.
     */
    static void prunePlanCache(WorldGrid grid, ConductorRegistry.Snapshot snapshot) {
        if (grid.planCache.isEmpty()) return;
        var plans = grid.planCache.values().iterator();
        boolean dropped = false;
        while (plans.hasNext()) {
            var plan = plans.next();
            if (plan.stamp.holds(snapshot)) continue;
            plans.remove(); dropped = true;
            grid.planCacheCells -= plan.cachedCells; grid.planCacheVertices -= plan.routeVertices;
        }
        if (!dropped) return;
        grid.planCacheCounts.clear();
        for (var plan : grid.planCache.values()) grid.planCacheCounts.put(plan.firstSource, plan.receiverCount);
    }

    /**
     * 0.1.10.8: ends the use of {@code plan} as the grid's plan in progress and keeps it in the plan
     * cache when it belongs to the live epoch and the cache has room. A full cache keeps its plans
     * (a cycle of more windows than the cache holds still reuses the cached ones). 0.1.11.0: except the
     * plans that no settlement used in this or the last tick: the source and receiver cursors moved on
     * from their windows. Until 0.1.10.44 such plans kept the room until an edit (a new generation)
     * emptied the cache: on a 4k comb 7.6 windows were built and 0.4 taken from the cache per tick, and
     * the island edits of 0.1.11.0, which keep the cache, made it worse (39 windows built per tick).
     */
    static void releasePlan(WorldGrid grid, NativeRoutePlan plan) {
        grid.nativePlan = null;
        var view = grid.routingView;
        if (view == null || plan.allSources != view.sources || plan.allSinks != view.sinks
                || plan.portsGeneration != grid.portsGeneration || !view.isCurrent(plan.graph, grid.portsGeneration)
                || !grid.conductors.isCurrent(plan.graph) || plan.sizing != grid.sizing) return;
        if (!planCacheCurrent(grid)) {
            clearPlanCache(grid);
            grid.planCacheSources = view.sources; grid.planCacheGeneration = grid.portsGeneration;
        }
        long key = planKey(plan.firstSource, plan.firstReceiver);
        if (grid.planCache.containsKey(key)) return;
        long now = grid.sampleTick;
        for (var eldest = grid.planCache.values().iterator(); eldest.hasNext() && (grid.planCache.size() >= PLAN_CACHE_PLANS
                || grid.planCacheCells + plan.arrayCells > PLAN_CACHE_CELLS
                || grid.planCacheVertices + plan.routeVertices > PLAN_CACHE_ROUTE_VERTICES); ) {
            var old = eldest.next();
            if (old.cachedAt >= now - 1) break;
            eldest.remove();
            grid.planCacheCells -= old.cachedCells; grid.planCacheVertices -= old.routeVertices;
            if (grid.planCache.values().stream().noneMatch(other -> other.firstSource == old.firstSource))
                grid.planCacheCounts.remove(old.firstSource);
        }
        if (grid.planCache.size() >= PLAN_CACHE_PLANS
                || grid.planCacheCells + plan.arrayCells > PLAN_CACHE_CELLS
                || grid.planCacheVertices + plan.routeVertices > PLAN_CACHE_ROUTE_VERTICES) return;
        plan.cachedCells = plan.arrayCells; plan.cachedAt = now;
        grid.planCache.put(key, plan);
        grid.planCacheCounts.put(plan.firstSource, plan.receiverCount);
        grid.planCacheCells += plan.cachedCells; grid.planCacheVertices += plan.routeVertices;
    }

    /**
     * Per-tick limits for route building and path visits of one grid.
     * Each {@code reserve} or {@code consume} method either takes the full
     * amount and returns {@code true}, or takes nothing and returns
     * {@code false}. The remaining values never go below 0.
     */
    static final class RouteBuildBudget {
        /** The tick of the current allowance. {@code Long.MIN_VALUE} means never reset. */
        private long tick = Long.MIN_VALUE;
        /** Route records left in this tick. Range {@code [0, MAX_ROUTE_RECORDS_PER_TICK]}. */
        private int records;
        /** Route array cells left in this tick. Range {@code [0, MAX_ROUTE_ARRAY_CELLS_PER_TICK]}. */
        private long arrayCells;
        /** Native path visits left in this tick (0.1.11.1: the FE export and import kinds went with their passes). */
        private long pathVisits;
        /** Refills all limits when {@code now} is a new tick. A second call in the same tick has no effect. */
        void reset(long now) {
            if (tick == now) return;
            tick = now; records = MAX_ROUTE_RECORDS_PER_TICK; arrayCells = MAX_ROUTE_ARRAY_CELLS_PER_TICK;
            pathVisits = MAX_NATIVE_PATH_VISITS_PER_TICK;
        }
        /** Takes one record and {@code cells} array cells, or nothing. */
        boolean consumeRecord(int cells) {
            if (records == 0 || !reserveArrays(cells)) return false;
            records--; return true;
        }
        /** Takes {@code cells} array cells, or nothing. A negative value is refused. */
        boolean reserveArrays(long cells) {
            if (cells < 0 || arrayCells < cells) return false;
            arrayCells -= cells; return true;
        }
        /** Takes {@code visits} path visits, or nothing. */
        boolean reserveVisits(long visits) {
            if (visits < 0 || visits > pathVisits) return false;
            pathVisits -= visits; return true;
        }
    }
}
