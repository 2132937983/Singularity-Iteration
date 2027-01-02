// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.bastion.build.Kit.Kind;
import com.miophas.singularity_iteration.common.bastion.build.Kit.Layout;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 0.1.11.470: the modules of a base, their cells, their light and how one goes on from the other. */
class KitTest {
    private static Slices slices(Kind k, int turn) throws Exception {
        String at = "/assets/mio_icif/bastion/" + k.name();
        try (InputStream m = KitTest.class.getResourceAsStream(at + ".arms"); InputStream o = KitTest.class.getResourceAsStream(at + ".open")) {
            assertNotNull(m, at);
            return Slices.of(ArmsModel.read(m), o.readAllBytes(), Kit.layout(k, turn));
        }
    }

    @Test
    void everyPartDrawsInOrNearItsOwnCell() throws Exception {
        for (Kind k : Kit.all()) for (int t = 0; t < k.turns(); t++) {
            Slices s = slices(k, t);
            int faces = 0;
            for (Slices.Face[] part : s.parts) for (Slices.Face f : part) {
                faces++;
                for (int c = 0; c < 4; c++) for (int i = 0; i < 3; i++) {
                    float v = f.v()[c * Slices.CORNER + i];
                    assertTrue(v > -2.1F && v < 3.1F, k + " turn " + t + " reaches " + v);
                    assertTrue(f.v()[c * Slices.CORNER + 3] >= 0 && f.v()[c * Slices.CORNER + 3] <= 1);
                }
                assertEquals(1, f.nx() * f.nx() + f.ny() * f.ny() + f.nz() * f.nz(), 1e-3);
            }
            assertTrue(faces > 0);
            assertTrue(k.parts() >= s.parts.length, k.name());
        }
    }

    /** The server does not read models, so the cells that shine are written down: they must be those of the model. */
    @Test
    void theCellsThatShineAreThoseOfTheModel() throws Exception {
        List<String> wrong = new ArrayList<>();
        for (Kind k : Kit.all()) for (int t = 0; t < k.turns(); t++) {
            Slices s = slices(k, t);
            for (int p = 0; p < s.parts.length; p++) if (s.lamps[p].length > 0 != s.layout.lit(p)) wrong.add(k + " turn " + t + " part " + p + (s.layout.lit(p) ? " has no lamp" : " is dark"));
        }
        assertEquals(List.of(), wrong);
    }

    /** A section is meshed again when the light of the game changes in it. So no lamp may act further than its light goes. */
    @Test
    void noLampReachesFurtherThanItsLight() throws Exception {
        for (Kind k : Kit.all()) if (k.light() > 0) for (Slices.Lamp[] part : slices(k, 0).lamps) for (Slices.Lamp l : part)
            assertTrue(Gleam.Source.of(l, k, 0, 0, 0).reach() <= k.light(), k.name());
    }

    /** All of it where it stands straight. Aslant it fills its own cells and no others: what it shows in the corners between them one can walk into, a third of a block deep. */
    @Test
    void oneBumpsIntoWhatOneSees() {
        List<String> wrong = new ArrayList<>();
        for (Kind k : Kit.all()) for (int t = 0; t < k.turns(); t++) {
            Layout l = Kit.layout(k, t);
            double volume = 0, want = 0;
            for (int p = 0; p < l.cells().length; p++) for (float[] b : l.solid(p)) {
                for (int i = 0; i < 3; i++) assertTrue(b[i] >= 0 && b[i + 3] <= 16 && b[i] < b[i + 3], k.name());
                volume += (b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2]);
            }
            for (float[] b : k.boxes()) want += (b[3] - b[0]) * (b[4] - b[1]) * (b[5] - b[2]) * l.stretch();
            boolean straight = Math.abs(Math.sin(Math.toRadians(k.yaw(t) * 2))) < 1e-4;
            if (k.family() != Kit.Family.WALK_TURN && (volume / want > 1.1 || volume / want < (straight ? .99 : .6))) wrong.add(k + " turn " + t + ": " + volume / want);
        }
        assertEquals(List.of(), wrong);
    }

    private final Map<Long, String> cells = new HashMap<>();
    private final List<Stand> built = new ArrayList<>();

    private Stand put(Stand s) {
        for (int[] c : s.layout().cells()) {
            long at = (s.x() + c[0] + 500L) * 1_000_000 + (s.y() + c[1]) * 1000L + s.z() + c[2] + 500;
            assertNull(cells.put(at, s.kind().name()), s + " stands in something");
        }
        built.add(s);
        return s;
    }

    /** Points at an end of a thing; side: along it, or against. */
    private static double[] end(Stand s, int side) {
        double a = Math.toRadians(s.kind().yaw(s.turn())), half = s.kind().w() / 2. * s.layout().stretch();
        return new double[]{s.x() + s.layout().cx() + Math.cos(a) * half * side, s.z() + s.layout().cz() - Math.sin(a) * half * side};
    }

    private Stand grow(String kind, Stand on, int side) {
        double[] h = end(on, side);
        return put(Stand.next(Kit.of(kind), on, 5, h[0], h[1], on.y(), false).orElseThrow());
    }

    /** The hall of eight sides: two walls, a column, two walls, ... and the last one ends where the first began. Nobody counted a cell. */
    @Test
    void eightSidesClose() {
        for (int start = 0; start < 8; start++) for (int side : new int[]{1, -1}) {
            cells.clear(); built.clear();
            Stand first = put(new Stand(Kit.of("wall_a"), start, 100, 0, 100)), s = first;
            for (int i = 0; i < 8; i++) {
                s = grow("wall_b", s, side);
                s = grow("corner_base", s, side);
                if (i < 7) s = grow("wall_a", s, side);
            }
            double[] h = end(s, side);
            assertEquals(first, Stand.next(Kit.of("wall_a"), s, 5, h[0], h[1], 0, false).orElseThrow(), "from turn " + start);
            Set<Integer> turns = new HashSet<>();
            for (Stand b : built) if (b.kind().family() == Kit.Family.COLUMN) turns.add(b.turn());
            assertEquals(8, turns.size());
        }
    }

    /** A gate is as long as two walls, whichever way it stands: the hall closes with one in every side. */
    @Test
    void aGateTakesThePlaceOfTwoWalls() {
        for (int start = 0; start < 8; start++) for (int side : new int[]{1, -1}) {
            cells.clear(); built.clear();
            Stand first = put(new Stand(Kit.of("gate"), start, 100, 0, 100)), s = first;
            for (int i = 0; i < 8; i++) {
                s = grow("corner_base", s, side);
                if (i == 7) break;
                if (i % 2 == 0) { s = grow("wall_a", s, side); s = grow("door", s, side); } else s = grow("gate", s, side);
            }
            double[] h = end(s, side);
            assertEquals(first, Stand.next(Kit.of("gate"), s, 5, h[0], h[1], 0, false).orElseThrow(), "from turn " + start);
        }
    }

    /** On top of a gate go two beams, on a wall beside it one; no matter how it stands. */
    @Test
    void twoBeamsLieOnAGate() {
        for (int t = 0; t < 8; t++) for (int side : new int[]{1, -1}) {
            cells.clear(); built.clear();
            Stand gate = put(new Stand(Kit.of("gate"), t, 50, 3, 50));
            for (int s : new int[]{side, -side}) {
                double[] h = end(gate, s);
                Stand b = put(Stand.next(Kit.of("beam"), gate, 1, (h[0] + gate.mx()) / 2, (h[1] + gate.mz()) / 2, 10, false).orElseThrow());
                assertEquals(11, b.y());
                for (int[] c : b.layout().cells()) assertTrue(gate.layout().part(b.x() + c[0] - gate.x(), 7, b.z() + c[2] - gate.z()) >= 0, t + ": it lies beside it");
            }
        }
    }

    @Test
    void stripsOfARoofLieSideBySide() {
        for (int t = 0; t < 4; t++) for (int side : new int[]{1, -1}) {
            cells.clear(); built.clear();
            Stand first = put(new Stand(Kit.of("sky"), t, 0, 9, 0)), s = first;
            for (int i = 0; i < 4; i++) s = grow("sky", s, side);
            assertEquals(16, Math.hypot(s.mx() - first.mx(), s.mz() - first.mz()), 1e-6);
            assertEquals(9, s.y());
            assertEquals(t, s.turn());
        }
    }

    /** What the leaves close is what one cannot walk through, and nothing of it is left when they are open. */
    @Test
    void theWayIsFree() {
        for (Kind k : Kit.all()) if (Way.opens(k)) for (int t = 0; t < k.turns(); t++) {
            Stand s = new Stand(k, t, 0, 0, 0);
            Way w = Way.of(s);
            double low = k.family() == Kit.Family.ROOF ? .3 : .05;
            assertTrue(w.blocked(s.mx(), low, s.mz(), .3, 1.8));
            double a = Math.toRadians(k.yaw(t));
            assertEquals(k.family() == Kit.Family.ROOF, w.blocked(s.mx() + Math.sin(a) * 2, low, s.mz() + Math.cos(a) * 2, .3, 1.8), "two blocks in front of it: " + k + t);
            int part = s.layout().part((int) Math.floor(s.mx() + Math.cos(a) * .1), k.family() == Kit.Family.ROOF ? 0 : 1, (int) Math.floor(s.mz() - Math.sin(a) * .1));
            assertTrue(Way.through(s.layout(), part) && s.layout().solid(part, false).isEmpty(), k + " " + t);
        }
    }

    @Test
    void itOpensForWhoComesAndNotForWhoPasses() {
        for (int t = 0; t < 8; t++) {
            Stand s = new Stand(Kit.of("door"), t, 10, 64, 10);
            Way w = Way.of(s);
            double a = Math.toRadians(s.kind().yaw(t)), nx = Math.sin(a), nz = Math.cos(a), ux = Math.cos(a), uz = -Math.sin(a), walk = .216;
            for (int side : new int[]{1, -1}) {
                double x = s.mx() + nx * 3.5 * side, z = s.mz() + nz * 3.5 * side;
                assertTrue(w.comes(x, 64, z, -nx * walk * side, 0, -nz * walk * side, 1.8, 18), "walks up to it");
                assertFalse(w.comes(x, 64, z, nx * walk * side, 0, nz * walk * side, 1.8, 18), "walks away");
                assertFalse(w.comes(x, 64, z, ux * walk, 0, uz * walk, 1.8, 18), "walks past it");
                assertFalse(w.comes(x, 70, z, -nx * walk * side, 0, -nz * walk * side, 1.8, 18), "on the floor above");
                assertTrue(w.comes(s.mx() + nx * 15 * side, 64, s.mz() + nz * 15 * side, -nx * side, 0, -nz * side, 1.8, 18), "flies towards it");
                assertTrue(w.comes(s.mx() + nx * side, 64, s.mz() + nz * side, 0, 0, 0, 1.8, 18), "stands at it");
            }
        }
    }

    @Test
    void aRoofOpensForWhoFliesThroughIt() {
        for (int t = 0; t < Kit.of("sky").turns(); t++) {
            Stand s = new Stand(Kit.of("sky"), t, 10, 80, 10);
            Way w = Way.of(s);
            double a = Math.toRadians(s.kind().yaw(t)), nx = Math.sin(a), nz = Math.cos(a), x = s.mx(), z = s.mz();
            assertTrue(w.falls(x, 60, z, 0, .6, 0, 1.8, 62), "comes from below");
            assertTrue(w.falls(x, 110, z, 0, -.6, 0, 1.8, 62), "comes from above");
            assertFalse(w.falls(x, 60, z, 0, -.6, 0, 1.8, 62), "goes down and away");
            assertFalse(w.falls(x, 60, z, 0, .1, 0, 1.8, 62), "too slow to be there soon");
            assertFalse(w.falls(x - nx * 30, 86, z - nz * 30, nx, 0, nz, 1.8, 62), "flies along over it");
            assertFalse(w.falls(x + nx * 5.5, 60, z + nz * 5.5, 0, .6, 0, 1.8, 62), "under the part that stays");
            assertTrue(w.falls(x - nx * 20, 60, z - nz * 20, nx * .6, .6, nz * .6, 1.8, 62), "aslant");
            assertTrue(w.falls(x, 77, z, 0, 0, 0, 1.8, 62), "waits right under it");
            assertTrue(w.crosses(x, 70, z, x, 110, z) && w.crosses(x, 110, z, x, 70, z));
            assertFalse(w.crosses(x, 70, z, x, 79, z) || w.crosses(x, 82, z, x, 110, z) || w.crosses(x + nx * 9, 70, z + nz * 9, x + nx * 9, 110, z + nz * 9));
        }
    }

    /** The walk in front of these walls closes too, and stands in the way of nothing. */
    @Test
    void theWalkGoesRound() {
        Stand s = put(new Stand(Kit.of("wall_a"), 4, 0, 4, 0)), first = null, w = null;
        for (int i = 0; i < 8; i++) { s = grow("wall_a", s, 1); s = grow("corner_mid", s, 1); if (i < 7) s = grow("wall_a", s, 1); }
        Stand wall = built.get(0);
        double a = Math.toRadians(wall.kind().yaw(wall.turn()));
        first = w = put(Stand.next(Kit.of("walk_lit"), wall, 2, wall.x() + wall.layout().cx() + Math.sin(a) * .4, wall.z() + wall.layout().cz() + Math.cos(a) * .4, 7, false).orElseThrow());
        assertEquals(7, first.y());
        for (int i = 0; i < 8; i++) { w = grow("walk", w, 1); w = grow("walk_turn", w, 1); if (i < 7) w = grow("walk", w, 1); }
        double[] h = end(w, 1);
        assertEquals(first, Stand.next(Kit.of("walk_lit"), w, 5, h[0], h[1], 7, false).orElseThrow());
    }

    @Test
    void onPlainGroundItLooksAtItsBuilder() {
        for (Kind k : Kit.all()) for (int yaw = -180; yaw < 180; yaw += 15) for (double f : new double[]{.1, .9}) {
            Stand s = Stand.free(k, 7, 3, -4, 1, yaw, 7 + f, -4 + f);
            assertTrue(s.layout().part(7 - s.x(), 0, -4 - s.z()) >= 0, "it stands where one points");
            double a = Math.toRadians(k.yaw(s.turn())), lx = -Math.sin(Math.toRadians(yaw)), lz = Math.cos(Math.toRadians(yaw));
            assertTrue(Math.sin(a) * lx + Math.cos(a) * lz < -Math.cos(Math.toRadians(k.step() / 2 + .1)) + 1e-3, k + " " + yaw);
        }
        Stand s = Stand.free(Kit.of("wall_a"), 0, 9, 0, 0, 0, .5, .5);
        assertEquals(6, s.y(), "from a ceiling it hangs down");
        assertEquals(2, Stand.free(Kit.of("wall_a"), 0, 0, 0, 5, 33, 0, .5).turn(), "held against a wall it looks away from it");
    }

    /** 0.1.11.483: a dock hangs on the wall one points at, its back to it, at the height one points at; between two walls that stand slanted it is right between them. */
    @Test
    void aDockHangsOnItsWall() {
        Kind dock = Kit.of("dock");
        for (int t = 0; t < 8; t++) {
            Stand wall = new Stand(Kit.of("wall_a"), t, 3, 10, 5);
            double a = Math.toRadians(wall.kind().yaw(t)), nx = Math.sin(a), nz = Math.cos(a);
            for (double along = -1.9; along <= 1.9; along += .19) {
                double hx = wall.mx() + nx * .5 + nz * along, hz = wall.mz() + nz * .5 - nx * along;
                Stand s = Stand.next(dock, wall, 2, hx, hz, 12, false).orElseThrow();
                assertEquals(12, s.y());
                assertEquals(wall.kind().yaw(t), s.kind().yaw(s.turn()), 1e-4);
                double dx = s.mx() - wall.mx(), dz = s.mz() - wall.mz();
                assertEquals(wall.kind().slanted(t) ? 1.5 * Math.sqrt(2) : 2, dx * nx + dz * nz, 1e-4);
                assertTrue(Math.abs(dx * nz - dz * nx - along) < .75, t + " " + along);
                Set<List<Integer>> own = new HashSet<>();
                for (int[] c : wall.layout().cells()) own.add(List.of(wall.x() + c[0], wall.y() + c[1], wall.z() + c[2]));
                for (int[] c : s.layout().cells()) assertTrue(!own.contains(List.of(s.x() + c[0], s.y() + c[1], s.z() + c[2])), "in the wall: " + s);
            }
            assertTrue(Stand.next(dock, wall, 2, wall.mx() - nx * .5, wall.mz() - nz * .5, 12, false).isEmpty(), "not on its back");
        }
    }

    @Test
    void whatStandsOnItStandsInLine() {
        for (int t = 0; t < 8; t++) {
            Stand on = new Stand(Kit.of("wall_a"), t, 3, 10, 5);
            assertEquals(new Stand(Kit.of("beam"), t, 3, 14, 5), Stand.next(Kit.of("beam"), on, 1, 0, 0, 13, false).orElseThrow());
            assertEquals(new Stand(Kit.of("window"), t, 3, 7, 5), Stand.next(Kit.of("window"), on, 0, 0, 0, 10, false).orElseThrow());
            assertTrue(Stand.next(Kit.of("col_mid"), on, 1, 0, 0, 13, false).isEmpty());
        }
    }

    /** A blueprint that is turned or mirrored: the parts change places, none is lost. */
    @Test
    void turnedWithTheWorldNoPartIsLost() {
        List<String> wrong = new ArrayList<>();
        for (Kind k : Kit.all()) for (int t = 0; t < k.turns(); t++) for (int q = 0; q < 4; q++) for (int[] m : new int[][]{{1, 1}, {-1, 1}, {1, -1}}) {
            Layout l = Kit.layout(k, t);
            Set<Integer> to = new HashSet<>();
            for (int p = 0; p < l.cells().length; p++) to.add(l.moved(p, m[0], m[1], q));
            boolean end = (k.slanted(t) && k.d() == 2 || k.family() == Kit.Family.WALK_TURN) && m[0] * m[1] < 0;      // Layout.moved says why
            int n = Kit.layout(k, Kit.turned(k, t, m[0], m[1], q)).cells().length;
            if (end && (to.size() - (to.contains(-1) ? 1 : 0)) * 2 <= n) wrong.add("the Blueprint Builder would not know " + k + " turn " + t);      // BuiltModules.whole
            if (!end && (to.contains(-1) || to.size() != l.cells().length)) wrong.add(k + " turn " + t + " quarters " + q + " mirrored " + m[0] + " " + m[1]);
        }
        assertEquals(List.of(), wrong);
    }
}
