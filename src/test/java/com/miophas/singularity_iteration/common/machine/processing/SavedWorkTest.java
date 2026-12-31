package com.miophas.singularity_iteration.common.machine.processing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 0.1.11.455: a save of a version with longer operations keeps the share of the work that was done. */
class SavedWorkTest {
    @Test void aPumpOfTwentyTicksGoesOnInTwelve() {
        int last = 0;
        for (int done = 0; done <= 20; done++) {
            int now = SavedWork.scaled(done, 20, 12);
            assertTrue(now >= last && now <= 12, done + " -> " + now);
            assertEquals(done == 20, now == 12, "finished only when it was: " + done);
            assertTrue(Math.abs(now / 12.0 - done / 20.0) < 1 / 12.0 + 1e-9);
            last = now;
        }
    }

    @Test void theSameLengthChangesNothing() { for (int done = 0; done <= 12; done++) assertEquals(done, SavedWork.scaled(done, 12, 12)); }

    @Test void longFurnaceRunsDoNotOverflow() { assertEquals(3_199, SavedWork.scaled(199_999, 200_000, 3_200)); }

    @Test void damagedWorkIsRefused() {
        assertEquals(-1, SavedWork.scaled(21, 20, 12));
        assertEquals(-1, SavedWork.scaled(-1, 20, 12));
        assertEquals(-1, SavedWork.scaled(3, 0, 12));
    }
}
