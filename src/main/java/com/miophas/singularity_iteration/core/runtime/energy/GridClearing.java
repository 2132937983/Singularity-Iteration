// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.fairReceivers;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.fairSources;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.inputLedger;
import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.windowOffer;
import static com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.PASS_REFRESH_TICKS;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.applyDelta;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.receiverLimit;
import static com.miophas.singularity_iteration.core.runtime.energy.SupplyProbes.noteProbes;

import com.miophas.singularity_iteration.core.api.energy.IOverloadFreeEnergySource;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyConductor;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.ClearingTable.Cables;
import com.miophas.singularity_iteration.core.runtime.energy.ClearingTable.Member;
import com.miophas.singularity_iteration.core.runtime.energy.OverloadEffects.ShockRoute;
import com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.ConductorFact;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyTally;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandClearing;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandFlow;
import com.miophas.singularity_iteration.core.runtime.energy.engine.NetworkCell;
import com.miophas.singularity_iteration.core.runtime.energy.engine.PacketAllowance;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * 0.1.11.472: settles the large cable runs of a grid as a whole, before the windows ({@link Settlement}) take the rest.
 *
 * <p>A window holds 32 sources and 128 receivers and weighs every pair of them. A run with more needs many windows in a tick:
 * the time grows with sources x receivers, the receivers of the first windows are served first, and on a very large base the
 * tick ends before every source had its turn. {@link IslandClearing} settles such a run in one step whose time grows with
 * the number of its endpoints, and every receiver gets its share of the same pool.
 *
 * <p><b>What is the same as in a window:</b> the offers and rooms ({@link FairInputs}), the allowances, fuel and foreign
 * energy that is brought in for a demand, the check of every port that gives or takes, one atomic commit, the tallies, the
 * callbacks. <b>What is not done here:</b> burning. When a packet is above what a cable or a machine of the run withstands,
 * or a protective cable would open, nothing is moved and the run goes to the windows in this tick, which look at every
 * delivery ({@link WindowEffects}). So the classic accidents happen exactly where and how they always did.
 */
final class GridClearing {
    /** Why a run went to the windows, and for how many ticks it stays there before it is tried again. */
    enum Hold {
        /** A cable of it has no block entity yet. */
        UNREAD(20),
        /** A packet is above a limit of the run. */
        LOUD(10),
        /** A protective cable is open, or would open. */
        GUARDED(1),
        /** A block is not what it was when the tick began. */
        CHANGED(1),
        /** The commit was refused. */
        REFUSED(1);

        final int ticks;
        Hold(int ticks) { this.ticks = ticks; }
    }

    private static final BitSet NONE = new BitSet();
    private static final FairShareDistributor.Receiver FULL = new FairShareDistributor.Receiver(EnergyAmount.ZERO, null, 0);
    private static final Cables PLAIN = new Cables(new int[0], new IndependentSpecialCableBlockEntity[0], new int[0], new IndependentSpecialCableBlockEntity[0],
        new int[0], new IEnergyConductor[0], new int[0], new double[0], null);

    private final IndependentSiEnergy engine;
    /** Runs settled as a whole, and runs that went to the windows, by reason (diagnostics). */
    long settled;
    final long[] held = new long[Hold.values().length];

    GridClearing(IndependentSiEnergy engine) { this.engine = engine; }

    /** The sources (by their place in the routing view) that no window must take. */
    static BitSet taken(WorldGrid grid) {
        var table = grid.clearing;
        return table == null || grid.routingView == null || table.view.sources() != grid.routingView.sources() ? NONE : table.taken;
    }

    /**
     * Settles every large run once.
     *
     * @param visited gets the sources that are done
     * @return false when a port is no longer what {@code ports} says: every port must be read again
     */
    boolean settle(ServerLevel level, WorldGrid grid, PortTable ports, IdentityHashMap<BlockEntity, PacketAllowance> allowances, Set<BlockPos> visited,
            boolean prepareDemand) {
        var view = grid.routingView;
        if (!IndependentEnergyMode.wholeNetworks()) {
            if (grid.clearing != null) { grid.clearing = null; replan(grid); }
            return true;
        }
        if (grid.clearing == null || grid.clearing.view != view) grid.clearing = ClearingTable.of(grid, view, grid.clearing);
        var table = grid.clearing;
        var done = new BitSet();
        var left = new BitSet();
        var pass = new Pass(level, grid, ports, allowances, table, prepareDemand);
        long tick = engine.server.getTickCount();
        for (int i = 0, n = table.members.size(); i < n; i++) {
            // a source on two runs gives to another one first every tick
            var member = table.members.get((int) Math.floorMod(level.getGameTime() + i, (long) n));
            Hold hold = !pass.current ? Hold.CHANGED : tick < member.heldUntil ? member.hold : pass.clear(member);
            if (hold == null) {
                settled++;
                for (int s : member.sources) done.set(s);
                continue;
            }
            held[hold.ordinal()]++;
            if (tick >= member.heldUntil) { member.hold = hold; member.heldUntil = tick + hold.ticks; }
            for (int s : member.sources) left.set(s);
        }
        done.andNot(left);
        for (int s = done.nextSetBit(0); s >= 0; s = done.nextSetBit(s + 1)) visited.add(view.sources().get(s).position());
        if (!done.equals(table.taken)) { table.taken = done; replan(grid); }
        return pass.current;
    }

    /** The windows cover other sources now: no plan made before holds. */
    private static void replan(WorldGrid grid) {
        grid.sizing++;
        grid.nativePlan = null;
        grid.idleRuns.clear();
        grid.idleStamps.clear();
    }

    /** What {@link Settlement} knows in this tick. */
    private final class Pass {
        private final ServerLevel level;
        private final WorldGrid grid;
        private final PortTable ports;
        private final IdentityHashMap<BlockEntity, PacketAllowance> allowances;
        private final ClearingTable table;
        private final boolean prepareDemand;
        /** Whether {@code ports} still is what the grid has. */
        boolean current = true;

        Pass(ServerLevel level, WorldGrid grid, PortTable ports, IdentityHashMap<BlockEntity, PacketAllowance> allowances, ClearingTable table,
                boolean prepareDemand) {
            this.prepareDemand = prepareDemand;
            this.level = level; this.grid = grid; this.ports = ports; this.allowances = allowances; this.table = table;
        }

        /** Returns null when the run is settled (also when there was nothing to move), or why it is left to the windows. */
        Hold clear(Member member) {
            long started = System.nanoTime();
            if (!member.cables.isCurrent()) return Hold.CHANGED;
            var facts = engine.profiles.islandFacts(level, grid, table.view.graph(), member.cables);
            if (facts.retryAfter() != 0) return Hold.UNREAD;
            if (member.facts != facts) { member.special = special(member.cables); member.facts = facts; }
            var round = new Round(member);
            Hold hold = round.run();
            if (hold == null && member.sources.length > 0)
                grid.settleNanos.addTo(table.view.sources().get(member.sources[0]).position().asLong(), System.nanoTime() - started);
            return hold;
        }

        private Cables special(ConductorRegistry.Run run) {
            var guardAt = new IntArrayList(); var detectorAt = new IntArrayList(); var showingAt = new IntArrayList(); var bareAt = new IntArrayList();
            var guards = new ArrayList<IndependentSpecialCableBlockEntity>(); var detectors = new ArrayList<IndependentSpecialCableBlockEntity>();
            var showing = new ArrayList<IEnergyConductor>();
            var absorbs = new DoubleArrayList();
            AABB box = null;
            ConductorFact[] facts = grid.conductorFacts.get(run.key());
            for (int i = 0; facts != null && i < facts.length; i++) {
                var fact = facts[i];
                if (fact == null) continue;
                if (fact.special() != null) {
                    if (fact.special().protective()) { guardAt.add(i); guards.add(fact.special()); }
                    if (fact.special().detector()) { detectorAt.add(i); detectors.add(fact.special()); }
                }
                if (fact.conductor() == null) continue;
                if (fact.conductor().showsPower()) { showingAt.add(i); showing.add(fact.conductor()); }
                double absorbed = fact.conductor().getInsulationEnergyAbsorption();
                if (absorbed < Integer.MAX_VALUE) {
                    bareAt.add(i); absorbs.add(absorbed);
                    var at = new AABB(fact.pos()).inflate(1);
                    box = box == null ? at : box.minmax(at);
                }
            }
            if (guardAt.isEmpty() && detectorAt.isEmpty() && showingAt.isEmpty() && bareAt.isEmpty()) return PLAIN;
            return new Cables(guardAt.toIntArray(), guards.toArray(IndependentSpecialCableBlockEntity[]::new), detectorAt.toIntArray(),
                detectors.toArray(IndependentSpecialCableBlockEntity[]::new), showingAt.toIntArray(), showing.toArray(IEnergyConductor[]::new),
                bareAt.toIntArray(), absorbs.toDoubleArray(), box);
        }

        /** One settlement of one run. */
        private final class Round {
            private final Member member;
            private final IslandClearing.Plan plan;
            private final Port[] sources, receivers;
            /** Per source and receiver: what it gives and gets. */
            private EnergyAmount[] debits, credits;
            /** Per source: the packet that a meter shows, and the one that burns cables (0 for a source without overload). */
            private final double[] shown, pushed;
            private double loudest;
            private IslandClearing.Result result;
            private IslandFlow flow, pressure;
            private final ArrayList<Port> moved = new ArrayList<>();

            Round(Member member) {
                this.member = member; plan = member.plan;
                sources = new Port[member.sources.length]; receivers = new Port[member.receivers.length];
                for (int i = 0; i < sources.length; i++) sources[i] = ports.sources.get(member.sources[i]);
                for (int i = 0; i < receivers.length; i++) receivers[i] = ports.sinks.get(member.receivers[i]);
                shown = new double[sources.length]; pushed = new double[sources.length];
            }

            Hold run() {
                if (!share(!prepareDemand)) return null;
                Hold hold = withstand();
                if (hold != null) return hold;
                if (prepareDemand) {
                    if (!engine.portReader.valid(level, grid, table.view.graph(), moved)) { engine.settlement.rejected++; return Hold.CHANGED; }
                    int brought = acquire();
                    if (brought < 0) return Hold.CHANGED;
                    if (brought > 0) {
                        // once more, from what is there now
                        if (!share(true)) return null;
                        if ((hold = withstand()) != null) return hold;
                    }
                }
                if (!commit()) { engine.settlement.rejected++; return Hold.REFUSED; }
                finish();
                return null;
            }

            /** Who gives and gets how much. {@code stored}: only from EU that is there. False when nothing can move. */
            private boolean share(boolean stored) {
                moved.clear();
                var budgets = new ArrayList<EnergyAmount>(sources.length);
                boolean offering = false;
                for (var source : sources) {
                    var offer = windowOffer(source, allowances, Integer.MAX_VALUE);
                    if (stored) offer = offer.min(source.quote().exactAmount());
                    budgets.add(offer);
                    offering |= !offer.isZero();
                }
                if (!offering) return false;
                int[] giver = plan.giver();
                var list = Arrays.asList(receivers);
                var rooms = new ArrayList<EnergyAmount>(receivers.length);
                // a full block that gives nothing either takes no part (most machines of a base are full)
                var open = new ArrayList<Port>();
                var openRooms = new ArrayList<EnergyAmount>();
                var place = new IntArrayList();
                boolean taking = false;
                for (int r = 0; r < receivers.length; r++) {
                    var room = FairInputs.room(grid, receivers[r]);
                    rooms.add(room);
                    taking |= !room.isZero();
                    if (room.isZero() && giver[r] < 0) continue;
                    open.add(receivers[r]); openRooms.add(room); place.add(r);
                }
                if (!grid.probes.isEmpty()) noteProbes(grid, list, rooms);
                if (!taking) { engine.settlement.saturatedWindows++; return false; }
                var fair = new FairShareDistributor.Receiver[receivers.length];
                Arrays.fill(fair, FULL);
                var some = fairReceivers(grid, open, openRooms);
                for (int i = 0; i < some.size(); i++) fair[place.getInt(i)] = some.get(i);
                result = IslandClearing.settle(plan, fairSources(grid, Arrays.asList(sources), budgets), Arrays.asList(fair),
                    IndependentEnergyMode.lineLoss(), level.getGameTime());
                if (!grid.probes.isEmpty()) for (int r = 0; r < receivers.length; r++) if (result.lossCut(r)) {
                    var probe = grid.probes.get(receivers[r].position().asLong());
                    if (probe != null) probe.lossCut(grid.sampleTick);
                }
                if (result.isEmpty()) return false;
                debits = new EnergyAmount[sources.length]; credits = new EnergyAmount[receivers.length];
                loudest = 0;
                boolean free = false;
                for (int s = 0; s < sources.length; s++) {
                    debits[s] = result.debit(s);
                    if (debits[s].isZero()) { shown[s] = pushed[s] = 0; continue; }
                    // as FairShareDistributor.Delivery: a source whose offer is below a packet pushes what it has
                    shown[s] = sources[s].foreign() != null ? 0 : Math.min((double) sources[s].packet(), budgets.get(s).toDouble());
                    boolean harmless = sources[s].tile() instanceof IOverloadFreeEnergySource never && never.ignoresOverload();
                    pushed[s] = harmless ? 0 : shown[s];
                    free |= harmless;
                    loudest = Math.max(loudest, pushed[s]);
                    moved.add(sources[s]);
                }
                for (int r = 0; r < receivers.length; r++) {
                    credits[r] = result.credit(r);
                    if (!credits[r].isZero() && (giver[r] < 0 || debits[giver[r]].isZero())) moved.add(receivers[r]);
                }
                flow = new IslandFlow(plan, result, shown);
                pressure = free ? new IslandFlow(plan, result, pushed) : flow;
                return true;
            }

            /** Whether the cables, the protective cables and the machines bear what would pass. */
            private Hold withstand() {
                if (IndependentEnergyMode.enetCableMeltdown() && loudest > member.facts.weakest()) return Hold.LOUD;
                if (IndependentEnergyMode.enetExplosions()) for (int r = 0; r < receivers.length; r++) if (!credits[r].isZero()) {
                    Long limit = receiverLimit(receivers[r]);
                    if (limit != null && loudest > limit) return Hold.LOUD;
                }
                var special = member.special;
                for (int g = 0; g < special.guards().length; g++) {
                    if (pressure.energy(special.guardAt()[g]) <= 0) continue;
                    var guard = special.guards()[g];
                    if (guard.isRemoved()) { member.facts = null; return Hold.CHANGED; }
                    if (!guard.relay().conducts() || guard.voltageExceeded(pressure.highest(special.guardAt()[g]))) return Hold.GUARDED;
                }
                return null;
            }

            /** Fuel and foreign energy for what a source gives beyond its stored EU. Returns how many sources brought some, -1 when one is gone. */
            private int acquire() {
                var brought = new ArrayList<Port>();
                for (int s = 0; s < sources.length; s++) {
                    var source = sources[s];
                    if (debits[s].compareTo(source.quote().exactAmount()) <= 0) continue;
                    if (source.tile() instanceof DemandEnergySource demand) demand.prepareEnergy(debits[s]);
                    else if (source.foreign() != null) engine.foreignSide.takeForeign(grid, source.foreign(), debits[s].subtract(source.quote().exactAmount()));
                    else continue;
                    brought.add(source);
                }
                if (brought.isEmpty()) return 0;
                grid.balanceWrites++;
                if (!engine.portReader.refreshInPlace(level, grid, false, brought, ports)) { current = false; return -1; }
                for (int s = 0; s < sources.length; s++) sources[s] = ports.sources.get(member.sources[s]);
                for (int r = 0; r < receivers.length; r++) receivers[r] = ports.sinks.get(member.receivers[r]);
                return brought.size();
            }

            private boolean commit() {
                var writes = new ArrayList<CustomEUEnergyStorage.NetworkWrite>(moved.size());
                var cells = new ArrayList<NetworkCell.Write>();
                var outputs = new ArrayList<FeLedger.OutputDebit>();
                int[] own = plan.own(), giver = plan.giver();
                for (int s = 0; s < sources.length; s++) {
                    var back = own[s] >= 0 ? credits[own[s]] : EnergyAmount.ZERO;
                    if (!debits[s].isZero() && sources[s].outputBudget() != null) outputs.add(new FeLedger.OutputDebit(sources[s].outputBudget(), debits[s]));
                    if (!debits[s].isZero() || !back.isZero()) write(sources[s], back, debits[s], writes, cells);
                }
                for (int r = 0; r < receivers.length; r++)
                    if (!credits[r].isZero() && giver[r] < 0) write(receivers[r], credits[r], EnergyAmount.ZERO, writes, cells);
                return FeLedger.commitNativeOutput(outputs, budgetCurrent -> CustomEUEnergyStorage.scexCommitNetwork(writes, cells, result.dissipated(),
                    () -> engine.portReader.valid(level, grid, table.view.graph(), moved) && budgetCurrent.getAsBoolean()));
            }

            private static void write(Port port, EnergyAmount credit, EnergyAmount debit, List<CustomEUEnergyStorage.NetworkWrite> writes, List<NetworkCell.Write> cells) {
                var next = applyDelta(port.quote().exactAmount(), credit, debit);
                if (port.transformer() != null) cells.add(new NetworkCell.Write(port.transformer().energy(), next));
                else if (port.foreign() != null) cells.add(new NetworkCell.Write(port.quote().cell(), next));
                else if (!credit.equals(debit)) writes.add(new CustomEUEnergyStorage.NetworkWrite(port.storage(), port.quote(), next));
            }

            /** Only from here allowances are spent and the world changes. */
            private void finish() {
                var out = new EnergyTally(); var in = new EnergyTally();
                for (int s = 0; s < sources.length; s++) {
                    if (debits[s].isZero()) continue;
                    out.add(debits[s]);
                    var allowance = allowances.get(sources[s].tile());
                    if (allowance != null) allowance.debit(debits[s]);
                }
                // the meters show what arrived, as in a window
                double[] given = new double[sources.length], highest = new double[receivers.length], lost = new double[sources.length];
                double carried = 0, most = 0;
                for (int d = 0; d < result.deliveries(); d++) {
                    given[result.source(d)] += result.arrived(d);
                    if (result.meeting(d) >= 0) {   // a block beside the source gets its energy without a cable
                        lost[result.source(d)] += result.lostOn(d);
                        carried += result.arrived(d);
                        most = Math.max(most, shown[result.source(d)]);
                    }
                    highest[result.receiver(d)] = Math.max(highest[result.receiver(d)], shown[result.source(d)]);
                }
                for (int s = 0; s < sources.length; s++) if (!debits[s].isZero()) {
                    sources[s].tally().add(grid, EnergyAmount.ZERO, 0, given[s], shown[s]);
                    sources[s].tally().lose(lost[s]);
                }
                for (int r = 0; r < receivers.length; r++) {
                    if (credits[r].isZero()) continue;
                    in.add(credits[r]);
                    receivers[r].tally().add(grid, credits[r], credits[r].toDouble(), 0, highest[r]);
                    var ledger = inputLedger(receivers[r]);
                    if (ledger != null) ledger.countNativeInput(credits[r]);
                }
                member.cables.meter().add(grid.sampleTick, carried, result.dissipated().toDouble(), most);
                grid.islandFlows.add(new RunFlow(member.cables, flow));
                cables();
                for (var port : moved) if (port.transformer() != null)
                    engine.afterCommit(level, port.tile(), ((IndependentTransformerBlockEntity) port.tile())::markNetworkChanged);
                grid.balanceWrites++;
                engine.settlement.committed(out.toAmount(), in.toAmount(), result.dissipated(), result.deliveries(), 0);
                shock();
                for (int r = 0; r < receivers.length; r++) {
                    var foreign = receivers[r].foreign();
                    if (foreign != null && foreign.hands() && !credits[r].isZero()) engine.foreignSide.handForeign(level, grid, foreign);
                }
                // the blocks that another run or a window reaches must show their new balance to it
                var again = new ArrayList<Port>();
                for (var port : moved) if (table.reached(port.position())) again.add(port);
                if (!again.isEmpty() && !engine.portReader.refreshInPlace(level, grid, prepareDemand, again, ports)) current = false;
            }

            /** The protective cables measure, the detectors switch, and the cables that show that they carry energy do so. */
            private void cables() {
                var special = member.special;
                for (int g = 0; g < special.guards().length; g++) {
                    double energy = flow.energy(special.guardAt()[g]);
                    if (energy > 0) special.guards()[g].carry(energy, flow.highest(special.guardAt()[g]));
                }
                for (int d = 0; d < special.detectors().length; d++) {
                    var detector = special.detectors()[d];
                    if (!detector.isRemoved() && flow.energy(special.detectorAt()[d]) > 0) engine.afterCommit(level, detector, detector::delivered);
                }
                long now = level.getGameTime();
                if (special.showing().length == 0 || now - member.passedAt < PASS_REFRESH_TICKS && now >= member.passedAt) return;
                member.passedAt = now;
                for (int i = 0; i < special.showing().length; i++) {
                    if (flow.energy(special.showingAt()[i]) <= 0) continue;
                    var conductor = special.showing()[i];
                    try { conductor.onEnergyPass(); }
                    catch (RuntimeException error) { engine.callbackFailed(level, conductor instanceof BlockEntity be ? be.getBlockPos() : null, error); }
                }
            }

            /** Shocks for whoever stands next to a cable whose packets its insulation does not hold. */
            private void shock() {
                var special = member.special;
                if (special.bareBox() == null || loudest <= member.facts.minAbsorption() || !IndependentEnergyMode.enetShockDamage()) return;
                var near = level.getEntitiesOfClass(LivingEntity.class, special.bareBox(), living -> living.isAlive() && !living.isSpectator());
                if (near.isEmpty()) return;
                var route = new ShockRoute(sources[0].position(), receivers[0].position());
                for (var living : near) {
                    var body = living.getBoundingBox();
                    double worst = 0;
                    // the cables whose centre is within 1.5 blocks of the body
                    for (int x = Mth.ceil(body.minX - 2); x < body.maxX + 1; x++) for (int y = Mth.ceil(body.minY - 2); y < body.maxY + 1; y++)
                        for (int z = Mth.ceil(body.minZ - 2); z < body.maxZ + 1; z++) {
                            int cable = member.cables.index(new ConductorRegistry.Position(x, y, z));
                            int bare = cable < 0 ? -1 : Arrays.binarySearch(special.bareAt(), cable);
                            if (bare >= 0) worst = Math.max(worst, pressure.exposure(cable, special.absorbs()[bare]));
                        }
                    if (worst > 0) grid.shocks.add(route, living, worst);
                }
            }
        }
    }

    /** What went through the cables of one run in one settlement of {@code WorldGrid.sampleTick}. */
    record RunFlow(ConductorRegistry.Run cables, IslandFlow flow) { }
}
