package com.miophas.singularity_iteration.common.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.client.field.FieldMesh;
import com.miophas.singularity_iteration.common.client.hud.ArrivalFigure.Plate;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowRules;
import com.miophas.singularity_iteration.common.client.suit.SuitUpRules;
import org.junit.jupiter.api.Test;

/** 0.1.11.467: the figure of the suit on its way, the frame of the slot, and the order of what the wearer sees when the visor shuts. */
class ArrivalFigureTest {
    private static HudInk ink() {
        HudInk ink = new HudInk();
        ink.begin(HudView.of(1920, 1080, 3, 1), t -> t.toString().length() * 8F, 0);
        return ink;
    }

    private static Plate[] plates(int state, float done) {
        Plate[] out = new Plate[4];
        for (int i = 0; i < 4; i++) (out[i] = new Plate()).set(state, done, 0);
        return out;
    }

    /** The box of all light: left, top, right, bottom in pixels. */
    private static float[] box(HudInk ink) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < ink.layers(); i++) {
            FieldMesh m = ink.layer(i).light;
            for (int v = 0; v < m.vertices(); v++) {
                float x = m.data()[v * FieldMesh.STRIDE], y = m.data()[v * FieldMesh.STRIDE + 1];
                b[0] = Math.min(b[0], x);
                b[1] = Math.min(b[1], y);
                b[2] = Math.max(b[2], x);
                b[3] = Math.max(b[3], y);
            }
        }
        return b;
    }

    @Test
    void aPlateComesInFromTheSideAndNeverLeavesTheEdgeOfTheView() {
        float last = Float.MAX_VALUE;
        for (float done = 0; done <= 1; done += 0.1F) {
            HudInk ink = ink();
            ArrivalFigure.draw(ink, 90, plates(Plate.COMES, done), HudInk.WAVE, -1, 1);
            float[] b = box(ink);
            assertTrue(b[2] <= last + 0.5F, "it comes nearer");
            assertTrue(b[0] >= 0 && b[2] < 1920 / 4F, "it stays at its side");
            last = b[2];
        }
    }

    @Test
    void theFigureStandsWhereTheCheckHasIt() {
        HudInk ink = ink();
        float h = ink.view.h();
        // SuitUpHud.list: the heading, a line 3 below it, and the first plate 9 below that
        assertEquals(h * 0.19F + ink.height(ArrivalFigure.SIZE) + 3 + 9, ArrivalFigure.top(ink, h), 1e-3);
    }

    @Test
    void theFrameOfTheSlotClosesAndFitsIt() {
        for (float done : new float[]{0, 0.3F, 0.5F, 1}) {
            HudInk ink = ink();
            ArrivalFigure.slot(ink, 200, 300, 20, done, 0, 1);
            if (done == 0) {
                assertTrue(ink.isEmpty());
                continue;
            }
            float[] b = box(ink);
            assertTrue(b[0] > 200 * 3 - 30 && b[2] < 220 * 3 + 30 && b[1] > 300 * 3 - 30 && b[3] < 320 * 3 + 30, "round its slot");
            assertEquals(done >= 0.8F, b[3] - b[1] > 56 && b[2] - b[0] > 56, "whole only when it is there");
        }
        HudInk none = ink();
        ArrivalFigure.slot(none, 200, 300, 20, 1, 1, 0);
        assertTrue(none.isEmpty());
    }

    @Test
    void theNumberIsShort() {
        assertEquals("2.5", ArrivalFigure.tenths(2.46F));
        assertEquals("0.0", ArrivalFigure.tenths(-3));
        assertEquals("12.0", ArrivalFigure.tenths(11.99F));
    }

    @Test
    void theVisorShutsWaitsOpensAndThenChecks() {
        assertTrue(SuitUpRules.LID < SuitUpRules.SHUT && SuitUpRules.SHUT < SuitUpRules.BOOT);
        assertTrue(SuitUpRules.BOOT + SuitUpRules.OPEN <= SuitUpRules.LIST, "the check begins when the view is free");
        assertTrue(SuitUpRules.BOOT - SuitUpRules.SHUT <= 3, "never blind for longer than three ticks");
    }

    @Test
    void everySuitLightsInItsOwnWayAndEndsTheSame() {
        for (int way = SuitGlowRules.FRONT; way <= SuitGlowRules.TOTALITY; way++) for (float d = 0; d <= SuitGlowRules.SWEEP_REACH; d += 2) for (float grain : new float[]{0, 0.5F, 0.99F}) {
            float before = -1;
            for (float t = 0; t < 2.2F; t += 0.01F) {
                float l = SuitGlowRules.wake(way, d, t, grain);
                assertTrue(l >= 0 && l <= 2.3F, way + " at " + d + " after " + t + ": " + l);
                if (way == SuitGlowRules.TOTALITY) assertTrue(l <= 1 && l >= before, "no flare, and it only rises");
                before = l;
            }
            assertEquals(1, SuitGlowRules.wake(way, d, 1.98F, grain), 0.04F, "way " + way + " at " + d);
            assertEquals(1, SuitGlowRules.wake(way, d, -1, grain));
        }
        assertFalse(SuitGlowRules.wake(SuitGlowRules.TOTALITY, 0, 0.3F, 0) > 0, "dark first");
        assertTrue(SuitGlowRules.wake(SuitGlowRules.TOTALITY, 26, 0.7F, 0) > SuitGlowRules.wake(SuitGlowRules.TOTALITY, 0, 0.7F, 0), "then from its ends");
    }
}
