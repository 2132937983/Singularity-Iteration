// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.runtime.energy.PortTotals;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** 0.1.11.474: the readings that the terminal and the diagnosis are made of are means of what really passed. */
class LineMeterTest {
    @Test
    void aSteadyLineReadsWhatPassesItInEveryTick() {
        var meter = new LineMeter();
        assertEquals(LineMeter.Reading.NONE, meter.read(50));
        for (long now = 100; now < 400; now++) {
            var before = meter.read(now);
            meter.add(now, 90, 10, 128);
            meter.add(now, 30, 2, 32);
            var after = meter.read(now);
            assertEquals(120, after.arrived(), 1e-9, "tick " + now);
            assertEquals(12, after.lost(), 1e-9);
            assertEquals(128, after.packet(), 0);
            if (now > 100) assertEquals(120, before.arrived(), 1e-9, "a reading before the settlement of a tick, " + now);
        }
        // a second later nothing of it is left
        assertEquals(0, meter.read(421).arrived(), 0);
        assertEquals(0, meter.read(421).packet(), 0);
    }

    @Test
    void aPulseIsSpreadOverItsSecondAndThenGone() {
        var meter = new LineMeter();
        meter.add(0, 0, 0, 0);
        for (long now = 1; now <= 60; now++) if (now == 30) meter.add(now, 2000, 0, 2000);
        assertEquals(100, meter.read(40).arrived(), 1e-9);
        assertEquals(2000, meter.read(40).packet(), 0);
        assertEquals(0, meter.read(51).arrived(), 1e-9);
    }

    @Test
    void theMeanOfAnyLoadIsTheMeanOfTheLastSecond() {
        var random = new SplittableRandom(474);
        var meter = new LineMeter();
        double[] sent = new double[500];
        for (int now = 0; now < sent.length; now++) {
            if (random.nextInt(3) > 0) meter.add(now, sent[now] = random.nextDouble(1e6), 0, 1);
            if (now < 40) continue;
            double last = 0;
            boolean settled = sent[now] > 0;
            for (int i = 0; i < LineMeter.TICKS; i++) last += sent[now - i - (settled ? 0 : 1)];
            assertEquals(last / LineMeter.TICKS, meter.read(now).arrived(), 1e-3, "tick " + now);
        }
    }

    @Test
    void theChangeOfTheTotalsSurvivesANewBlock() {
        var before = new PortTotals(1000, 500, 20, 128);
        var mean = new PortTotals(1400, 900, 60, 32).since(before).per(20);
        assertEquals(new PortTotals(20, 20, 2, 32), mean);
        assertEquals(22, mean.spent(), 0);
        // the block was broken and placed again: its totals start at zero, and no change is negative
        var fresh = new PortTotals(40, 0, 0, 8).since(before);
        assertTrue(fresh.in() == 40 && fresh.out() == 0 && fresh.lost() == 0);
    }
}
