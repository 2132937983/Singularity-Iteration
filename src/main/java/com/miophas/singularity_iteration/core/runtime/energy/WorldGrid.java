// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.ForeignExchange.FOREIGN_CANDIDATE_LIMIT;
import static com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.CONDUCTOR_LIMIT;
import static com.miophas.singularity_iteration.core.runtime.energy.Settlement.CUT_WINDOW;
import static com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.ENDPOINT_LIMIT;
import static com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.LOG;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;
import static com.miophas.singularity_iteration.core.runtime.energy.SupplyProbes.DROPPED_KEPT;

import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.api.energy.IEnergyConductiveEndpoint;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyTile;
import com.miophas.singularity_iteration.core.api.energy.grid.NodeStats;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.ForeignExchange.ForeignContact;
import com.miophas.singularity_iteration.core.runtime.energy.GridSamples.PendingWire;
import com.miophas.singularity_iteration.core.runtime.energy.OverloadEffects.ShockRoute;
import com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.ConductorFact;
import com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.IslandFacts;
import com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.PathProfile;
import com.miophas.singularity_iteration.core.runtime.energy.PortFacts.PortSkeleton;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.IslandStamp;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteBuildBudget;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteEndpoint;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RoutingView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.BoundedContactIndex;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DeferredEntries;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import com.miophas.singularity_iteration.core.runtime.energy.grid.FECompatTile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyTimings;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FlowField;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ShockAccumulator;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * All energy state of one dimension. The engine creates one grid per
 * {@link ServerLevel} and closes it when the level unloads or the server
 * stops. A grid can contain many separate circuits. Only the server thread
 * reads or writes a grid.
 *
 * <p><b>Two layers.</b> {@code entries} holds the observed entries. They are
 * not visible to routing yet. {@link #apply} publishes changes into the
 * routing indexes ({@code conductors}, {@code machines}
 * and the side maps). Only published data affects a transfer.
 *
 * <p><b>Generation counters.</b>
 * <ul>
 *   <li>{@code endpointEdits}: increments when {@code apply} publishes a
 *       change or an effect removes an endpoint. Cached port lists are then
 *       stale.</li>
 *   <li>{@code balanceWrites}: increments on each native balance write.
 *       Cached quotes are then stale.</li>
 *   <li>{@code portsGeneration}: increments when the routing identity of the
 *       source or sink lists changes. Plans of an older generation are
 *       discarded.</li>
 * </ul>
 * <p>The counters only increase. A cache stores the value it was built from,
 * and compares it with the live value.
 */
final class WorldGrid implements AutoCloseable {
    /** Observed entries per position, published one frame later. Bounded to 104,096 entries. */
    final DeferredEntries<BlockPos, Element> entries = new DeferredEntries<>(104_096, 65_536);
    // Retain small independent networks without a 32-source cyclic scan miss.
    // Route arrays remain bounded by the previous 32 x 100,000-node maximum.
    final ConductorRegistry conductors = new ConductorRegistry(CONDUCTOR_LIMIT, 4096, 3_200_000);
    // Search admission of the native pass: <=200k component vertices per world tick, including START/END. 0.1.11.1:
    // the FE export and import searches (100k each) went with their passes; foreign blocks are native ports now.
    final ConductorRegistry.SearchBudget nativeSearch = new ConductorRegistry.SearchBudget(200_000);
    /** Route build limits of this grid for the current tick. */
    final RouteBuildBudget routeBudget = new RouteBuildBudget();
    /** 0.1.11.23: settlement passes stopped by the time cap (diagnostics). */
    long timeCapped;
    /** 0.1.11.280: settlement passes that ran all 128 windows and stopped there, and the windows run in all (diagnostics). */
    long batchLimited, batchesRun;
    /**
     * 0.1.11.282: the divisor of the path-visit budget that windows are sized by (1, or more after a round that did not
     * fit a fresh tick), the plan count when it last grew, and how often it grew (diagnostics).
     */
    int windowShrink = 1;
    long windowShrinkAt, windowShrinks;
    /** The native plan in progress, or {@code null}. A plan with origins left resumes on the next tick. */
    NativeRoutePlan nativePlan;
    /**
     * 0.1.10.8: released plans of a multi-window cycle, by first source and first receiver
     * ({@link Routing#planKey}). A plan is a function of the routing view and generation, the islands
     * at its origins (0.1.11.0; until 0.1.10.44 the snapshot and the endpoint edits), its first
     * source and its first receiver. So a plan of the same epoch and key whose islands are
     * unchanged is the plan that the constructor would build again. The cache belongs to one
     * epoch ({@code planCacheSources}, {@code planCacheGeneration}) and is emptied when the epoch
     * changes; a snapshot change drops only the plans of edited islands ({@link Routing#prunePlanCache}).
     * 0.1.11.0: in the order of their return to the cache (a plan taken out and returned goes to the end), so the
     * first plan is the one unused longest ({@link Routing#releasePlan}).
     */
    HashMap<Long, NativeRoutePlan> planCache = new LinkedHashMap<>();
    /** Reachable sink count per first source of the cached plans. It is the same for every plan of one source in one epoch. */
    HashMap<Integer, Integer> planCacheCounts = new HashMap<>();
    /** The epoch of {@code planCache}: the source list of the routing view (by identity) and the generation. */
    List<RouteEndpoint> planCacheSources;
    long planCacheGeneration = -1;
    /** Route array cells and route search weights held by {@code planCache}. */
    long planCacheCells, planCacheVertices;
    /**
     * 0.1.10.10 (E12): per endpoint, the parts of its port that change only with its block state or
     * with an endpoint edit (block type, conductor faces, emission positions), for
     * {@code skeletonEdits}. Live parts (balance, faces a machine opens, output switch, remote
     * switch, packet policy) are read every tick. 0.1.11.438: in the order of {@code machineList}.
     */
    PortSkeleton[] skeletons = {};
    long skeletonEdits = -1;
    /** 0.1.11.399: the ports of the last settlement and their indexes. */
    PortTable portTable = new PortTable();
    /** 0.1.10.10 (E12): the endpoint list that {@code ports} walks, for {@code machinesRevision}. */
    List<Map.Entry<BlockPos, BlockEntity>> machineList;
    long machineListRevision = -1, machinesRevision;
    /**
     * 0.1.11.438: a port was not what the world has at its place: the next reading of the ports compares every block entity
     * with its chunk (it did so every tick; a removed or replaced block entity says so itself).
     */
    boolean doubt;
    /** Routing identities of all sources and sinks for {@code portsGeneration}, or {@code null}. */
    RoutingView routingView;
    /**
     * Routing generation. It only increases. See the class comment. 0.1.11.0: it follows the routing identities of the
     * endpoints only; a new snapshot with the same endpoints rebases the view ({@link RoutingView#rebase}).
     */
    long portsGeneration;
    /** Diagnostics counters. See {@link RoutingMetrics}. */
    long plansBuilt, plansResumed, budgetYields;
    /** Bumped whenever the endpoint/conductor sets change. Cached port lists must then be rebuilt. */
    long endpointEdits;
    /**
     * Index of the first source of the next native window. Any {@code int}
     * value is allowed in storage. The code applies {@code floorMod} with the
     * source count before use.
     */
    int nativeCursor;
    /**
     * Per first source of a window: the index of the first sink of the next
     * window. The plan constructor applies {@code floorMod} with the reachable
     * sink count before use.
     */
    final Map<BlockPos, Integer> receiverCursors = new HashMap<>();
    /**
     * Published endpoints by position, in publication order. At most
     * {@link IndependentSiEnergy#ENDPOINT_LIMIT} entries. A dual tile ({@link IEnergyConductiveEndpoint})
     * is a conductor and an endpoint at the same time.
     */
    final Map<BlockPos, BlockEntity> machines = new LinkedHashMap<>();
    /** Number of endpoints and registrations that the limit refused. Used to throttle the warning log. */
    long endpointLimitDrops, registrationLimitDrops;
    /** 0.1.11.32 (cable audit E-1): conductors over the conductor bound, and the entry drops already warned about. */
    long conductorLimitDrops, entryDropsWarned;
    /** Published routing signature per transformer. A transformer with another live signature is not used. */
    final Map<BlockPos, Integer> transformerRouting = new HashMap<>();
    /** Published transformers, for the mode refresh in {@code beforeLevel}. */
    final Map<BlockPos, IndependentTransformerBlockEntity> transformers = new LinkedHashMap<>();
    /** Published special cables (switching and detector cables). */
    final Map<BlockPos, IndependentSpecialCableBlockEntity> specialCables = new LinkedHashMap<>();
    /** 0.1.10.22 (G7): nanoseconds spent on the windows that start at each source position (cumulative). */
    final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap settleNanos = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();
    /** Special cable state: last observed value and last published value per position. */
    final Map<BlockPos, Element> specialObserved = new HashMap<>(), specialPublished = new HashMap<>();
    /** Special cable changes per publication frame. {@code observeSpecial} throws when more than 4 frames are pending. */
    final NavigableMap<Long, Map<BlockPos, Element>> specialPending = new TreeMap<>();
    /**
     * Per generator: the conductors that touched it when it was published.
     * {@code NativeRoutePlan.origins} uses this to keep two original contacts
     * as separate route entries.
     */
    final Map<BlockPos, Set<BlockPos>> initialGeneratorContacts = new HashMap<>();
    /**
     * Number of published conductors per chunk ({@link ChunkPos#asLong} key). No zero values are kept.
     * 0.1.10.44 (P-7): fastutil (mixed hash). {@code Long.hashCode} of a chunk key is {@code x ^ z}: the chunks of an
     * 8 x 8 area fell into 8 buckets.
     */
    final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap conductorChunks = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
    /** 0.1.11.23: the chunks of the endpoints, foreign ports, registrations and special cables; built at most once a tick. */
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet endpointChunks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    private long endpointChunksKey = Long.MIN_VALUE;
    /** Chunks that have ever had any grid entry, special cable, registration, foreign contact or catch-up position. */
    final it.unimi.dsi.fastutil.longs.LongOpenHashSet knownChunks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    void markChunk(BlockPos at) { knownChunks.add(ChunkPos.asLong(at)); }

    /** Rebuilt when the endpoints change (their revision, the edit count or the sizes of the other maps). */
    it.unimi.dsi.fastutil.longs.LongOpenHashSet endpointChunks(long tick) {
        long key = machinesRevision * 31 + endpointEdits;
        key = key * 31 + foreignPorts.size(); key = key * 31 + registered.size(); key = key * 31 + specialCables.size();
        if (key != endpointChunksKey) {
            endpointChunksKey = key;
            endpointChunks.clear();
            for (var at : machines.keySet()) endpointChunks.add(ChunkPos.asLong(at));
            for (var at : foreignPorts.keySet()) endpointChunks.add(ChunkPos.asLong(at));
            for (var at : registered.keySet()) endpointChunks.add(ChunkPos.asLong(at));
            for (var at : specialCables.keySet()) endpointChunks.add(ChunkPos.asLong(at));
        }
        return endpointChunks;
    }
    /** Block type of each published conductor. Effects use it to find limits. */
    final Map<BlockPos, ResourceLocation> conductorTypes = new HashMap<>();
    /** Block entity of each published conductor. */
    final Map<BlockPos, BlockEntity> conductorOwners = new HashMap<>();
    /** Tiles registered through {@link EnergyNetGlobal#addTile}. At most {@link IndependentSiEnergy#ENDPOINT_LIMIT} entries. */
    final Map<BlockPos, IEnergyTile> registered = new LinkedHashMap<>();
    /**
     * {@code catchUpEndpoints}: endpoints that an END paused. The next START
     * settles them. {@code effectEndpoints}: endpoints near a world effect.
     * They pause at the END of the effect pause frame.
     */
    final Set<BlockPos> catchUpEndpoints = new HashSet<>(), effectEndpoints = new HashSet<>();
    /** Settlement durations. */
    final EnergyTimings timings = new EnergyTimings();
    /**
     * The scope of a scoped settlement. {@code null} means no limit. Only
     * {@code settleScoped} sets these fields, and it always resets them to
     * {@code null} in a {@code finally} block.
     */
    Set<BlockPos> includedEndpoints, excludedEndpoints;
    /** Shock damage collected in one settlement. It is applied and cleared at the end of the settlement. */
    final ShockAccumulator<ShockRoute, LivingEntity> shocks =
        new ShockAccumulator<>();
    /** Known foreign FE contacts. At most 4096 entries. */
    final BoundedContactIndex<ForeignContact, FECompatTile> foreign = new BoundedContactIndex<>(4096);
    /**
     * 0.1.11.1: the foreign blocks of {@code foreign} as ports of the native pass, by block, in contact order. Built
     * again when the contact snapshot changes ({@code foreignSource}); a block with a new block entity gets a new
     * endpoint.
     */
    final LinkedHashMap<BlockPos, ForeignEndpoint> foreignPorts = new LinkedHashMap<>();
    List<Map.Entry<ForeignContact, FECompatTile>> foreignSource;
    /**
     * 0.1.10.39: neighbours probed without an energy capability, and the tick to probe them again (every 10 s; a change of
     * the grid probes everything at once). Air and plain blocks were probed again every round.
     */
    final HashMap<ForeignContact, Long> foreignMisses = new HashMap<>();
    /** The tick of the last foreign contact maintenance. Maintenance runs once per tick. */
    long foreignMaintenanceTick = Long.MIN_VALUE;
    /** True during foreign discovery. It stops a callback from starting a second discovery. */
    boolean discoveringForeign;
    /** Foreign contacts whose query threw in {@code queryTick}. At most 4096 entries. */
    final Set<ForeignContact> failedQueries = new HashSet<>();
    /** The tick that {@code failedQueries} belongs to. */
    long queryTick = Long.MIN_VALUE;
    /** 0.1.11.438: what each endpoint took and gave ({@link PortTally}), by {@link BlockPos#asLong()}. */
    final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<PortTally> tallies = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    /** Rises when {@code sampleTick} changes: the tallies of an earlier value are empty. */
    long tallyFrame;
    /** The endpoint edits may have removed blocks: drops the tallies of the positions without an endpoint. */
    void pruneTallies() {
        if (tallies.size() <= 64 + 2 * (machines.size() + foreignPorts.size())) return;
        var used = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(machines.size() + foreignPorts.size());
        for (var at : machines.keySet()) used.add(at.asLong());
        for (var at : foreignPorts.keySet()) used.add(at.asLong());
        tallies.keySet().retainAll(used);
    }
    /**
     * Meter samples of the conductors in {@code sampleTick}: EU through, and the highest
     * voltage per position. The values for a node are sums over the tick.
     */
    final Map<BlockPos, NodeStats> samples = new HashMap<>();
    /**
     * 0.1.10.7: the wires of the deliveries of {@code sampleTick} that are not yet in {@code samples}, in the order they were
     * taken. A meter that reads a conductor adds them ({@link GridSamples#read}). Most ticks nobody does, so the per-wire
     * work of a delivery is never done.
     */
    final ArrayList<PendingWire> pendingWires = new ArrayList<>();
    /** 0.1.11.474: who sends into which run, for {@link GridSurvey}; made when somebody asks. */
    GridSurvey.Lines lines;
    /** 0.1.11.472: which runs are settled as a whole, for the routing view, and what went through them in {@code sampleTick}. */
    ClearingTable clearing;
    final ArrayList<GridClearing.RunFlow> islandFlows = new ArrayList<>();
    /** 0.1.11.478: which way the energy goes through the cables that somebody looks at ({@link GridView}). */
    final FlowField flows = new FlowField();
    /** 0.1.11.487: the state of the runs that somebody looks at, by the run; it goes when its run goes. A second watcher costs no second reading. */
    final Map<Object, GridView.Known> lineViews = new java.util.WeakHashMap<>();
    /**
     * 0.1.10.7: effect profiles of the delivery paths ({@link PathProfile}). 0.1.11.0 (P-3): a new snapshot
     * ({@code profileSnapshot}) drops only the profiles of islands that an edit ended (until 0.1.10.44: all).
     */
    ConductorRegistry.Snapshot profileSnapshot;
    final HashMap<Object, PathProfile> pathProfiles = new HashMap<>();
    /** 0.1.11.282: wire positions held by {@code pathProfiles}, profiles built, and profiles built but not kept since the last reset. */
    long profiledPositions, profilesBuilt, profilesNotKept;
    /** 0.1.11.283: the {@link IslandFacts} of each cable island (by identity), kept like the conductor facts. */
    final HashMap<Object, IslandFacts> islandFacts = new HashMap<>();
    /** 0.1.11.283: deliveries that needed no path profile because their whole island was quiet for them. */
    long quietIslandDeliveries;
    /**
     * 0.1.11.285: rises when an island turns out quiet ({@link IslandFacts}); plans sized before (for deliveries that
     * visit their paths) are not taken from or kept in the plan cache, so the next plans take the larger windows.
     */
    int sizing;
    /** 0.1.11.284: the last tick whose settlement stopped early ({@link IndependentSiEnergy#cutShort}), how many did, and when (by tick modulo the window). */
    long cutAt = Long.MIN_VALUE, cutTicks;
    final long[] cutRing = new long[CUT_WINDOW];
    { Arrays.fill(cutRing, Long.MIN_VALUE); }
    /**
     * 0.1.10.44 (P-2): what a profile reads of each conductor ({@link ConductorFact}): per component (by identity), an
     * array by the conductor's index in the component. 0.1.11.0: kept while the island is current.
     */
    final IdentityHashMap<Object, ConductorFact[]> conductorFacts = new IdentityHashMap<>();
    /**
     * 0.1.10.7: idle native passes (no source has an allowance): start cursor to {end cursor,
     * plans built}, valid for one routing generation and source count, and (0.1.11.0) while the islands of the
     * plans it built are unchanged ({@code idleStamps}; until 0.1.10.44 one snapshot and endpoint edit count).
     */
    HashMap<Integer, long[]> idleRuns = new HashMap<>();
    ConductorRegistry.Snapshot idleSnapshot;
    long idleGeneration = Long.MIN_VALUE;
    int idleSources = -1;
    ArrayList<IslandStamp> idleStamps = new ArrayList<>();
    // 0.1.10.16 (E-3): the per-tick lookup tables below are keyed by BlockPos.asLong() (fastutil, no
    // entry object per put). The engine only reads, merges and clears them, never iterates them.
    /** 0.1.11.277: the sinks someone reads the supply of ({@link SupplyProbe}). */
    final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<SupplyProbe> probes = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    /** 0.1.11.277: endpoints left out over {@link IndependentSiEnergy#ENDPOINT_LIMIT} (at most {@code DROPPED_KEPT} kept, for the readout). */
    final it.unimi.dsi.fastutil.longs.LongOpenHashSet droppedEndpoints = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    /** 0.1.10.12: storage blocks whose output reaches a receiver, for one routing view ({@code relayFeedsView}). */
    it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Boolean> relayFeeds = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    Object relayFeedsView;
    /** 0.1.11.399: the cable run that a storage block or a bank both gives to and takes from ({@link FairInputs#bus}), for one routing view. */
    IdentityHashMap<Object, Integer> buses = new IdentityHashMap<>();
    Object busView;
    /** 0.1.11.455: the dispatch orders that terminals of this level set for their networks. */
    final DispatchRules dispatchRules = new DispatchRules();
    /** Anchor positions for foreign discovery: conductors, then endpoints. */
    List<BlockPos> scanAnchors = List.of();
    /** Positions whose balances the latest native commit wrote (its window's ports). */
    final it.unimi.dsi.fastutil.longs.LongOpenHashSet lastCommitted = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    /** Bumped on every native balance write (commit or demand acquisition). It drives the quote refresh. */
    long balanceWrites;
    /**
     * Round-robin cursor of the next discovery anchor. Each use applies
     * {@code floorMod} first, and each advance wraps to 0 at the end. The
     * stored value is therefore in {@code [0, size)} after each advance.
     */
    int scanCursor;
    /** True when {@code scanAnchors} must be rebuilt and a full pass run (a new grid, or too many changes to queue). */
    boolean scanDirty = true;
    /**
     * 0.1.11.0: true when {@code scanAnchors} must be rebuilt for the sweep (an anchor was added or removed). Until
     * 0.1.10.44 such an edit set {@code scanDirty}: every anchor of the level was probed again (a 4k grid: 32 ticks of
     * 128 anchors) and the misses were forgotten, also for an edit far from the grid.
     */
    boolean sweepDirty;
    /**
     * 0.1.10.44 (P-5): anchors left in the full discovery pass that follows a rebuild of {@code scanAnchors}. At 0 only
     * the slow sweep runs ({@link ForeignExchange#FOREIGN_SWEEP_ANCHORS} anchors per tick); block changes next to the grid are probed
     * through {@code foreignCandidates}.
     */
    int scanPassLeft;
    /** 0.1.10.44 (P-5): chunks of the anchors and of their neighbours ({@link ChunkPos#asLong}), built with {@code scanAnchors}. */
    final it.unimi.dsi.fastutil.longs.LongOpenHashSet anchorChunks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    /** 0.1.10.44 (P-5): positions ({@link BlockPos#asLong}) whose block changed in {@code anchorChunks}, in order, to probe. */
    final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet foreignCandidates = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();

    /**
     * 0.1.10.44 (P-5): queues a changed position that touches an anchor for the next discovery batch (nothing to do
     * while a full pass is pending).
     */
    void foreignCandidate(BlockPos at) {
        if (scanDirty || closed || !anchorChunks.contains(ChunkPos.asLong(at))) return;
        var next = new BlockPos.MutableBlockPos();
        boolean touches = false;
        for (var side : Direction.values()) {
            next.setWithOffset(at, side);
            if (machines.containsKey(next) || conductorOwners.containsKey(next)) { touches = true; break; }
        }
        if (!touches) return;
        if (foreignCandidates.size() >= FOREIGN_CANDIDATE_LIMIT) { foreignCandidates.clear(); scanDirty = true; return; }
        foreignCandidates.add(at.asLong());
    }

    /**
     * 0.1.11.0: an anchor came ({@code added}) or went at {@code at}. The sweep list is built again at the next batch; the
     * six neighbours of a new anchor are probed then (a contact can only appear beside it). A removed anchor's contacts
     * fail their route check before any transfer, as before. More changes than the candidate queue holds (a chunk
     * load) start one full pass, as every anchor edit did until 0.1.10.44.
     */
    void anchorChanged(BlockPos at, boolean added) {
        if (scanDirty || closed) return;
        sweepDirty = true;
        if (!added) return;
        if (foreignCandidates.size() + 6 > FOREIGN_CANDIDATE_LIMIT) { foreignCandidates.clear(); scanDirty = true; return; }
        addAnchorChunks(anchorChunks, at);
        for (var side : Direction.values()) foreignCandidates.add(at.relative(side).asLong());
    }

    /** 0.1.10.44 (P-5): the chunk of {@code anchor} and the chunks of its neighbours across a chunk border. */
    static void addAnchorChunks(it.unimi.dsi.fastutil.longs.LongOpenHashSet chunks, BlockPos anchor) {
        chunks.add(ChunkPos.asLong(anchor));
        int x = anchor.getX() & 15, z = anchor.getZ() & 15;
        if (x == 0) chunks.add(ChunkPos.asLong((anchor.getX() >> 4) - 1, anchor.getZ() >> 4));
        if (x == 15) chunks.add(ChunkPos.asLong((anchor.getX() >> 4) + 1, anchor.getZ() >> 4));
        if (z == 0) chunks.add(ChunkPos.asLong(anchor.getX() >> 4, (anchor.getZ() >> 4) - 1));
        if (z == 15) chunks.add(ChunkPos.asLong(anchor.getX() >> 4, (anchor.getZ() >> 4) + 1));
    }
    // Chunk availability is queried by native settlement and both FE
    // directions in the same server tick.  Re-evaluating every registered
    // conductor for each pass was a hot O(chunks * passes) path.  The
    // topology observer revokes this value when a chunk is removed. Normal
    // ticket changes are consequently observed on the next tick at the
    // latest. All transaction leases still recheck isCurrent().
    long accessibilityTick = Long.MIN_VALUE;
    /** 0.1.11.32 (E-3): conductor chunks cut by availability: the tick since which they are available again, or MAX_VALUE. */
    final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap cutChunks = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();
    /** The topology readiness revision of the cached accessibility result. */
    long accessibilityRevision = Long.MIN_VALUE;
    /** The cached accessibility result. Valid only for {@code accessibilityTick} and {@code accessibilityRevision}. */
    boolean accessibilityResult;
    /**
     * The server tick of {@code samples} and {@code tallies}. {@code Long.MIN_VALUE} means "never sampled".
     * Do not subtract from it without a sentinel test.
     */
    long sampleTick = Long.MIN_VALUE;
    /** True when {@code catchUpEndpoints} has entries for the next START. */
    boolean catchUp;
    /**
     * 0.1.11.0 (C-1): the server tick of the END that paused {@code catchUpEndpoints}. The START catch-up of the next
     * tick settles them within the per-tick budgets of that tick ({@code settleScoped}).
     */
    long catchUpFrame = Long.MIN_VALUE;
    /** True after {@link #close()}. */
    boolean closed;
    /** The frame whose END pauses {@code effectEndpoints}, or -1 for none. */
    long effectPauseFrame = -1;
    /**
     * Queues one special cable observation for publication in {@code frame + 1}.
     * An observation equal to the last one is ignored.
     * Unlike ordinary physical add/remove coalescing, measured splitter
     * pulses preserve the observed off/on transitions in consecutive frames.
     *
     * @param value the new entry, or {@code null} when the special cable is gone
     * @throws IllegalStateException when more than 100,000 positions are
     *         observed or more than 4 frames are pending
     */
    void observeSpecial(long frame, BlockPos at, Element value) {
        if (Objects.equals(specialObserved.get(at), value)) return;
        if (value == null) specialObserved.remove(at); else specialObserved.put(at, value);
        if (specialObserved.size() > 100_000 || specialPending.size() > 4)
            throw new IllegalStateException("Special cable queue limit reached");
        specialPending.computeIfAbsent(frame + 1, ignored -> new LinkedHashMap<>()).put(at, value);
    }
    /**
     * Publishes all special cable changes of frames up to {@code frame}.
     * An enabling change is published only when the cable still conducts now.
     *
     * @return the changes to give to {@link #apply}, in frame order
     */
    List<DeferredEntries.Change<BlockPos, Element>> advanceSpecial(long frame) {
        var result = new ArrayList<DeferredEntries.Change<BlockPos, Element>>();
        while (!specialPending.isEmpty() && specialPending.firstKey() <= frame) {
            for (var item : specialPending.pollFirstEntry().getValue().entrySet()) {
                var at = item.getKey(); var before = specialPublished.get(at); var after = item.getValue();
                if (after != null && after.conductorLoss >= 0) {
                    var current = specialObserved.get(at);
                    // A transient enabling pulse which ended before publication
                    // must not create a conducting entry for the START catch-up.
                    if (current == null || current.tile != after.tile || current.conductorLoss < 0) continue;
                }
                if (after == null) specialPublished.remove(at); else specialPublished.put(at, after);
                if (!Objects.equals(before, after)) result.add(new DeferredEntries.Change<>(at, before, after));
            }
        }
        return result;
    }
    /**
     * Removes every observed and published entry whose position matches.
     * It does not change the routing indexes. Give the result to
     * {@link #apply} to remove the entries from routing.
     *
     * @return one removal change per published entry that matched
     */
    List<DeferredEntries.Change<BlockPos, Element>> forget(Predicate<BlockPos> predicate) {
        var result = new ArrayList<>(entries.forgetIf(predicate));
        var iterator = specialPublished.entrySet().iterator();
        while (iterator.hasNext()) {
            var item = iterator.next();
            if (predicate.test(item.getKey())) { result.add(new DeferredEntries.Change<>(item.getKey(), item.getValue(), null)); iterator.remove(); }
        }
        specialObserved.keySet().removeIf(predicate);
        specialPending.values().forEach(batch -> batch.keySet().removeIf(predicate));
        specialPending.values().removeIf(Map::isEmpty);
        return result;
    }
    /**
     * Publishes changes into the routing indexes. This is the only method that
     * adds conductors and endpoints to routing.
     *
     * <p>For each change:
     * <ol>
     *   <li>Fast path: a conductor whose loss, tile, type and routing stay the
     *       same gets only a face update. Its other state is kept.</li>
     *   <li>Otherwise the method removes all state of the old entry, and then
     *       adds the new entry, if there is one.</li>
     *   <li>A new endpoint beyond {@link IndependentSiEnergy#ENDPOINT_LIMIT} is not added. The
     *       method logs a warning and continues.</li>
     *   <li>A new generator records its initial conductor contacts.</li>
     * </ol>
     * <p>Postcondition: {@code endpointEdits} increased when {@code changes}
     * is not empty, and the accessibility cache is invalid.
     */
    void apply(List<DeferredEntries.Change<BlockPos, Element>> changes) {
        if (!changes.isEmpty()) {
            endpointEdits++;
            // A publication can add/remove a conductor after an earlier
            // accessibility pass in this tick. Do not let a later route
            // query reuse the old chunk mask.
            accessibilityTick = Long.MIN_VALUE;
        }
        for (var change : changes) {
            var at = change.key(); long chunk = ChunkPos.asLong(at);
            var before = change.before(); var next = change.after();
            // 0.1.11.0 (P-3): only the facts of the island at the position (until 0.1.10.44: all); the islands that the edit
            // ends are dropped with their profiles at the next snapshot
            if (!conductorFacts.isEmpty() && (wired(before) || wired(next))) {
                var island = conductors.islandAt(point(at));
                if (island != null) conductorFacts.remove(island);
            }
            // Face/routing updates do not change the discovery work set.
            // Restarting here would starve anchors beyond the scan budget.
            boolean wasAnchor = conductorOwners.containsKey(at) || machines.containsKey(at);
            boolean isAnchor = next != null && (next.conductorLoss >= 0
                    || !(next.tile instanceof IndependentSpecialCableBlockEntity));
            if (wasAnchor != isAnchor) anchorChanged(at, isAnchor);
            if (before != null && next != null && before.conductorLoss >= 0
                    && before.conductorLoss == next.conductorLoss && before.tile == next.tile
                    && before.type.equals(next.type) && before.routing == next.routing) {
                conductors.put(point(at), next.conductorLoss, next.faces);
                if (next.tile instanceof IEnergyConductiveEndpoint) {
                    // The fast path only refreshed the conductor index. A dual tile
                    // keeps its endpoint registration and its port.
                    machines.put(at, next.tile); machinesRevision++;
                }
                continue;
            }
            if (change.before() != null && change.before().conductorLoss >= 0) {
                for (Direction side : Direction.values()) {
                    var initial = initialGeneratorContacts.get(at.relative(side));
                    if (initial != null) initial.remove(at);
                }
                conductors.remove(point(at));
                conductorTypes.remove(at);
                conductorOwners.remove(at);
                // A null result removes the key, so the map never holds a zero count.
                if (conductorChunks.addTo(chunk, -1) == 1) conductorChunks.remove(chunk);
            }
            machines.remove(at); machinesRevision++;
            receiverCursors.remove(at);
            transformerRouting.remove(at);
            transformers.remove(at);
            specialCables.remove(at);
            initialGeneratorContacts.remove(at);
            var after = change.after();
            if (after == null) continue;
            if (after.tile instanceof IndependentSpecialCableBlockEntity cable) specialCables.put(at, cable);
            if (after.conductorLoss >= 0) {
                // 0.1.11.32 (cable audit E-1): over the bound a new conductor stays disconnected (as an endpoint over
                // ENDPOINT_LIMIT); it threw before, and the rebuild of the level hit the bound again
                if (!conductors.hasRoomFor(point(at))) {
                    conductorLimitDrops++;
                    if (conductorLimitDrops == 1 || conductorLimitDrops % 1000 == 0)
                        LOG.warn("Conductor limit {} reached on one level; extra cables stay disconnected (drops={})",
                            CONDUCTOR_LIMIT, conductorLimitDrops);
                    continue;
                }
                conductors.put(point(at), after.conductorLoss, after.faces);
                conductorTypes.put(at, after.type);
                conductorOwners.put(at, after.tile);
                conductorChunks.addTo(chunk, 1);
                if (after.tile instanceof IEnergyConductiveEndpoint) {
                    // IC2 dual-node layout: the position carries routes to endpoints
                    // beyond it and still owns a port, so its balance keeps charging.
                    machines.put(at, after.tile); machinesRevision++;
                }
            } else if (!(after.tile instanceof IndependentSpecialCableBlockEntity)) {
                if (machines.size() >= ENDPOINT_LIMIT) {
                    endpointLimitDrops++;
                    if (droppedEndpoints.size() < DROPPED_KEPT) droppedEndpoints.add(at.asLong());
                    if (endpointLimitDrops == 1 || endpointLimitDrops % 1000 == 0)
                        LOG.warn("Endpoint limit {} reached on one level; extra endpoints stay disconnected (drops={})",
                            ENDPOINT_LIMIT, endpointLimitDrops);
                    continue;
                }
                machines.put(at, after.tile); machinesRevision++;
                droppedEndpoints.remove(at.asLong());
                if (after.tile instanceof IndependentTransformerBlockEntity transformer) {
                    transformerRouting.put(at, after.routing); transformers.put(at, transformer);
                }
                if (EnergyNodeRegistry.isGenerator(after.type)) {
                    var initial = new HashSet<BlockPos>();
                    for (Direction side : Direction.values()) {
                        var neighbour = at.relative(side);
                        if (conductors.permitsRegistered(point(neighbour), side.getOpposite().get3DDataValue())) initial.add(neighbour);
                    }
                    initialGeneratorContacts.put(at, initial);
                }
            }
        }
    }
    /** Releases all state of this grid. A second call has no effect. Do not use the grid after this call. */
    @Override public void close() {
        if (closed) return;
        closed = true;
        nativePlan = null; routingView = null; receiverCursors.clear();
        // 0.1.11.1: the staging cells end with the grid (the level is gone)
        for (var endpoint : foreignPorts.values()) endpoint.retired = true;
        foreignPorts.clear(); foreignSource = null;
        planCache.clear(); planCacheCounts.clear(); planCacheSources = null;
        skeletons = new PortSkeleton[0]; machineList = null; portTable = new PortTable();
        catchUpEndpoints.clear(); effectEndpoints.clear(); shocks.clear(); includedEndpoints = null; excludedEndpoints = null;
        registered.clear(); foreign.clear(); failedQueries.clear(); samples.clear(); tallies.clear(); pendingWires.clear(); flows.clear(); lineViews.clear(); islandFlows.clear(); clearing = null; scanAnchors = List.of();
        entries.close(); conductors.close(); machines.clear(); machinesRevision++; transformerRouting.clear(); transformers.clear(); specialCables.clear(); specialObserved.clear(); specialPublished.clear(); specialPending.clear(); initialGeneratorContacts.clear(); conductorChunks.clear(); cutChunks.clear(); conductorTypes.clear(); conductorOwners.clear(); catchUp = false; effectPauseFrame = -1;
    }

    /**
     * One topology entry, as {@code position} observed it.
     * {@code conductorLoss}: milli-EU per block for a conductor ({@code >= 0}),
     * -1 for an endpoint, -2 for a special cable that does not conduct now.
     * {@code routing}: the routing signature of a transformer, else 0.
     * {@code faces}: the face mask. Equality compares {@code tile} by identity,
     * because two different block entities at one position are two entries.
     */
    record Element(ResourceLocation type, long conductorLoss, BlockEntity tile, int routing, int faces) {
        @Override public boolean equals(Object other) {
            return other instanceof Element e && type.equals(e.type) && conductorLoss == e.conductorLoss && tile == e.tile && routing == e.routing && faces == e.faces;
        }
        @Override public int hashCode() { return 31 * type.hashCode() + Long.hashCode(conductorLoss) + System.identityHashCode(tile) + routing + 31 * faces; }
    }

    /** 0.1.10.44 (P-2): true for an element that path profiles read (a conductor or a special cable). */
    static boolean wired(Element element) {
        return element != null && (element.conductorLoss >= 0 || element.tile instanceof IndependentSpecialCableBlockEntity);
    }
}
