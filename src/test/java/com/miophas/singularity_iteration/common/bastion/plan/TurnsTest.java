// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A small job has its turn while big ones run, what one leaves the other gets, and the time that is said is about the time that it takes. */
class TurnsTest {
    @Test void aDrillDoesNotWaitForSixSuits() {
        long[] suits = {100_000_000, 100_000_000, 100_000_000, 100_000_000, 100_000_000, 100_000_000};
        long drill = 30_000, rate = 256, budget = 2048;
        int t = 0;
        while (drill > 0) {
            long kept = Turns.kept(budget, Math.min(rate, drill)), left = budget - kept;
            for (int i = 0; i < suits.length; i++) { long g = Math.min(left, Math.min(8192, suits[i])); suits[i] -= g; left -= g; }
            drill -= Math.min(kept + left, Math.min(rate, drill));
            t++;
        }
        assertEquals(Turns.left(30_000, rate), t, "as soon as it can take it");
        assertEquals(0, Turns.kept(budget, 0), "nobody needs it: the suits get all");
        assertEquals(512, Turns.kept(budget, 1_000_000), "never more than a quarter");
    }

    @Test void theSumIsNeverMore() {
        Random r = new Random(5);
        for (int k = 0; k < 2000; k++) {
            long budget = r.nextInt(100_000), want = r.nextInt(100_000), kept = Turns.kept(budget, want);
            assertTrue(kept >= 0 && kept <= budget && kept <= want);
        }
        assertEquals(0, Turns.kept(-5, 10));
    }

    @Test void whatIsSaidIsWhatItTakes() {
        assertEquals(100, Turns.until(100, 50_000, 1000, 1_000_000, 0), "it cannot take it faster");
        assertEquals(500, Turns.until(100, 500_000, 1000, 1_000_000, 0), "those before it have their turn first");
        assertEquals(-1, Turns.until(100, 500_000, 1000, 400_000, 0), "there is not enough, and nothing comes");
        assertEquals(1000, Turns.until(100, 500_000, 1000, 400_000, 100), "it waits for what comes in");
        assertEquals(0, Turns.left(0, 0));
        assertEquals(-1, Turns.left(5, 0));
        assertEquals(3, Turns.left(5, 2));
        // step by step: two suits one after the other
        long a = 120_000, b = 80_000, budget = 700;
        int ta = 0, tb = 0, t = 0;
        while (a + b > 0) {
            long left = budget, g = Math.min(left, Math.min(500, a));
            a -= g; left -= g;
            b -= Math.min(left, Math.min(500, b));
            t++;
            if (a == 0 && ta == 0) ta = t;
            if (b == 0 && tb == 0) tb = t;
        }
        assertEquals(ta, Turns.until(240, 120_000, budget, 1 << 30, 0), 1);
        int said = Turns.until(160, 200_000, budget, 1 << 30, 0);
        assertTrue(said <= tb && said >= .9 * tb, said + " was said, " + tb + " it took");      // what the first one leaves is not always all that the second could take
    }
}
