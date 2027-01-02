// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import java.math.BigInteger;
import java.util.List;

/**
 * 0.1.11.477: how a substation shares energy among the lines that it joins. Its cabinets hold one direct-current bus together, and
 * how full the bus is says what every line shall do, as in a real direct-current microgrid (the bus voltage is the signal):
 * <ul>
 *   <li>below {@link #LOW} percent it asks every line, batteries too, as a load asks;</li>
 *   <li>from there to {@link #HIGH} percent it asks as a load, but only what does not come out of batteries;</li>
 *   <li>above, it takes only what is left over, and only that part charges the batteries of other lines.</li>
 * </ul>
 * So generators of one line feed the loads of another first and its batteries after that, batteries of one line feed the loads of
 * another when no generator can, and no battery is emptied into another. A cabinet works in one direction at a time: a line that
 * got energy is asked for none in the next {@link #HOLD} ticks, so nothing goes around in it.
 *
 * <p>A cabinet is made of {@link #MODULES} converter modules of one packet a tick, and only as many of them work as the flow needs
 * (real converters shed phases in the same way). The bus is as large as {@link #SPAN} ticks of the modules at work. So a small
 * flow does not have to fill a large bus first. Pure arithmetic: no world access.
 */
public final class HubRule {
    /** Percent of the bus. */
    public static final int LOW = 40, HIGH = 60;
    /** Packets a tick of a cabinet: as much as eight transformers. */
    public static final int MODULES = 32;
    /** The bus is full with this many ticks of output. Shorter, and two stations on one line would pass energy to and fro. */
    public static final int SPAN = 24;
    public static final int HOLD = 20;
    /** With a more important line in the station, a normal line gets nothing below this percent, a deferrable one below the second. */
    static final int NORMAL_FROM = 8, DEFERRABLE_FROM = 25;
    private static final int MOST = 1000, NOTHING_LOW = 100, NOTHING_HIGH = 0;
    private static final BigInteger WHOLE = BigInteger.ONE.shiftLeft(EnergyAmount.FRACTION_BITS);

    private HubRule() { }

    /** What a cabinet sees of its line. {@code id}: equal for two cabinets on one line, -1 for none. */
    public record Line(int id, long packet, int lowest, int highest) {
        /** No line, or one that nothing is known about yet: the smallest packet harms nothing. */
        public static final Line NONE = new Line(-1, 32, NOTHING_LOW, NOTHING_HIGH);
        /** The id of a cabinet whose front touches a machine without a cable. */
        public static final int TOUCHING = -2;
        /** A line without storage. */
        public static Line of(int id, long packet) { return new Line(id, packet, NOTHING_LOW, NOTHING_HIGH); }
    }

    /** One cabinet of the station. */
    public interface Cabinet {
        EnergyAmount stored();
        long capacity();
        Line line();
        /** Switched on, and something is connected. */
        boolean open();
        /** 0 critical, 1 normal, 2 deferrable. */
        int priority();
        /** Moves energy between the cabinets of one station: takes out (negative) or puts in, exactly. */
        void move(BigInteger units);
        Memory memory();
    }

    /** What the rule remembers of a cabinet from tick to tick. */
    public static final class Memory {
        private EnergyAmount after;
        private long sentAt = Long.MIN_VALUE / 2;
        /** What its line got from it (positive) or gave to it in the last tick. */
        private double sent;
        private int modules = 1, strained;
        private long busyAt;
        private State state = State.OFF;
        public double sent() { return sent; }
        public State state() { return state; }
        /** The converter modules at work. */
        public int modules() { return modules; }
        /** After a restart: as many as before, so the bus is not taken for overfull. */
        public void restore(int modules) { this.modules = Integer.highestOneBit(Math.clamp(modules, 1, MODULES)); }
    }

    /**
     * What a cabinet does in the next settlement.
     *
     * @param level how full the bus is, in percent (more than 100 when the lines need a smaller bus than it holds)
     * @param asks what it asks for as a load does
     * @param fromStorage whether batteries give to it
     * @param takes the most it takes in this tick, 0 while its line gets energy from it
     * @param gives whether its line gets energy
     * @param spare the part of its store that may charge batteries
     * @param lowest the fill of the emptiest storage behind it, in percent
     * @param highest that of the fullest
     */
    public record State(int level, long asks, boolean fromStorage, long takes, boolean gives, long spare, int lowest, int highest) {
        public static final State OFF = new State(0, 0, false, 0, false, 0, NOTHING_LOW, NOTHING_HIGH);
        /** Above this the energy is left over somewhere else; below, somebody makes it for this line. */
        public boolean surplus() { return level >= HIGH; }
    }

    /**
     * The cabinet as a source of its line. What is left over elsewhere comes before fuel, but after the generators of the line;
     * otherwise it ranks as the fullest storage behind it. {@code bus} says which other stations are on the line: between two of
     * them energy goes only from the fuller bus to the emptier one.
     */
    public static FairShareDistributor.Source source(State state, EnergyAmount budget, long packet, DispatchRule rule, int station, int bus) {
        var gives = state.gives() ? budget : EnergyAmount.ZERO;
        return new FairShareDistributor.Source(gives, packet, 0, state.surplus() ? 0 : rule.rank(true, false, state.highest()),
            true, station, bus, state.level(), DispatchRule.NO_LIMIT, FairShareDistributor.TIERS - 1, gives.subtract(gives.min(EnergyAmount.of(state.spare()))));
    }

    /** The cabinet as a receiver of its line. Fuel charges through it only what it would charge beside it. */
    public static FairShareDistributor.Receiver receiver(State state, EnergyAmount room, int station, int bus) {
        var takes = EnergyAmount.of(state.takes());
        return new FairShareDistributor.Receiver(room.min(takes), takes, 1, EnergyAmount.of(state.asks()), FairShareDistributor.NORMAL_TIER, state.fromStorage(),
            station, bus, state.level(), state.lowest());
    }

    /** One tick of the modules at work. */
    private static long power(Cabinet cabinet) { return cabinet.line().packet() * cabinet.memory().modules; }

    /** One tick of a station: shares the energy out to the cabinets and says what each does. Returns how full the bus is (1 = full). */
    public static double turn(List<? extends Cabinet> cabinets, long now) {
        int n = cabinets.size();
        BigInteger[] have = new BigInteger[n];
        BigInteger total = BigInteger.ZERO;
        double scale = 0;
        boolean critical = false, normal = false;
        for (int i = 0; i < n; i++) {
            var cabinet = cabinets.get(i);
            var memory = cabinet.memory();
            var stored = cabinet.stored();
            have[i] = stored.units();
            total = total.add(have[i]);
            memory.sent = memory.after == null ? 0 : memory.after.compareTo(stored) >= 0 ? memory.after.subtract(stored).toDouble() : -stored.subtract(memory.after).toDouble();
            if (memory.sent > 1e-6) memory.sentAt = now;
            if (!cabinet.open()) continue;
            double flow = Math.abs(memory.sent);
            // two ticks in a row: between two stations energy moves in single bursts, which need no more modules
            memory.strained = flow * 2 > power(cabinet) ? memory.strained + 1 : 0;
            if (memory.strained >= 2) { memory.modules = Math.min(MODULES, memory.modules * 2); memory.strained = 0; }
            if (flow * 8 > power(cabinet)) memory.busyAt = now;
            scale += (double) power(cabinet) * SPAN;
            critical |= cabinet.priority() == 0;
            normal |= cabinet.priority() == 1;
        }
        double held = EnergyAmount.fromUnits(total).toDouble();
        // modules without work go off, but never so that what the bus holds would count as left over
        for (var cabinet : cabinets) if (cabinet.open() && cabinet.memory().modules > 1 && now - cabinet.memory().busyAt > HOLD) {
            double less = scale - (double) power(cabinet) / 2 * SPAN;
            if (held * 100 > less * LOW) continue;
            cabinet.memory().modules /= 2;
            scale = less;
        }
        if (scale > 0) spread(cabinets, have, total);
        double part = scale <= 0 ? 0 : held / scale;
        int level = (int) Math.min(MOST, Math.floor(part * 100)), askers = 0;
        for (var cabinet : cabinets) if (cabinet.open() && !holds(cabinets, cabinet, now)) askers++;
        for (int i = 0; i < n; i++) {
            var cabinet = cabinets.get(i);
            var memory = cabinet.memory();
            memory.after = cabinet.stored();
            if (!cabinet.open()) { memory.state = State.OFF; continue; }
            long takes = 0, asks = 0;
            int lowest = NOTHING_LOW, highest = NOTHING_HIGH;
            boolean joins = false;
            for (var other : cabinets) if (other != cabinet && other.open() && (other.line().id() < 0 || other.line().id() != cabinet.line().id())) {
                joins = true;
                lowest = Math.min(lowest, other.line().lowest());
                highest = Math.max(highest, other.line().highest());
            }
            if (joins && !holds(cabinets, cabinet, now)) {
                long room = Math.max(0, cabinet.capacity() - memory.after.whole() - 1);
                takes = Math.min(Math.min(room, power(cabinet)), (long) Math.ceil(Math.max(0, scale - held) / askers));
                asks = Math.min(takes, (long) Math.ceil(Math.max(0, scale * HIGH / 100 - held) / askers));
            }
            int from = cabinet.priority() == 2 && (critical || normal) ? DEFERRABLE_FROM : cabinet.priority() == 1 && critical ? NORMAL_FROM : 0;
            long spare = part * 100 <= HIGH ? 0 : (long) (memory.after.toDouble() * (1 - HIGH / 100.0 / part));
            // a station with one line has nothing to do there: what it still holds is left over, and goes back
            memory.state = joins ? new State(level, asks, part * 100 < LOW, takes, part * 100 >= from, spare, lowest, highest)
                : new State(MOST, 0, false, 0, true, memory.after.whole() + 1, lowest, highest);
        }
        return part;
    }

    /** Whether the line of this cabinet got energy from the station a moment ago. */
    private static boolean holds(List<? extends Cabinet> cabinets, Cabinet cabinet, long now) {
        int line = cabinet.line().id();
        for (var other : cabinets) if ((other == cabinet || line >= 0 && other.line().id() == line) && now - other.memory().sentAt < HOLD) return true;
        return false;
    }

    /** Every cabinet gets the same number of ticks of its output; a closed one gets nothing. */
    private static void spread(List<? extends Cabinet> cabinets, BigInteger[] have, BigInteger total) {
        int n = have.length;
        BigInteger[] target = new BigInteger[n];
        BigInteger weights = BigInteger.ZERO, left = total;
        for (var cabinet : cabinets) if (cabinet.open()) weights = weights.add(BigInteger.valueOf(power(cabinet)));
        for (int i = 0; i < n; i++) {
            var cabinet = cabinets.get(i);
            target[i] = !cabinet.open() ? BigInteger.ZERO
                : total.multiply(BigInteger.valueOf(power(cabinet))).divide(weights).min(BigInteger.valueOf(cabinet.capacity()).multiply(WHOLE));
            left = left.subtract(target[i]);
        }
        // the rest of the division, and what one cabinet cannot hold
        for (int pass = 0; pass < 2 && left.signum() > 0; pass++) for (int i = 0; i < n && left.signum() > 0; i++) {
            if (pass == 0 && !cabinets.get(i).open()) continue;
            BigInteger put = BigInteger.valueOf(cabinets.get(i).capacity()).multiply(WHOLE).subtract(target[i]).min(left);
            if (put.signum() <= 0) continue;
            target[i] = target[i].add(put);
            left = left.subtract(put);
        }
        if (left.signum() != 0) return;
        boolean worth = false;
        for (int i = 0; i < n; i++) worth |= target[i].subtract(have[i]).abs().compareTo(WHOLE) >= 0;
        if (!worth) return;
        // first out, then in: no cabinet ever holds more than it can
        for (int i = 0; i < n; i++) if (target[i].compareTo(have[i]) < 0) cabinets.get(i).move(target[i].subtract(have[i]));
        for (int i = 0; i < n; i++) if (target[i].compareTo(have[i]) > 0) cabinets.get(i).move(target[i].subtract(have[i]));
    }

    /** The largest standard packet that a line with this limit bears, at most {@code most}. */
    public static long packet(double limit, long most) {
        long packet = 32;
        while (packet * 4 <= Math.min(limit, most)) packet *= 4;
        return packet;
    }
}
