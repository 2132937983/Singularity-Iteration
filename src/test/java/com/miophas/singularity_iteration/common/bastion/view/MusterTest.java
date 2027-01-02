// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** 0.1.11.489: a base gets ready from where the order came. */
class MusterTest {
    private static Muster.Call call(long at, int ticks, boolean fast, Long... racks) { return new Muster.Call(7, 0, 0, 0, at, ticks, fast, Set.of(racks)); }

    @Test
    void theNearerIsReadyFirst() {
        Muster m = new Muster();
        assertTrue(m.idle(0));
        m.hear(call(100, 80, false, 5L));
        double last = -1;
        for (int d = 1; d <= Muster.REACH; d += 4) {
            int t = 100;
            while (!m.ready(d, 0, 0, t)) assertTrue(++t < 200, "never at " + d);
            assertTrue(t - 100 > last, d + " at " + t);
            last = t - 100;
        }
        assertTrue(last < 30, "the far end after " + last);
        assertFalse(m.ready(Muster.REACH + 2, 0, 0, 170), "too far");
        assertTrue(m.rack(5, 3, 0, 0, 110));
        assertFalse(m.rack(6, 3, 0, 0, 110), "one that was not named");
        assertFalse(m.ready(1, 0, 0, 100 + 80 + Muster.STAYS + 1), "it is over by itself");
        assertTrue(m.idle(100 + 80 + Muster.STAYS + 1));
    }

    @Test
    void inAFightAllAtOnce() {
        Muster m = new Muster();
        m.hear(call(100, 40, true));
        assertTrue(m.ready(Muster.REACH, 0, 0, 100));
    }

    @Test
    void sixInARowAreOneOrder() {
        Muster m = new Muster();
        for (int i = 0; i < 6; i++) m.hear(new Muster.Call(7, i, 0, 0, 100 + i * 8, 60 + i * 8, false, Set.of((long) i)));
        for (long i = 0; i < 6; i++) assertTrue(m.rack(i, 1, 0, 0, 145), "rack " + i);
        assertTrue(m.ready(30, 0, 0, 126), "the front goes on from where the first one was");
        assertFalse(m.idle(100 + 40 + 100 + Muster.STAYS));
        assertTrue(m.idle(100 + 40 + 100 + Muster.STAYS + 1));
        m.hear(new Muster.Call(7, 0, 0, 0, 100, 60, false, Set.of()));
        m.hear(new Muster.Call(8, 100, 0, 0, 100, 60, false, Set.of()));
        assertTrue(m.ready(100, 0, 0, 101), "another base has its own");
        assertTrue(m.ready(0, 0, 0, 101));
        assertTrue(m.idle(10), "the clock of the world was set back");
    }

    @Test
    void theDelayIsShort() { assertEquals(0, Muster.delay(40, true)); assertTrue(Muster.delay(Muster.REACH, false) <= 30, "a second and a half through the base"); }
}
