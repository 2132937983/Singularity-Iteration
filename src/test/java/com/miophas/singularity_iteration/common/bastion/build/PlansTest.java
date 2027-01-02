// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.bastion.build.Plans.Base;
import com.miophas.singularity_iteration.common.bastion.build.Plans.Cell;
import com.miophas.singularity_iteration.core.api.multiblock.StructureBlueprint;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 0.1.11.470: the three buildings that are ready to be built: nothing stands in anything else (they would not be made at all), and one can walk in, get everywhere, and not out through a hole. */
class PlansTest {
    private static final Map<String, Base> ALL = Plans.all();

    private static boolean free(Base b, int x, int y, int z) {
        Cell c = b.at(x, y, z);
        return c == null || c.of() != null && (Way.opens(c.of().kind()) ? Way.through(c.of().layout(), c.part()) : c.of().layout().solid(c.part(), false).isEmpty());
    }

    /** Something is in this box; {@code met}: what it belongs to. */
    private static boolean hits(Base b, double x0, double y0, double z0, double x1, double y1, double z1, Set<Stand> met) {
        boolean hit = false;
        for (int y = (int) Math.floor(y0); y <= Math.floor(y1); y++) for (int z = (int) Math.floor(z0); z <= Math.floor(z1); z++) for (int x = (int) Math.floor(x0); x <= Math.floor(x1); x++) {
            Cell c = b.at(x, y, z);
            if (c == null) continue;
            if (c.of() == null) { hit = true; continue; }
            for (float[] s : c.of().layout().solid(c.part(), false))
                if (x0 < x + s[3] / 16 && x1 > x + s[0] / 16 && y0 < y + s[4] / 16 && y1 > y + s[1] / 16 && z0 < z + s[5] / 16 && z1 > z + s[2] / 16) { hit = true; if (met != null) met.add(c.of()); }
        }
        return hit;
    }

    /** Everywhere one gets on foot from {@code from}, at the height of the floor, with room for the head. */
    private static Set<List<Integer>> walk(Base b, int x, int y, int z, int reach) {
        Set<List<Integer>> been = new HashSet<>();
        ArrayDeque<List<Integer>> open = new ArrayDeque<>();
        open.add(List.of(x, z));
        while (!open.isEmpty()) {
            List<Integer> c = open.poll();
            if (Math.abs(c.get(0) - x) > reach || Math.abs(c.get(1) - z) > reach || !free(b, c.get(0), y, c.get(1)) || !free(b, c.get(0), y + 1, c.get(1)) || !been.add(c)) continue;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) open.add(List.of(c.get(0) + d[0], c.get(1) + d[1]));
        }
        return been;
    }

    @Test
    void aBlueprintTakesThem() {
        for (var e : ALL.entrySet()) for (int s : e.getValue().size()) assertTrue(s <= StructureBlueprint.MAX_SIZE, e.getKey() + " " + s);
        assertEquals(List.of("bastion_room", "bastion_hall", "bastion_chamber", "bastion_flagship"), List.copyOf(ALL.keySet()));
    }

    /** A module of the plan is a module: all its cells, each once. */
    @Test
    void everyModuleIsWhole() {
        for (Base b : ALL.values()) {
            int cells = 0;
            for (Stand s : b.stands()) {
                int[][] at = s.layout().cells();
                cells += at.length;
                for (int p = 0; p < at.length; p++) {
                    Cell c = b.at(s.x() + at[p][0], s.y() + at[p][1], s.z() + at[p][2]);
                    assertTrue(c.of() == s && c.part() == p, s + " part " + p);
                }
            }
            assertEquals(cells, b.cells().stream().filter(c -> c.of() != null).count());
        }
    }

    /** The Blueprint Builder turns and mirrors them: made whole again there, they stand as well. */
    @Test
    void theyStandInAMirrorToo() {
        for (Base b : ALL.values()) for (int q = 0; q < 4; q++) for (int m : new int[]{1, -1}) {
            Base to = new Base();
            for (Stand s : b.stands()) {
                double x = s.mx() * m, z = s.mz();
                for (int i = 0; i < q; i++) { double n = x; x = -z; z = n; }
                int turn = Kit.turned(s.kind(), s.turn(), m, 1, q);
                Kit.Layout l = Kit.layout(s.kind(), turn);
                to.put(new Stand(s.kind(), turn, (int) Math.round(x - l.cx()), s.y(), (int) Math.round(z - l.cz())));
            }
            assertEquals(b.stands().size(), to.stands().size());
        }
    }

    /** From outside through the way in, to whatever is used inside, and there is a floor under every step and a roof over it. */
    @Test
    void oneWalksInAndGetsToEverything() {
        ALL.forEach((name, b) -> {
            Stand in = b.stands().stream().filter(s -> s.kind().name().equals("door") || s.kind().name().equals("gate")).max(Comparator.comparingDouble(Stand::mz)).orElseThrow();
            int x = (int) Math.floor(in.mx()), z = (int) Math.floor(in.mz()), top = b.low()[1] + b.size()[1] - 1;
            assertEquals(b.low()[2] + b.size()[2] - 1, z + (name.equals("bastion_room") ? 0 : z(b, in)), name + ": the way in looks to the south");
            Set<List<Integer>> been = walk(b, x, 1, z - 1, 60);      // the gate itself is a way: this goes out, too
            assertTrue(been.contains(List.of(x, z + 6)), name + ": out of the way in");
            Set<List<Integer>> inside = new HashSet<>();
            for (List<Integer> c : been) if (b.at(c.get(0), 0, c.get(1)) != null) inside.add(c);
            for (List<Integer> c : inside) {
                boolean roof = false;
                for (int y = 3; y <= top; y++) roof |= b.at(c.get(0), y, c.get(1)) != null;
                assertTrue(roof, name + ": no roof over " + c);
            }
            for (List<Integer> c : inside) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {      // no way out but the one
                int nx = c.get(0) + d[0], nz = c.get(1) + d[1];
                if (b.at(nx, 0, nz) == null && free(b, nx, 1, nz) && free(b, c.get(0), 1, c.get(1))) assertTrue(Math.abs(nx - in.mx()) < 4.5 && nz > z - 2, name + ": a hole at " + c);
            }
            for (Stand s : b.stands()) if (List.of("cradle", "magazine", "gear_wall").contains(s.kind().name())) {
                double a = Math.toRadians(s.kind().yaw(s.turn())), far = s.kind().d() / 2. + .9;
                int fx = (int) Math.floor(s.mx() + Math.sin(a) * far), fz = (int) Math.floor(s.mz() + Math.cos(a) * far);
                assertTrue(inside.contains(List.of(fx, fz)), name + ": nobody can stand before " + s);
            }
        });
    }

    private static int z(Base b, Stand in) { return b.low()[2] + b.size()[2] - 1 - (int) Math.floor(in.mz()); }

    /** What opens has nothing in its way, and the lift goes from the floor to the walk. */
    @Test
    void whatMovesHasRoom() {
        for (String n : new String[]{"bastion_chamber", "bastion_flagship"}) whatMovesHasRoom(ALL.get(n));
        for (String n : new String[]{"bastion_hall", "bastion_chamber", "bastion_flagship"}) {
            Base h = ALL.get(n);
            for (Stand s : h.stands()) if (s.kind().name().equals("sky")) for (int p = 0; p < s.layout().cells().length; p++) if (Way.through(s.layout(), p)) for (int y = 1; y < s.y(); y++)
                assertNull(h.at(s.x() + s.layout().cells()[p][0], y, s.z() + s.layout().cells()[p][2]), n + ": under the roof that opens");
        }
    }

    /** The arsenal (0.1.11.483): from the lift along the walk one gets to every dock and through the doors into the room behind it, and no dock is in the way. */
    @Test
    void theWalkOfTheArsenalLeadsEverywhere() {
        Base b = ALL.get("bastion_flagship");
        Stand lift = b.stands().stream().filter(s -> s.kind().name().equals("landing")).max(Comparator.comparingInt(Stand::y)).orElseThrow();
        int y = lift.y() + 1;
        Set<List<Integer>> been = whatMovesHasRoom(b);      // in quarters of a block
        List<Stand> docks = b.stands().stream().filter(s -> s.kind().name().equals("dock")).toList();
        assertEquals(4, docks.size());
        for (Stand s : docks) {
            double near = been.stream().mapToDouble(c -> Math.hypot(c.get(0) / 4. - s.mx(), c.get(1) / 4. - s.mz())).min().orElseThrow();
            assertTrue(near < 3.4 && s.y() > y + 2, s + " " + near);
        }
        int ways = 0;
        for (Stand s : b.stands()) if (s.kind().name().equals("door") && s.y() == y) {      // through a door: a slanted one has no row of cells to walk along, so from one side to the other (KitTest sees that it is free)
            double a = Math.toRadians(s.kind().yaw(s.turn())), nx = Math.sin(a) * 1.5, nz = Math.cos(a) * 1.5;
            int[] in = {(int) Math.round(4 * (s.mx() + nx)), (int) Math.round(4 * (s.mz() + nz))}, out = {(int) Math.floor(s.mx() - nx), (int) Math.floor(s.mz() - nz)};
            assertTrue(been.contains(List.of(in[0], in[1])), "from the walk to " + s);
            Set<List<Integer>> room = walk(b, out[0], y, out[1], 60);
            assertTrue(room.contains(List.of(0, -36)) && room.size() > 200, "into the control room: " + room.size());
            for (List<Integer> c : room) assertNotNull(b.at(c.get(0), y - 1, c.get(1)), "no floor at " + c);
            ways++;
        }
        assertEquals(2, ways);
        assertEquals(6, b.stands().stream().filter(s -> s.kind().name().equals("cradle")).count());
    }

    /** Everywhere one gets on the walk, in quarters of a block. */
    private static Set<List<Integer>> whatMovesHasRoom(Base b) {
        List<Stand> stops = b.stands().stream().filter(s -> s.kind().name().equals("landing")).toList();
        assertEquals(2, stops.size());
        Stand low = stops.get(0), high = stops.get(1);
        assertTrue(low.x() == high.x() && low.z() == high.z() && high.y() > low.y());
        for (int y = low.y() + 1; y < high.y(); y++) for (int x = 0; x < 6; x++) for (int z = 0; z < 6; z++) assertNull(b.at(low.x() + x, y, low.z() + z), "in the shaft");
        // with the boxes as they are, a quarter of a block at a time: from the deck where the lift stops round to its other end, and nowhere down
        double feet = high.y() + 1, r = .3;
        Set<List<Integer>> been = new HashSet<>();
        ArrayDeque<List<Integer>> open = new ArrayDeque<>();
        open.add(List.of(4 * (high.x() + 7), 4 * (high.z() + 2)));
        Set<Stand> met = new HashSet<>();
        while (!open.isEmpty()) {
            List<Integer> c = open.poll();
            double px = c.get(0) / 4., pz = c.get(1) / 4.;
            if (been.contains(c) || hits(b, px - r, feet + .01, pz - r, px + r, feet + 1.8, pz + r, null)) continue;
            been.add(c);
            assertTrue(hits(b, px - r, feet - .1, pz - r, px + r, feet - .01, pz + r, met), "one falls at " + px + " " + pz);
            if (px < high.x() + 6 && px > high.x() && pz > high.z() && pz < high.z() + 6) continue;      // on the lift: its own plate is there when it is
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) open.add(List.of(c.get(0) + d[0], c.get(1) + d[1]));
        }
        assertEquals(b.stands().stream().filter(s -> s.kind().family() == Kit.Family.WALK || s.kind().family() == Kit.Family.WALK_TURN).count(),
            met.stream().filter(s -> s.kind().family() == Kit.Family.WALK || s.kind().family() == Kit.Family.WALK_TURN).count(), "the walk goes round");
        return been;
    }
}
