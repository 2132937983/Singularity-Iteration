// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PanelMotionTest {
    private static final float EPS = 1e-6F;

    @Test
    void socketTierAndCompanionChooseTheMatchingParts() {
        var worn = Set.of("heat_sink_fins");
        assertFalse(PanelMotion.visible(0, 0, "", worn::contains));
        for (int tier = 1; tier <= 2; tier++) {
            assertTrue(PanelMotion.visible(tier, 0, "", worn::contains));
            assertTrue(PanelMotion.visible(tier, tier, "", worn::contains));
            assertFalse(PanelMotion.visible(tier, 3 - tier, "heat_sink_fins", worn::contains));
            assertTrue(PanelMotion.visible(tier, tier, "heat_sink_fins", worn::contains));
            assertFalse(PanelMotion.visible(tier, tier, "!heat_sink_fins", worn::contains));
            assertFalse(PanelMotion.visible(tier, 0, "thermal_camo", worn::contains));
            assertTrue(PanelMotion.visible(tier, 0, "!thermal_camo", worn::contains));
        }
    }

    // A two-pixel square, four XYZUV corners, outward normal and assembly segment.
    private static float[] panel() {
        return new float[]{
            2, 3, 4, .25F, .5F,   4, 3, 4, .75F, .5F,
            4, 5, 4, .75F, .875F, 2, 5, 4, .25F, .875F,
            0, 0, 1, 2
        };
    }

    @Test
    void halfSlideMovesBothRowsWithoutMovingTheNormal() {
        float[] plain = Arrays.copyOf(panel(), 23);
        float[][] src = {plain, panel()};
        float[][] dst = {plain.clone(), src[1].clone()};
        PanelMotion.apply(src, dst, new float[]{1, -2, .5F}, null, .5F);
        float[] expected = panel();
        for (int i = 0; i < 20; i += 5) {
            expected[i] += .5F;
            expected[i + 1] -= 1;
            expected[i + 2] += .25F;
        }
        assertArrayEquals(Arrays.copyOf(expected, 23), dst[0], 0F);
        assertArrayEquals(expected, dst[1], 0F);
    }

    @Test
    void hingeRotatesAboutItsOwnPivotBeforeTheSlideAndAlwaysStartsAtRest() {
        float[][] src = {panel()}, dst = {src[0].clone()};
        float[] move = {1, -2, 3};
        float[] turn = {90, 1, 0, 0, 2, 3, 4};
        float[] open = {
            3, 1, 7, .25F, .5F,   5, 1, 7, .75F, .5F,
            5, 1, 9, .75F, .875F, 3, 1, 9, .25F, .875F,
            0, -1, 0, 2
        };
        for (int pass = 0; pass < 3; pass++) {
            PanelMotion.apply(src, dst, move, turn, 1F);
            assertArrayEquals(open, dst[0], EPS);
            PanelMotion.apply(src, dst, move, turn, .5F);
            assertEquals(2 + Math.sqrt(2), dst[0][11], EPS);
            assertEquals(5.5 + Math.sqrt(2), dst[0][12], EPS);
            assertEquals(-Math.sqrt(.5), dst[0][21], EPS);
            assertEquals(Math.sqrt(.5), dst[0][22], EPS);
            PanelMotion.apply(src, dst, move, turn, 0F);
            assertArrayEquals(panel(), dst[0], 0F);
            assertArrayEquals(panel(), src[0], 0F);
        }
    }

    @Test
    void aStowedUnitFoldsInAndARunningOneUnfoldsOnce() {
        assertEquals(1, PanelMotion.unfold(-1, true, 0.5F, 12), EPS);     // the first look shows no motion
        assertEquals(0, PanelMotion.unfold(-1, false, 0.5F, 12), EPS);
        assertEquals(1, PanelMotion.unfold(0, true, 40, 12), EPS);        // nor one that was not looked at for long
        float out = 0;
        for (int i = 0; i < 24; i++) out = PanelMotion.unfold(out, true, 0.5F, 12);
        assertEquals(1, out, 1e-4F);
        assertEquals(0.75F, PanelMotion.unfold(1, false, 3, 12), EPS);
        for (float work : new float[]{0, 0.4F, 1}) {
            assertEquals(0, PanelMotion.stroke(work, 0), EPS);
            assertEquals(work, PanelMotion.stroke(work, 1), EPS);
            assertEquals(1, PanelMotion.stroke(work, 0.5F), EPS);         // the whole stroke, whatever it does afterwards
            float last = 0;
            for (int i = 0; i <= 200; i++) {
                float at = PanelMotion.stroke(work, i / 200F), light = PanelMotion.light(work, i / 200F);
                assertTrue(at >= 0 && at <= 1 && light >= 0 && light <= 1);
                assertTrue(Math.abs(at - last) < 0.03F, "the mechanism jumps at " + i);
                last = at;
            }
        }
    }
}
