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
}
