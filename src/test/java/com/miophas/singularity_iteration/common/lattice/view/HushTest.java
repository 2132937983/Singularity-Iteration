// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;

import com.miophas.singularity_iteration.common.lattice.view.Hush.Say;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HushTest {
    @Test void aClickIsAlwaysAnswered() {
        Hush h = new Hush();
        for (Say s : Say.values()) h.may(s, 0, false);
        assertTrue(h.may(Say.SENT, 1, true));
        assertTrue(h.may(Say.SENT, 2, true));
    }

    @Test void nothingSpeaksIntoAWeightierWord() {
        Hush h = new Hush();
        assertTrue(h.may(Say.SENT, 1000, false));
        assertFalse(h.may(Say.FOCUS, 1100, false));
        assertTrue(h.may(Say.FOCUS, 1200, false));
    }

    @Test void aFightIsQuiet() {
        for (Say s : new Say[] {Say.NODE, Say.FOCUS, Say.TROUBLE}) assertFalse(new Hush().may(s, 0, true));
        for (Say s : new Say[] {Say.LOST, Say.BACK, Say.OPEN, Say.SHUT}) assertTrue(new Hush().may(s, 0, true));
    }

    /** However wildly one looks around: a minute stays a quiet minute. */
    @Test void aMinuteOfLookingAround() {
        Hush h = new Hush();
        Random r = new Random(7);
        int said = 0, trouble = 0;
        for (long t = 0; t < 60_000; t += 50) {
            if (r.nextInt(3) == 0 && h.may(Say.FOCUS, t, false)) said++;
            if (h.may(Say.TROUBLE, t, false)) trouble++;
        }
        assertTrue(said > 40 && said <= 86, "focus " + said);
        assertEquals(15, trouble);
    }

    @Test void noMachineRattlesWhenTheAnswersComeBack() {
        assertEquals(0, Hush.nodes(Entry.Pace.AGAIN));
        assertEquals(0, Hush.nodes(Entry.Pace.FIGHT));
        assertTrue(Hush.nodes(Entry.Pace.FIRST) > Hush.nodes(Entry.Pace.EVERY_DAY));
    }
}
