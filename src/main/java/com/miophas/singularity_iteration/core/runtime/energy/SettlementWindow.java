// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.fairReceivers;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.fairSources;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.inputLedger;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.ratedInput;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.rotationKey;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.spent;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.windowOffer;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.applyDelta;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.MAX_NATIVE_PATH_VISITS_PER_TICK;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.clearPlanCache;
import static com.miophas.singularity_iteration.core.runtime.energy.Routing.domains;
import static com.miophas.singularity_iteration.core.runtime.energy.SupplyProbes.noteProbes;

import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.SteadyRound;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DomainDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyTally;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.NetworkCell;
import com.miophas.singularity_iteration.core.runtime.energy.engine.PacketAllowance;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.Comparator;

/**
 * 0.1.11.400: settles one finished native window: allocates energy, commits the new balances, and applies world effects.
 *
 * <p><b>Steps:</b>
 * <ol>
 *   <li>{@link #open}: the room of each sink and the offer of each source. The window ends here when a port changed its routing
 *       identity, the conductor snapshot is not current, or no sink has room.</li>
 *   <li>{@link #distribute}: one domain per conductor component, and the fair round over them
 *       ({@link FairShareDistributor}): one debit per source, one credit per sink, and the conductor loss.</li>
 *   <li>{@link #acquire}: a {@link DemandEnergySource} whose debit is above its stored EU makes fuel into EU, and a foreign
 *       block hands over its FE. The window is then quoted again and settled once more from real stored EU only.</li>
 *   <li>{@link #reserveWork}: the path visits for the effects and the meter samples. Nothing is written when the budget of
 *       the tick cannot pay them.</li>
 *   <li>{@link #trace}: what each delivery does on its path ({@link WindowEffects}); the totals of the deliveries must equal
 *       those of the round.</li>
 *   <li>{@link #commit}: all balance writes and the output budget debits in one atomic call, only when the ports still are
 *       what the plan knew.</li>
 *   <li>{@link #finish}, after a successful commit only: allowances, meter samples, callbacks, counters, world effects.</li>
 * </ol>
 *
 * <p><b>Conservation:</b> the sum of source debits equals the sum of sink credits plus {@code round.dissipated()}. A mismatch
 * throws {@link IllegalStateException}. The commit applies all writes or none.
 */
final class SettlementWindow {
    private final IndependentSiEnergy engine;
    private final Settlement settlement;
    private final ServerLevel level;
    private final WorldGrid grid;
    private final NativeRoutePlan plan;
    private final IdentityHashMap<BlockEntity, PacketAllowance> allowances;
    private final List<Port> sources, windowSinks;
    private final boolean known;

    /** The sinks that take part, their room, and their places in the window (the index of their losses and paths). */
    private final ArrayList<Port> sinks = new ArrayList<>();
    private final ArrayList<EnergyAmount> room = new ArrayList<>();
    private int[] places;
    /** The ports of the round, each once: the sources, then the sinks that are not sources too; {@code slot[sink]} is the place of a sink here. */
    private final ArrayList<Port> involved = new ArrayList<>();
    private int[] slot;
    private final ArrayList<DomainDistributor.SharedStorage> shared = new ArrayList<>();

    private FairShareDistributor.Round round;
    private List<List<ConductorRegistry.Path[]>> paths;
    /** Per involved port. A port that is a source and a sink gets both. */
    private EnergyAmount[] debits, credits;
    private EnergyAmount debit, credit;
    private final ArrayList<FeLedger.OutputDebit> outputDebits = new ArrayList<>();
    /** The ports that the round gives or takes energy. Only they are validated, written and quoted again. */
    private final ArrayList<Port> moved = new ArrayList<>();

    /** When {@link #moved} was found valid: the commit reuses that while nothing was written since (0.1.10.7). */
    private boolean validated;
    private long validTick, validWrites, validEdits, validReadiness;

    /** The window of {@code plan} with its live ports in {@code table}. */
    static SettlementWindow of(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, NativeRoutePlan plan, PortTable table,
            IdentityHashMap<BlockEntity, PacketAllowance> allowances) {
        boolean known = table.locate(plan);
        return new SettlementWindow(engine, level, grid, plan, known ? table.at(plan.sourcePlaces) : List.of(), known ? table.at(plan.sinkPlaces) : List.of(),
            known, allowances);
    }

    /**
     * @param sources the live ports of the plan's sources, in window order
     * @param windowSinks the live ports of the plan's sinks, in window order
     * @param known whether they still route as the plan knew them
     */
    SettlementWindow(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, NativeRoutePlan plan, List<Port> sources, List<Port> windowSinks,
            boolean known, IdentityHashMap<BlockEntity, PacketAllowance> allowances) {
        this.engine = engine; settlement = engine.settlement; this.level = level; this.grid = grid; this.plan = plan;
        this.sources = sources; this.windowSinks = windowSinks; this.known = known; this.allowances = allowances;
    }

    /**
     * @param prepareDemand {@code true} lets demand sources and foreign blocks bring in energy for a routable demand
     * @return {@code true} when the window is finished (with or without a transfer). {@code false} when a tick budget is
     *         empty. The caller must then stop the pass for this tick.
     */
    boolean settle(boolean prepareDemand) {
        if (!known || !grid.conductors.isCurrent(plan.graph)) { settlement.staleWindows++; return true; }
        if (!open()) { settlement.saturatedWindows++; return true; }
        distribute();
        if (!balance()) return true;
        if (prepareDemand) {
            validTick = engine.server.getTickCount(); validWrites = grid.balanceWrites; validEdits = grid.endpointEdits;
            validReadiness = engine.topology.readinessRevision();
            if (!engine.portReader.valid(level, grid, plan.graph, moved)) { settlement.rejected++; return true; }
            validated = true;
            if (acquire()) return again();
        }
        if (!reserveWork()) return false;
        var effects = trace();
        if (effects.held()) { effects.trip(); settlement.protectionHolds++; return true; }
        if (commit()) finish(effects); else settlement.rejected++;
        return true;
    }

    /**
     * The sinks that take part. 0.1.11.399: a full sink takes nothing, so it has no part in the round (with most machines of a
     * base full, most of the round was spent on them). A full storage block that sends in this window stays: it makes room as
     * it sends.
     *
     * @return {@code false} when no sink has room: the window is finished (0.1.10.10, E11)
     */
    private boolean open() {
        var rooms = new ArrayList<EnergyAmount>(windowSinks.size());
        boolean taking = false;
        for (var sink : windowSinks) {
            var space = sink.quote().exactAmount().roomBelow(sink.capacity());
            // 0.1.11.1: the limit of a grid-tie interface caps its SI input per tick (the fair round gives other storage
            // its room in the last stage, beyond the rated input)
            if (sink.tile() instanceof GridExchangePort) {
                var rated = ratedInput(grid, sink);
                space = rated == null ? EnergyAmount.ZERO : space.min(rated);
            }
            rooms.add(space); taking |= !space.isZero();
        }
        if (!grid.probes.isEmpty()) noteProbes(grid, windowSinks, rooms);
        if (!taking) return false;
        places = new int[windowSinks.size()];
        for (int i = 0; i < windowSinks.size(); i++) {
            var sink = windowSinks.get(i);
            if (rooms.get(i).isZero() && (sink.outputs() == 0 || place(sources, sink) < 0)) continue;
            places[sinks.size()] = i; sinks.add(sink); room.add(rooms.get(i));
        }
        places = Arrays.copyOf(places, sinks.size());
        involved.addAll(sources);
        slot = new int[sinks.size()];
        for (int r = 0; r < slot.length; r++) {
            var sink = sinks.get(r);
            slot[r] = sink.outputs() == 0 ? -1 : place(sources, sink);
            if (slot[r] < 0) { slot[r] = involved.size(); involved.add(sink); }
            // A port that is a source and a sink in this window (for example, a storage block) shares one balance. The
            // distributor must not let it receive energy that it sends in the same round.
            else if (sink.potential() == null) shared.add(new DomainDistributor.SharedStorage(slot[r], r, sink.capacity()));
        }
        shared.sort(Comparator.comparingInt(DomainDistributor.SharedStorage::source));
        return true;
    }

    /** The place of {@code port} itself (not of an equal one) in {@code ports}, or -1. */
    private static int place(List<Port> ports, Port port) {
        for (int i = 0; i < ports.size(); i++) if (ports.get(i) == port) return i;
        return -1;
    }

    /**
     * The fair round. 0.1.10.20 (G2): it is a pure function of its inputs (the source budgets, packets and classes, the
     * receiver rooms, rated inputs, classes and relay demands, the shared storage, the line loss mode, and the rotation start
     * of each source class), and the domains depend only on this plan and on which budgets are zero. A window of a factory in
     * steady state has the same inputs every tick: the plan keeps the last rounds per rotation start, and equal inputs reuse
     * the domains and the allocation. The commit, its validation and the world effects still run every tick.
     */
    private void distribute() {
        var budgets = new ArrayList<EnergyAmount>(sources.size());
        for (var source : sources) budgets.add(windowOffer(source, allowances, plan.packetLimit));
        var fairSources = fairSources(grid, sources, budgets);
        var fairReceivers = fairReceivers(grid, sinks, room);
        var lineLoss = IndependentEnergyMode.lineLoss();
        long rotation = level.getGameTime(), key = rotationKey(fairSources, rotation);
        var memo = plan.steady.get(key);
        if (memo != null && Arrays.equals(memo.places(), places) && memo.matches(lineLoss, fairSources, fairReceivers, shared)) {
            settlement.steadyReplays++;
            paths = memo.effectPaths();
            round = memo.round();
        } else {
            var domains = domains(plan, budgets);
            round = FairShareDistributor.allocate(fairSources, domains.domains(), places, fairReceivers, shared, lineLoss, rotation);
            paths = domains.paths();
            plan.rememberSteady(key, new SteadyRound(lineLoss, fairSources, fairReceivers, List.copyOf(shared), places, paths, round));
        }
        if (grid.probes.isEmpty()) return;
        for (int r = 0; r < sinks.size(); r++) {
            if (!round.lossCut(r)) continue;
            var probe = grid.probes.get(sinks.get(r).position().asLong());
            if (probe != null) probe.lossCut(grid.sampleTick);
        }
    }

    /** The net change of each port. Returns {@code false} when there is nothing to move. */
    private boolean balance() {
        debits = new EnergyAmount[involved.size()]; credits = new EnergyAmount[involved.size()];
        Arrays.fill(debits, EnergyAmount.ZERO); Arrays.fill(credits, EnergyAmount.ZERO);
        EnergyTally out = new EnergyTally(), in = new EnergyTally();
        for (int i = 0; i < sources.size(); i++) {
            var value = round.debit(i);
            out.add(value); debits[i] = value;
            if (!value.isZero() && sources.get(i).outputBudget() != null) outputDebits.add(new FeLedger.OutputDebit(sources.get(i).outputBudget(), value));
        }
        if (out.isZero()) return false;
        for (int r = 0; r < sinks.size(); r++) { var value = round.credit(r); in.add(value); credits[slot[r]] = value; }
        for (int i = 0; i < involved.size(); i++) if (!debits[i].isZero() || !credits[i].isZero()) moved.add(involved.get(i));
        debit = out.toAmount(); credit = in.toAmount();
        return true;
    }

    /** External fuel and FE are acquired only for a routable, nonzero demand, and credited to owned EU first. Returns whether a source acquired. */
    private boolean acquire() {
        boolean acquired = false;
        for (int i = 0; i < sources.size(); i++) {
            var source = sources.get(i);
            if (debits[i].compareTo(source.quote().exactAmount()) <= 0) continue;
            if (source.tile() instanceof DemandEnergySource demand) demand.prepareEnergy(debits[i]);
            // 0.1.11.1: FE from the foreign block for this routable debit, into its staging cell
            else if (source.foreign() != null) engine.foreignSide.takeForeign(grid, source.foreign(), debits[i].subtract(source.quote().exactAmount()));
            else continue;
            acquired = true;
        }
        return acquired;
    }

    /** Settles the window again from the owned balances after {@link #acquire}, never from simulated fuel. */
    private boolean again() {
        // Acquisition already changed owned balances: the quotes of these ports are stale whether or not a commit follows.
        grid.balanceWrites++;
        for (var port : moved) grid.lastCommitted.add(port.position().asLong());
        // Without budget the acquired EU stays in the owned storage. A later window or tick can send it.
        if (!grid.routeBudget.reserveArrays(plan.arrayCells * 3)) return false;
        // Only the ports of the round were touched. The full sinks keep their quotes; they must be there, since the plan
        // expects every sink of its window (0.1.11.399 left them out, and the acquired EU waited for the next tick).
        var requoted = new ArrayList<Port>(engine.portReader.refreshQuotes(level, grid, involved, false));
        for (var sink : windowSinks) if (place(involved, sink) < 0) requoted.add(sink);
        var live = new PortTable();
        live.fill(requoted);
        List<Port> from = live.of(plan.sources), to = live.of(plan.sinks);
        return new SettlementWindow(engine, level, grid, plan, from, to, plan.matchesSelected(from, to), allowances).settle(false);
    }

    /**
     * Each delivery visits its path twice: once for the effects, once for the meter samples. 0.1.11.285: a delivery over a
     * quiet island (0.1.11.283) visits nothing and counts 1. No debit or world effect is committed until both passes fit.
     */
    private boolean reserveWork() {
        long work = 0;
        boolean shocking = IndependentEnergyMode.enetShockDamage();
        Object component = null;
        PathProfiles.IslandFacts island = null;
        for (var delivery : round.deliveries()) {
            var path = path(delivery);
            if (path == null) continue;
            // the deliveries of a window mostly run over one island
            if (path.component() != component) island = grid.islandFacts.get(component = path.component());
            double voltage = delivery.voltage();
            work += island != null && island.plain() && voltage <= island.weakest() && (!shocking || voltage <= island.minAbsorption())
                ? 1 : 2L * path.vertexCount();
        }
        if (grid.routeBudget.reserveVisits(work)) return true;
        // 0.1.11.282: a round that cannot fit even a fresh tick would stall its window for good: halve the budget the
        // windows are sized by, and build this one again (smaller) at the next tick
        if (work > MAX_NATIVE_PATH_VISITS_PER_TICK && plan.sinks.size() > 1) {
            grid.windowShrink = Math.min(64, grid.windowShrink * 2);
            grid.windowShrinkAt = grid.plansBuilt;
            grid.windowShrinks++;
            grid.nativePlan = null;
            clearPlanCache(grid);
        }
        return false;
    }

    private ConductorRegistry.Path path(FairShareDistributor.Delivery delivery) {
        return paths.get(delivery.domain()).get(delivery.entry())[places[delivery.receiver()]];
    }

    private WindowEffects trace() {
        var effects = new WindowEffects(engine, level, grid, plan.graph, sources, sinks, round.deliveries().size());
        EnergyTally out = new EnergyTally(), in = new EnergyTally(), lost = new EnergyTally();
        int index = 0;
        for (var delivery : round.deliveries()) {
            out.add(delivery.credit()).add(delivery.pathLoss());
            in.add(delivery.credit());
            lost.add(delivery.pathLoss());
            effects.trace(index++, delivery, path(delivery));
        }
        if (!out.is(debit) || !in.is(credit) || !lost.is(round.dissipated()))
            throw new IllegalStateException("Delivery trace does not reconcile with the round");
        return effects;
    }

    /** Transformers and (0.1.11.1) foreign ports store EU in a {@link NetworkCell}. All other ports use their owned storage. */
    private boolean commit() {
        var writes = new ArrayList<CustomEUEnergyStorage.NetworkWrite>(moved.size());
        var cells = new ArrayList<NetworkCell.Write>();
        for (int i = 0; i < involved.size(); i++) {
            if (debits[i].isZero() && credits[i].isZero()) continue;
            var port = involved.get(i);
            var next = applyDelta(port.quote().exactAmount(), credits[i], debits[i]);
            // A cell that takes part gets a write, also when its balance stays the same.
            if (port.transformer() != null) cells.add(new NetworkCell.Write(port.transformer().energy(), next));
            else if (port.foreign() != null) cells.add(new NetworkCell.Write(port.quote().cell(), next));
            else if (!credits[i].equals(debits[i])) writes.add(new CustomEUEnergyStorage.NetworkWrite(port.storage(), port.quote(), next));
        }
        return FeLedger.commitNativeOutput(outputDebits, budgetCurrent -> CustomEUEnergyStorage.scexCommitNetwork(
            writes, cells, round.dissipated(), () -> stillValid() && budgetCurrent.getAsBoolean()));
    }

    private boolean stillValid() {
        if (validated && engine.server.getTickCount() == validTick && grid.balanceWrites == validWrites
                && grid.endpointEdits == validEdits && engine.topology.readinessRevision() == validReadiness
                && engine.currentWorld(level, grid) && grid.conductors.isCurrent(plan.graph)) { settlement.reusedValidations++; return true; }
        return engine.portReader.valid(level, grid, plan.graph, moved);
    }

    /** Only from here may a window spend allowances or change the world. */
    private void finish(WindowEffects effects) {
        for (int i = 0; i < sources.size(); i++) {
            var allowance = allowances.get(sources.get(i).tile());
            if (allowance != null) allowance.debit(debits[i]);
        }
        int index = 0;
        for (var delivery : round.deliveries()) {
            Port source = sources.get(delivery.source()), sink = sinks.get(delivery.receiver());
            double received = delivery.credit().toDouble(), voltage = source.foreign() != null ? 0 : delivery.voltage();
            source.tally().add(grid, EnergyAmount.ZERO, 0, received, voltage);
            sink.tally().add(grid, delivery.credit(), received, 0, voltage);
            var ledger = inputLedger(sink);   // 0.1.10.44 (I-3): one input budget for native EU and FE
            if (ledger != null && !delivery.credit().isZero()) ledger.countNativeInput(delivery.credit());
            effects.sampleWires(index++, received, voltage);
        }
        effects.powerCables();
        for (int i = 0; i < involved.size(); i++)
            if (involved.get(i).transformer() != null && !credits[i].equals(debits[i]))
                engine.afterCommit(level, involved.get(i).tile(), ((IndependentTransformerBlockEntity) involved.get(i).tile())::markNetworkChanged);
        grid.balanceWrites++;
        for (var port : moved) grid.lastCommitted.add(port.position().asLong());
        settlement.committed(debit, credit, round.dissipated(), round.deliveries().size(), effects.wireVisits());
        effects.strike();
        // 0.1.11.1: the credits of foreign receivers go to their blocks, after every SI effect (foreign code runs last)
        for (int i = 0; i < involved.size(); i++) {
            var foreign = involved.get(i).foreign();
            if (foreign != null && foreign.hands() && !credits[i].isZero()) engine.foreignSide.handForeign(level, grid, foreign);
        }
    }
}
