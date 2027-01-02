// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 0.1.11.489: a rack opens for who wants something of it. */
class HeedTest {
    @Test
    void whoPassesByDoesNotCount() {
        assertFalse(Heed.counts(0, 3, 1, 0, .22, 0, 4.5), "he walks along the wall");
        assertFalse(Heed.counts(0, 1.2, 1, 0, .28, 0, 4.5), "he runs close along it");
        assertFalse(Heed.counts(0, 3, 0, -1, 0, 0, 4.5), "he stands with his back to it");
        assertFalse(Heed.counts(0, 5, 0, 1, 0, 0, 4.5), "he looks at it from too far");
        assertTrue(Heed.counts(0, 3, 0, 1, 0, 0, 4.5), "he looks at it");
        assertTrue(Heed.counts(0, 4, 1, 0, .02, .2, 4.5), "he comes");
        assertTrue(Heed.counts(0, 1.2, 0, -1, 0, 0, 4.5), "he leans on it");
        assertTrue(Heed.counts(0, 0, 1, 0, 0, 0, 4.5), "he is in it");
    }

    @Test
    void aGlanceIsNotEnoughAndItWaitsForHim() {
        Heed h = new Heed();
        for (int i = 0; i < 50; i++) assertFalse(h.step(i % 4 != 3, 1), "glances do not add up");
        h.step(false, 1);
        for (int i = 1; i <= Heed.SURE; i++) assertEquals(i >= Heed.SURE, h.step(true, 1));
        for (int i = 1; i < Heed.STAYS; i++) assertTrue(h.step(false, 1), "he chooses");
        assertTrue(h.step(true, 1));
        int n = 0;
        while (h.step(false, 1)) n++;
        assertTrue(n >= Heed.STAYS && n < Heed.STAYS + 10, "it shuts after " + n);
        assertFalse(h.step(false, 1));
    }
}
