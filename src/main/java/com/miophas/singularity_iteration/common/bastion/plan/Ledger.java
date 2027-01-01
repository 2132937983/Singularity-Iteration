// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.LongConsumer;

/**
 * 0.1.11.470 (BASTION): who has spoken for what. The ledger holds no equipment and is never asked where a piece is; it only makes sure that a piece is
 * promised to one order at a time, that it leaves once and arrives once, and that whatever goes wrong, each piece that is under way has a place it belongs to.
 *
 * <p>An order takes all it needs or nothing. Every step says whether it has just happened: a caller moves a piece only on {@code true}, so a message that comes
 * twice, or comes again after a restart, moves nothing twice.
 */
public final class Ledger {
    public enum Answer { TAKEN, ALREADY_OPEN, ALREADY_CLOSED, SPOKEN_FOR, NOTHING }
    public enum Phase { CLAIMED, MOVING, STRAY }

    /** One piece in one order. from: where it was taken; it goes back there when the order fails. */
    public static final class Hold {
        public final long asset, order;
        private Phase phase = Phase.CLAIMED;
        private long from;

        Hold(long asset, long order) { this.asset = asset; this.order = order; }

        public Phase phase() { return phase; }
        public long from() { return from; }
    }

    /** rank: 0 is the house itself (charging, tidying up), higher ones are people; a person's order takes over what the house has only claimed. */
    public static final class Order {
        public final long id, who, to, since, until;
        public final int rank;
        private final Map<Long, Hold> holds = new LinkedHashMap<>();

        Order(long id, long who, int rank, long to, long since, long until) { this.id = id; this.who = who; this.rank = rank; this.to = to; this.since = since; this.until = until; }

        public Collection<Hold> holds() { return java.util.Collections.unmodifiableCollection(holds.values()); }
    }

    private final TreeMap<Long, Order> orders = new TreeMap<>();
    private final Map<Long, Hold> held = new HashMap<>();
    private long next = 1;

    /** Numbers only go up. A number that was given out and is not open is closed, however long ago that was. */
    public long number() { return next++; }

    public Answer open(long id, long who, int rank, long to, long now, long until, Collection<Long> assets) {
        if (orders.containsKey(id)) return Answer.ALREADY_OPEN;
        if (id <= 0 || id >= next) throw new IllegalArgumentException("a number this ledger never gave out: " + id);
        if (id <= closedUpTo || closed.contains(id)) return Answer.ALREADY_CLOSED;
        if (assets.isEmpty()) return Answer.NOTHING;
        for (long a : assets) {
            Hold h = held.get(a);
            if (h != null && (h.phase != Phase.CLAIMED || orders.get(h.order).rank >= rank || rank == 0)) return Answer.SPOKEN_FOR;
        }
        Order o = new Order(id, who, rank, to, now, until);
        for (long a : assets) {
            Hold h = held.get(a);
            if (h != null) drop(h);
            h = new Hold(a, id);
            held.put(a, h);
            o.holds.put(a, h);
        }
        orders.put(id, o);
        return Answer.TAKEN;
    }

    /** The piece is taken out of {@code from}. Only on true may the caller take it. */
    public boolean leave(long order, long asset, long from) {
        Hold h = hold(order, asset);
        if (h == null || h.phase != Phase.CLAIMED) return false;
        h.phase = Phase.MOVING;
        h.from = from;
        return true;
    }

    /** It is where it was sent. Only on true may the caller put it there. */
    public boolean arrive(long order, long asset) {
        Hold h = hold(order, asset);
        if (h == null || h.phase != Phase.MOVING) return false;
        drop(h);
        return true;
    }

    /** The order is off. What was only claimed is free at once; what is under way is a stray until it is {@link #home}. Returns the strays. */
    public List<Hold> cancel(long order) {
        Order o = orders.get(order);
        List<Hold> strays = new ArrayList<>();
        if (o == null) return strays;
        for (Hold h : List.copyOf(o.holds.values())) {
            if (h.phase == Phase.CLAIMED) drop(h);
            else { if (h.phase == Phase.MOVING) h.phase = Phase.STRAY; strays.add(h); }
        }
        return strays;
    }

    /** A stray is safe again. Only on true may the caller put it away. */
    public boolean home(long asset) {
        Hold h = held.get(asset);
        if (h == null || h.phase != Phase.STRAY) return false;
        drop(h);
        return true;
    }

    /** Orders whose time is over are off. {@code gone} hears of each. */
    public void expire(long now, LongConsumer gone) {
        for (Order o : List.copyOf(orders.values())) if (now >= o.until && o.holds.values().stream().anyMatch(h -> h.phase != Phase.STRAY)) { cancel(o.id); gone.accept(o.id); }
    }

    /**
     * After a restart, or when a store wakes up: what is really there. A piece that is under way and lies where it came from has never left; one that lies where it was
     * sent has arrived. Places nobody can look into now say nothing, and nothing is concluded from them.
     */
    public void seen(long place, Collection<Long> assets) {
        for (long a : assets) {
            Hold h = held.get(a);
            if (h == null || h.phase == Phase.CLAIMED) continue;
            Order o = orders.get(h.order);
            if (h.phase == Phase.STRAY || place == o.to) drop(h);
            else if (place == h.from) { h.phase = Phase.CLAIMED; h.from = 0; }
        }
    }

    public Hold of(long asset) { return held.get(asset); }
    public Order order(long id) { return orders.get(id); }
    public Collection<Order> open() { return java.util.Collections.unmodifiableCollection(orders.values()); }
    public int size() { return held.size(); }

    // ------------------------------------------------------------------------------------------------ closed numbers, without a list that grows
    private final java.util.TreeSet<Long> closed = new java.util.TreeSet<>();
    private long closedUpTo;

    private void close(long id) {
        orders.remove(id);
        closed.add(id);
        while (closed.remove(closedUpTo + 1)) closedUpTo++;
    }

    /** A number was asked for and the order never came about. */
    public void unused(long id) { if (id < next && id > closedUpTo && !orders.containsKey(id)) close(id); }

    private Hold hold(long order, long asset) {
        Hold h = held.get(asset);
        return h != null && h.order == order ? h : null;
    }

    private void drop(Hold h) {
        held.remove(h.asset);
        Order o = orders.get(h.order);
        o.holds.remove(h.asset);
        if (o.holds.isEmpty()) close(o.id);
    }

    // ------------------------------------------------------------------------------------------------ on disk: numbers only
    /** {next, closedUpTo, n closed, ...}, then per order {id, who, rank, to, since, until, n, (asset, phase, from) ...}. */
    public long[] save() {
        List<Long> l = new ArrayList<>(List.of(next, closedUpTo, (long) closed.size()));
        l.addAll(closed);
        for (Order o : orders.values()) {
            l.addAll(List.of(o.id, o.who, (long) o.rank, o.to, o.since, o.until, (long) o.holds.size()));
            for (Hold h : o.holds.values()) l.addAll(List.of(h.asset, (long) h.phase.ordinal(), h.from));
        }
        return l.stream().mapToLong(Long::longValue).toArray();
    }

    /** What cannot be read is left out, order by order; a piece never gets two promises from a damaged file. */
    public static Ledger load(long[] v) {
        Ledger r = new Ledger();
        if (v.length < 3) return r;
        r.next = Math.max(1, v[0]);
        r.closedUpTo = Math.max(0, Math.min(v[1], r.next - 1));
        int i = 3;
        for (long n = v[2]; n > 0 && i < v.length; n--, i++) if (v[i] > r.closedUpTo && v[i] < r.next) r.closed.add(v[i]);
        while (i + 7 <= v.length) {
            Order o = new Order(v[i], v[i + 1], (int) v[i + 2], v[i + 3], v[i + 4], v[i + 5]);
            long n = v[i + 6];
            i += 7;
            if (n < 0 || n > (v.length - i) / 3) break;
            boolean good = o.id > r.closedUpTo && o.id < r.next && !r.closed.contains(o.id) && !r.orders.containsKey(o.id);
            for (long k = 0; k < n; k++, i += 3) {
                if (!good || r.held.containsKey(v[i]) || v[i + 1] < 0 || v[i + 1] >= Phase.values().length) continue;
                Hold h = new Hold(v[i], o.id);
                h.phase = Phase.values()[(int) v[i + 1]];
                h.from = v[i + 2];
                o.holds.put(h.asset, h);
                r.held.put(h.asset, h);
            }
            if (good && !o.holds.isEmpty()) r.orders.put(o.id, o);
        }
        return r;
    }

    /** For tests: what must always be true. */
    void check() {
        int n = 0;
        for (Order o : orders.values()) {
            if (o.holds.isEmpty()) throw new AssertionError("an order that holds nothing is still open: " + o.id);
            for (Hold h : o.holds.values()) {
                n++;
                if (held.get(h.asset) != h || h.order != o.id) throw new AssertionError("a piece with two promises: " + h.asset);
                if (h.phase != Phase.CLAIMED && h.from == 0) throw new AssertionError("under way, and nobody knows where it belongs: " + h.asset);
            }
            if (o.id <= closedUpTo || closed.contains(o.id) || o.id >= next) throw new AssertionError("open and closed: " + o.id);
        }
        if (n != held.size()) throw new AssertionError("promises without an order");
    }
}
