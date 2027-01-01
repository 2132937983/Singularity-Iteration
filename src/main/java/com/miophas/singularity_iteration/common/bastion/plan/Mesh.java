// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.1.11.470 (BASTION): blocks that work as one because they touch: a rail, a wall of storage cells. Each cell says to which sides it is open; two that are open to each
 * other belong together. Adding a cell joins groups (the smaller one is renamed), taking one away looks only at the group it was in. Nothing scans the world.
 */
public final class Mesh {
    /** The six sides in the order of the game: down, up, north, south, west, east. Side {@code s ^ 1} is the opposite one. */
    private static final int[] DX = {0, 0, 0, 0, -1, 1}, DY = {-1, 1, 0, 0, 0, 0}, DZ = {0, 0, -1, 1, 0, 0};

    private static final class Cell {
        int open;
        Group group;
    }

    /** A connected piece. {@code version} goes up whenever its shape changes. */
    public static final class Group {
        private final Set<Long> cells = new HashSet<>();
        private int version;
        public Collection<Long> cells() { return java.util.Collections.unmodifiableCollection(cells); }
        public int size() { return cells.size(); }
        public int version() { return version; }
    }

    private final Map<Long, Cell> cells = new HashMap<>();
    private int looked;

    /** As the game packs a block position: 26 bits x, 26 bits z, 12 bits y. */
    public static long at(int x, int y, int z) { return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL; }
    public static int x(long p) { return (int) (p >> 38); }
    public static int y(long p) { return (int) (p << 52 >> 52); }
    public static int z(long p) { return (int) (p << 26 >> 38); }
    static long beside(long p, int s) { return at(x(p) + DX[s], y(p) + DY[s], z(p) + DZ[s]); }

    /** open: one bit per side. */
    public void put(long p, int open) {
        Cell c = cells.get(p);
        if (c != null && c.open == open) return;
        if (c != null) remove(p);
        c = new Cell();
        c.open = open;
        c.group = new Group();
        c.group.cells.add(p);
        cells.put(p, c);
        for (int s = 0; s < 6; s++) {
            Cell o = linked(p, c, s);
            if (o == null || o.group == c.group) continue;
            Group big = o.group.size() >= c.group.size() ? o.group : c.group, small = big == o.group ? c.group : o.group;
            for (long q : small.cells) cells.get(q).group = big;
            big.cells.addAll(small.cells);
            looked += small.size();
        }
        c.group.version++;
    }

    public void remove(long p) {
        Cell c = cells.remove(p);
        if (c == null) return;
        Group g = c.group;
        g.cells.remove(p);
        g.version++;
        List<Long> ends = new ArrayList<>();
        for (int s = 0; s < 6; s++) { Cell o = linked(p, c, s); if (o != null) ends.add(beside(p, s)); }
        // what its neighbours can still reach: one piece, or several; the largest keeps the name
        List<Set<Long>> parts = new ArrayList<>();
        for (long e : ends) if (parts.stream().noneMatch(q -> q.contains(e))) {
            Set<Long> part = flood(e);
            if (part.size() == g.cells.size()) return;
            parts.add(part);
        }
        parts.sort((u, v) -> v.size() - u.size());
        for (Set<Long> part : parts.subList(Math.min(1, parts.size()), parts.size())) {
            Group n = new Group();
            n.cells.addAll(part);
            n.version = 1;
            for (long q : part) cells.get(q).group = n;
            g.cells.removeAll(part);
        }
    }

    public Group group(long p) { Cell c = cells.get(p); return c == null ? null : c.group; }
    public int size() { return cells.size(); }
    /** How many cells were touched so far: the work, for measuring. */
    public int looked() { return looked; }

    /** The shortest way, both ends included; null: there is none. */
    public List<Long> route(long from, long to) {
        Cell a = cells.get(from), b = cells.get(to);
        if (a == null || b == null || a.group != b.group) return null;
        Map<Long, Long> back = new HashMap<>();
        ArrayDeque<Long> next = new ArrayDeque<>();
        back.put(to, to);
        next.add(to);
        while (!next.isEmpty() && !back.containsKey(from)) {
            long p = next.poll();
            looked++;
            Cell c = cells.get(p);
            for (int s = 0; s < 6; s++) if (linked(p, c, s) != null && back.putIfAbsent(beside(p, s), p) == null) next.add(beside(p, s));
        }
        List<Long> way = new ArrayList<>(List.of(from));
        for (long p = from; p != to; ) way.add(p = back.get(p));
        return way;
    }

    private Cell linked(long p, Cell c, int s) {
        if ((c.open >> s & 1) == 0) return null;
        Cell o = cells.get(beside(p, s));
        return o != null && (o.open >> (s ^ 1) & 1) != 0 ? o : null;
    }

    private Set<Long> flood(long from) {
        Set<Long> in = new HashSet<>();
        ArrayDeque<Long> next = new ArrayDeque<>();
        in.add(from);
        next.add(from);
        while (!next.isEmpty()) {
            long p = next.poll();
            looked++;
            Cell c = cells.get(p);
            for (int s = 0; s < 6; s++) if (linked(p, c, s) != null && in.add(beside(p, s))) next.add(beside(p, s));
        }
        return in;
    }

    /** For tests: every group is exactly what can be reached. */
    void check() {
        for (var e : cells.entrySet()) {
            Group g = e.getValue().group;
            if (!g.cells.contains(e.getKey())) throw new AssertionError("a cell outside its group");
            if (flood(e.getKey()).size() != g.size()) throw new AssertionError("a group in two pieces, or two that touch");
        }
    }
}
