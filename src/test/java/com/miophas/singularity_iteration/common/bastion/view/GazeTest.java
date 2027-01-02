// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class GazeTest {
    private static final Vector3f AHEAD = new Vector3f(0, 0, 1);

    private static Gaze.Spot at(double degrees, double far, double size) {
        double a = Math.toRadians(degrees);
        return new Gaze.Spot(new Vector3f((float) (Math.sin(a) * far), 0, (float) (Math.cos(a) * far)), (float) size);
    }

    @Test
    void oneOfSeveral() {
        assertEquals(-1, Gaze.pick(AHEAD, List.of(), -1));
        assertEquals(-1, Gaze.pick(AHEAD, List.of(at(180, 5, 1)), -1), "what is behind one");
        assertEquals(-1, Gaze.pick(AHEAD, List.of(at(40, 10, .5)), -1), "what is at the side");
        assertEquals(1, Gaze.pick(AHEAD, List.of(at(12, 6, .6), at(1, 6, .6)), -1), "what is in the middle");
        assertEquals(0, Gaze.pick(AHEAD, List.of(at(0, 5, .3), at(6, 6, 1.1)), -1), "the small one before the large one behind it");
        assertEquals(0, Gaze.pick(AHEAD, List.of(at(20, 1, .7)), -1), "what one stands right before");
        assertEquals(-1, Gaze.pick(AHEAD, List.of(new Gaze.Spot(new Vector3f(), 1)), -1), "what is in the eye itself");
    }

    /** A hand that trembles by less than a degree between two things keeps the one it had. */
    @Test
    void itDoesNotFlicker() {
        for (int had = 0; had < 2; had++) for (double shake = -.9; shake <= .9; shake += .1)
            assertEquals(had, Gaze.pick(AHEAD, List.of(at(-4 + shake, 8, .5), at(4 + shake, 8, .5)), had), had + " at " + shake);
        assertEquals(1, Gaze.pick(AHEAD, List.of(at(-9, 8, .5), at(-1, 8, .5)), 0), "a real turn of the head is one");
        double edge = Math.toDegrees(Math.atan2(.5, 8)) + Gaze.NEAR + Gaze.KEEP / 2;
        assertEquals(-1, Gaze.pick(AHEAD, List.of(at(edge, 8, .5)), -1));
        assertEquals(0, Gaze.pick(AHEAD, List.of(at(edge, 8, .5)), 0));
    }

    @Test
    void theWorldStepsBackOnce() {
        float last = -1;
        for (int i = 0; i <= 100; i++) {
            float f = Gaze.front(i / 100F);
            assertTrue(f > last, "at " + i);
            last = f;
        }
        assertEquals(0, Gaze.front(0));
        assertTrue(Gaze.front(.25F) < 3 && Gaze.front(.5F) < 15, "one sees where it begins");
        assertTrue(Gaze.front(1) > 1e5F, "and then it is everywhere");
    }
}
