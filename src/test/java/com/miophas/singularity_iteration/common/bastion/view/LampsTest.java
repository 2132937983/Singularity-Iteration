// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LampsTest {
    private static final double[][] NOBODY = {}, HERE = {{4, 65, 4}};

    @Test
    void aGroupKnowsItsBlocks() {
        for (int[] p : new int[][]{{0, 0, 0}, {-1, -64, -1}, {7, 319, 8}, {-30000000, -2000, 29999999}, {1234567, 2031, -7654321}}) {
            long g = Lamps.group(p[0], p[1], p[2]);
            for (int i = 0; i < 3; i++) assertEquals(Math.floorDiv(p[i], 8) * 8, Lamps.corner(g, i), p[0] + " " + p[1] + " " + p[2] + " axis " + i);
        }
    }

    @Test
    void theyWakeRestAndWork() {
        Lamps l = new Lamps();
        long g = Lamps.group(4, 64, 4);
        assertEquals(Lamps.REST, l.level(4, 64, 4, 80), "nobody is here");
        assertEquals(List.of(), l.tick(0, NOBODY, k -> false));
        assertEquals(List.of(g), l.tick(10, HERE, k -> false));
        assertEquals(Lamps.ON, l.level(0, 71, 7, 80));
        assertEquals(List.of(), l.tick(20, HERE, k -> false), "once");
        assertEquals(List.of(), l.tick(20 + Lamps.STAYS - 1, NOBODY, k -> false), "it stays for a while");
        assertEquals(List.of(g), l.tick(20 + Lamps.STAYS, NOBODY, k -> false));
        assertEquals(Lamps.REST, l.level(4, 64, 4, 0), "one that is known keeps what it has");
        assertEquals(List.of(g), l.tick(1000, NOBODY, k -> k == g), "work lights it with nobody there");
        assertEquals(Lamps.WORK, l.level(4, 64, 4, 0));
        assertEquals(List.of(g), l.tick(1000 + Lamps.AFTER, NOBODY, k -> false));
        assertEquals(Lamps.ON, l.level(4, 64, 4, 0), "one step at a time");
        assertEquals(List.of(g), l.tick(1000 + Lamps.AFTER + Lamps.STAYS, NOBODY, k -> false));
        assertEquals(List.of(), l.tick(5000, NOBODY, k -> false));
    }

    /** A base one comes to is lit as it will be: its walls are built once. */
    @Test
    void nothingIsBuiltTwiceWhenOneArrives() {
        Lamps l = new Lamps();
        for (int x = 0; x < 64; x += 8) for (int z = 0; z < 64; z += 8) l.level(x, 64, z, Math.hypot(x + 4, z + 4));
        int changed = l.tick(0, new double[][]{{0, 65, 0}}, k -> false).size();
        assertTrue(changed <= 4, changed + " of 64");
        l.forget(0, 0, 30);
        assertTrue(l.size() > 0 && l.size() < 20);
    }

    /** Who stands still changes nothing, and when somebody walks through a hall the lamps near him come first. */
    @Test
    void lightRunsAheadOfHim() {
        Lamps l = new Lamps();
        for (int x = 0; x < 128; x += 8) l.level(x, 64, 0, 200);
        List<Long> first = l.tick(0, HERE, k -> false);
        for (int i = 1; i < first.size(); i++) assertTrue(Lamps.corner(first.get(i), 0) >= Lamps.corner(first.get(i - 1), 0));
        int n = 0;
        for (int t = 10; t < 400; t += 10) n += l.tick(t, HERE, k -> false).size();
        assertEquals(0, n);
        for (int t = 400; t < 900; t += 10) n += l.tick(t, new double[][]{{(t - 400) / 4., 65, 4}}, k -> false).size();
        assertTrue(n < 40, "each group at most on and off again: " + n);
        assertEquals(1, Lamps.face(Lamps.WORK));
        assertTrue(Lamps.face(Lamps.REST) > .4 && Lamps.face(Lamps.REST) < .6);
    }

    @Test
    void aClockThatIsSetBackDoesNotHoldThem() {
        Lamps l = new Lamps();
        l.level(4, 64, 4, 0);
        l.tick(1_000_000, HERE, k -> false);
        assertEquals(1, l.tick(0, NOBODY, k -> false).size());
    }
}
