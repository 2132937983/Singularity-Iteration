// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/** 0.1.11.488 (BASTION IV): the buildings that come with the mod. They are made of the same blocks that anybody has, and every one of them works as soon as its last block is in place. */
public final class Works {
    private Works() { }

    /** A place that a plan says nothing about. Cell.AIR: it has to be free. */
    public static final int KEEP = -1;

    /**
     * @param low   how many layers lie below the ground one walks on, its floor among them
     * @param cells by x, then z, then y; {@link #KEEP}: whatever is there may stay
     */
    public record Plan(String id, int wide, int high, int deep, int low, int[] cells) implements Field {
        @Override public int at(int x, int y, int z) { return x < 0 || y < 0 || z < 0 || x >= wide || y >= high || z >= deep ? Cell.AIR : Math.max(0, cells[(y * deep + z) * wide + x]); }
        public boolean keeps(int x, int y, int z) { return cells[(y * deep + z) * wide + x] == KEEP; }
        /** How many blocks of each kind. */
        public Map<Integer, Integer> needs() { Map<Integer, Integer> m = new TreeMap<>(); for (int c : cells) if (c > 0) m.merge(Cell.what(c), 1, Integer::sum); return m; }
    }

    static long key(int x, int y, int z) { return (long) (x + 512) << 20 | (long) (y + 512) << 10 | z + 512; }

    private static Plan plan(String id, Consumer<Site> draw) {
        Site s = new Site();
        draw.accept(s);
        int[] lo = {1 << 20, 1 << 20, 1 << 20}, hi = {-(1 << 20), -(1 << 20), -(1 << 20)};
        for (long k : s.cells().keySet()) { int[] p = {(int) (k >> 20) - 512, (int) (k >> 10 & 1023) - 512, (int) (k & 1023) - 512}; for (int i = 0; i < 3; i++) { lo[i] = Math.min(lo[i], p[i]); hi[i] = Math.max(hi[i], p[i]); } }
        int w = hi[0] - lo[0] + 1, h = hi[1] - lo[1] + 1, d = hi[2] - lo[2] + 1;
        int[] c = new int[w * h * d];
        for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) c[(y * d + z) * w + x] = s.cells().getOrDefault(key(x + lo[0], y + lo[1], z + lo[2]), KEEP);
        return new Plan(id, w, h, d, -lo[1], c);
    }

    public static final List<String> ALL = List.of("room", "hall", "breech", "base", "cell", "well", "stack", "hangar", "command", "line");

    private static final Map<String, Plan> MADE = new java.util.concurrent.ConcurrentHashMap<>();
    public static Plan of(String id) { return MADE.computeIfAbsent(id, Works::draw); }

    private static Plan draw(String id) {
        return plan(id, switch (id) {
            case "room" -> Works::room;
            case "hall" -> Works::hall;
            case "breech" -> Works::breech;
            case "base" -> Works::base;
            case "cell" -> Works::cell;
            case "well" -> Works::well;
            case "stack" -> Works::stack;
            case "hangar" -> Works::hangar;
            case "command" -> Works::command;
            case "line" -> Works::line;
            default -> throw new IllegalArgumentException(id);
        });
    }

    /** One room: a suit behind the wall, what belongs to it on both sides, the Armory. */
    private static void room(Site s) {
        s.room(0, 0, 8, 7, 5).bones(0, 0, 8, 7, 5);
        Site back = s.at(Cell.SOUTH, 0, 0, -1);
        back.niche(3, 3, true, false).racks(0, 1, 2, 2).racks(7, 1, 2, 2);
        s.at(Cell.NORTH, 8, 0, 8).gate(3, 3, 3);
        s.at(Cell.WEST, 9, 0, 0).vault(4);
        s.lamps(2, 5, 1, 2, 6).lamps(6, 5, 1, 6, 6);
    }

    /** A hall with a nave: three suits on each side, the Armory at its end between two walls of gear. */
    private static void hall(Site s) {
        int w = 16, d = 14, h = 6;
        s.room(0, 0, w, d, h);
        for (int i = 0; i < 4; i++) for (int x : new int[]{-1, w + 1}) s.fill(Cell.FRAME, x, -1, 1 + i * 4, x, h, 1 + i * 4);
        s.bones(0, 0, w, d, h);
        for (int i = 0; i < 4; i++) s.fill(Cell.FRAME, 0, h, 1 + i * 4, w, h, 1 + i * 4);
        Site left = s.at(Cell.EAST, -1, 0, 0), right = s.at(Cell.WEST, w + 1, 0, 0), back = s.at(Cell.SOUTH, 0, 0, -1), front = s.at(Cell.NORTH, w, 0, d + 1);
        for (int i = 0; i < 3; i++) { left.niche(-4 - i * 4, 3, true, false); right.niche(2 + i * 4, 3, true, false); }
        back.fill(Cell.FRAME, -1, 4, 0, w + 1, 4, 0).vault(8).racks(1, 0, 4, 3).racks(w - 4, 0, 4, 3);
        front.gate(6, 5, 4).glass(2, 1, 2, 3).glass(13, 1, 2, 3);
        s.lamps(3, h, 2, 3, d - 1).lamps(w - 3, h, 2, w - 3, d - 1);
        for (int i = 0; i < 4; i++) for (int x : new int[]{3, w - 3}) s.set(Cell.FRAME, x, h, 1 + i * 4);
        s.line(6, 3, 6, d).line(10, 3, 10, d);
    }

    /** An octagon of steps: how far it reaches to both sides at each depth. */
    private static int reach(int r, int cut, int z) { int a = Math.abs(z); return a <= r - cut ? r : r - (a - (r - cut)); }

    /** An octagon around a shaft: Wingmen hang on its walls, and its roof opens. */
    private static void breech(Site s) {
        int r = 10, cut = 5, h = 17;
        for (int z = -r - 1; z <= r + 1; z++) {
            int out = reach(r + 1, cut, z), in = Math.abs(z) <= r ? reach(r, cut, z) : -1;
            s.fill(Cell.SHELL, -out, 0, z, out, h, z).fill(Cell.DECK, -out, -1, z, out, -1, z);
            if (in >= 0) s.fill(Cell.AIR, -in, 0, z, in, h - 1, z);
        }
        int[] sides = {Cell.SOUTH, Cell.EAST, Cell.NORTH, Cell.WEST};
        for (int k = 0; k < 4; k++) {
            Site wall = s.at(sides[k], k == 0 ? 0 : k == 1 ? -r - 1 : k == 2 ? 0 : r + 1, 0, k == 0 ? -r - 1 : k == 1 ? 0 : k == 2 ? r + 1 : 0);
            for (int x : new int[]{-5, 5}) wall.fill(Cell.FRAME, x, -1, 0, x, h, 0);
            for (int y : new int[]{5, 11}) wall.fill(Cell.FRAME, -5, y, 0, 5, y, 0);
            if (k != 2) { wall.dock(-2, 8).dock(2, 8).dock(-2, 14).dock(2, 14).niche(-1, 3, true, false); } else { wall.dock(-2, 14).dock(2, 14).glass(-2, 7, 5, 3).gate(-2, 5, 4); }
            if (k == 1 || k == 3) wall.racks(-4, 0, 2, 3).racks(3, 0, 2, 3);
        }
        s.hatch(Cell.DECK, 0, -1, 0, 2).pit(0, -2, 0, 2).hatch(Cell.SHELL, 0, h, 0, 2).rails(0, 0, 0, h - 1, 2);
        for (int x : new int[]{-6, 6}) { s.lamps(x, h, -3, x, 3); s.lamps(-3, h, x, 3, x); }
        for (int x : new int[]{-5, 5}) s.line(x, -2, x, 2);
        s.at(Cell.SOUTH, 0, 0, -r - 1).fill(Cell.UNIT, -4, 0, 0, -3, 2, 0).fill(Cell.UNIT, 3, 0, 0, 4, 2, 0);
        s.set(Cell.of(Cell.CORE, Cell.SOUTH), 7, 0, -6);
    }

    /** The whole of it: a nave with aisles. Suits below, Wingmen above, a deck that goes from the crossing up through the roof, a room that looks down on all of it. */
    private static void base(Site s) {
        int w = 16, d = 22, h = 11, m = 8, c = 11;
        int[] posts = {0, 4, 8, 14, 18, 22};
        s.fill(Cell.SHELL, -4, 0, -1, w + 4, 4, d + 1).fill(Cell.DECK, -4, -1, -1, w + 4, -1, d + 1);      // the aisles
        s.room(0, 0, w, d, h);
        s.fill(Cell.SHELL, -1, 0, -5, w + 1, h, -1).fill(Cell.DECK, -1, -1, -5, w + 1, -1, -1).fill(Cell.AIR, 0, 0, -4, w, 3, -2).fill(Cell.DECK, 0, 4, -4, w, 4, -2).fill(Cell.AIR, 0, 5, -4, w, h - 1, -2);      // behind it: stores below, the room above
        for (int z : posts) { if (z > 0 && z < d) for (int x : new int[]{-1, w + 1}) s.fill(Cell.FRAME, x, -1, z, x, h, z); s.fill(Cell.FRAME, 0, h, z, w, h, z); }
        s.fill(Cell.FRAME, -1, 4, 0, -1, 4, d).fill(Cell.FRAME, w + 1, 4, 0, w + 1, 4, d).fill(Cell.FRAME, -1, h, 0, -1, h, d).fill(Cell.FRAME, w + 1, h, 0, w + 1, h, d);
        Site left = s.at(Cell.EAST, -1, 0, 0), right = s.at(Cell.WEST, w + 1, 0, 0), back = s.at(Cell.SOUTH, 0, 0, -1), front = s.at(Cell.NORTH, w, 0, d + 1);
        for (int i = 0; i < 5; i++) {
            int a = posts[i] + 1, n = posts[i + 1] - a, mid = a + n / 2;
            left.niche(-mid - 1, 3, true, false);
            if (n > 3) right.niche(mid - 1, 3, true, false); else right.racks(a, 0, n, 3);
            left.dock(-mid, 8); right.dock(mid, 8);
            if (n > 3) { left.dock(-mid - 2, 8).dock(-mid + 2, 8).set(Cell.SHELL, -mid, 8, 0); right.dock(mid - 2, 8).dock(mid + 2, 8).set(Cell.SHELL, mid, 8, 0); }
        }
        for (int x : new int[]{-4, w + 4}) { for (int i = 1; i < 5; i++) s.fill(Cell.FRAME, x, -1, posts[i], x, 4, posts[i]); s.fill(Cell.FRAME, x, -1, -1, x, 4, -1).fill(Cell.FRAME, x, -1, d + 1, x, 4, d + 1).fill(Cell.FRAME, x, 4, -1, x, 4, d + 1); }
        back.fill(Cell.FRAME, -1, 0, 0, -1, h, 0).fill(Cell.FRAME, w + 1, 0, 0, w + 1, h, 0).fill(Cell.FRAME, -1, 4, 0, w + 1, 4, 0);
        back.glass(3, 6, 11, 3).vault(m).gate(2, 2, 3).racks(12, 0, 4, 3);
        for (int i = 0; i < 5; i++) s.fill(Cell.DECK, 6 + i, 0, -4, 6 + i, i - 1, -4).fill(Cell.AIR, 6 + i, i, -4, 6 + i, 4, -4);      // steps
        s.fill(Cell.AIR, 5, 0, -4, 5, 3, -4);
        front.fill(Cell.FRAME, -1, 0, 0, -1, h, 0).fill(Cell.FRAME, w + 1, 0, 0, w + 1, h, 0).fill(Cell.FRAME, -1, h, 0, w + 1, h, 0).glass(3, 7, 11, 2).gate(5, 7, 5);
        s.hatch(Cell.DECK, m, -1, c, 2).pit(m, -2, c, 2).hatch(Cell.SHELL, m, h, c, 2).rails(m, 0, c, h - 1, 2);
        for (int x : new int[]{2, w - 2}) { s.lamps(x, h, 1, x, d - 1); for (int z : posts) s.set(Cell.FRAME, x, h, z); }
        for (int x : new int[]{5, w - 5}) { s.line(x, 1, x, 7); s.line(x, 15, x, d); }
        s.lamps(3, h, -3, w - 3, -3).lamps(2, 4, -3, 4, -3);
        s.at(Cell.SOUTH, 0, 5, -5).fill(Cell.UNIT, 6, 0, 0, 10, 2, 0);
    }

    /** Behind a wall that is already there: five wide, and nobody knows of it. */
    private static void cell(Site s) {
        s.fill(Cell.SHELL, 0, 0, 0, 8, 4, 0).fill(Cell.DECK, 0, -1, 0, 8, -1, 0);
        s.niche(2, 5, true, true).set(Cell.of(Cell.CORE, Cell.SOUTH), 2, 0, -2).set(Cell.UNIT, 6, 0, -2);
    }

    /** From above there is a floor in the grass. Under it a shaft, and at its foot a room. */
    private static void well(Site s) {
        int deep = 15;
        s.fill(Cell.DECK, -4, -1, -4, 4, -1, 4).hatch(Cell.DECK, 0, -1, 0, 2).edge(Cell.FRAME, -4, -1, -4, 4, 4);
        Site b = s.at(Cell.SOUTH, 0, -deep, 0);
        b.fill(Cell.SHELL, -4, 5, -4, 4, deep - 2, 4).fill(Cell.AIR, -3, 5, -3, 3, deep - 2, 3);
        b.fill(Cell.SHELL, -7, 0, -7, 7, 5, 7).fill(Cell.DECK, -7, -1, -7, 7, -1, 7).fill(Cell.AIR, -6, 0, -6, 6, 4, 6).fill(Cell.AIR, -3, 5, -3, 3, 5, 3).edge(Cell.FRAME, -4, 5, -4, 4, 4).edge(Cell.FRAME, -4, 9, -4, 4, 4);
        for (int i = 0; i < 4; i++) b.fill(Cell.FRAME, i % 2 == 0 ? -7 : 7, -1, i < 2 ? -7 : 7, i % 2 == 0 ? -7 : 7, 5, i < 2 ? -7 : 7);
        b.hatch(Cell.DECK, 0, -1, 0, 2).pit(0, -2, 0, 2).rails(0, 0, 0, deep - 2, 2);
        b.at(Cell.SOUTH, 0, 0, -7).niche(-1, 3, true, false).racks(-5, 0, 3, 3).racks(3, 0, 3, 3);
        b.at(Cell.EAST, -7, 0, 0).niche(-1, 3, true, false).fill(Cell.UNIT, -5, 0, 0, -3, 2, 0).fill(Cell.UNIT, 3, 0, 0, 5, 2, 0);
        b.at(Cell.WEST, 7, 0, 0).niche(-1, 3, true, false).racks(-5, 0, 3, 3).racks(3, 0, 3, 3);
        b.at(Cell.NORTH, 0, 0, 7).vault(0).racks(-5, 0, 3, 3).racks(3, 0, 3, 3);
        for (int x : new int[]{-5, 5}) b.lamps(x, 5, -5, x, 5);
        for (int k : new int[]{6, 7, 10, 11}) for (int x : new int[]{-4, 4}) b.set(Cell.of(Cell.LAMP, x < 0 ? Cell.EAST : Cell.WEST), x, k, 0);
    }

    /** Three floors of gear around a well of light, and a deck that goes through all of them. */
    private static void stack(Site s) {
        int w = 14, floors = 3, h = 5;
        for (int f = 0; f < floors; f++) {
            Site b = s.at(Cell.SOUTH, 0, f * (h + 1), 0);
            b.room(0, 0, w, w, h);
            Site[] walls = {b.at(Cell.SOUTH, 0, 0, -1), b.at(Cell.EAST, -1, 0, w), b.at(Cell.NORTH, w, 0, w + 1), b.at(Cell.WEST, w + 1, 0, 0)};
            for (int k = 0; k < 4; k++) {
                for (int x : new int[]{-1, 4, 10, w + 1}) walls[k].fill(Cell.FRAME, x, -1, 0, x, h, 0);
                walls[k].fill(Cell.FRAME, -1, h, 0, w + 1, h, 0);
                if (f == 0 && k == 2) walls[k].gate(5, 5, 4); else if (k == 2) walls[k].glass(5, 1, 5, 3); else walls[k].racks(5, 0, 5, 4);
                walls[k].racks(0, 0, 4, 4).racks(w - 3, 0, 4, 4);
            }
            b.edge(Cell.FRAME, 5, h, 5, 9, 9);
            if (f + 1 < floors) b.fill(Cell.DECK, 0, h, 0, w, h, w).edge(Cell.FRAME, 5, h, 5, 9, 9).hatch(Cell.DECK, 7, h, 7, 1);
            b.rails(7, 0, 7, h - 1, 1);
            b.lamps(2, h, 2, 2, w - 2).lamps(w - 2, h, 2, w - 2, w - 2);
        }
        for (int f = -1; f < floors; f++) s.edge(Cell.FRAME, -1, f * (h + 1) + h, -1, w + 1, w + 1);
        s.hatch(Cell.DECK, 7, -1, 7, 1).pit(7, -2, 7, 1).fill(Cell.DECK, 5, -1, w + 1, 9, -1, w + 1);
        s.at(Cell.SOUTH, 0, 2 * (h + 1), 0).set(Cell.of(Cell.CORE, Cell.SOUTH), 7, 0, 1);
    }

    /** Wingmen by the dozen, and a gate as wide as the hall. */
    private static void hangar(Site s) {
        int w = 20, d = 20, h = 13;
        int[] posts = {0, 5, 10, 15, 20};
        s.room(0, 0, w, d, h);
        for (int z : posts) { for (int x : new int[]{-1, w + 1}) s.fill(Cell.FRAME, x, -1, z, x, h, z); s.fill(Cell.FRAME, 0, h, z, w, h, z); }
        for (int x : posts) s.fill(Cell.FRAME, x, -1, -1, x, h, -1);
        s.bones(0, 0, w, d, h);
        Site left = s.at(Cell.EAST, -1, 0, 0), right = s.at(Cell.WEST, w + 1, 0, 0), back = s.at(Cell.SOUTH, 0, 0, -1), front = s.at(Cell.NORTH, w, 0, d + 1);
        for (Site q : new Site[]{left, right, back}) for (int y : new int[]{4, 8}) q.fill(Cell.FRAME, q == left ? -d : 0, y, 0, q == left ? 0 : d, y, 0);
        for (int i = 0; i < 4; i++) for (int j = 0; j < 3; j++) for (int k : new int[]{1, 4}) {
            int x = posts[i] + (k == 1 ? 1 : 4);
            if (j > 0) { left.dock(-x, 2 + j * 4); right.dock(x, 2 + j * 4); back.dock(x, 2 + j * 4); }
        }
        for (int i = 0; i < 4; i++) { left.racks(-posts[i] - 4, 0, 4, 3); right.fill(Cell.UNIT, posts[i] + 1, 0, 0, posts[i] + 4, 2, 0); }
        back.niche(6, 3, true, false).niche(12, 3, true, false).racks(1, 0, 4, 3).racks(16, 0, 4, 3);
        front.gate(3, 15, 9);
        front.fill(Cell.FRAME, -1, h, 0, w + 1, h, 0);
        for (int x : new int[]{3, w - 3}) { s.lamps(x, h, 1, x, d - 1); for (int z : posts) s.set(Cell.FRAME, x, h, z); }
        for (int x : new int[]{5, w - 5}) s.line(x, 2, x, d);
    }

    /** A room that sees to all sides; from here one tells the others what to do. */
    private static void command(Site s) {
        int r = 8, cut = 4, h = 5;
        for (int z = -r - 1; z <= r + 1; z++) {
            int out = reach(r + 1, cut, z), in = Math.abs(z) <= r ? reach(r, cut, z) : -1;
            s.fill(Cell.SHELL, -out, 0, z, out, h, z).fill(Cell.DECK, -out, -1, z, out, -1, z);
            if (in >= 0) s.fill(Cell.AIR, -in, 0, z, in, h - 1, z);
        }
        int[] sides = {Cell.SOUTH, Cell.EAST, Cell.NORTH, Cell.WEST};
        for (int k = 0; k < 4; k++) {
            Site wall = s.at(sides[k], k == 1 ? -r - 1 : k == 3 ? r + 1 : 0, 0, k == 0 ? -r - 1 : k == 2 ? r + 1 : 0);
            if (k == 2) wall.gate(-1, 3, 3).glass(-4, 1, 2, 3).glass(3, 1, 2, 3); else if (k == 0) wall.niche(-1, 3, true, false).racks(-4, 1, 2, 2).racks(3, 1, 2, 2); else wall.glass(-4, 1, 9, 3);
        }
        s.fill(Cell.DECK, -3, 0, -3, 3, 0, 3).edge(Cell.FRAME, -3, 0, -3, 3, 3).edge(Cell.of(Cell.LAMP, Cell.DOWN), -3, h, -3, 3, 3);
        s.set(Cell.of(Cell.CORE, Cell.SOUTH), 0, 1, 0);
        for (int x : new int[]{-2, 2}) s.set(Cell.UNIT, x, 1, 0);
    }

    /** A line: suits come in at one end and leave at the other; what they need is on the other side. */
    private static void line(Site s) {
        int w = 28, d = 8, h = 6;
        int[] posts = {0, 4, 8, 12, 16, 20, 24, 28};
        s.room(0, 0, w, d, h);
        for (int x : posts) if (x > 0 && x < w) { for (int z : new int[]{-1, d + 1}) s.fill(Cell.FRAME, x, -1, z, x, h, z); s.fill(Cell.FRAME, x, h, 0, x, h, d); }
        s.bones(0, 0, w, d, h);
        Site back = s.at(Cell.SOUTH, 0, 0, -1), front = s.at(Cell.NORTH, w, 0, d + 1);
        back.fill(Cell.FRAME, 0, 4, 0, w, 4, 0); front.fill(Cell.FRAME, 0, 4, 0, w, 4, 0);
        for (int i = 0; i < 7; i++) {
            int x = posts[i] + 1;
            s.set(Cell.of(Cell.BAY, Cell.UP), x + 1, -1, 2);
            if (i % 2 == 0) back.racks(x, 0, 3, 3); else back.fill(Cell.UNIT, x, 0, 0, x + 2, 2, 0);
            if (i % 2 == 0) front.glass(w - x - 2, 1, 3, 2); else front.racks(w - x - 2, 0, 3, 3);
            s.lamps(x, h, 2, x + 2, 2).lamps(x, h, 6, x + 2, 6);
        }
        s.at(Cell.EAST, -1, 0, d).gate(3, 4, 4);
        s.at(Cell.WEST, w + 1, 0, 0).gate(2, 4, 4);
        s.line(1, 6, w - 1, 6);
    }

    /** What is in a plan, by its kind: {x, y, z, cell}. */
    public static List<int[]> find(Plan p, int what) {
        List<int[]> out = new ArrayList<>();
        for (int y = 0; y < p.high; y++) for (int z = 0; z < p.deep; z++) for (int x = 0; x < p.wide; x++) { int c = p.at(x, y, z); if (Cell.what(c) == what) out.add(new int[]{x, y, z, c}); }
        return out;
    }
}
