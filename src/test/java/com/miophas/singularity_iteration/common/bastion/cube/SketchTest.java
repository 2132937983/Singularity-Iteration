// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 0.1.11.489: what the block in the hand will do is what it does. */
class SketchTest {
    private static final int S = Cell.SHELL, F = Cell.FRAME, D = Cell.DECK, DRIVE = Cell.of(Cell.DRIVE, Cell.EAST);

    /** A wall with a framed door three wide and three high, its drive at -1 1 0. */
    private static Blocks door() { return new Blocks().fill(D, -5, -1, -3, 7, -1, 3).fill(S, -5, 0, 0, 7, 6, 0).fill(F, -1, 0, 0, 3, 3, 0).fill(S, 0, 0, 0, 2, 2, 0); }

    @Test
    void aDriveSaysWhatItWillOpen() {
        Sketch s = Sketch.of(door(), List.of(), -1, 1, 0, DRIVE);
        assertEquals(Sketch.Says.OPENS, s.says());
        assertEquals(3, s.opening().wide());
        assertEquals(s.opening(), Finder.of(door().fill(DRIVE, -1, 1, 0, -1, 1, 0), -1, 1, 0).opening());
        List<float[]> goes = Sketch.goes(s.opening());
        assertEquals(2, goes.size(), "half to each side");
        assertEquals(0, goes.get(0)[3], 1e-6);
        assertEquals(3, goes.get(1)[0], 1e-6);
    }

    @Test
    void itCountsWhatTheFrameLacksAndTheLastOneMakesTheDoor() {
        Blocks b = door().fill(Cell.AIR, 3, 0, 0, 7, 6, 0).fill(Cell.AIR, 0, 3, 0, 2, 6, 0).fill(DRIVE, -1, 1, 0, -1, 1, 0);
        List<int[]> drives = List.of(new int[]{-1, 1, 0});
        int left = 99;
        for (int n = 0; n < 40; n++) {
            List<int[]> lacks = Finder.lacks(b, -1, 1, 0);
            if (lacks.isEmpty()) break;
            int[] q = lacks.getFirst();
            Sketch s = Sketch.of(b, drives, q[0], q[1], q[2], q[3]);
            b.fill(q[3], q[0], q[1], q[2], q[0], q[1], q[2]);
            boolean opens = Finder.of(b, -1, 1, 0).opening() != null;
            assertEquals(opens, s.says() == Sketch.Says.OPENS, "after " + n);
            if (!opens && s.says() == Sketch.Says.LACKS && s.why() == Finder.Why.FRAME) { assertTrue(s.lacks().size() < left || s.lacks().getFirst()[3] == S); left = s.lacks().size(); }
        }
        assertNotNull(Finder.of(b, -1, 1, 0).opening(), "who does what it says has a door");
    }

    @Test
    void aBlockInTheWrongPlaceIsSaidBefore() {
        Blocks b = door().fill(DRIVE, -1, 1, 0, -1, 1, 0);
        Sketch s = Sketch.of(b, List.of(new int[]{-1, 1, 0}), 1, 1, 0, F);
        assertEquals(Sketch.Says.STOPS, s.says());
        assertEquals(3, s.opening().wide());
        assertEquals(Sketch.Says.NONE, Sketch.of(b, List.of(new int[]{-1, 1, 0}), 6, 1, 2, S).says(), "what changes nothing says nothing");
    }

    @Test
    void twoHatchesInLineAreALift() {
        Blocks b = new Blocks();
        for (int y : new int[]{0, 6}) b.fill(D, -6, y, -6, 6, y, 6).fill(F, -2, y, -2, 2, y, 2).fill(D, -1, y, -1, 1, y, 1);
        int up = Cell.of(Cell.DRIVE, Cell.SOUTH);
        assertEquals(Sketch.Says.OPENS, Sketch.of(b, List.of(), 0, 0, -2, up).says());
        b.fill(up, 0, 0, -2, 0, 0, -2);
        assertEquals(Sketch.Says.LIFT, Sketch.of(b, List.of(new int[]{0, 0, -2}), 0, 6, -2, up).says());
    }

    @Test
    void racksInARow() {
        int r = Cell.of(Cell.RACK, Cell.SOUTH);
        Blocks b = new Blocks().fill(r, 0, 0, 0, 2, 0, 0);
        Sketch s = Sketch.of(b, List.of(), 3, 0, 0, r);
        assertEquals(Sketch.Says.ROW, s.says());
        assertEquals(3, s.row()[0] + s.row()[1]);
        assertEquals(Sketch.Says.NONE, Sketch.of(b, List.of(), 3, 1, 0, r).says());
    }

    /** Anything put anywhere into a wall: what was said is what the drive finds afterwards. */
    @Test
    void itNeverSaysWhatDoesNotComeTrue() {
        Random r = new Random(7);
        int[] kinds = {S, F, D, Cell.WALL, Cell.GLASS, Cell.of(Cell.RACK, Cell.SOUTH)};
        int opens = 0, stops = 0;
        for (int n = 0; n < 4000; n++) {
            Blocks b = door().fill(DRIVE, -1, 1, 0, -1, 1, 0);
            for (int k = r.nextInt(3); k > 0; k--) { int x = r.nextInt(7) - 2, y = r.nextInt(5); if (x != -1 || y != 1) b.fill(r.nextBoolean() ? Cell.AIR : F, x, y, 0, x, y, 0); }
            int x = r.nextInt(7) - 2, y = r.nextInt(5), c = kinds[r.nextInt(kinds.length)];
            if (x == -1 && y == 1) continue;
            Opening had = Finder.of(b, -1, 1, 0).opening();
            Sketch s = Sketch.of(b, new ArrayList<>(List.of(new int[]{-1, 1, 0})), x, y, 0, c);
            Opening is = Finder.of(b.fill(c, x, y, 0, x, y, 0), -1, 1, 0).opening();
            if (s.says() == Sketch.Says.OPENS) { opens++; assertEquals(is, s.opening()); }
            else if (s.says() == Sketch.Says.STOPS) { stops++; assertNull(is); assertEquals(had, s.opening()); }
            else assertEquals(had, is, "it said nothing");
        }
        assertTrue(opens > 50 && stops > 50, opens + " " + stops);
    }
}
