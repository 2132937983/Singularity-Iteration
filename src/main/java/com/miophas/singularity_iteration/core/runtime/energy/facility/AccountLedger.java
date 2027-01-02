// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.facility;

import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 0.1.11.473: one energy account behind many ports. The account is the only authority. What a port holds is a loan: {@link #open}
 * cuts the balance into loans and the free room into allowances, never more than there is, and {@link #close} books what each
 * port really moved. Ports therefore cannot spend the same EU twice, however many networks they serve.
 *
 * <p>When there is enough, every port may move its full limit. When there is not, the ports share by what they used in the last
 * tick (max-min fair): one that needs little gets it all, the others split the rest, and an idle port keeps a small part, so that
 * it can start.
 *
 * <p>0.1.11.481: what a tick moved is added to the account at the moment it is booked, so a port that leaves before the tick is over
 * (broken, or its chunk unloaded) is still counted, once. These records stop at {@link EnergyAmount#MAX}; the balance never needs
 * that. A quote ({@code simulate}) is exactly what the same call then does.
 *
 * <p>It knows no world and no blocks. Not thread safe: server thread only.
 */
public final class AccountLedger {
    /** What the account sees of a port: a store that the network fills and drains. */
    public interface Store {
        /** What is in the store now. */
        EnergyAmount held();
        /** Sets the store: {@code amount} EU in it, {@code capacity} at most, and the limits a tick. */
        void lend(long amount, long capacity, long maxReceive, long maxExtract);
    }

    /** One port of the account. */
    public static final class Port {
        private final Store store;
        private long outLimit, inLimit, loan, room;
        private boolean open, drained, filled;
        private EnergyAmount gave = EnergyAmount.ZERO, took = EnergyAmount.ZERO, gaveLast = EnergyAmount.ZERO, tookLast = EnergyAmount.ZERO;
        private boolean wantsMore = true, offersMore = true;
        /** The account that {@link #gave} and {@link #took} are about, and its tick. */
        private AccountLedger home;
        private long turn;

        public Port(Store store) { this.store = store; }

        /** EU a tick that this port may give and take; the next {@link AccountLedger#open} uses it. */
        public void limits(long out, long in) {
            if (out < 0 || in < 0) throw new IllegalArgumentException("Negative port limit");
            outLimit = out; inLimit = in;
        }
        public long outLimit() { return outLimit; }
        public long inLimit() { return inLimit; }
        /** The loan and the allowance of the last {@link AccountLedger#open}. */
        public long loan() { return loan; }
        public long room() { return room; }
        /** What the port gave to and took from the networks in the last full tick. */
        public EnergyAmount gave() { return gaveLast; }
        public EnergyAmount took() { return tookLast; }
        /** Whether the last full tick used up the whole loan, or the whole allowance. */
        public boolean wantsMore() { return wantsMore; }
        public boolean offersMore() { return offersMore; }
    }

    private final List<Port> ports = new ArrayList<>();
    private EnergyAmount balance;
    private long capacity, reserve, lent, promised;
    private boolean opened, halted;
    private EnergyAmount generated = EnergyAmount.ZERO, consumed = EnergyAmount.ZERO, generatedLast = EnergyAmount.ZERO, consumedLast = EnergyAmount.ZERO,
        gave = EnergyAmount.ZERO, took = EnergyAmount.ZERO, gaveLast = EnergyAmount.ZERO, tookLast = EnergyAmount.ZERO;
    private long turns;

    public AccountLedger(EnergyAmount balance, long capacity) {
        this.balance = balance;
        setCapacity(capacity);
    }

    public EnergyAmount balance() { return balance; }
    public long capacity() { return capacity; }
    public long reserve() { return reserve; }
    public List<Port> ports() { return List.copyOf(ports); }
    public int portCount() { return ports.size(); }
    public EnergyAmount generatedLastTick() { return generatedLast; }
    public EnergyAmount consumedLastTick() { return consumedLast; }
    public EnergyAmount gaveLastTick() { return gaveLast; }
    public EnergyAmount tookLastTick() { return tookLast; }

    /** A smaller capacity than the balance destroys nothing: the account just takes nothing until there is room again. */
    public void setCapacity(long eu) {
        if (eu < 0) throw new IllegalArgumentException("Negative capacity");
        capacity = eu;
    }

    /** EU that the ports never give away: for the facility itself, for example to start again. */
    public void setReserve(long eu) {
        if (eu < 0) throw new IllegalArgumentException("Negative reserve");
        reserve = eu;
    }

    /** While halted the ports get nothing; the balance stays. */
    public void halt(boolean yes) { halted = yes; }
    public boolean halted() { return halted; }

    /**
     * Connects a port. In the tick in which it left it goes on with its counts, because its limits are for the whole tick; otherwise
     * it begins anew: what it did before is in the record of that tick.
     */
    public void add(Port port) {
        if (ports.contains(port)) throw new IllegalArgumentException("Port added twice");
        if (port.open) throw new IllegalArgumentException("Port of another account");
        ports.add(port);
        if (port.home == this && port.turn == turns) return;
        port.home = this; port.turn = turns;
        port.gave = port.took = port.gaveLast = port.tookLast = EnergyAmount.ZERO;
        port.drained = port.filled = false;
        port.wantsMore = port.offersMore = true;
    }

    /** Books what the port still has to settle and lets it go; its store is left empty. */
    public void remove(Port port) {
        if (!ports.remove(port)) return;
        settle(port);
        port.store.lend(0, 0, 0, 0);
    }

    /** Everything that the ports hold goes back into the account. Afterwards the balance is exact, for a save for example. */
    public void close() {
        if (!opened) return;
        for (var port : ports) settle(port);
        opened = false;
        lent = promised = 0;
    }

    /** After an error: books what can be booked and takes every loan back, so that no store keeps EU that the account has as well. */
    public void shut() {
        close();
        for (var port : ports) port.store.lend(0, 0, 0, 0);
    }

    /** What the ports would return if they were closed now; changes nothing. */
    public EnergyAmount exactBalance() {
        var exact = balance;
        for (var port : ports) if (port.open) exact = exact.subtract(EnergyAmount.of(port.loan)).add(port.store.held());
        return exact;
    }

    private void settle(Port port) {
        if (!port.open) return;
        var held = port.store.held();
        var loan = EnergyAmount.of(port.loan);
        int change = held.compareTo(loan);
        if (change > 0) {
            var in = held.subtract(loan);
            balance = balance.add(in);   // the only step that could fail is the first one
            port.took = port.took.addCapped(in);
            took = took.addCapped(in);
        } else if (change < 0) {
            var out = loan.subtract(held);
            balance = balance.subtract(out);
            port.gave = port.gave.addCapped(out);
            gave = gave.addCapped(out);
        }
        port.open = false;
        // once in a tick is enough: FE cables pull before the networks settle and get a second loan that they do not see
        port.drained |= port.loan > 0 && held.whole() == 0;
        port.filled |= port.room > 0 && held.compareTo(EnergyAmount.of(port.loan + port.room)) >= 0;
        lent -= port.loan; promised -= port.room;
        port.loan = port.room = 0;
    }

    /** A tick is over: what it moved becomes the record of the last tick. Call it between {@link #close} and {@link #open}. */
    public void nextTick() {
        if (opened) throw new IllegalStateException("Close the account first");
        turns++;
        for (var port : ports) {
            port.turn = turns;
            port.gaveLast = port.gave; port.tookLast = port.took;
            // a port that had nothing to lend may have been asked: it counts as one that wants more
            port.wantsMore = port.drained || port.gave.isZero() && balance.whole() == 0;
            port.offersMore = port.filled || port.took.isZero() && balance.whole() >= capacity;
            port.gave = port.took = EnergyAmount.ZERO;
            port.drained = port.filled = false;
        }
        generatedLast = generated; consumedLast = consumed; gaveLast = gave; tookLast = took;
        generated = consumed = gave = took = EnergyAmount.ZERO;
    }

    /** Cuts the balance into loans and the room into allowances. */
    public void open() {
        if (opened) throw new IllegalStateException("The account is open");
        int n = ports.size();
        opened = true;
        lent = promised = 0;
        long[] limits = new long[n], wants = new long[n], loans = new long[n], rooms = new long[n];
        if (!halted && n > 0) {
            for (int i = 0; i < n; i++) {
                var port = ports.get(i);
                limits[i] = Math.max(0, port.outLimit - port.gave.whole());
                wants[i] = want(port.wantsMore || port.drained, port.gaveLast);
            }
            share(Math.max(0, balance.whole() - reserve), limits, wants, loans, turns);
            for (int i = 0; i < n; i++) {
                var port = ports.get(i);
                limits[i] = Math.max(0, port.inLimit - port.took.whole());
                wants[i] = want(port.offersMore || port.filled, port.tookLast);
            }
            share(balance.roomBelow(capacity).whole(), limits, wants, rooms, turns);
        }
        for (int i = 0; i < n; i++) {
            var port = ports.get(i);
            long loan = loans[i], room = Math.min(rooms[i], Long.MAX_VALUE - loan);
            port.store.lend(loan, loan + room, port.inLimit, port.outLimit);
            port.loan = loan; port.room = room; port.open = true;   // only a loan that was really given is booked
            lent += loan; promised += room;
        }
    }

    private static long want(boolean more, EnergyAmount used) {
        if (more) return Long.MAX_VALUE;
        long whole = used.whole();
        return whole > Long.MAX_VALUE / 2 ? Long.MAX_VALUE : whole + whole / 8 + 1;
    }

    /**
     * Shares {@code pool} among ports. Enough for every limit: each gets its limit. Else max-min fair by {@code wants}, each at
     * least a quarter of an equal share; what is left then goes, equally, to whoever can still take it. The sum never exceeds
     * {@code pool}, no port gets more than its limit, and {@code turn} moves the odd EU around.
     */
    static void share(long pool, long[] limits, long[] wants, long[] out, long turn) {
        int n = limits.length;
        Arrays.fill(out, 0);
        if (n == 0 || pool <= 0) return;
        boolean enough = true;
        long left = pool;
        for (long limit : limits) { if (limit > left) { enough = false; break; } left -= limit; }
        if (enough) { System.arraycopy(limits, 0, out, 0, n); return; }
        long floor = pool / n / 4;
        long[] room = new long[n];
        for (int i = 0; i < n; i++) room[i] = Math.min(limits[i], Math.max(wants[i], floor));
        left = level(pool, room, out, turn);
        if (left <= 0) return;
        for (int i = 0; i < n; i++) room[i] = limits[i] - out[i];
        level(left, room, out, turn);
    }

    /** Max-min fair: adds to {@code out} up to {@code room} each and returns what is left of {@code pool}. */
    private static long level(long pool, long[] room, long[] out, long turn) {
        int n = room.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        // equal wants: the turn decides who is first and so who gets the odd EU
        Arrays.sort(order, (a, b) -> room[a] != room[b] ? Long.compare(room[a], room[b])
            : Long.compare(Math.floorMod(a - turn, (long) n), Math.floorMod(b - turn, (long) n)));
        for (int k = 0; k < n && pool > 0; k++) {
            int i = order[k];
            long parts = n - k, part = pool / parts + (pool % parts > 0 ? 1 : 0), given = Math.min(room[i], part);
            out[i] += given;
            pool -= given;
        }
        return pool;
    }

    /** EU made inside the facility: returns what fits. It may take back allowances that the ports did not use yet. */
    public long generate(long eu, boolean simulate) {
        if (eu <= 0) return 0;
        long fits = Math.min(eu, exactBalance().roomBelow(capacity).whole());
        if (simulate || fits <= 0) return Math.max(0, fits);
        boolean recall = opened && fits > balance.roomBelow(capacity).whole() - promised;
        if (recall) { close(); fits = Math.min(eu, balance.roomBelow(capacity).whole()); }
        balance = balance.add(EnergyAmount.of(fits));
        generated = generated.addCapped(EnergyAmount.of(fits));
        if (recall) open();
        return fits;
    }

    /** Moves up to {@code eu} EU into {@code target}: as much as both accounts can, and both book the same. */
    long transfer(AccountLedger target, long eu) {
        if (target == this) return 0;
        long moved = target.generate(consume(eu, true), true);
        if (moved <= 0) return 0;
        // both quotes are kept, so nothing has to be given back
        consume(moved, false);
        target.generate(moved, false);
        return moved;
    }

    /** EU spent inside the facility, the reserve included: returns what was paid. It may take back loans that the ports did not use yet. */
    public long consume(long eu, boolean simulate) {
        if (eu <= 0) return 0;
        long paid = Math.min(eu, exactBalance().whole());
        if (simulate || paid <= 0) return paid;
        boolean recall = opened && paid > balance.whole() - lent;
        if (recall) { close(); paid = Math.min(eu, balance.whole()); }
        balance = balance.subtract(EnergyAmount.of(paid));
        consumed = consumed.addCapped(EnergyAmount.of(paid));
        if (recall) open();
        return paid;
    }
}
