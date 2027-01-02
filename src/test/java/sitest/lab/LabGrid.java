package sitest.lab;

import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DomainDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode.DispatchMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.RouteCosts;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongToDoubleFunction;

/**
 * One cable run of the industrial lab: sources, storage and machines, settled every tick by the distributor of the game
 * ({@link FairShareDistributor}) in the order of the game ({@link DispatchRule}). What the lab leaves out: the world (chunks,
 * cable ratings, explosions) and the settlement windows; every port sees every other at the same line loss.
 */
final class LabGrid {
    /** Something with a buffer of whole EU on the cable. */
    static class Node {
        final String name;
        final long capacity, rate, packet;
        double stored;
        double in, out;
        /** 0 critical, 1 normal, 2 deferrable. */
        int tier = FairShareDistributor.NORMAL_TIER;
        /** 0.1.11.476: a store for short, high power. */
        boolean peak;
        Node(String name, long capacity, long rate, long packet) { this.name = name; this.capacity = capacity; this.rate = rate; this.packet = packet; }
        double room() { return Math.max(0, capacity - stored); }
    }

    /** A generator: {@code output} EU/t at a tick; one that burns fuel stands while its buffer is full, the others lose what has no room. */
    static final class Maker extends Node {
        final LongToDoubleFunction output;
        final boolean fuel;
        double made, lost, burnt;
        Maker(String name, long capacity, long rate, long packet, boolean fuel, LongToDoubleFunction output) {
            super(name, capacity, rate, packet);
            this.output = output; this.fuel = fuel;
        }
        void tick(long now) {
            double eu = output.applyAsDouble(now);
            if (eu <= 0) return;
            if (fuel && room() < eu) return;
            double kept = Math.min(eu, room());
            stored += kept; made += kept; lost += eu - kept;
            if (fuel) burnt += eu;
        }
    }

    /** A cabinet of a substation: its line, its station and what the game's {@link HubRule} told it. */
    static final class Cabinet extends Node implements HubRule.Cabinet {
        final LabGrid line;
        final int id, station;
        final HubRule.Memory memory = new HubRule.Memory();
        boolean open = true;
        EnergyAmount exact = EnergyAmount.ZERO;
        int priority = 1;
        Cabinet(String name, LabGrid line, int id, int station, long packet) {
            super(name, 1L << 25, packet * HubRule.MODULES, packet);
            this.line = line; this.id = id; this.station = station;
            line.cabinets.add(this);
        }
        @Override public EnergyAmount stored() { return exact; }
        @Override public long capacity() { return capacity; }
        @Override public boolean open() { return open; }
        @Override public int priority() { return priority; }
        @Override public HubRule.Memory memory() { return memory; }
        @Override public void move(BigInteger units) { exact = EnergyAmount.fromUnits(exact.units().add(units)); stored = value(exact); }
        /** As {@code GridSurvey.hubLine}: storage counts as it is, another station with what is behind it. */
        @Override public HubRule.Line line() {
            int lowest = 100, highest = 0;
            for (var s : line.stores) { lowest = Math.min(lowest, s.peak ? DispatchRule.peakTakes(fill(s)) : fill(s)); if (!s.peak) highest = Math.max(highest, fill(s)); }
            for (var c : line.cabinets) if (c.station != station) {
                lowest = Math.min(lowest, c.memory.state().lowest() + 1);
                highest = Math.max(highest, c.memory.state().highest() - 1);
            }
            return new HubRule.Line(id, packet, lowest, highest);
        }
    }

    final List<Maker> makers = new ArrayList<>();
    final List<Node> stores = new ArrayList<>(), loads = new ArrayList<>();
    /** 0.1.11.477: the cabinets of substations on this line. */
    final List<Cabinet> cabinets = new ArrayList<>();
    DispatchRule rule;
    /** EU lost in the line for each EU delivered: cable loss per block x blocks / packet. */
    final double loss;
    double dissipated;
    private final RouteCosts route;

    LabGrid(DispatchMode mode, int reserve, double loss) {
        rule = new DispatchRule(mode, reserve);
        this.loss = loss;
        route = new RouteCosts() {
            @Override public boolean reaches(int contact) { return true; }
            @Override public long lossMilliTo(int contact) { return Math.round(loss * 1000 * 1000); }
        };
    }

    void settle(long now) {
        for (var maker : makers) maker.tick(now);
        var from = new ArrayList<Node>();
        var sources = new ArrayList<FairShareDistributor.Source>();
        for (var m : makers) if (m.stored >= 1) {
            from.add(m);
            sources.add(new FairShareDistributor.Source(amount(Math.min(m.stored, m.rate)), 1000, 0, rule.rank(false, m.fuel, 0), rule.charges(m.fuel),
                -1, -1, 0, rule.chargeLimit(m.fuel)));
        }
        int firstStore = sources.size();
        for (var s : stores) if (s.stored >= 1) {
            from.add(s);
            sources.add(new FairShareDistributor.Source(amount(Math.min(s.stored, s.rate)), 1000, 1, s.peak ? DispatchRule.PEAK_RANK : rule.rank(true, false, fill(s)), true,
                -1, 0, s.peak ? DispatchRule.PEAK_GIVES : fill(s),
                DispatchRule.NO_LIMIT, rule.lastTier(true, fill(s))));
        }
        for (var c : cabinets) if (c.stored >= 1) {
            from.add(c);
            sources.add(HubRule.source(c.memory.state(), c.exact.min(EnergyAmount.of(c.packet * c.memory.modules())), 1000, rule, c.station, 1));
        }
        var to = new ArrayList<Node>();
        var receivers = new ArrayList<FairShareDistributor.Receiver>();
        for (var l : loads) if (l.room() >= 1) {
            to.add(l);
            receivers.add(new FairShareDistributor.Receiver(amount(l.room()), amount(l.rate), 0, EnergyAmount.ZERO, l.tier, true, -1, -1, 0));
        }
        for (var s : stores) if (s.room() >= 1) {
            to.add(s);
            receivers.add(new FairShareDistributor.Receiver(amount(s.room()), amount(s.rate), 1, EnergyAmount.ZERO, FairShareDistributor.NORMAL_TIER, true, -1, 0,
                s.peak ? DispatchRule.peakTakes(fill(s)) : fill(s)));
        }
        for (var c : cabinets) { to.add(c); receivers.add(HubRule.receiver(c.memory.state(), c.exact.roomBelow(c.capacity), c.station, 1)); }
        if (from.isEmpty() || to.isEmpty()) return;
        int[] ids = new int[from.size()], contacts = new int[to.size()];
        var routes = new ArrayList<RouteCosts>();
        for (int i = 0; i < ids.length; i++) { ids[i] = i; routes.add(route); }
        for (int i = 0; i < contacts.length; i++) contacts[i] = i;
        var shared = new ArrayList<DomainDistributor.SharedStorage>();
        for (int i = firstStore; i < from.size(); i++) {
            int own = to.indexOf(from.get(i));
            if (own >= 0) shared.add(new DomainDistributor.SharedStorage(i, own, from.get(i).capacity));
        }
        var round = FairShareDistributor.allocate(sources, List.of(new DomainDistributor.Domain(ids, routes)), contacts, receivers, shared,
            loss > 0 ? FairShareDistributor.LineLoss.PROPORTIONAL : FairShareDistributor.LineLoss.LOSSLESS, now);
        for (int i = 0; i < from.size(); i++) {
            double eu = value(round.debit(i)); from.get(i).stored -= eu; from.get(i).out += eu;
            if (from.get(i) instanceof Cabinet c) c.move(round.debit(i).units().negate());
        }
        for (int i = 0; i < to.size(); i++) {
            double eu = value(round.credit(i)); to.get(i).stored += eu; to.get(i).in += eu;
            if (to.get(i) instanceof Cabinet c) c.move(round.credit(i).units());
        }
        dissipated += value(round.dissipated());
    }

    /** Made = used + lost in the line + what the buffers hold more than at the start. */
    double made() { return makers.stream().mapToDouble(m -> m.made).sum(); }
    double stored() {
        double sum = 0;
        for (var n : makers) sum += n.stored;
        for (var n : stores) sum += n.stored;
        for (var n : loads) sum += n.stored;
        for (var n : cabinets) sum += n.stored;
        return sum;
    }

    static int fill(Node n) { return (int) (100 * n.stored / n.capacity); }
    static EnergyAmount amount(double eu) { long whole = (long) eu; return new EnergyAmount(whole, Math.min(EnergyAmount.UNITS - 1, (long) ((eu - whole) * EnergyAmount.UNITS))); }
    static double value(EnergyAmount eu) { return eu.whole() + eu.fraction() / (double) EnergyAmount.UNITS; }
}
