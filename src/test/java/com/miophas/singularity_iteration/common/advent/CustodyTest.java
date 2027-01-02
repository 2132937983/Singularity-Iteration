// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.463: an item under way is in exactly one place, whatever happens in whatever order. */
class CustodyTest {
    private static final Custody.Holder[] OUT = {Custody.Holder.WEARER, Custody.Holder.HOME};

    @Test
    void theItemChangesHandsOnce() {
        Random r = new Random(463);
        for (int run = 0; run < 100_000; run++) {
            Custody c = new Custody();
            int worn = 0, home = 0, asked = 1 + r.nextInt(6);
            for (int i = 0; i < asked; i++) {
                Custody.Holder to = OUT[r.nextInt(2)];
                if (!c.pass(to)) continue;
                if (to == Custody.Holder.WEARER) worn++; else home++;
            }
            assertEquals(1, worn + home, "copied or lost");
            assertFalse(c.carries());
            assertEquals(worn == 1 ? Custody.Holder.WEARER : Custody.Holder.HOME, c.holder());
        }
    }

    @Test
    void nobodyGivesItBackToAPiece() {
        Custody c = new Custody();
        assertFalse(c.pass(Custody.Holder.PIECE));
        assertTrue(c.carries());
        assertTrue(c.pass(Custody.Holder.HOME));
        assertFalse(c.pass(Custody.Holder.PIECE));
        assertEquals(Custody.Holder.HOME, c.holder());
    }

    @Test
    void whatIsNewInTheHandStaysThere() {
        assertEquals(3, Custody.grasp(3, true, 3, false, 20), "the sword it replaces goes home");
        assertEquals(3, Custody.grasp(3, true, 7, false, 20), "he looks at another place: the tool still comes where it was called to");
        assertEquals(20, Custody.grasp(3, false, 3, false, 20), "he put something else there: that stays");
        assertEquals(7, Custody.grasp(3, false, 7, true, 20), "the hand is free");
        assertEquals(-1, Custody.grasp(3, false, 3, false, -1), "no room: it goes home");
        assertEquals(0, Custody.grasp(-1, false, 0, true, 0), "a save from before");
    }

    /** 0.1.11.485 (LATTICE): what comes along and is not for the hand. */
    @Test
    void whatComesAlongPushesNothingAway() {
        assertEquals(4, Custody.stow(4, true, 9, 0), "where it was last");
        assertEquals(9, Custody.stow(4, false, 9, 0), "something lies there now: beside it, and the free hand stays free");
        assertEquals(0, Custody.stow(-1, false, -1, 0), "only the hand is free");
        assertEquals(-1, Custody.stow(4, false, -1, -1), "no room: it goes home");
    }

    /** 0.1.11.469 (KINESIS): a second pickaxe of the same kind is not the one that lay there. */
    @Test
    void aDoubleIsNotTheSame() {
        assertTrue(Custody.same(true, true, false), "nobody touched it");
        assertTrue(Custody.same(true, false, false), "the same tool, used meanwhile: its charge is another one");
        assertTrue(Custody.same(false, true, false), "put down and taken up again");
        assertFalse(Custody.same(false, true, true), "the old one lies elsewhere: this is its double");
        assertFalse(Custody.same(false, false, false), "the same kind with other enchantments");
    }
}
