// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Cells that touch are one; taken apart they are several; and a way is a way. */
class MeshTest {
    @Test void positionsComeBack() {
        Random r = new Random(1);
        for (int i = 0; i < 10000; i++) {
            int x = r.nextInt(60_000_000) - 30_000_000, y = r.nextInt(4000) - 2000, z = r.nextInt(60_000_000) - 30_000_000;
            long p = Mesh.at(x, y, z);
            assertEquals(x, Mesh.x(p)); assertEquals(y, Mesh.y(p)); assertEquals(z, Mesh.z(p));
        }
    }

    @Test void builtAndTakenApart() {
        for (int seed = 0; seed < 30; seed++) {
            Random r = new Random(seed);
            Mesh m = new Mesh();
            for (int i = 0; i < 500; i++) {
                long p = Mesh.at(r.nextInt(6), r.nextInt(3), r.nextInt(6));
                if (r.nextInt(3) == 0) m.remove(p); else m.put(p, r.nextInt(4) == 0 ? r.nextInt(64) : 63);
                m.check();
            }
        }
    }

    @Test void theWayIsTheShortest() {
        Mesh m = new Mesh();
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) if (x % 4 == 0 || z % 4 == 0) m.put(Mesh.at(x, 0, z), 63);
        List<Long> way = m.route(Mesh.at(0, 0, 0), Mesh.at(8, 0, 8));
        assertEquals(17, way.size());
        Set<Long> once = new HashSet<>(way);
        assertEquals(17, once.size());
        m.remove(Mesh.at(8, 0, 7)); m.remove(Mesh.at(7, 0, 8));
        assertNull(m.route(Mesh.at(0, 0, 0), Mesh.at(8, 0, 8)));
    }

    @Test void theWorkIsSmall() {
        Mesh m = new Mesh();
        for (int x = 0; x < 2000; x++) m.put(Mesh.at(x, 0, 0), 63);
        assertTrue(m.looked() < 4000, "a rail that grows at its end: " + m.looked());
        int was = m.looked();
        m.remove(Mesh.at(1999, 0, 0));
        assertTrue(m.looked() - was <= 2000);
    }

    @Test void openings() {
        Opening.Free hole = (u, v) -> u >= 0 && u < 7 && v >= 0 && v < 5;
        for (int u = 0; u < 7; u++) { var f = Opening.find(hole, u, 4); assertEquals(Opening.State.FINE, f.state()); assertEquals(7, f.wide()); assertEquals(5, f.high()); assertEquals(0, f.u0()); }
        assertEquals(Opening.State.BLOCKED, Opening.find(hole, 7, 4).state());
        assertEquals(Opening.State.TOO_LARGE, Opening.find((u, v) -> true, 0, 0).state());
        var f = Opening.find((u, v) -> hole.at(u, v) && !(u == 3 && v == 0), 0, 4);
        assertEquals(Opening.State.NOT_SQUARE, f.state());
        assertEquals(3, f.atU()); assertEquals(0, f.atV());
    }
}
