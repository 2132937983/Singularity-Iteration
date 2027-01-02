// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** 0.1.11.488 (BASTION IV): what a drive opens is said with blocks. */
class FinderTest {
    private static final int S = Cell.SHELL, F = Cell.FRAME, D = Cell.DECK;

    @Test
    void aDoorIsAsLargeAsItsFrame() {
        for (int w = 1; w <= 15; w++) for (int h = 2; h <= 6; h++) {
            Blocks b = new Blocks().fill(D, -4, -1, -3, w + 3, -1, 3).fill(S, -4, 0, 0, w + 3, 7, 0).fill(F, -1, 0, 0, w, h, 0).fill(S, 0, 0, 0, w - 1, h - 1, 0);
            b.fill(Cell.of(Cell.DRIVE, Cell.EAST), -1, 1, 0, -1, 1, 0);
            Opening o = Finder.of(b, -1, 1, 0).opening();
            assertNotNull(o, w + " by " + h);
            assertEquals(w, o.axis() == 0 ? o.wide() : o.high());
            assertEquals(h, o.axis() == 0 ? o.high() : o.wide());
            assertEquals(2, o.normal());
            b.shut(o);
            assertEquals(o, Finder.of(b, -1, 1, 0).opening(), "the same when it is shut");
            b.gap(o, Cell.OPEN);
            assertEquals(o, Finder.of(b, -1, 1, 0).opening(), "and when it is open");
        }
    }

    @Test
    void aDoorThatNobodySees() {
        for (int n = 1; n < 6; n++) {
            Blocks b = new Blocks().fill(D, -8, -1, -3, 12, -1, 3).fill(S, -8, 0, 0, 12, 6, 0).fill(Cell.of(Cell.DRIVE, Cell.SOUTH), 0, 3, -1, n - 1, 3, -1);
            for (int i = 0; i < n; i++) {
                Opening o = Finder.of(b, i, 3, -1).opening();
                assertNotNull(o);
                assertEquals(n + 2, o.wide());
                assertEquals(3, o.high());
                assertEquals(-1, o.x());
                assertEquals(0, o.y());
            }
        }
    }

    @Test
    void aHatchInTheFloor() {
        Blocks b = new Blocks().fill(D, -6, 0, -6, 6, 0, 6).fill(F, -3, 0, -3, 3, 0, 3).fill(D, -2, 0, -2, 2, 0, 2).fill(Cell.of(Cell.DRIVE, Cell.SOUTH), 0, 0, -3, 0, 0, -3);
        Opening o = Finder.of(b, 0, 0, -3).opening();
        assertNotNull(o);
        assertEquals(1, o.normal());
        assertEquals(5, o.wide());
        assertEquals(5, o.high());
    }

    @Test
    void itSaysWhatIsMissing() {
        Blocks b = new Blocks().fill(S, -9, 0, -9, 9, 9, -9).fill(Cell.of(Cell.DRIVE, Cell.EAST), -10, 3, -9, -10, 3, -9);
        assertEquals(Finder.Why.FRAME, Finder.of(b, -10, 3, -9).why(), "a wall without an end");
        b = new Blocks().fill(Cell.of(Cell.DRIVE, Cell.EAST), 0, 0, 0, 0, 0, 0);
        assertEquals(Finder.Why.NOTHING, Finder.of(b, 0, 0, 0).why());
        b = new Blocks().fill(Cell.WALL, -1, -1, 0, 8, 4, 0).fill(S, 0, 0, 0, 7, 3, 0).fill(Cell.of(Cell.DRIVE, Cell.EAST), -1, 1, 0, -1, 1, 0);
        assertEquals(Finder.Why.ROOM, Finder.of(b, -1, 1, 0).why(), "rock on all sides");
        b = new Blocks().fill(D, -5, -1, -2, 5, -1, 2).fill(S, -5, 0, 0, 5, 4, 0).fill(Cell.of(Cell.DRIVE, Cell.SOUTH), 0, 1, -1, 0, 1, -1);
        assertEquals(Finder.Why.LOW, Finder.of(b, 0, 1, -1).why());
    }

    /** 0.1.11.491: a block is a part of one door only. */
    @Test
    void doorsThatWouldShareABlockAreOneDoor() {
        for (int apart = 1; apart < 8; apart++) {
            int drive = Cell.of(Cell.DRIVE, Cell.SOUTH);
            Blocks b = new Blocks().fill(D, -12, -1, -3, 18, -1, 3).fill(S, -12, 0, 0, 18, 6, 0).fill(drive, 0, 3, -1, 0, 3, -1).fill(drive, apart, 3, -1, apart, 3, -1);
            Opening o = Finder.of(b, 0, 3, -1).opening(), p = Finder.of(b, apart, 3, -1).opening();
            assertNotNull(o); assertNotNull(p);
            if (apart < 3) { assertEquals(o, p, "one door, whichever of them one asks"); assertEquals(apart + 3, o.wide()); assertTrue(o.meets(p)); }
            else { assertFalse(o.meets(p)); assertFalse(p.meets(o)); assertEquals(3, o.wide()); }
        }
    }
}
