// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BerthWayTest {
    @Test
    void heStandsThenStepsOutAndRises() {
        for (boolean quick : new boolean[]{false, true}) {
            double[] last = {0, 0, 0};
            for (double t = 0; t <= BerthWay.ticks(quick); t += .5) {
                double[] p = BerthWay.out(t, quick);
                if (t <= BerthWay.unlock(quick)) assertArrayEquals(new double[]{0, 0, 0}, p, 1e-9);
                assertTrue(p[0] >= last[0] - 1e-9 && p[1] >= last[1] - 1e-9 && p[2] == 0);
                assertTrue(p[1] < .35 || p[0] > .75, "he rises before he is clear of the frame: " + p[0] + " " + p[1]);
                assertTrue(Math.hypot(p[0] - last[0], p[1] - last[1]) < .35, "a jump at " + t);
                last = p;
            }
            assertArrayEquals(new double[]{BerthWay.OUT, BerthWay.UP, 0}, last, 1e-9);
        }
        assertTrue(BerthWay.ticks(true) < BerthWay.ticks(false));
    }

    /** From wherever he arrives: never under the floor, not through the sides, and the last of it straight back. */
    @Test
    void heBacksIn() {
        for (double out = .2; out <= 3.4; out += .4) for (double up = -.6; up <= 3.2; up += .4) for (double side = -1.8; side <= 1.8; side += .6) {
            double[] from = {out, up, side}, last = from;
            assertArrayEquals(from, BerthWay.home(from, 0), 1e-9);
            for (double t = .5; t <= BerthWay.homeTicks(); t += .5) {
                double[] p = BerthWay.home(from, t);
                assertTrue(p[1] >= Math.min(0, up) - 1e-9);
                assertTrue(p[0] > .9 || Math.abs(p[2]) < .35 || out < 1, "into the frame: " + p[0] + " " + p[2] + " from " + out + " " + side);
                assertTrue(Math.sqrt(sq(p[0] - last[0]) + sq(p[1] - last[1]) + sq(p[2] - last[2])) < .25, "a jump at " + t);
                last = p;
                if (BerthWay.stands(t)) assertArrayEquals(new double[]{0, 0, 0}, p, 1e-9);
            }
        }
    }

    private static double sq(double x) { return x * x; }

    @Test
    void theBayKnowsWhereThatIs() {
        for (int turn = 0; turn < 8; turn++) {
            Bay bay = new Bay(new Vec3(10, 64, -7), turn);
            Vec3 gate = bay.at(new double[]{BerthWay.OUT, BerthWay.UP, 0});
            assertEquals(0, gate.distanceTo(bay.mouth()), 1e-9);
            double[] p = {1.2, .4, -.7};
            assertArrayEquals(p, bay.from(bay.at(p)), 1e-9);
            double yaw = Math.toRadians(bay.yaw());      // he looks out of it
            assertEquals(1, -Math.sin(yaw) * bay.x() + Math.cos(yaw) * bay.z(), 1e-6);
        }
    }
}
