// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;


import com.miophas.singularity_iteration.core.runtime.energy.PortTable.RestState;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.NativeWindowKey;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteEndpoint;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RoutingView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyTally;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.PacketAllowance;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ReceiverContacts;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.noAllowance;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.spent;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.windowOffer;
import static com.miophas.singularity_iteration.core.runtime.energy.ForeignExchange.interleave;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.clearPlanCache;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.planCacheCurrent;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.planKey;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.prunePlanCache;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.releasePlan;
import static com.miophas.singularity_iteration.core.runtime.energy.SupplyProbes.closeProbes;

/**
 * 0.1.11.400: moves the energy of one grid for one tick: passes over the sources, windows of sources and receivers, the fair
 * round of a window, the commit, and what follows it (samples, cables, effects). {@link IndependentSiEnergy} says when a
 * settlement runs; its class comment explains the terms and the order of the steps.
 */
final class Settlement {
    private final IndependentSiEnergy engine;

    Settlement(IndependentSiEnergy engine) { this.engine = engine; }

    /** 0.1.11.23: the time cap of one settlement pass, applied from its {@code SETTLE_CAP_AFTER_WINDOWS}-th window on. */
    static final long SETTLE_TIME_CAP_NANOS = 8_000_000L;

    static final int SETTLE_CAP_AFTER_WINDOWS = 8;

    /** 0.1.11.285: the most deliveries a window of proportional line loss is sized for (32 sources x 32 receivers). */
    static final int PROPORTIONAL_WINDOW_DELIVERIES = 1024;

    /**
     * Counters since the engine started. {@code ticks}: server ticks.
     * {@code commits}: successful commits (native and FE). {@code rejected}:
     * commits that a validity check refused, and FE transfers that threw.
     * {@code debited}, {@code credited}, {@code dissipated}: whole EU parts of
     * the exact totals below, or {@link Long#MAX_VALUE} when a total is larger.
     */
    long commits, rejected, debited, credited, dissipated;

    /** Exact EU totals. Invariant: totalDebit == totalCredit + totalLoss after each commit. */
    // 0.1.11.481: two blocks at the largest voltage move more in a few ticks than a long holds. The energy has moved when it is counted,
    // so these are 128 bits wide: an error here came too late to stop anything
    final EnergyTally totalDebit = new EnergyTally(), totalCredit = new EnergyTally(), totalLoss = new EnergyTally();

    /** Effect counters: deliveries, conductor visits, melted conductors, exploded sinks, blocks removed by blasts. */
    long deliveryCount, deliveryWireVisits, fusedWires, destroyedReceivers, blastBlocks;

    /**
     * 0.1.10.7 performance counters (diagnostics only): deliveries whose world effects came from a
     * cached path profile, deliveries that visited their path conductor by conductor, idle native
     * passes answered from the idle memo, and commit validations that reused the check of the same
     * window.
     */
    long pathProfileHits, pathSlowVisits, idleMemoHits, reusedValidations;

    /** 0.1.10.8: native windows taken from the plan cache instead of a new plan. */
    long planCacheHits;

    /** 0.1.10.10: windows ended early because none of their sinks had room (E11). */
    long saturatedWindows;

    /** 0.1.10.20 (G2): fair windows whose allocation was replayed from an earlier tick with equal inputs. */
    long steadyReplays;

    /** 0.1.11.34 (cable audit W5): windows held back because a protective cable opened for an overvoltage before the commit. */
    long protectionHolds;

    /** 0.1.11.399: passes answered at once because the network was at rest. */
    long restingPasses;

    /** 0.1.11.399: windows left because a port no longer was what the plan knew. */
    long staleWindows;

    /** Changes when a window moved energy, or did not for a passing reason (a stale port, a refused commit, an opened breaker). */
    long outcomes() { return commits + rejected + staleWindows + protectionHolds + engine.callbackFailures; }

    /**
     * Runs one full settlement of a grid: foreign discovery, the foreign ports,
     * then the native pass (0.1.11.1: foreign blocks are ports of the native
     * pass; until 0.1.11.0 an FE export and an FE import pass followed it). The
     * current settlement scope ({@code participates}) applies.
     *
     * <p>The numbers of the tick ({@code samples}, {@link PortTally}) are cleared only on the first settlement of a
     * server tick. A START catch-up and the END settlement of one tick therefore
     * share them.
     *
     * <p>The native pass fills one {@code allowances} map. Each settlement
     * creates a new map. A START catch-up therefore gives the paused endpoints
     * the allowance of the tick that they missed.
     *
     * <p>Shock damage is applied in the {@code finally} block. Damage that a pass
     * collected before an exception is still applied.
     */
    void settle(ServerLevel level, WorldGrid grid) { settle(level, grid, engine.server.getTickCount()); }

    /**
     * 0.1.11.0 (C-1): a settlement in the frame of server tick {@code frame}: the per-tick maps and the per-tick budgets
     * of the FE ledgers ({@link FeLedger#inFrame}) are those of that tick. Only the START catch-up uses an earlier frame
     * (the tick of the END that paused its endpoints).
     */
    void settle(ServerLevel level, WorldGrid grid, long frame) {
        if (grid.sampleTick != frame) {
            if (!grid.probes.isEmpty()) closeProbes(grid, frame);
            GridSamples.flows(grid, frame);
            grid.sampleTick = frame; grid.samples.clear(); grid.pendingWires.clear(); grid.islandFlows.clear(); grid.tallyFrame++;
        }
        grid.shocks.clear();
        long started = System.nanoTime();
        engine.portReader.forgetChunks(level);   // 0.1.10.7: the chunk cache of the port scans lives for one settlement
        var allowances = new IdentityHashMap<BlockEntity, PacketAllowance>();
        try {
            if (frame == engine.server.getTickCount()) passes(level, grid, allowances, frame);
            else FeLedger.inFrame(frame, () -> passes(level, grid, allowances, frame));
        } finally {
            engine.portReader.forgetChunks(null);
            grid.shocks.apply((entity, damage) -> {
                if (entity.isAlive()) entity.hurt(level.damageSources().lightningBolt(), damage);
            });
            grid.timings.add(engine.server.getTickCount(), System.nanoTime() - started);
        }
    }

    /**
     * The passes of one settlement: foreign discovery and the foreign ports of the frame ({@link ForeignExchange#syncForeign}), then the
     * native pass, which settles SI endpoints and foreign blocks together (0.1.11.1). Until 0.1.11.0: native EU, FE
     * export, FE import (discovery ran in the export pass, after the native pass).
     */
    void passes(ServerLevel level, WorldGrid grid, IdentityHashMap<BlockEntity, PacketAllowance> allowances, long frame) {
        if (engine.accessible(level, grid)) {
            engine.foreignSide.discoverForeign(level, grid);
            if (!engine.currentWorld(level, grid)) return;
            engine.foreignSide.syncForeign(level, grid, frame);
            if (!engine.currentWorld(level, grid)) return;
        }
        settle(level, grid, true, allowances);
    }

    /**
     * The native EU pass. It settles windows of sources and sinks until every
     * source had its turn, a budget is empty, or 128 batches ran.
     *
     * <p><b>One batch:</b>
     * <ol>
     *   <li>Get the port lists. Batch 0 builds them and freezes one
     *       {@link PacketAllowance} per source. A later batch re-quotes only the
     *       ports that the last commit wrote ({@code refreshInPlace}). It falls
     *       back to a full re-quote when this is not possible.</li>
     *   <li>Check the routing view. When the routing identity changed,
     *       increment {@code portsGeneration}. Old plans are then invalid.</li>
     *   <li>Resume {@code grid.nativePlan}, or build a new plan from the first
     *       source at {@code nativeCursor} that was not visited.</li>
     *   <li>Skip a window that this settlement already settled, or whose sources
     *       offer nothing.</li>
     *   <li>Advance the plan. Return when the search budget is empty. The plan
     *       stays in the grid and resumes on the next tick.</li>
     *   <li>Settle the window ({@link SettlementWindow}). Advance the cursors.</li>
     * </ol>
     *
     * <p><b>visited</b> holds the sources that are done in this settlement. A
     * source is done when its allowance is empty or when the window covered all
     * its reachable sinks. The pass stops when every source is visited.
     *
     * <p>Callers must not reuse {@code allowances} across ticks. A source would
     * then get a second allowance.
     *
     * @param prepareDemand {@code true} lets demand sources acquire fuel for a
     *        routable demand
     * @param allowances output: one frozen allowance per source tile
     */
    void settle(ServerLevel level, WorldGrid grid, boolean prepareDemand,
            IdentityHashMap<BlockEntity, PacketAllowance> allowances) {
        if (!engine.accessible(level, grid)) return;
        grid.nativeSearch.reset(engine.server.getTickCount());
        grid.routeBudget.reset(engine.server.getTickCount());
        var visited = new HashSet<BlockPos>();
        var windows = new HashSet<NativeWindowKey>();
        // Port lists are built once per tick. A commit only changes the balances
        // of its own window, so afterwards only those ports are re-quoted in
        // place (O(window)), instead of re-quoting every machine in the
        // dimension and rebuilding all lists for each of up to 128 batches.
        // 0.1.11.399: the lists and their indexes live from tick to tick (PortTable).
        var table = grid.portTable;
        boolean quoted = false, reread = false;
        RestState started = null;
        long outcomesBefore = 0;
        long cachedAtCommits = -1, cachedAtEdits = -1;
        // 0.1.11.472: the routing view whose large runs were settled as a whole, and how often that began in this pass
        RoutingView cleared = null;
        int clearings = 0;
        // Freeze each source offer once. Receiver windows and source groups
        // rotate independently. Neither can renew a source's output allowance.
        long passStarted = System.nanoTime();
        for (int batch = 0; batch < 128; batch++) {
            // 0.1.11.23: a time cap besides the operation budgets. After the first windows of the tick, a pass that has run
            // SETTLE_TIME_CAP_NANOS stops; the cursors keep their place and the next tick goes on from there (as when an
            // operation budget runs out). Large edits of a large island could otherwise make ticks of tens of ms.
            if (batch >= SETTLE_CAP_AFTER_WINDOWS && System.nanoTime() - passStarted > SETTLE_TIME_CAP_NANOS) { grid.timeCapped++; cutShort(grid); return; }
            grid.batchesRun++;
            if (!quoted) {
                // 0.1.11.1: the foreign ports spread among the SI ports (see interleave)
                var foreign = engine.foreignSide.foreignPorts(level, grid, prepareDemand);
                var si = engine.portReader.ports(level, grid, prepareDemand);
                table.fill(foreign.isEmpty() ? si : interleave(si, foreign));
                // 0.1.11.399: a network at rest: the last pass moved nothing and no offer, room, route or mode changed since.
                // A probe ("why no power") needs the windows, so a probed network always runs them. So does a network whose
                // rules can change without a change of a port: a grid-tie interface, or economic dispatch (the generators' classes).
                var rest = new RestState(grid.conductors.snapshot(), grid.endpointEdits, IndependentEnergyMode.lineLoss(), IndependentEnergyMode.dispatchMode(),
                    grid.dispatchRules.revision());
                if (table.unchanged && rest.equals(table.settled) && grid.probes.isEmpty() && !table.live
                        && !grid.dispatchRules.restless(grid)) { restingPasses++; return; }
                table.settled = null;
                started = rest; outcomesBefore = outcomes();
                for (var port : table.ports) if (port.outputs() != 0)
                    allowances.putIfAbsent(port.tile(), new PacketAllowance(port.policy(), port.offered()));
                quoted = true;
            } else if (grid.balanceWrites != cachedAtCommits) {
                // A balance write happened since the cache was built. An endpoint
                // edit, or a write with no recorded positions, forces a full re-quote.
                if (grid.endpointEdits != cachedAtEdits || grid.lastCommitted.isEmpty()
                        || !engine.portReader.afterCommit(level, grid, prepareDemand, grid.lastCommitted, table))
                    table.fill(engine.portReader.refreshQuotes(level, grid, table.ports, prepareDemand));
            }
            grid.lastCommitted.clear();
            cachedAtCommits = grid.balanceWrites;
            cachedAtEdits = grid.endpointEdits;
            var allSources = table.sources;
            var allSinks = table.sinks;
            // Early return before any modulo: the cursor math below divides by allSources.size().
            if (allSources.isEmpty() || allSinks.isEmpty()) { grid.nativePlan = null; return; }
            var snapshot = grid.conductors.snapshot();
            // Balances change every tick. Routing identities usually do not.
            // Preserve incomplete plans until topology, directions or owners change.
            // The O(ports) comparison runs only when a routing identity or the topology changed.
            var view = grid.routingView;
            if (view == null || view.graph() != snapshot || table.checked != view || table.checkedAt != table.routing) {
                if (view == null || !view.sameEndpoints(allSources, allSinks)) {
                    grid.portsGeneration++;
                    var sourceIds = allSources.stream().map(RouteEndpoint::of).toList();
                    var sinkIds = allSinks.stream().map(RouteEndpoint::of).toList();
                    var contacts = new ReceiverContacts(snapshot, sinkIds.stream()
                        .map(p -> new ReceiverContacts.Endpoint(point(p.position()), p.inputs())).toList());
                    grid.routingView = new RoutingView(snapshot, sourceIds, sinkIds, contacts, grid.portsGeneration);
                } else if (view.graph() != snapshot) {
                    // 0.1.11.0 (P-3): the same endpoints on a later snapshot keep their generation; the plans of the islands
                    // that no edit touched stay (until 0.1.10.44 a new generation dropped every plan)
                    grid.routingView = view.rebase(snapshot);
                    prunePlanCache(grid, snapshot);
                }
                table.checked = grid.routingView; table.checkedAt = table.routing;
            }
            // 0.1.10.7: no source has an allowance, so no window can offer: the pass only walks
            // the source windows. The same walk on the same topology gives the same cursor, so it
            // is answered from the idle memo after the first time.
            if (batch == 0 && grid.nativePlan == null && noAllowance(allSources, allowances)) {
                settleIdle(grid, snapshot, allSources, allSinks);
                return;
            }
            // 0.1.11.472: the large runs first, each as a whole; the windows then take what is left. Once a pass, and again
            // when the endpoints turned out to be others (the allowances are spent, so nothing is given twice).
            if (cleared != grid.routingView && clearings < 3) {
                cleared = grid.routingView; clearings++;
                boolean trusted = !grid.doubt && !reread;
                boolean same = engine.clearing.settle(level, grid, table, allowances, visited, prepareDemand);
                if (!engine.accessible(level, grid)) return;
                if (trusted && grid.doubt) { reread = true; quoted = false; cleared = null; continue; }
                if (grid.balanceWrites != cachedAtCommits || !same) {
                    // the ports that a window can reach were read again already; -1: read all of them
                    cachedAtCommits = same && grid.endpointEdits == cachedAtEdits ? grid.balanceWrites : -1;
                    grid.lastCommitted.clear();
                    continue;
                }
            }
            var plan = grid.nativePlan;
            // Shape guard: drop a plan whose window does not fit inside the live lists.
            if (plan != null) {
                int planSrcEnd = plan.sourceIndexes[plan.sourceIndexes.length - 1] + 1;
                int planSnkEnd = plan.firstReceiver + plan.sinks.size();
                if (plan.allSources.size() != allSources.size()
                        || plan.allSinks.size() != allSinks.size()
                        || planSrcEnd > allSources.size()
                        || planSnkEnd > allSinks.size()) {
                    plan = null; grid.nativePlan = null;
                }
            }
            // A plan that contains a finished source would settle that source twice.
            if (plan != null && plan.anyIn(visited)) plan = null;
            if (plan == null || plan.portsGeneration != grid.portsGeneration || plan.allSources != grid.routingView.sources()
                    || !plan.rebase(snapshot)) {
                // floorMod maps any stored cursor (also a negative or stale one) into [0, size).
                int start = Math.floorMod(grid.nativeCursor, allSources.size());
                int skipped = 0;
                // Find the first source that is not visited. Return when all are visited.
                while (visited.contains(allSources.get(start).position())) {
                    if (++skipped == allSources.size()) { if (outcomes() == outcomesBefore && !reread) table.settled = started; return; }
                    start = (start + 1) % allSources.size();
                }
                // 0.1.10.8: a window of a multi-window cycle comes from the plan cache when its
                // epoch and first receiver are unchanged (the same plan as a new one).
                plan = cachedPlan(grid, snapshot, allSources, start);
                if (plan == null) {
                    // 0.1.11.282: a shrunk window budget grows back after 20,000 plans (an edit may have ended the cause)
                    if (grid.windowShrink > 1 && grid.plansBuilt - grid.windowShrinkAt > 20_000) {
                        grid.windowShrink /= 2;
                        grid.windowShrinkAt = grid.plansBuilt;
                    }
                    plan = new NativeRoutePlan(snapshot, allSources, allSinks, start, grid);
                    grid.plansBuilt++;
                }
                grid.nativePlan = plan;
            } else if (plan.originIndex < plan.origins.size()) {
                grid.plansResumed++;
            }
            var windowKey = new NativeWindowKey(grid.portsGeneration, plan.sources.getFirst().tile(), plan.firstReceiver);
            // This window was already settled in this settlement: the receiver cursor
            // wrapped. Mark its sources as done and move to the next source group.
            if (windows.contains(windowKey)) {
                plan.visit(visited);
                // 0.1.10.12: a source group with more than one receiver window went around all of
                // them in this tick. Start the next tick one window later. Until 0.1.10.11 the
                // cursor came back to the same first window every tick: its receivers took the
                // allowance of the group first every tick and the last windows starved.
                if (plan.nextReceiver != plan.firstReceiver)
                    grid.receiverCursors.put(plan.sources.getFirst().position(), plan.nextReceiver);
                grid.nativeCursor = plan.nextSource; releasePlan(grid, plan);
                continue;
            }
            boolean offering = false;
            // The plan window is quoted from its own generation. Clamp to the
            // live list so a generation mismatch degrades to a skipped window
            // instead of an IndexOutOfBounds that halts the whole grid.
            for (int i : plan.sourceIndexes) {
                if (i >= allSources.size()) break;
                var source = allSources.get(i);
                offering |= !windowOffer(source, allowances, plan.packetLimit).isZero();
            }
            if (!offering) {
                plan.visit(visited);
                grid.nativeCursor = plan.nextSource; releasePlan(grid, plan);
                if (visited.size() == allSources.size()) { if (outcomes() == outcomesBefore && !reread) table.settled = started; return; }
                continue;
            }
            // Budget empty: keep grid.nativePlan as it is, so the next tick resumes at originIndex.
            if (!plan.advance(grid.nativeSearch, grid.routeBudget)) { grid.budgetYields++; cutShort(grid); return; }
            // Reserve the eligibility and priority vectors (including copies)
            // before finalizing, not after performing an unbounded allocation.
            if (!grid.routeBudget.reserveArrays(plan.arrayCells * 3)) { cutShort(grid); return; }
            // 0.1.11.438: receivers that an earlier window of this pass filled. One that is gone or routes differently now:
            // every port is read again, and the plan with it.
            var stale = table.staleOf(plan);
            if (!stale.isEmpty() && !engine.portReader.refreshInPlace(level, grid, prepareDemand, stale, table)) {
                table.fill(engine.portReader.refreshQuotes(level, grid, table.ports, prepareDemand));
                continue;
            }
            // 0.1.10.22 (G7): the cost of each window, kept per first source for the monitoring panel
            long settleStart = System.nanoTime();
            boolean trusted = !grid.doubt && !reread;
            boolean settled = SettlementWindow.of(engine, level, grid, plan, table, allowances).settle(prepareDemand);
            // 0.1.11.438: a port was not what the world has at its place, and the window moved nothing. A window holds many
            // separate circuits: they do not wait for the next tick. All ports are read again (without that one), once a pass.
            if (trusted && grid.doubt) { reread = true; quoted = false; continue; }
            if (!plan.sources.isEmpty()) {
                if (grid.settleNanos.size() > 65536) grid.settleNanos.clear();
                grid.settleNanos.addTo(plan.sources.get(0).position().asLong(), System.nanoTime() - settleStart);
            }
            if (!settled) { cutShort(grid); return; }   // out of route budget (settle returns false only then)
            windows.add(windowKey);
            // The sources are done when every allowance is empty, or when this
            // window started at sink 0 and covered all reachable sinks (or no sink
            // is reachable: then firstReceiver == nextReceiver == 0).
            boolean exhausted = true;
            for (var endpoint : plan.sources) {
                var allowance = allowances.get(endpoint.tile());
                exhausted &= spent(allowance);
            }
            if (exhausted || plan.nextReceiver == plan.firstReceiver)
                plan.visit(visited);
            grid.receiverCursors.put(plan.sources.getFirst().position(), plan.nextReceiver);
            grid.nativeCursor = plan.nextSource;
            // Keep a complete single-window plan hot. A multi-window cycle
            // releases the plan into the bounded plan cache (0.1.10.8).
            if (plan.nextSource != plan.firstSource || plan.nextReceiver != plan.firstReceiver)
                releasePlan(grid, plan);
            if (visited.size() == allSources.size()) { if (outcomes() == outcomesBefore && !reread) table.settled = started; return; }
            if (!engine.accessible(level, grid)) return;
        }
        grid.batchLimited++;
        cutShort(grid);
    }

    /** 0.1.11.284: seconds of history kept for the cut-short count of {@code /mio_icif perf}. */
    static final int CUT_WINDOW = 1200;

    /**
     * 0.1.11.284 (P4 of the grid performance plan): the settlement of this tick stopped before every source had its turn (the
     * time cap, the 128-window stop or a route budget). The sources not reached keep their output for the next tick; the
     * probes of loads that no window reached in such a tick count it ({@link SupplyProbe}), so the "why no power" readout can
     * say so, and {@code /mio_icif perf} shows how often it happens.
     */
    static void cutShort(WorldGrid grid) {
        if (grid.cutAt == grid.sampleTick) return;
        grid.cutAt = grid.sampleTick;
        grid.cutTicks++;
        grid.cutRing[(int) Math.floorMod(grid.sampleTick, (long) CUT_WINDOW)] = grid.sampleTick;
    }

    /** Counts one commit and its energy, in whole EU. */
    void committed(EnergyAmount debit, EnergyAmount credit, EnergyAmount loss, int deliveries, long wireVisits) {
        commits++;
        totalDebit.add(debit); totalCredit.add(credit); totalLoss.add(loss);
        debited = totalDebit.toAmountCapped().whole(); credited = totalCredit.toAmountCapped().whole(); dissipated = totalLoss.toAmountCapped().whole();
        deliveryCount += deliveries; deliveryWireVisits += wireVisits;
    }

    /**
     * 0.1.10.7: the native pass when no source has an allowance. It is the loop of
     * {@code settle} without the steps that cannot happen then: build the window at the cursor,
     * see that it offers nothing, mark its sources, move the cursor. The result depends only on
     * the snapshot, the routing generation, the endpoints and the start cursor, so it is kept per
     * start cursor and replayed while those stay the same.
     */
    void settleIdle(WorldGrid grid, ConductorRegistry.Snapshot snapshot, List<Port> allSources, List<Port> allSinks) {
        int first = Math.floorMod(grid.nativeCursor, allSources.size());
        // 0.1.11.0 (P-3): a later snapshot keeps the memo while the islands of its plans are unchanged
        if (grid.idleSnapshot != null && grid.idleSnapshot != snapshot && grid.idleStamps.stream().allMatch(stamp -> stamp.holds(snapshot)))
            grid.idleSnapshot = snapshot;
        if (grid.idleSnapshot == snapshot && grid.idleGeneration == grid.portsGeneration
                && grid.idleSources == allSources.size()) {
            var memo = grid.idleRuns.get(first);
            if (memo != null) {
                grid.nativeCursor = (int) memo[0]; grid.plansBuilt += memo[1]; grid.nativePlan = null; idleMemoHits++;
                return;
            }
        } else {
            grid.idleRuns.clear(); grid.idleSnapshot = snapshot; grid.idleGeneration = grid.portsGeneration;
            grid.idleSources = allSources.size(); grid.idleStamps.clear();
        }
        long plansBefore = grid.plansBuilt;
        var visited = new HashSet<BlockPos>();
        var taken = GridClearing.taken(grid);
        for (int s = taken.nextSetBit(0); s >= 0 && s < allSources.size(); s = taken.nextSetBit(s + 1)) visited.add(allSources.get(s).position());
        for (int batch = 0; batch < 128; batch++) {
            int start = Math.floorMod(grid.nativeCursor, allSources.size());
            int skipped = 0; boolean all = false;
            while (visited.contains(allSources.get(start).position())) {
                if (++skipped == allSources.size()) { all = true; break; }
                start = (start + 1) % allSources.size();
            }
            if (all) break;
            var plan = new NativeRoutePlan(snapshot, allSources, allSinks, start, grid);
            grid.plansBuilt++;
            grid.idleStamps.add(plan.stamp);
            plan.visit(visited);
            grid.nativeCursor = plan.nextSource;
            if (visited.size() == allSources.size()) break;
        }
        grid.nativePlan = null;
        grid.idleRuns.put(first, new long[]{grid.nativeCursor, grid.plansBuilt - plansBefore});
    }

    /**
     * 0.1.10.8: takes the cached plan of the window at source {@code start} out of the cache, or
     * returns {@code null}. The first receiver comes from the live receiver cursor and the reachable
     * sink count of that source, as in the constructor.
     */
    NativeRoutePlan cachedPlan(WorldGrid grid, ConductorRegistry.Snapshot snapshot, List<Port> allSources, int start) {
        if (grid.planCache.isEmpty()) return null;
        if (!planCacheCurrent(grid)) { clearPlanCache(grid); return null; }
        Integer count = grid.planCacheCounts.get(start);
        if (count == null) return null;
        int firstReceiver = count == 0 ? 0 : Math.floorMod(grid.receiverCursors.getOrDefault(allSources.get(start).position(), 0), count);
        var plan = grid.planCache.remove(planKey(start, firstReceiver));
        if (plan == null) return null;
        grid.planCacheCells -= plan.cachedCells; grid.planCacheVertices -= plan.routeVertices;
        if (plan.firstSource != start || plan.firstReceiver != firstReceiver || plan.receiverCount != count
                || plan.portsGeneration != grid.portsGeneration || plan.allSources != grid.routingView.sources()
                || plan.allSinks != grid.routingView.sinks() || plan.sizing != grid.sizing || !plan.rebase(snapshot)) return null;
        planCacheHits++;
        return plan;
    }
}
