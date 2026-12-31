// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import org.junit.jupiter.api.Test;

/** 0.1.11.455: the figures of a source and of a store are what went through them, no more and no less. */
class EnergyFlowTest {
    @Test
    void aSourceTellsWhatItMakesAndWhatItSends() {
        var flow = new EnergyFlow();
        long now = 1000;
        for (int t = 0; t < 200; t++) {
            flow.made(now + t, 64, 128);
            flow.moved(now + t, -40);
        }
        var report = flow.maker(now + 200, 128, 30);
        assertEquals(64, report.power(), 1e-9);
        assertEquals(40, report.delivered(), 1e-9);
        assertEquals(0.5, report.load(), 1e-9);
        assertEquals(200 * 64, report.total(), 1e-6);
        assertEquals(30, report.secondsLeft(), 1e-9);
        assertTrue(report.unwanted(true));
    }

    @Test
    void aFullStoreHidesNothingOfWhatTheSourceCouldGive() {
        var flow = new EnergyFlow();
        for (int t = 0; t < 40; t++) flow.made(t, 100, 100);
        assertEquals(100, flow.able(40, false), 1e-9);
        for (int t = 40; t < 100; t++) flow.made(t, 5, 100);   // the store is full, so it makes only what is taken
        assertEquals(100, flow.able(100, true), 1e-9);
        assertEquals(5, flow.able(100, false), 1e-9);
    }

    @Test
    void aStoreSaysWhenItIsFullOrEmpty() {
        var flow = new EnergyFlow();
        for (int t = 0; t < 40; t++) { flow.moved(t, 50); flow.moved(t, -10); }
        var filling = flow.store(40, 512, 2000, 10_000);
        assertEquals(RunReport.Kind.STORES, filling.kind());
        assertEquals(8000 / 40.0 / 20, filling.secondsLeft(), 1e-9);
        for (int t = 40; t < 80; t++) flow.moved(t, -100);
        assertEquals(2000 / 100.0 / 20, flow.store(80, 512, 2000, 10_000).secondsLeft(), 1e-9);
        assertEquals(-1, flow.store(400, 512, 2000, 10_000).secondsLeft(), 1e-9);
    }
}
