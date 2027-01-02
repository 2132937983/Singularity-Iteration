// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.bastion.build.Kit;
import org.junit.jupiter.api.Test;

class DrumTest {
    @Test
    void itTurnsTheShortWayAndStops() {
        for (int from = 0; from < Kit.PLACES; from++) for (int to = 0; to < Kit.PLACES; to++) {
            float way = Drum.way(from, to), ticks = Drum.ticks(way);
            assertTrue(Math.abs(way) <= 3 && ticks <= 22);
            assertEquals(0, Drum.way(from + way, to), 1e-5);
            assertEquals(from, Drum.at(from, to, 0), 1e-5);
            assertEquals(from + way, Drum.at(from, to, ticks), 1e-5);
            assertEquals(from + way, Drum.at(from, to, 1e6F), 1e-5);
            assertEquals(from != to, Drum.turns(from, to, 1));
            assertTrue(!Drum.turns(from, to, ticks));
            float last = from;
            for (float t = .25F; t <= ticks; t += .25F) {      // never back, and never so fast that one does not see which way
                float now = Drum.at(from, to, t);
                assertTrue((now - last) * Math.signum(way) >= -1e-5 && Math.abs(now - last) < .1F, from + " to " + to + " at " + t);
                last = now;
            }
        }
    }

    /** Whoever looks at a suit that nothing hides gets that one: from near and far, from straight ahead and from the side, whichever way the module stands. */
    @Test
    void onePicksTheSuitThatOneSees() {
        for (int turn = 0; turn < 8; turn++) for (int at = 0; at < Kit.PLACES; at++) for (double r = 3; r < 6; r += .5) for (int side = -50; side <= 50; side += 10) {
            double a = Math.toRadians(45 * turn + side), ex = Math.sin(a) * r, ez = Math.cos(a) * r;
            for (int i = 0; i < Kit.PLACES; i++) {
                double b = Math.toRadians(45 * turn + Drum.yaw(i, at)), x = Math.sin(b) * Kit.DRUM, z = Math.cos(b) * Kit.DRUM, away = Math.hypot(x - ex, z - ez);
                boolean hidden = false;
                for (int k = 0; k < Kit.PLACES; k++) {
                    double c = Math.toRadians(45 * turn + Drum.yaw(k, at)), kx = Math.sin(c) * Kit.DRUM, kz = Math.cos(c) * Kit.DRUM;
                    double aside = Math.abs((kx - ex) * (z - ez) - (kz - ez) * (x - ex)) / away;
                    hidden |= k != i && Math.hypot(kx - ex, kz - ez) < away && aside < .56;
                }
                if (!hidden) assertEquals(i, Drum.pick(ex, ez, x - ex, z - ez, 45 * turn, at));
            }
            assertEquals(at, Drum.pick(Math.sin(Math.toRadians(45 * turn)) * r, Math.cos(Math.toRadians(45 * turn)) * r, -Math.sin(Math.toRadians(45 * turn)), -Math.cos(Math.toRadians(45 * turn)), 45 * turn, at));
        }
    }

    /** With nobody there: who gains most comes to the front, little is not worth a turn, and who is being served is served to the end. */
    @Test
    void itTurnsOnlyForAReason() {
        double[] idle = {0, 0, 0, 0, 0, 0}, one = {0, 0, 0, 2400, 900, 0}, little = {0, 0, 200, 0, 0, 0};
        assertEquals(1, Drum.next(1, -1, idle, 8));
        assertEquals(3, Drum.next(0, -1, one, 8));
        assertEquals(0, Drum.next(0, -1, little, 8));
        assertEquals(4, Drum.next(4, -1, one, 8), "it is being served");
        assertEquals(4, Drum.next(0, 4, one, 8), "its owner waits for that one");
        assertEquals(3, Drum.next(0, -1, new double[]{-1, -1, -1, 2400, -1, -1}, 8), "nothing hangs at the front");
        assertEquals(2, Drum.next(2, -1, new double[]{-1, 0, 0, -1, 5000, 0}, 1), "no faster there than elsewhere");

        // six empty suits, left alone for a night: each comes to the front at most once, and it ends
        double[] work = {9000, 4000, 12000, 700, 6000, 100};
        int front = 5, turns = 0;
        for (int t = 0; t < 40_000; t += 100) {
            int next = Drum.next(front, -1, work, 8);
            if (next != front) { turns++; front = next; }
            for (int i = 0; i < 6; i++) work[i] = Math.max(0, work[i] - (i == front ? 800 : 100));
        }
        assertTrue(turns >= 3 && turns <= 5, turns + " turns");
        for (double w : work) assertEquals(0, w);
    }

    /** 0.1.11.484: what the lattice says is left of a turn. */
    @Test
    void theTimeThatIsLeftIsTheTimeItTakes() {
        for (float from = 0; from < 6; from += .5F) for (int to = 0; to < 6; to++) for (int age = 0; age < 30; age++) {
            float left = Drum.left(from, to, age);
            org.junit.jupiter.api.Assertions.assertEquals(Drum.turns(from, to, age), left > 0);
            org.junit.jupiter.api.Assertions.assertEquals(0, Drum.way(Drum.at(from, to, age + left), to), 1e-4F);
        }
    }
}
