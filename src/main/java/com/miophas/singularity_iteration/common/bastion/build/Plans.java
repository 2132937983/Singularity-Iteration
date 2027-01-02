// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import com.miophas.singularity_iteration.common.bastion.build.Kit.Family;
import com.miophas.singularity_iteration.common.bastion.build.Kit.Kind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.1.11.470 (BASTION): three buildings that are ready to be built, from a room for one suit to the chamber with its roof that opens. They are put together by the rules a player's
 * own clicks follow ({@link Stand}), so whatever stands here can be built by hand too, and goes on from there.
 *
 * <p>The Armory is no part of them: most have one, and it belongs to every base of its owner within reach.
 */
public final class Plans {
    private Plans() { }

    public static final String LIGHT = "hull_light", DARK = "hull_dark", DECK = "deck_light", EDGE = "deck_dark";

    /** One cell: which block, and for a module which part of what. */
    public record Cell(int x, int y, int z, String block, Stand of, int part) { }

    /** A building. Its lowest corner is 0 0 0; it looks to the south, where its way in is. */
    public static final class Base {
        private final Map<Long, Cell> cells = new LinkedHashMap<>();
        private final List<Stand> stands = new ArrayList<>();
        private int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};

        private static long key(int x, int y, int z) { return (x + 512L) << 40 | (y + 512L) << 20 | z + 512L; }

        private void set(Cell c) {
            if (cells.putIfAbsent(key(c.x, c.y, c.z), c) != null) throw new IllegalStateException(c + " stands in " + cells.get(key(c.x, c.y, c.z)));
            lo = new int[]{Math.min(lo[0], c.x), Math.min(lo[1], c.y), Math.min(lo[2], c.z)};
            hi = new int[]{Math.max(hi[0], c.x), Math.max(hi[1], c.y), Math.max(hi[2], c.z)};
        }

        Stand put(Stand s) {
            int[][] at = s.layout().cells();
            for (int i = 0; i < at.length; i++) set(new Cell(s.x() + at[i][0], s.y() + at[i][1], s.z() + at[i][2], s.kind().name(), s, i));
            stands.add(s);
            return s;
        }

        /** A plain block, where nothing stands yet. */
        void fill(String block, int x, int y, int z) { if (at(x, y, z) == null) set(new Cell(x, y, z, block, null, 0)); }

        void fill(String block, int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) for (int x = x0; x < x1; x++) fill(block, x, y, z);
        }

        public Cell at(int x, int y, int z) { return cells.get(key(x, y, z)); }
        public Collection<Cell> cells() { return Collections.unmodifiableCollection(cells.values()); }
        public List<Stand> stands() { return Collections.unmodifiableList(stands); }
        public int[] low() { return lo.clone(); }
        public int[] size() { return new int[]{hi[0] - lo[0] + 1, hi[1] - lo[1] + 1, hi[2] - lo[2] + 1}; }
    }

    private static Stand stand(String kind, int turn, int x, int y, int z) { return new Stand(Kit.of(kind), turn, x, y, z); }

    // ------------------------------------------------------------------ what goes round
    /** Goes on past an end of {@code on}. */
    private static Stand next(String kind, Stand on) {
        double a = Math.toRadians(on.kind().yaw(on.turn())), half = on.kind().w() / 2. * on.layout().stretch();
        return Stand.next(Kit.of(kind), on, 5, on.mx() + Math.cos(a) * half, on.mz() - Math.sin(a) * half, on.y(), false).orElseThrow();
    }

    /** What lies on {@code on}. */
    private static Stand over(String kind, Stand on) { return new Stand(Kit.of(kind), on.turn(), on.x(), on.y() + on.kind().h(), on.z()); }

    /** Eight sides, each of so many walls and a column after them, from {@code first} on. The walls and the columns, in their order. */
    private record Ring(List<Stand> walls, List<Stand> columns) { }

    private static Ring ring(Stand first, int each, String column) {
        List<Stand> walls = new ArrayList<>(), columns = new ArrayList<>();
        Stand s = first;
        for (int side = 0; side < 8; side++) {
            for (int i = 0; i < each; i++) walls.add(s = side + i == 0 ? first : next(first.kind().name(), s));
            columns.add(s = next(column, s));
        }
        return new Ring(walls, columns);
    }

    /** The cells that a ring shuts in, seen from above. */
    private static Set<Long> inside(Base b, int y, int x, int z) {
        Set<Long> in = new HashSet<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(new int[]{x, z});
        in.add(Base.key(x, 0, z));
        while (!open.isEmpty()) {
            int[] c = open.poll();
            if (in.size() > 2000) throw new IllegalStateException("the ring is open");
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = c[0] + d[0], nz = c[1] + d[1];
                Cell there = b.at(nx, y, nz);
                if ((there == null || there.of == null || there.of.kind().family() == Family.SMALL) && in.add(Base.key(nx, 0, nz))) open.add(new int[]{nx, nz});
            }
        }
        return in;
    }

    private static int x(long key) { return (int) (key >> 40) - 512; }
    private static int z(long key) { return (int) (key & 0xFFFFF) - 512; }

    /** The floor under a ring, darker along its edge, and the roof over it. high: the layer of the roof. */
    private static void shut(Base b, Set<Long> in, int floor, int high) {
        Set<Long> ring = new HashSet<>();
        for (Stand s : b.stands) if (s.y() == floor + 1 && (s.kind().family() == Family.WALL || s.kind().family() == Family.COLUMN))
            for (int[] c : s.layout().cells()) ring.add(Base.key(s.x() + c[0], 0, s.z() + c[2]));
        for (long k : in) {
            boolean edge = false;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) edge |= !in.contains(Base.key(x(k) + dx, 0, z(k) + dz));
            b.fill(edge ? EDGE : DECK, x(k), floor, z(k));
            b.fill(LIGHT, x(k), high, z(k));
        }
        for (long k : ring) {
            b.fill(DARK, x(k), floor, z(k));
            b.fill(LIGHT, x(k), high, z(k));
            for (int y = floor + 1; y < high; y++) if (b.at(x(k), y, z(k)) == null) b.fill(LIGHT, x(k), y, z(k));      // over a column, beside the beams
        }
    }

    // ------------------------------------------------------------------ the three
    /** A room for one suit: 12 by 8 inside, a door, two gear walls. */
    public static Base room() {
        Base b = new Base();
        String[] back = {"gear_wall", "wall_c", "gear_wall"}, front = {"wall_a", "door", "wall_a"};
        for (int i = 0; i < 3; i++) {
            b.put(over(i == 1 ? "beam_lit" : "beam", b.put(stand(back[i], 0, 1 + 4 * i, 1, 0))));
            b.put(over(i == 1 ? "beam_lit" : "beam", b.put(stand(front[i], 4, 1 + 4 * i, 1, 9))));
        }
        for (int i = 0; i < 2; i++) {
            b.put(over("beam", b.put(stand(i == 0 ? "cells" : "wall_a", 2, 0, 1, 1 + 4 * i))));
            b.put(over("beam", b.put(stand(i == 0 ? "cells" : "wall_a", 6, 13, 1, 1 + 4 * i))));
        }
        for (int x : new int[]{0, 13}) for (int z : new int[]{0, 9}) b.fill(DARK, x, 1, z, x + 1, 6, z + 1);
        b.put(stand("cradle", 0, 5, 1, 2));
        for (int x : new int[]{2, 11}) for (int z : new int[]{3, 6}) b.put(stand("spot", 0, x, 5, z));
        b.fill(EDGE, 1, 0, 1, 13, 1, 2);
        b.fill(DECK, 1, 0, 2, 13, 1, 9);
        b.fill(DARK, 0, 0, 0, 14, 1, 10);
        b.fill(LIGHT, 0, 6, 0, 14, 7, 10);
        return b;
    }

    /** A hall of eight sides with a magazine for six suits, and a roof that opens. */
    public static Base hall() {
        Base b = new Base();
        // as the ring goes: south with the way in, south-west, west, north-west, north, north-east, east, south-east
        String[] low = {"door", "wall_a", "cells", "gear_wall", "wall_c", "gear_wall", "cells", "wall_a"}, high = {"wall_g", "wall_g", "wall_c", "wall_g", "wall_c", "wall_g", "wall_c", "wall_g"};
        Ring r = ring(stand("wall_a", 4, 0, 1, 0), 1, "corner_mid");
        for (int i = 0; i < 8; i++) {
            Stand w = r.walls.get(i), c = r.columns.get(i);
            b.put(over("beam_lit", b.put(over(high[i], b.put(new Stand(Kit.of(low[i]), w.turn(), w.x(), w.y(), w.z()))))));
            b.put(over("corner_lit", b.put(c)));
        }
        Stand door = r.walls.getFirst(), back = r.walls.get(4);
        int cx = (int) Math.round(door.mx()), cz = (int) Math.round((door.mz() + back.mz()) / 2);
        Set<Long> in = inside(b, 1, cx, cz);
        b.put(stand("magazine", 0, cx - 3, 1, back.z() + 3));
        for (int i = -1; i < 1; i++) b.put(stand("sky", 0, cx + 4 * i, 10, cz - 4));      // not over the suits
        for (int s : new int[]{-6, 5}) for (int z : new int[]{-3, 2}) b.put(stand("spot", 0, cx + s, 9, cz + z));
        shut(b, in, 0, 10);
        return b;
    }

    /** The chamber: sixteen walls round, two floors, a gate for Wingmen, a lift, and rifled walls up to a roof that opens. */
    public static Base chamber() {
        Base b = new Base();
        Ring r = ring(stand("wall_a", 4, 0, 1, 0), 2, "corner_mid");
        String[] low = {"", "wall_a", "cells", "gear_wall", "wall_c", "gear_wall", "wall_a", "wall_a"};      // the sides in the order of the ring, see hall
        Stand a = r.walls.get(0), z = r.walls.get(1), back = r.walls.get(8), east = r.walls.get(12);
        b.put(new Stand(Kit.of("gate"), 4, Math.min(a.x(), z.x()), 1, a.z()));
        for (int i = 0; i < 16; i++) {
            Stand w = r.walls.get(i);
            for (int row = i < 2 ? 2 : 0; row < 4; row++) b.put(new Stand(Kit.of(row == 0 ? low[i / 2] : row == 1 ? "wall_b" : "wall_r" + i % 4), w.turn(), w.x(), 1 + 4 * row, w.z()));
            b.put(new Stand(Kit.of("beam_lit"), w.turn(), w.x(), 17, w.z()));
        }
        for (Stand c : r.columns) b.put(over("corner_mid", b.put(over("corner_lit", b.put(over("corner_lit", b.put(c)))))));
        int cx = Math.max(a.x(), z.x()), cz = (int) Math.round((a.mz() + back.mz()) / 2);
        Set<Long> in = inside(b, 1, cx, cz);

        // the walk goes round in front of the third row; on the east side its rail has two ways through: there the lift stops
        Stand on = r.walls.get(2), s = Stand.next(Kit.of("walk_lit"), on, 3, on.mx() + Math.sin(rad(on)) * .6, on.mz() + Math.cos(rad(on)) * .6, WALK, false).orElseThrow();
        int ex = east.x(), ez = Math.min(east.z(), r.walls.get(13).z());
        for (int i = 0; i < 24; i++) {
            b.put(s.kind().family() == Family.WALK && Math.abs(s.mx() - ex) < 2.5 ? new Stand(Kit.of("walk_open"), s.turn(), s.x(), s.y(), s.z()) : s);
            s = next(i % 3 == 1 ? "walk_turn" : "walk_lit", s);
        }
        for (int y : new int[]{0, WALK}) b.put(stand("landing", 0, ex - 8, y, ez + 1));

        b.put(stand("magazine", 0, cx - 3, 1, back.z() + 1));
        for (int i = -2; i < 2; i++) b.put(stand("sky", 1, cx - 6, 18, cz + 4 * i));      // along the way from the gate to the magazine, beside the lift
        for (int q : new int[]{-10, 9}) for (int t : new int[]{-4, 3}) b.put(stand("spot", 0, cx + q, 17, cz + t));
        shut(b, in, 0, 18);
        return b;
    }

    /** The layer of the walk in the chamber: over the gate's way, under the third row of walls. */
    private static final int WALK = 8;

    private static double rad(Stand s) { return Math.toRadians(s.kind().yaw(s.turn())); }

    /** By the name of its plan, the smallest first. */
    public static Map<String, Base> all() {
        Map<String, Base> out = new LinkedHashMap<>();
        out.put("bastion_room", room());
        out.put("bastion_hall", hall());
        out.put("bastion_chamber", chamber());
        return out;
    }
}
