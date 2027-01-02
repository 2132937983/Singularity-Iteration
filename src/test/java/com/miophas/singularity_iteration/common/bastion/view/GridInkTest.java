// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.478: what the grid view draws says what was measured. */
class GridInkTest {
    private static final Vector3f EYE = new Vector3f(2, 3, 9);
    private static final int MV = GridInk.colour(128);

    /** Where the points of a line are, as pieces of its way; the way goes 4 along X, 3 along Z and 3 back along X. */
    private static List<float[]> points(double clock, boolean back) {
        // the same line with the energy the other way round: every stroke keeps its place and its flow turns over
        float flow = back ? -40 : 40;
        Ink ink = new Ink(0, 0, 0);
        GridInk.cable(ink, new Stroke(0, 0, 0, 0, 4, 0, flow), clock, 1, MV, EYE);
        GridInk.cable(ink, new Stroke(4, 0, 0, 2, 3, 0, flow), clock, 1, MV, EYE);
        GridInk.cable(ink, new Stroke(1, 0, 3, 0, 3, 0, -flow), clock, 1, MV, EYE);
        List<float[]> out = new ArrayList<>();
        for (int i = 0; i < ink.strokes(); i++) {
            if (ink.colour(i) != GridInk.light(MV)) continue;
            int o = i * Ink.STROKE;
            float a = along(ink.stroke(), o), b = along(ink.stroke(), o + 3);
            out.add(new float[] {Math.min(a, b), Math.max(a, b)});
        }
        out.sort(Comparator.comparingDouble(f -> f[0]));
        List<float[]> whole = new ArrayList<>();
        for (float[] f : out) {      // one that is on its way round a corner is two strokes
            if (!whole.isEmpty() && f[0] - whole.getLast()[1] < 1e-4F) whole.getLast()[1] = f[1];
            else whole.add(f);
        }
        return whole;
    }

    private static float along(float[] v, int o) {
        float x = v[o] - .5F, z = v[o + 2] - .5F;
        return z < 1e-4F ? x : x > 4 - 1e-4F ? 4 + z : 7 + 4 - x;
    }

    @Test
    void thePointsRunRoundEveryCornerWithoutAJump() {
        for (int i = 0; i < 400; i++) for (boolean back : new boolean[] {false, true}) {
            var at = points(i * .013, back);
            assertTrue(at.size() >= 5, at.size() + " points on ten blocks");
            for (int k = 1; k < at.size() - 1; k++) {
                assertEquals(.5F, at.get(k)[1] - at.get(k)[0], 1e-3, "one point is as long as the next");
                if (k > 1) assertEquals(2, at.get(k)[0] - at.get(k - 1)[0], 1e-3, "they keep their distance at " + i);
            }
        }
    }

    @Test
    void theyGoWhereTheEnergyGoes() {
        for (boolean back : new boolean[] {false, true}) {
            float a = points(1, back).get(2)[0], b = points(1.1, back).get(2)[0];
            assertEquals(back ? -.25F : .25F, b - a, 1e-3);
        }
    }

    @Test
    void aCableWithoutCurrentHasNoPointsAndNoColour() {
        Ink ink = new Ink(0, 0, 0);
        GridInk.cable(ink, new Stroke(0, 0, 0, 0, 9, 0, 0), 3, 1, MV, EYE);
        GridInk.joint(ink, 0, 0, 0, 0, 0, -1, 0, 1, MV, EYE);
        assertEquals(2, ink.strokes());
        assertEquals(GridInk.IDLE, ink.colour(0));
        assertEquals(GridInk.IDLE, ink.colour(1));
    }

    @Test
    void moreIsWiderAndEveryVoltageHasItsColour() {
        float last = GridInk.width(0);
        for (float eu = 1; eu < 1e9; eu *= 10) { float w = GridInk.width(eu); assertTrue(w >= last && w == GridInk.width(-eu)); last = w; }
        int[] packets = {32, 128, 512, 2048, 8192, 32768};
        for (int i = 1; i < packets.length; i++) assertNotEquals(GridInk.colour(packets[i - 1]), GridInk.colour(packets[i]));
        assertEquals(GridInk.colour(5), GridInk.colour(32));
        assertEquals(GridInk.colour(1e12), GridInk.colour(32768));
    }

    /** The arrow of a source points into the cable, the one of a load into the load. */
    @Test
    void theArrowsPointTheWayTheEnergyGoes() {
        for (float flow : new float[] {20, -20}) {
            Ink ink = new Ink(0, 0, 0);
            GridInk.joint(ink, 0, 0, 0, 1, 0, 0, flow, 1, MV, EYE);
            assertEquals(5, ink.strokes());
            for (int i = 1; i < 5; i++) {
                float foot = ink.stroke()[i * Ink.STROKE], head = ink.stroke()[i * Ink.STROKE + 3];
                assertTrue(flow > 0 ? head < foot : head > foot && head == 1);      // the face of the block beside it
            }
        }
    }

    @Test
    void oneLooksAtTheNearestPlaceOfALine() {
        float[] at = new float[1];
        Vector3f look = new Vector3f(0, 0, 1);
        assertEquals(0, Gaze.line(look, new Vector3f(-2, 0, 5), new Vector3f(6, 0, 5), at), .01);
        assertEquals(.25F, at[0], 1e-4);
        assertEquals(45, Gaze.line(look, new Vector3f(5, 0, 5), new Vector3f(9, 0, 5), at), .01);
        assertEquals(0, at[0]);
        assertEquals(180, Gaze.line(look, new Vector3f(-2, 1, -5), new Vector3f(6, 1, -5), at));
        assertEquals(0, Gaze.line(look, new Vector3f(0, 0, 2), new Vector3f(0, 0, 9), at), .05);      // along the eye
    }
}
