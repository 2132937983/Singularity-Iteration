// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 0.1.11.486: what one hears goes as fast as what one sees. */
class PaceTest {
    @Test void paceIsTheSpeedOfTheGlide() {
        for (float x = .01F; x < 1; x += .01F) assertEquals((Curve.glide(x + .001F) - Curve.glide(x - .001F)) / .002F / 1.875F, Curve.pace(x), .01, "at " + x);
        assertEquals(0, Curve.pace(-1));
        assertEquals(0, Curve.pace(2));
    }

    @Test void aGateIsHeardWhileItsPlatesGo() {
        for (String name : new String[] {"gate", "sky", "door"}) {
            Leaves l = Leaves.of(name);
            for (boolean opens : new boolean[] {true, false}) {
                float most = 0;
                for (int t = -4; t <= l.ticks() + 4; t++) {
                    float pace = l.pace(opens, opens ? 0 : 1, t), moved = Math.abs(l.gone(l.at(opens, opens ? 0 : 1, t + .5F), 0) - l.gone(l.at(opens, opens ? 0 : 1, t - .5F), 0));
                    most = Math.max(most, pace);
                    assertTrue(pace >= 0 && pace <= 1);
                    if (moved == 0) assertEquals(0, pace, .02, name + " stands still at " + t);
                    if (moved > .05) assertTrue(pace > .05, name + " goes silently at " + t);
                }
                assertTrue(most > .95, name + " never gets loud: " + most);
            }
        }
    }

    @Test void oneStripOfARoofSpeaksForAll() {
        assertEquals(0, Leaves.after(1));
        for (int n = 1; n <= 65; n++) {
            long last = 0, mine = 0;
            for (int i = 0; i < n; i++) {
                long later = Math.round(Math.abs(i - (n - 1) / 2.) * Leaves.AFTER);
                last = Math.max(last, later);
                if (i == n / 2) mine = later;
            }
            assertEquals(last - mine, Leaves.after(n), n + " strips");
        }
    }

    @Test void aDrumBrakesOnceHoweverFarItCame() {
        assertEquals(0, Drum.last(1));
        assertEquals(10, Drum.last(3));
        float one = 0, half = 0;
        for (int t = 0; t < 30; t++) {
            one = Math.max(one, Drum.pace(0, 1, t));
            half = Math.max(half, Drum.pace(0, 3, t));
        }
        assertEquals(1, half, .03);
        assertTrue(one > .4 && one < .75, "one place is slower than half a turn: " + one);
        assertEquals(0, Drum.pace(2, 2, 3));
        assertEquals(0, Drum.pace(0, 1, 12));
    }

    @Test void aDeckIsSilentWhenItStands() {
        Lift l = Lift.of(64, 80);
        assertEquals(0, l.pace(0));
        assertEquals(0, l.pace(l.arrives()));
        assertTrue(l.pace(l.arrives() / 2.) > Lift.of(64, 67).pace(Lift.of(64, 67).arrives() / 2.), "a long way goes faster");
    }

    /** The units are heard from the first corner they take until they are at home, without a jump of their place. */
    @Test void theUnitsCarryAndGoHome() {
        for (boolean take : new boolean[] {true, false}) for (int ticks : new int[] {Handover.TAKE, Handover.HASTE, Handover.PUT}) {
            float before = -1;
            boolean there = false;
            for (float t = 0; t < ticks + Handover.HOME + 2; t += .25F) {
                float away = Handover.away(take, ticks, t), busy = Handover.busy(take, ticks, t);
                assertEquals(away >= 0, busy > 0, take + " " + t);
                assertTrue(busy <= 1);
                if (before >= 0 && away >= 0) assertTrue(Math.abs(away - before) < .2, take + " jumps at " + t + ": " + before + " " + away);
                there |= away > .97;
                before = away;
            }
            assertTrue(there, "never at the hand");
            assertEquals(-1, Handover.away(take, ticks, ticks + Handover.HOME + 1));
            assertTrue(Handover.grips(take, ticks) > 0 && Handover.grips(take, ticks) < ticks);
        }
    }
}
