// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.488 (BASTION IV): what blocks look like together. */
class SkinTest {
    private static List<Face> draw(Field f, int x, int y, int z) { List<Face> l = new ArrayList<>(); new Skin(f, l::add).draw(x, y, z); return l; }

    /** One block by itself is a whole block: it has all six sides and nothing of it sticks out. */
    @Test
    void aloneItIsAWholeBlock() {
        for (int what = Cell.SHELL; what <= Cell.CORE; what++) for (int face = 0; face < 6; face++) {
            if (what == Cell.CORE && face < 2 || what == Cell.RACK && face < 2 || what == Cell.BAY && face == 0) continue;
            int cell = Cell.of(what, face), w = what;
            List<Face> all = draw((x, y, z) -> x == 0 && y == 0 && z == 0 ? cell : Cell.AIR, 0, 0, 0);
            double[] area = new double[6];
            for (Face q : all) {
                for (float v : q.p()) assertTrue(v > -.03F && v < 1.03F, w + " sticks out: " + v);
                float[] p = q.p();
                int n = Cell.axisOf(q.side()), a = (n + 1) % 3, b = (n + 2) % 3;
                float a0 = 9, a1 = -9, b0 = 9, b1 = -9;
                for (int i = 0; i < 4; i++) { a0 = Math.min(a0, p[i * 3 + a]); a1 = Math.max(a1, p[i * 3 + a]); b0 = Math.min(b0, p[i * 3 + b]); b1 = Math.max(b1, p[i * 3 + b]); }
                area[q.side()] += (a1 - a0) * (b1 - b0);
            }
            for (int s = 0; s < 6; s++) assertTrue(area[s] > .9, "a " + w + " that looks to " + face + " has a hole in side " + s + ": " + area[s]);
            assertTrue(all.size() < 700, w + " has " + all.size() + " faces");
        }
    }

    /** What nobody sees is not drawn. */
    @Test
    void insideThereIsNothing() {
        for (int what : new int[]{Cell.SHELL, Cell.FRAME, Cell.DECK, Cell.UNIT}) assertTrue(draw((x, y, z) -> what, 0, 0, 0).isEmpty());
    }

    /** However blocks stand beside each other, it is drawn without a fault, and no block draws outside of itself. */
    @Test
    void anyNeighboursAtAll() {
        Random r = new Random(7);
        for (int run = 0; run < 400; run++) {
            int[] c = new int[5 * 5 * 5];
            for (int i = 0; i < c.length; i++) { int w = r.nextInt(3) == 0 ? 0 : Cell.SHELL + r.nextInt(10), face = w == Cell.CORE || w == Cell.RACK ? 2 + r.nextInt(4) : w == Cell.BAY ? 1 + r.nextInt(5) : r.nextInt(6); c[i] = w == 0 ? 0 : Cell.of(w, face); }
            Field f = (x, y, z) -> x < 0 || y < 0 || z < 0 || x > 4 || y > 4 || z > 4 ? Cell.AIR : c[(y * 5 + z) * 5 + x];
            for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) for (int x = 0; x < 5; x++) for (Face q : draw(f, x, y, z)) for (int i = 0; i < 4; i++) {
                float[] p = q.p();
                assertTrue(p[i * 3] > x - .05F && p[i * 3] < x + 1.05F && p[i * 3 + 1] > y - .05F && p[i * 3 + 1] < y + 1.05F && p[i * 3 + 2] > z - .05F && p[i * 3 + 2] < z + 1.05F, "a face of " + Cell.what(f.at(x, y, z)) + " leaves its block");
                assertTrue(q.uv()[i * 2] >= 0 && q.uv()[i * 2] <= 1 && q.uv()[i * 2 + 1] >= 0 && q.uv()[i * 2 + 1] <= 1);
            }
        }
    }

    /** 0.1.11.491: one that draws section after section does not take one door for another that is at the same place now. */
    @Test
    void itForgetsTheDoorThatWasThere() {
        List<Face> out = new ArrayList<>();
        Field[] now = {null};
        Skin one = new Skin((x, y, z) -> now[0].at(x, y, z), out::add);
        for (int[] s : new int[][]{{3, 3}, {5, 3}, {2, 4}, {7, 5}, {3, 3}}) {
            Blocks b = new Blocks().fill(Cell.SHELL, -6, 0, 0, 14, 7, 0);
            Opening o = Opening.plan(b, 0, 0, 0, 2, 0, s[0], s[1]);
            assertNotNull(o);
            now[0] = b.shut(o);
            one.begin();
            for (int i = 0; i < o.wide(); i++) for (int j = 0; j < o.high(); j++) {
                List<Face> want = new ArrayList<>();
                out.clear();
                one.draw(i, j, 0);
                new Skin(b, want::add).draw(i, j, 0);
                assertEquals(want.size(), out.size(), s[0] + " by " + s[1] + " at " + i + " " + j);
                for (int k = 0; k < want.size(); k++) assertArrayEquals(want.get(k).p(), out.get(k).p());
            }
        }
    }
}
