// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.469 (KINESIS): an arm that is cut at the elbow has lost nothing, and its picture runs on over the cut. */
class BendTest {
    /** The front of an arm: 4 wide, from -2 to 10. */
    private static float[] side() { return new float[]{1, -2, -2, .5F, .2F, -3, -2, -2, .6F, .2F, -3, 10, -2, .6F, .8F, 1, 10, -2, .5F, .8F, 0, 0, -1}; }

    private static float area(float[] q) {
        Vector3f a = new Vector3f(q[10] - q[0], q[11] - q[1], q[12] - q[2]), b = new Vector3f(q[15] - q[5], q[16] - q[6], q[17] - q[7]);
        return a.cross(b).length() / 2;
    }

    @Test
    void theTwoHalvesAreTheWhole() {
        float[] q = side();
        List<float[]> up = new ArrayList<>(), low = new ArrayList<>(), rim = new ArrayList<>();
        Bend.cut(q, 4, true, up, rim);
        Bend.cut(q, 4, false, low, null);
        float sum = 0;
        for (float[] f : up) { sum += area(f); for (int i = 0; i < 20; i += 5) assertTrue(f[i + 1] <= 4.0001F); }
        for (float[] f : low) { sum += area(f); for (int i = 0; i < 20; i += 5) assertTrue(f[i + 1] >= 3.9999F); }
        assertEquals(area(q), sum, 1e-3F);
        assertEquals(1, rim.size());
        for (List<float[]> half : List.of(up, low)) for (float[] f : half) for (int i = 0; i < 20; i += 5) {
            assertEquals(.2F + (f[i + 1] + 2) / 12 * .6F, f[i + 4], 1e-4F, "the picture is torn at the cut");
            assertEquals(-1, f[22]);
        }
    }

    @Test
    void whatIsWhollyOnOneSideStaysWhatItIs() {
        float[] q = side();
        List<float[]> out = new ArrayList<>();
        Bend.cut(q, 20, true, out, null);
        assertEquals(1, out.size());
        assertTrue(out.get(0) == q);
        Bend.cut(q, 20, false, out, null);
        assertEquals(1, out.size());
    }

    @Test
    void aSlantedCutKeepsItsArea() {
        float[] q = {0, 0, 0, 0, 0, 4, 2, 0, 1, 0, 4, 9, 0, 1, 1, 0, 7, 0, 0, 1, 0, 0, 1};
        for (float y = .5F; y < 9; y += .7F) {
            List<float[]> up = new ArrayList<>(), low = new ArrayList<>();
            Bend.cut(q, y, true, up, null);
            Bend.cut(q, y, false, low, null);
            float sum = 0;
            for (float[] f : up) sum += area(f);
            for (float[] f : low) sum += area(f);
            assertEquals(area(q), sum, .01F, "cut at " + y);
        }
    }
}
