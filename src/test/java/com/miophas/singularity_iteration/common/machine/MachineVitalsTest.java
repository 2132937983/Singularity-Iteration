// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.blockentity.FlowMeter;
import org.junit.jupiter.api.Test;

/** 0.1.11.448: what a machine says about itself survives the way to the client. */
class MachineVitalsTest {
    @Test
    void everythingArrives() {
        for (MachineStatus status : MachineStatus.values())
            for (int i = 0; i <= 30; i++) {
                MachineVitals sent = new MachineVitals().status(status).load(i / 10.0).speed(i / 30.0).heat(1 - i / 30.0).flow(0.5).variant(i % 8);
                MachineVitals got = new MachineVitals().unpack(sent.pack());
                assertEquals(status, got.status());
                assertEquals(i / 10.0, got.load(), 0.026);
                assertEquals(i / 30.0, got.speed(), 0.017);
                assertEquals(1 - i / 30.0, got.heat(), 0.017);
                assertEquals(0.5, got.flow(), 0.017);
                assertEquals(i % 8, got.variant());
            }
    }

    /** 0.1.11.456: a store tells how full it is, at rest too, and it does not disturb the other numbers. */
    @Test
    void howFullAStoreIs() {
        for (int i = 0; i <= 30; i++) {
            MachineVitals got = new MachineVitals().unpack(new MachineVitals().status(MachineStatus.OFF).flow(1).variant(7).level(i / 30.0).pack());
            assertEquals(MachineStatus.OFF, got.status());
            assertEquals(i / 30.0, got.level(), 0.001);
            assertEquals(1, got.flow(), 0.001);
            assertEquals(7, got.variant());
        }
        assertTrue(new MachineVitals().unpack(new MachineVitals().running(true).pack()).level() < 0);
        assertTrue(new MachineVitals().level(Double.NaN).level() < 0);
        assertEquals(1, new MachineVitals().level(9).level());
    }

    @Test
    void theUnknownStaysUnknown() {
        MachineVitals got = new MachineVitals().unpack(new MachineVitals().running(true).speed(Double.NaN).load(0.0 / 0.0).pack());
        assertTrue(got.load() < 0 && got.speed() < 0 && got.heat() < 0 && got.flow() < 0);
        assertEquals(3.1, new MachineVitals().load(500).load(), 0.01);
        assertEquals(0, new MachineVitals().heat(-3).heat());
    }

    @Test
    void aFlowIsHeardAtOnceAndEnds() {
        FlowMeter flow = new FlowMeter();
        assertEquals(0, flow.perTick(5));
        for (int t = 100; t < 140; t++) flow.add(t, 50);
        assertEquals(50, flow.perTick(140), 0.01);
        assertEquals(50, flow.perTick(159), 0.01);
        assertEquals(0, flow.perTick(160), 0.01);
        flow.add(1000, 40);
        assertTrue(flow.perTick(1001) > 0);
    }
}
