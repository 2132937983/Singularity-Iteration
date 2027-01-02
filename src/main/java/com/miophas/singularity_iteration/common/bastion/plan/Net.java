// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 0.1.11.470 (BASTION): which facility belongs to which armory. Put down is connected: a facility joins the nearest armory of its owner within {@link #REACH}, and it
 * stays with that one; an armory that is built later takes only what stands alone. Nothing here looks at the world: the blocks say when they come, go, wake and sleep,
 * and only what changed is worked on.
 *
 * <p>Asleep is not gone. A facility whose chunk is unloaded keeps its place and is shown as it was last known; only a block that was really taken away is removed.
 */
public final class Net {
    public static final int REACH = 48;

    public enum Kind { STORE, BAY, RACK, CELL, TRACK, DECK, GATE, ARCH, TABLE }

    /** team: who it works for; facilities only join an armory of the same team. */
    public record Node(long id, long team, Kind kind, int world, int x, int y, int z) {
        double far(Node o) { double a = x - o.x, b = y - o.y, c = z - o.z; return a * a + b * b + c * c; }
    }

    private record Cell(int world, int x, int z) { }

    private final Map<Long, Node> nodes = new HashMap<>();
    private final Map<Cell, Set<Long>> stores = new HashMap<>();
    private final Map<Long, Long> hub = new HashMap<>();
    private final Map<Long, Set<Long>> members = new HashMap<>();
    private final Map<Long, Set<Long>> alone = new HashMap<>();      // by team
    private final Set<Long> asleep = new HashSet<>(), changed = new LinkedHashSet<>();

    /** A block was placed, or a saved one is known again. Twice is once. */
    public void put(Node n) {
        Node o = nodes.get(n.id);
        if (n.equals(o)) return;
        if (o != null) remove(o.id);
        nodes.put(n.id, n);
        if (n.kind == Kind.STORE) {
            stores.computeIfAbsent(cell(n), k -> new LinkedHashSet<>()).add(n.id);
            members.put(n.id, new LinkedHashSet<>());
            changed.add(n.id);
            for (long a : Set.copyOf(alone.getOrDefault(n.team, Set.of()))) if (near(nodes.get(a), n)) join(a, n.id);
        } else settle(n);
    }

    /** The block is gone for good. What belonged to an armory looks for another one. */
    public void remove(long id) {
        Node n = nodes.remove(id);
        if (n == null) return;
        asleep.remove(id);
        if (n.kind == Kind.STORE) {
            Cell c = cell(n);
            Set<Long> s = stores.get(c);
            s.remove(id);
            if (s.isEmpty()) stores.remove(c);
            changed.add(id);
            for (long m : members.remove(id)) { hub.remove(m); settle(nodes.get(m)); }
        } else leave(n);
    }

    /** The chunk of a node was loaded or unloaded. */
    public void wake(long id, boolean awake) {
        if (!nodes.containsKey(id) || (awake ? !asleep.remove(id) : !asleep.add(id))) return;
        changed.add(hub.getOrDefault(id, id));
    }

    /** The player says where it belongs. false: too far, or not his. */
    public boolean assign(long id, long store) {
        Node n = nodes.get(id), s = nodes.get(store);
        if (n == null || s == null || n.kind == Kind.STORE || s.kind != Kind.STORE || n.team != s.team || !near(n, s)) return false;
        leave(n);
        join(id, store);
        return true;
    }

    public Node node(long id) { return nodes.get(id); }
    /** Null: nobody knows it. */
    public Kind kind(long id) { return nodes.containsKey(id) ? nodes.get(id).kind : null; }

    public boolean awake(long id) { return nodes.containsKey(id) && !asleep.contains(id); }
    /** 0: it stands alone. */
    public long hub(long id) { return hub.getOrDefault(id, 0L); }
    public Collection<Long> members(long store) { return java.util.Collections.unmodifiableCollection(members.getOrDefault(store, Set.of())); }
    public int size() { return nodes.size(); }

    /** The armories whose picture is out of date, once. */
    public Set<Long> changed() {
        Set<Long> r = new LinkedHashSet<>(changed);
        changed.clear();
        return r;
    }

    private static boolean near(Node a, Node b) { return a.world == b.world && a.far(b) <= (double) REACH * REACH; }
    private static Cell cell(Node n) { return new Cell(n.world, Math.floorDiv(n.x, REACH), Math.floorDiv(n.z, REACH)); }

    private void settle(Node n) {
        Node best = null;
        Cell c = cell(n);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (long s : stores.getOrDefault(new Cell(n.world, c.x + dx, c.z + dz), Set.of())) {
            Node o = nodes.get(s);
            if (o.team == n.team && near(n, o) && (best == null || n.far(o) < n.far(best) || n.far(o) == n.far(best) && o.id < best.id)) best = o;
        }
        if (best != null) join(n.id, best.id); else alone.computeIfAbsent(n.team, k -> new LinkedHashSet<>()).add(n.id);
    }

    private void join(long id, long store) {
        hub.put(id, store);
        members.get(store).add(id);
        lonely(nodes.get(id));
        changed.add(store);
    }

    private void leave(Node n) {
        Long h = hub.remove(n.id);
        if (h != null) { members.get(h).remove(n.id); changed.add(h); }
        lonely(n);
    }

    private void lonely(Node n) {
        Set<Long> s = alone.get(n.team);
        if (s != null && s.remove(n.id) && s.isEmpty()) alone.remove(n.team);
    }

    /** For tests: what must always be true. */
    void check() {
        int in = 0;
        for (var e : members.entrySet()) for (long m : e.getValue()) {
            in++;
            Node a = nodes.get(m), b = nodes.get(e.getKey());
            if (a == null || b == null || hub(m) != b.id || a.team != b.team || !near(a, b)) throw new AssertionError("a member that is none: " + m);
        }
        int lonely = 0;
        for (var s : alone.values()) for (long m : s) { lonely++; if (hub.containsKey(m) || !nodes.containsKey(m)) throw new AssertionError("alone and not alone: " + m); }
        long all = nodes.values().stream().filter(n -> n.kind != Kind.STORE).count();
        if (in != hub.size() || in + lonely != all) throw new AssertionError(in + " members, " + lonely + " alone, " + all + " facilities");
        for (var s : alone.entrySet()) for (long m : s.getValue()) for (long h : members.keySet()) if (nodes.get(h).team == s.getKey() && near(nodes.get(m), nodes.get(h))) throw new AssertionError("alone beside an armory: " + m);
    }
}
