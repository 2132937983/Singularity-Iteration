// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.SIDES;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.isStorage;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteEndpoint;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.PacketAllowance;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;

/**
 * 0.1.11.400: turns the ports of one settlement window into the sources and receivers of the fair round
 * ({@link com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor}): classes, ranks, rated inputs,
 * banks, buses and storage relays.
 */
final class FairInputs {
    private FairInputs() {}

    /**
     * Returns the EU that a source can offer to one window: the remaining
     * frozen allowance, limited by the live offer and by
     * {@code min(packetLimit, packet count)} packets.
     *
     * @return {@link EnergyAmount#ZERO} when the source has no allowance, or
     *         when its packet policy differs from the frozen policy
     */
    static EnergyAmount windowOffer(Port port, IdentityHashMap<BlockEntity, PacketAllowance> allowances, int packetLimit) {
        var allowance = allowances.get(port.tile());
        return allowance == null ? EnergyAmount.ZERO : allowance.quote(port.policy(), port.offered(), packetLimit);
    }

    /**
     * Allocates one native window with the {@link FairShareDistributor}.
     *
     * <ul>
     *   <li>Source class: 1 for a storage port, else 0 (generator, relay).</li>
     *   <li>Receiver class: 0 for a transformer and a load, 1 for storage. A
     *       storage receiver also declares its relay demand ({@code relayDemand},
     *       0.1.10.12).</li>
     *   <li>Rated input: a transformer accepts {@code outputPacket * outputPackets}
     *       (4 low packets) per tick in both modes. Another sink accepts its
     *       {@code maxReceive} per tick. The EU that the sink already received
     *       in this tick ({@link PortTally}) is subtracted. A value of 0
     *       or less means no rated limit.</li>
     *   <li>Rotation: the world time. Sources of one class take turns to give
     *       first.</li>
     * </ul>
     */
    /**
     * The sources of a fair round: the window budget, the packet size, the class (1 for storage) and, since 0.1.10.22
     * (G3), the dispatch rank and whether the source charges storage ({@link IndependentEnergyMode#dispatchMode()}):
     * merit order = must-run and relays, fuel, storage; economic = must-run and relays, storage, fuel (no charging);
     * rotation = the order before (generators and relays, storage). 0.1.11.455: a terminal can set the order of its own
     * networks ({@link DispatchRules}); the arithmetic is in {@link com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule}.
     */
    static List<FairShareDistributor.Source> fairSources(WorldGrid grid, List<Port> sources, List<EnergyAmount> budgets) {
        var server = IndependentEnergyMode.dispatchRule();
        var fairSources = new ArrayList<FairShareDistributor.Source>(sources.size());
        for (int i = 0; i < sources.size(); i++) {
            var source = sources.get(i);
            var rule = grid.dispatchRules.of(grid, source, server);
            // 0.1.11.1: a foreign battery and a bidirectional grid-tie interface supply loads only (storage rank, no
            // storage charging); a foreign block that only extracts and an importing grid-tie interface are generators
            if (source.foreign() != null || source.tile() instanceof GridExchangePort) {
                boolean loadsOnly = source.foreign() != null ? source.foreign().role != null
                    : ((GridExchangePort) source.tile()).exchangeLoadsOnly();
                fairSources.add(new FairShareDistributor.Source(budgets.get(i), source.packet(), loadsOnly ? 1 : 0,
                    loadsOnly ? rule.rank(true, false, fill(source)) : 0, !loadsOnly));   // a foreign battery keeps nothing back: it is not ours to ration
                continue;
            }
            if (source.tile() instanceof GridHub hub) {
                fairSources.add(HubRule.source(hub.hubState(), budgets.get(i), source.packet(), rule, hub.hubStation(), hubBus(grid, source)));
                continue;
            }
            boolean storage = isStorage(source);
            boolean fuel = !storage && source.transformer() == null && source.tile() instanceof IGridDispatch dispatch
                && dispatch.dispatchClass() == DispatchClass.DISPATCHABLE;
            int fill = storage ? fill(source) : 0;
            boolean peak = storage && peak(source);
            fairSources.add(new FairShareDistributor.Source(budgets.get(i), source.packet(), storage ? 1 : 0, peak ? DispatchRule.PEAK_RANK : rule.rank(storage, fuel, fill),
                rule.charges(fuel), bankGroup(source), storage ? bus(grid, source) : -1, peak ? DispatchRule.PEAK_GIVES : fill, rule.chargeLimit(fuel),
                rule.lastTier(storage, fill)));
        }
        return List.copyOf(fairSources);
    }

    /**
     * 0.1.11.275: the battery bank a port belongs to (its identity), or -1: the boxes of a bank share their energy already,
     * so the round does not let them charge each other.
     */
    static int bankGroup(Port port) {
        var pool = pool(port);
        if (pool != null) return System.identityHashCode(pool) & Integer.MAX_VALUE;   // 0.1.11.473: ports of one account
        if (port.foreign() != null || port.transformer() != null
                || !(port.tile() instanceof AbstractEnergyStorageBlockEntity box)) return -1;
        var bank = box.getBank();
        return bank != null && bank.valid() && bank.size() > 1 ? System.identityHashCode(bank) & Integer.MAX_VALUE : -1;
    }

    /** 0.1.11.476: a store for short, high power: the last to give, the first to be filled up ({@link DispatchRule#peakTakes}). */
    static boolean peak(Port port) { return port.tile() instanceof AbstractEnergyStorageBlockEntity box && box.peakStore(); }

    /** 0.1.11.473: the shared account behind a facility port, or null. */
    private static EnergyPool pool(Port port) { return port.storage() == null ? null : port.storage().scexPool(); }

    /** 0.1.11.399: how full a storage block is, in percent (the boxes of a bank share their energy, so each shows the bank's). */
    static int fill(Port port) {
        var pool = pool(port);
        if (pool != null) return pool.fillPercent();   // 0.1.11.473: the port holds a loan only
        return port.capacity() <= 0 ? 0 : (int) (100.0 * Math.min(port.quote().amount(), port.capacity()) / port.capacity());
    }

    /**
     * 0.1.11.399: the cable run that a storage block (or any box of its bank) both gives to and takes from, or -1. Storage
     * blocks of one run only level out ({@link FairShareDistributor#LEVEL_MARGIN}); one whose output leads to another run
     * charges it as always. Kept per routing view, once per bank.
     */
    static int bus(WorldGrid grid, Port port) {
        var pool = pool(port);
        if (pool == null && (port.inputs() == 0 || port.outputs() == 0 && bankGroup(port) < 0)) return -1;
        var view = grid.routingView;
        if (view == null) return -1;
        if (grid.busView != view) { grid.buses.clear(); grid.busView = view; }
        var bank = port.tile() instanceof AbstractEnergyStorageBlockEntity box && box.getBank() != null && box.getBank().valid() ? box.getBank() : null;
        Object unit = pool != null ? pool : bank != null ? bank : port.tile();
        Integer known = grid.buses.get(unit);
        if (known != null) return known;
        var gives = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
        var takes = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
        if (pool != null) for (var member : pool.members()) collectRuns(view.graph(), member.position(), member.outputs(), member.inputs(), gives, takes);
        else if (bank == null) collectRuns(view.graph(), port.position(), port.outputs(), port.inputs(), gives, takes);
        else for (var box : bank.members()) {
            int out = 0, in = 0;
            for (var side : SIDES) {
                if (box.canProvidePowerFromSide(side)) out |= 1 << side.ordinal();
                if (box.canConsumePowerFromSide(side)) in |= 1 << side.ordinal();
            }
            collectRuns(view.graph(), box.getBlockPos(), out, in, gives, takes);
        }
        int bus = -1;
        for (int run : gives) if (takes.contains(run) && (bus < 0 || run < bus)) bus = run;
        grid.buses.put(unit, bus);
        return bus;
    }

    /** 0.1.11.477: the line of a substation cabinet, as a number that no battery on it has: only other stations compare with it. */
    private static int hubBus(WorldGrid grid, Port port) {
        int run = GridSurvey.run(grid, port.position(), port.outputs() | port.inputs());
        return run < 0 ? -1 : 1 << 30 | run;
    }

    /** Adds the conductor components at the output faces of {@code at} to {@code gives} and at its input faces to {@code takes}. */
    static void collectRuns(ConductorRegistry.Snapshot graph, BlockPos at, int outputs, int inputs,
            it.unimi.dsi.fastutil.ints.IntSet gives, it.unimi.dsi.fastutil.ints.IntSet takes) {
        for (var side : SIDES) {
            int bit = 1 << side.ordinal();
            if (((outputs | inputs) & bit) == 0) continue;
            var next = point(at.relative(side));
            if (!graph.contains(next) || !graph.permits(next, side.getOpposite().ordinal())) continue;
            if ((outputs & bit) != 0) gives.add(graph.componentOf(next));
            if ((inputs & bit) != 0) takes.add(graph.componentOf(next));
        }
    }

    /**
     * The room of a receiver. 0.1.11.1: the limit of a grid-tie interface caps its SI input per tick (the fair round gives
     * other storage its room in the last stage, beyond the rated input).
     */
    static EnergyAmount room(WorldGrid grid, Port sink) {
        var space = sink.quote().exactAmount().roomBelow(sink.capacity());
        if (sink.tile() instanceof GridHub hub) return space.min(EnergyAmount.of(hub.hubState().takes()));
        if (!(sink.tile() instanceof GridExchangePort)) return space;
        var rated = ratedInput(grid, sink);
        return rated == null ? EnergyAmount.ZERO : space.min(rated);
    }

    /** The receivers of a fair round: room, rated input, class (1 for storage) and relay demand. */
    static List<FairShareDistributor.Receiver> fairReceivers(WorldGrid grid, List<Port> sinks, List<EnergyAmount> room) {
        var fairReceivers = new ArrayList<FairShareDistributor.Receiver>(sinks.size());
        for (int r = 0; r < sinks.size(); r++) {
            var sink = sinks.get(r);
            // 0.1.11.1: foreign receivers and the grid-tie interface are in the storage class (the surplus after the loads);
            // a foreign block takes what it accepts in this tick (its room), the grid-tie its rated input; a bidirectional
            // grid-tie takes nothing from storage sources
            if (sink.foreign() != null) {
                // 0.1.11.276: a block of another mod that only receives is a load (it shares with the SI loads of its tier);
                // a battery that charges takes the surplus with the storage
                int foreignClass = sink.foreign().role != null ? 1 : 0;
                fairReceivers.add(new FairShareDistributor.Receiver(room.get(r), null, foreignClass, EnergyAmount.ZERO, FairShareDistributor.NORMAL_TIER));
                continue;
            }
            if (sink.tile() instanceof GridExchangePort tie) {
                fairReceivers.add(new FairShareDistributor.Receiver(room.get(r), ratedInput(grid, sink), 1, EnergyAmount.ZERO,
                    FairShareDistributor.NORMAL_TIER, !tie.exchangeSurplusOnly()));
                continue;
            }
            if (sink.tile() instanceof GridHub hub) {
                fairReceivers.add(HubRule.receiver(hub.hubState(), room.get(r), hub.hubStation(), hubBus(grid, sink)));
                continue;
            }
            boolean storage = sink.transformer() == null && isStorage(sink);
            var relay = storage ? relayDemand(sink) : EnergyAmount.ZERO;
            if (!relay.isZero() && !feedsReceivers(grid, sink)) relay = EnergyAmount.ZERO;
            int bus = storage ? bus(grid, sink) : -1, fill = storage ? fill(sink) : 0;
            if (storage && peak(sink)) {
                fill = DispatchRule.peakTakes(fill);
                // on the line of the loads it would ask for many packets before them, only to give them back a tick later
                if (bus >= 0) relay = EnergyAmount.ZERO;
            }
            // 0.1.10.22 (G4): the load priority of the endpoint (transformers stay normal)
            int tier = sink.transformer() == null && sink.tile() instanceof ILoadPriority prioritized
                ? prioritized.loadPriority().ordinal() : FairShareDistributor.NORMAL_TIER;
            fairReceivers.add(new FairShareDistributor.Receiver(room.get(r), ratedInput(grid, sink),
                storage ? 1 : 0, relay, tier, true, bankGroup(sink), bus, fill));
        }
        return List.copyOf(fairReceivers);
    }

    /**
     * 0.1.10.20 (G2): the part of the world time that the fair round uses: the start of the visit order of
     * each source rank ({@code rotation mod size}, see {@code FairShareDistributor.sourceOrder}; 0.1.10.22: per rank).
     */
    static long rotationKey(List<FairShareDistributor.Source> sources, long rotation) {
        return FairShareDistributor.rotationKey(sources, rotation);
    }

    /**
     * 0.1.10.12: the relay demand of a storage receiver: one tick of its output
     * ({@code packet * packets}) minus the EU that it holds, or zero. A storage
     * block that feeds machines is drained every tick and asks for that tick of
     * output with load priority (stage 1 of the fair round). Until 0.1.10.11 it
     * was served only after every load that the source reached directly was full:
     * a large load next to the source (a Molecular Transformer holds 120,000,000
     * EU) starved the whole branch behind the storage block. A storage block that
     * holds more than one tick of output asks nothing with priority; its charging
     * stays behind the loads, as before.
     */
    static EnergyAmount relayDemand(Port sink) {
        var pool = pool(sink);
        if (pool != null) return pool.relayDemand();   // 0.1.11.473: a hub asks for a tick of what it passes on
        if (sink.outputs() == 0 || sink.packets() <= 0) return EnergyAmount.ZERO;
        return sink.quote().exactAmount().roomBelow(sink.policy().maximumTransfer());
    }

    /**
     * 0.1.10.12: true when the output of the storage block {@code port} reaches at
     * least one other receiver (directly or through its conductor component), so
     * its relay demand feeds machines. A storage block whose output touches nothing
     * keeps the old order (it charges after the loads). Kept per routing view; no
     * route search, only the origins of the port and the contact index of the view.
     */
    static boolean feedsReceivers(WorldGrid grid, Port port) {
        var view = grid.routingView;
        if (view == null) return false;
        if (grid.relayFeedsView != view) { grid.relayFeeds.clear(); grid.relayFeedsView = view; }
        Boolean known = grid.relayFeeds.get(port.position().asLong());
        if (known != null) return known;
        boolean feeds = false;
        var pool = pool(port);
        if (pool == null) feeds = feedsReceivers(grid, view, RouteEndpoint.of(port), at -> at.equals(port.position()));
        else {
            var own = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            for (var member : pool.members()) own.add(member.position().asLong());
            for (var member : pool.members()) {
                if (member.outputs() == 0) continue;
                feeds = feedsReceivers(grid, view, new RouteEndpoint(member.position(), member.tile(), member.inputs(), member.outputs(),
                    List.of(member.position()), port.policy()), at -> own.contains(at.asLong()));
                if (feeds) break;
            }
        }
        grid.relayFeeds.put(port.position().asLong(), Boolean.valueOf(feeds));
        return feeds;
    }

    private static boolean feedsReceivers(WorldGrid grid, Routing.RoutingView view, RouteEndpoint port, java.util.function.Predicate<BlockPos> self) {
        boolean feeds = false;
        for (var origin : NativeRoutePlan.origins(port, 0, view.graph(), grid)) {
            for (int receiver : view.contacts().at(origin.position()))
                if (!self.test(view.sinks().get(receiver).position())) { feeds = true; break; }
            if (feeds) break;
            if (origin.component() >= 0) for (var contact : view.contacts().inComponent(origin.component()))
                if (!self.test(view.sinks().get(contact.receiver()).position())) { feeds = true; break; }
            if (feeds) break;
        }
        return feeds;
    }

    /**
     * Returns the rated input of a sink that remains in this tick, or
     * {@code null} when the sink has no rated limit.
     */
    static EnergyAmount ratedInput(WorldGrid grid, Port sink) {
        long cap;
        if (sink.transformer() != null) {
            var limits = sink.transformer().limits();
            cap = limits.outputPacket() > Long.MAX_VALUE / limits.outputPackets() ? Long.MAX_VALUE
                : limits.outputPacket() * limits.outputPackets();
        } else cap = sink.quote().maxReceive();
        if (cap <= 0) return null;
        var used = sink.tally().received(grid);
        // 0.1.10.44 (I-3): FE, whole-EU and Joule input of this tick share the rated input
        var ledger = inputLedger(sink);
        if (ledger != null) used = used.add(ledger.inputThisTick());
        return used.roomBelow(cap);
    }

    /**
     * 0.1.10.44 (I-3): the FE ledger of a native sink (the same storage as {@link PortFacts#ownedStorage}), or {@code null}
     * (transformers, demand sources). Native credits are reported to it, and its FE input counts against the rated input.
     */
    static FeLedger inputLedger(Port sink) {
        if (sink.foreign() != null || sink.transformer() != null || sink.tile() instanceof DemandEnergySource) return null;
        if (sink.tile() instanceof EnergyComponentHost host) return host.energyComponent().internalLedger();
        if (sink.tile() instanceof AbstractEnergyBlockEntity machine) return machine.scexFeBridge().ledger();
        return null;
    }

    /**
     * 0.1.11.285: the smallest amounts a fair round can move: one step of its fixed-point grid (2^-24 EU), and with line loss
     * two (a credit of one step costs it and its loss, so one step left can never move).
     */
    static final EnergyAmount SMALLEST_SHARE = new EnergyAmount(0, 1L << (EnergyAmount.FRACTION_BITS - FairShareDistributor.COARSE_BITS)),
        SMALLEST_LOSSY_SHARE = SMALLEST_SHARE.add(SMALLEST_SHARE);

    /**
     * 0.1.11.285: whether an allowance has nothing a round can move. A fair round reads budgets rounded down to 2^-24 EU and,
     * with proportional line loss, moves nothing from one step; until 0.1.11.284 such a remainder still counted as energy left,
     * and its source group walked every receiver window of the tick for it (on a 5,000-cable base 95 of 118 windows a tick
     * moved nothing, and the 128-window stop ended almost every tick). The remainder (at most 1.2e-7 EU) stays with the source.
     */
    static boolean spent(PacketAllowance allowance) {
        if (allowance == null) return true;
        var smallest = IndependentEnergyMode.lineLoss() == FairShareDistributor.LineLoss.PROPORTIONAL ? SMALLEST_LOSSY_SHARE : SMALLEST_SHARE;
        return allowance.spent(smallest);
    }

    /** True when no source has an allowance left: then no window of the native pass can offer energy. */
    static boolean noAllowance(List<Port> sources, IdentityHashMap<BlockEntity, PacketAllowance> allowances) {
        for (var source : sources) {
            var allowance = allowances.get(source.tile());
            if (!spent(allowance)) return false;
        }
        return true;
    }
}
