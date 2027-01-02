// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** 0.1.11.482: no forecast is better than a wrong one. */
class LatticeTrendTest {
    @Test
    void itSaysNothingBeforeTenSeconds() {
        var t = new LatticeTrend();
        for (int i = 0; i <= 180; i++) t.add(i, i);
        assertEquals(-1, t.secondsTo(1000));
        for (int i = 180; i <= 240; i++) t.add(i, i);
        assertEquals(20, t.perSecond(), 1e-9);
        assertEquals((1000 - 240) / 20.0, t.secondsTo(1000), 1e-9);
    }

    @Test
    void onlyTheLastMinuteCounts() {
        var t = new LatticeTrend();
        for (int i = 0; i < 2400; i += 40) t.add(i, 0);
        assertEquals(-1, t.secondsTo(100));
        for (int i = 2400; i < 4800; i += 40) t.add(i, i - 2400);
        assertEquals(20, t.perSecond(), 1e-9);
    }

    @Test
    void theWrongWayIsNoForecast() {
        var t = new LatticeTrend();
        for (int i = 0; i < 1000; i += 10) t.add(i, 5000 - i);
        assertEquals(-1, t.secondsTo(6000));
        assertTrue(t.secondsTo(0) > 0);
    }

    @Test
    void aGapOrAClockThatGoesBackStartsAnew() {
        var t = new LatticeTrend();
        for (int i = 0; i < 1000; i += 40) t.add(i, i);
        t.add(9000, 5);
        assertEquals(0, t.perSecond());
        for (int i = 9000; i < 9400; i += 40) t.add(i, i);
        assertTrue(t.perSecond() > 0);
        t.add(100, 3);
        assertEquals(0, t.perSecond());
    }
}
