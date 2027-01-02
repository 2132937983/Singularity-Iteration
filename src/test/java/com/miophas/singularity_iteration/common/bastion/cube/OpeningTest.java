// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 0.1.11.488 (BASTION IV): what opens goes somewhere, meets nothing on the way, and comes back the way it went. */
class OpeningTest {
    private static final float E = 1e-3F;

    /** A wall along x, room blocks on each side of an opening, and what ends it: solid rock. */
    private static Blocks wall(int wide, int high, int low, int up) {
        return new Blocks().fill(Cell.WALL, -low - 1, -1, 0, wide + up, high, 0).fill(Cell.SHELL, -low, 0, 0, wide + up - 1, high - 1, 0);
    }

    private static boolean meet(float[] a, float[] b) { return a[0] < b[1] - E && b[0] < a[1] - E && a[2] < b[3] - E && b[2] < a[3] - E; }

    @Test
    void platesNeverMeetAndAlwaysFit() {
        int plans = 0;
        for (int w = 1; w <= Opening.WIDEST; w++) for (int low = 0; low < 5; low++) for (int up = 0; up < 5; up++) {
            Blocks f = wall(w, 3, low, up);
            Opening o = Opening.plan(f, 0, 0, 0, 2, 0, w, 3);
            if (o == null) { assertTrue(Math.min(3, Math.max(low, up)) * 3 < w && Math.min(3, Math.min(low, up)) * 6 < w, w + " wide with " + low + " and " + up + " has room"); continue; }
            plans++;
            f.shut(o);
            assertEquals(o, Opening.of(f, w / 2, 1, 0), "read from the blocks themselves");
            List<Leaf> all = Leaf.of(f, o);
            assertEquals(2 * (o.parts().length - 1), all.size());
            for (int s = 0; s <= 200; s++) {
                float q = s / 200F;
                for (int i = 0; i < all.size(); i++) {
                    float[] a = all.get(i).box(q);
                    assertTrue(a[0] >= -Math.min(low, 3) * 16 - E && a[1] <= (w + Math.min(up, 3)) * 16 + E, "out of its room: " + o + " at " + q);
                    assertTrue(a[2] >= -E && a[3] <= 16 + E, "out of its wall: " + o + " at " + q);
                    for (int j = i + 1; j < all.size(); j++) assertFalse(meet(a, all.get(j).box(q)), o + ": " + i + " meets " + j + " at " + q);
                    if (q == 1) assertTrue(a[1] <= E || a[0] >= w * 16 - E, "it is still in the way: " + o);
                    if (q == 0) assertTrue(all.get(i).face() > 0 ? a[3] == 16 : a[2] == 0, "flush when it is shut");
                }
            }
        }
        assertTrue(plans > 150);
    }

    /** Between two openings lies one column: both plates may be in it. */
    @Test
    void twoOpeningsShareWhatLiesBetweenThem() {
        for (int between = 1; between < 4; between++) for (int w = 1; w < 7; w++) {
            Blocks f = new Blocks().fill(Cell.SHELL, -4, 0, 0, 2 * w + between + 3, 2, 0);
            Opening a = Opening.plan(f, 0, 0, 0, 2, 0, w, 3), b = Opening.plan(f, w + between, 0, 0, 2, 0, w, 3);
            assertNotNull(a); assertNotNull(b);
            f.shut(a).shut(b);
            Opening a2 = Opening.of(f, 0, 0, 0), b2 = Opening.of(f, w + between, 0, 0);
            if (a2 == null || b2 == null) { assertTrue(w * 8 > between * 8 * Opening.MOST || w * 8 > 48, "no room for " + w + " with " + between + " between"); continue; }
            for (int i = 0; i <= 40; i++) for (int j = 0; j <= 40; j++) for (Leaf p : Leaf.of(f, a2)) for (Leaf q : Leaf.of(f, b2)) {
                if (i % 8 != 0 && j % 8 != 0) continue;
                float[] x = p.box(i / 40F), y = q.box(j / 40F);
                y[0] += (w + between) * 16; y[1] += (w + between) * 16;
                assertFalse(meet(x, y), a2 + " and " + b2);
            }
        }
    }

    /** In a corner the plates of one wall would cross those of the other. */
    @Test
    void aCornerBelongsToOneWall() {
        Blocks f = new Blocks().fill(Cell.SHELL, 0, 0, 0, 8, 2, 0).fill(Cell.SHELL, 0, 0, 0, 0, 2, 8);
        Opening a = Opening.plan(f, 1, 0, 0, 2, 0, 3, 3);
        assertEquals(3, a.ends(), "the corner is room for the first");
        f.shut(a);
        Opening b = Opening.plan(f, 0, 0, 1, 0, 2, 3, 3);
        assertTrue(b == null || b.ends() == 2, "but not for the second: " + b);
    }

    @Test
    void itMovesOneWayAndInOrder() {
        Opening o = new Opening(0, 0, 0, 2, 0, 9, 4, 2, 3);
        for (int i = 0; i < o.plates(); i++) for (int s = 1; s <= 300; s++) {
            assertTrue(o.gone(i, s / 300F) >= o.gone(i, (s - 1) / 300F) - E && o.deep(i, s / 300F) >= o.deep(i, (s - 1) / 300F) - E);
            if (o.gone(i, s / 300F) > 0) assertEquals(o.deep(i, 1), o.deep(i, s / 300F), 1E-3, "it slides before it is deep enough");
        }
        assertTrue(new Opening(0, 0, 0, 2, 0, 15, 9, 3, 3).ticks() > 1.5F * o.ticks() * .9F, "what is large is slow");
    }

    @Test
    void everyPlateIsCutOutOfTheWallThatWasThere() {
        Blocks f = wall(4, 3, 3, 3);
        Opening o = Opening.plan(f, 0, 0, 0, 2, 0, 4, 3);
        f.shut(o);
        List<Face> front = new ArrayList<>();
        Skin skin = new Skin(f, q -> { if (q.side() == Cell.SOUTH) front.add(q); });
        for (int x = 0; x < 4; x++) for (int y = 0; y < 3; y++) skin.draw(x, y, 0);
        double before = front.stream().mapToDouble(OpeningTest::area).sum(), after = Leaf.of(f, o).stream().filter(l -> l.face() > 0).flatMap(l -> l.faces().stream()).filter(q -> q.side() == Cell.SOUTH).mapToDouble(OpeningTest::area).sum();
        assertEquals(before, after, before * .01);
    }

    private static double area(Face q) {
        float[] p = q.p();
        double ux = p[3] - p[0], uy = p[4] - p[1], uz = p[5] - p[2], vx = p[9] - p[0], vy = p[10] - p[1], vz = p[11] - p[2];
        return Math.sqrt(Math.pow(uy * vz - uz * vy, 2) + Math.pow(uz * vx - ux * vz, 2) + Math.pow(ux * vy - uy * vx, 2));
    }
}
