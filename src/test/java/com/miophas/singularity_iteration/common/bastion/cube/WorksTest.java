// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 0.1.11.488 (BASTION IV): every building works as soon as its last block is in place. */
class WorksTest {
    @Test
    void everyDriveOpensSomethingAndAllOfThemTogether() {
        for (String id : Works.ALL) {
            Works.Plan p = Works.of(id);
            Blocks f = new Blocks(p);
            List<Opening> all = new ArrayList<>();
            for (int[] d : Works.find(p, Cell.DRIVE)) {
                Finder g = Finder.of(f, d[0], d[1], d[2]);
                assertNotNull(g.opening(), id + ": the drive at " + d[0] + " " + d[1] + " " + d[2] + " opens nothing: " + g.why());
                if (Cell.gap(f.at(g.opening().x(), g.opening().y(), g.opening().z())) == Cell.PLAIN) { all.add(g.opening()); f.shut(g.opening()); }
            }
            for (Opening o : all) {
                Opening n = Opening.of(f, o.x(), o.y(), o.z());
                assertNotNull(n, id + ": " + o + " has no room beside the others");
                assertEquals(3, n.ends(), id + ": " + n + " opens to one side only");
            }
            assertFalse(all.isEmpty(), id + " has no door");
        }
    }

    /** 0.1.11.492: a blueprint may be turned and mirrored. The same doors open, of the same size, and their plates take as long. */
    @Test
    void aBuildingThatIsTurnedOrMirroredOpensTheSame() {
        for (String id : Works.ALL) {
            Works.Plan p = Works.of(id);
            List<String> want = opens(p, Works.find(p, Cell.DRIVE));
            for (int turn = 1; turn < 8; turn++) {
                int[] size = {p.wide(), p.deep()};
                Map<String, Integer> at = new HashMap<>();
                List<int[]> drives = new ArrayList<>();
                for (int y = 0; y < p.high(); y++) for (int z = 0; z < p.deep(); z++) for (int x = 0; x < p.wide(); x++) {
                    int c = p.at(x, y, z), f = Cell.face(c), a = x, b = z, wide = size[0], deep = size[1];
                    if (turn > 3) { a = wide - 1 - a; if (f >= Cell.WEST) f = f == Cell.WEST ? Cell.EAST : Cell.WEST; }
                    for (int i = 0; i < turn % 4; i++) {
                        int t = a; a = deep - 1 - b; b = t;
                        t = wide; wide = deep; deep = t;
                        f = f == Cell.NORTH ? Cell.EAST : f == Cell.EAST ? Cell.SOUTH : f == Cell.SOUTH ? Cell.WEST : f == Cell.WEST ? Cell.NORTH : f;
                    }
                    at.put(a + " " + y + " " + b, c & ~(7 << 4) | f << 4);
                    if (Cell.what(c) == Cell.DRIVE) drives.add(new int[]{a, y, b});
                }
                assertEquals(want, opens((x, y, z) -> at.getOrDefault(x + " " + y + " " + z, Cell.AIR), drives), id + " turned " + turn);
            }
        }
    }

    /** What each drive opens, in an order that does not depend on where it is. */
    private static List<String> opens(Field f, List<int[]> drives) {
        List<String> out = new ArrayList<>();
        for (int[] d : drives) {
            Opening o = Finder.of(f, d[0], d[1], d[2]).opening();
            assertNotNull(o);
            boolean flat = o.normal() == 1;      // a hatch may open along either way
            out.add(d[1] + (flat ? " hatch " + Math.min(o.wide(), o.high()) + " " + Math.max(o.wide(), o.high()) : " door " + o.wide() + " " + o.high()) + " in " + o.plates() + " to " + (o.ends() == 3 ? "both" : "one"));
        }
        java.util.Collections.sort(out);
        return out;
    }

    @Test
    void whatIsPutSomewhereHasRoom() {
        for (String id : Works.ALL) {
            Works.Plan p = Works.of(id);
            for (int[] b : Works.find(p, Cell.BAY)) {
                int f = Cell.face(b[3]);
                if (f == Cell.UP) for (int i = 1; i < 4; i++) assertEquals(Cell.AIR, p.at(b[0], b[1] + i, b[2]), id + ": a suit at " + b[0] + " " + b[1] + " " + b[2]);
                else for (int i = 1; i < 4; i++) for (int j = -1; j < 2; j++) assertEquals(Cell.AIR, p.at(b[0] + Cell.step(f, 0) * i, b[1] + j, b[2] + Cell.step(f, 2) * i), id + ": a Wingman at " + b[0] + " " + b[1] + " " + b[2]);
            }
            for (int what : new int[]{Cell.RACK, Cell.LAMP, Cell.CORE}) for (int[] b : Works.find(p, what)) {
                int f = Cell.face(b[3]);
                assertEquals(Cell.AIR, p.at(b[0] + Cell.step(f, 0), b[1] + Cell.step(f, 1), b[2] + Cell.step(f, 2)), id + ": nothing may stand before " + what + " at " + b[0] + " " + b[1] + " " + b[2]);
            }
            for (int[] b : Works.find(p, Cell.CORE)) for (int i = 1; i < 3; i++) assertEquals(Cell.AIR, p.at(b[0], b[1] + i, b[2]), id + ": its roof has to open");
        }
    }

    @Test
    void theyFitIntoWhatOneCanBuild() {
        for (String id : Works.ALL) {
            Works.Plan p = Works.of(id);
            assertTrue(p.wide() <= 32 && p.deep() <= 32 && p.high() <= 32, id);
            assertTrue(p.needs().values().stream().mapToInt(i -> i).sum() < 5000, id);
            assertTrue(p.low() >= 1 && p.low() <= p.high());
        }
    }
}
