// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.484: the rest of a way that was told half a second ago. */
class OnwardTest {
    private static Vector3f v(float x, float z) { return new Vector3f(x, 0, z); }
    private static final List<Vector3f> WAY = List.of(v(5, 0), v(10, 0), v(10, 8), v(4, 8));

    @Test
    void whatIsPassedIsGone() {
        assertEquals(List.of(v(0, 0), v(5, 0), v(10, 0), v(10, 8), v(4, 8)), Onward.rest(v(0, 0), WAY), "still before the first corner");
        assertEquals(List.of(v(7, .3F), v(10, 0), v(10, 8), v(4, 8)), Onward.rest(v(7, .3F), WAY));
        assertEquals(List.of(v(9.7F, 4), v(10, 8), v(4, 8)), Onward.rest(v(9.7F, 4), WAY));
        assertEquals(List.of(v(5, 8.2F), v(4, 8)), Onward.rest(v(5, 8.2F), WAY));
    }

    @Test
    void theEndStays() {
        assertEquals(List.of(v(3, 3), v(1, 1)), Onward.rest(v(3, 3), List.of(v(1, 1))));
        assertEquals(List.of(v(3, 8), v(4, 8)), Onward.rest(v(3, 8), WAY));
        assertEquals(List.of(v(3, 3)), Onward.rest(v(3, 3), List.of()));
    }

    /** From the front of the first corner to a little behind it there is no step back. */
    @Test
    void heNeverTurnsRound() {
        int was = 5;
        for (float x = 0; x <= 10; x += .25F) {
            int n = Onward.rest(v(x, 0), WAY).size();
            assertEquals(true, n <= was, "at " + x);
            was = n;
        }
    }
}
