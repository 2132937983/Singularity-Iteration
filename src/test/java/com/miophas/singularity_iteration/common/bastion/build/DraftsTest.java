// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.cube.Works;
import com.miophas.singularity_iteration.core.api.multiblock.StructureBlueprint;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 0.1.11.488 (BASTION IV): the buildings as blueprints, and what a block of an opening keeps in its state. */
class DraftsTest {
    @Test
    void aBlueprintTakesThem() {
        for (String n : Works.ALL) {
            Works.Plan p = Works.of(n);
            assertTrue(Math.max(p.wide(), Math.max(p.high(), p.deep())) <= StructureBlueprint.MAX_SIZE, n);
            Set<Drafts.Piece> kinds = new HashSet<>();
            int blocks = 0;
            for (int y = 0; y < p.high(); y++) for (int z = 0; z < p.deep(); z++) for (int x = 0; x < p.wide(); x++) {
                Drafts.Piece b = Drafts.piece(p, x, y, z);
                assertEquals(p.at(x, y, z) <= Cell.WALL - 1 || p.at(x, y, z) == Cell.AIR, b == null, n + ": a cell that no block stands for, or one too many");
                if (b != null) { kinds.add(b); blocks++; }
            }
            assertTrue(blocks > 50 && kinds.size() < 40, n + " " + kinds.size());
            assertFalse(Drafts.RETIRED.contains(Drafts.name(n)), "the name of a building of before");
        }
    }

    /** Whoever steps up to a suit in a floor stands in front of it, not behind a wall. */
    @Test
    void everySuitLooksWhereOneComes() {
        for (String n : Works.ALL) {
            Works.Plan p = Works.of(n);
            for (int[] at : Works.find(p, Cell.BAY)) {
                if (Cell.face(p.at(at[0], at[1], at[2])) != Cell.UP) continue;
                int f = Drafts.front(p, at[0], at[1] + 1, at[2]);
                for (int k = 1; k <= 2; k++) assertTrue(Drafts.free(p, Drafts.openings(p), at[0] + Cell.step(f, 0) * k, at[1] + 1, at[2] + Cell.step(f, 2) * k), n + ": something stands before the suit at " + at[0] + " " + at[1] + " " + at[2]);
            }
        }
    }

    @Test
    void theStateOfABlockSaysItsOpening() {
        Set<Integer> seen = new HashSet<>();
        for (int normal = 0; normal < 3; normal++) for (int axis = 0; axis < 3; axis++) for (int how = Cell.SHUT; how <= Cell.OPEN; how++) {
            if (axis == normal) continue;
            int m = Cell.mark(normal, axis, how);
            assertTrue(m > 0 && m <= Cell.MARKS && seen.add(m), "twice: " + m);
            assertEquals(normal, Cell.markNormal(m));
            assertEquals(axis, Cell.markAxis(m));
            assertEquals(how, Cell.markHow(m));
        }
        assertEquals(Cell.MARKS, seen.size());
        assertEquals(0, Cell.mark(1, 0, Cell.PLAIN));
        assertEquals(Cell.PLAIN, Cell.markHow(0));
    }

    /** The way through a wall and through a roof: in the middle of what opens, as large as it, and only who goes through it opens it. */
    @Test
    void theWayIsTheOpening() {
        Opening door = new Opening(10, 64, -5, 2, 0, 3, 3, 1, 2);
        Way w = Way.of(door);
        assertEquals(11.5, w.mx()); assertEquals(64, w.y0()); assertEquals(-4.5, w.mz());
        assertEquals(3, w.hi()[0] - w.lo()[0]); assertEquals(3, w.hi()[1]);
        assertTrue(w.comes(11.5, 64, -2, 0, 0, -.2, 1.8, 20), "he walks at it");
        assertFalse(w.comes(11.5, 64, -1, .2, 0, 0, 1.8, 20), "he walks past it");
        assertTrue(w.blocked(11.5, 64, -4.5, .3, 1.8));
        assertFalse(w.blocked(14, 64, -4.5, .3, 1.8));
        Opening east = new Opening(0, 0, 0, 0, 2, 5, 3, 1, 2);
        Way e = Way.of(east);
        assertEquals(.5, e.mx()); assertEquals(2.5, e.mz());
        assertTrue(e.blocked(.5, 0, 4.6, .3, 1.8) && !e.blocked(.5, 0, 5.6, .3, 1.8) && !e.blocked(3, 0, .5, .3, 1.8), "turned by a quarter");
        Opening roof = new Opening(0, 80, 0, 1, 0, 6, 4, 1, 2);
        Way r = Way.of(roof);
        assertEquals(3, r.mx()); assertEquals(2, r.mz());
        assertTrue(r.falls(3, 90, 2, 0, -.8, 0, 1.8, 20), "he comes down on it");
        assertFalse(r.falls(3, 90, 2, .8, 0, 0, 1.8, 20), "he flies along over it");
    }
}
