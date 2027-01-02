// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.bastion.plan.Berthing.Task;
import org.junit.jupiter.api.Test;

class DockTest {
    @Test
    void whatItDoesSaysWhoIsExpected() {
        for (Task from : Task.values()) for (Task to : Task.values()) {
            Dock was = Dock.at(Dock.REST, from, 1e4F);
            assertEquals(was, Dock.at(was, to, 0), from + " to " + to + " begins where it was");
            Dock last = was;
            for (float t = 0; t < 120; t += .25F) {
                Dock now = Dock.at(was, to, t);
                assertTrue(now.yoke() >= 0 && now.yoke() <= 1 && now.jaws() >= 0 && now.jaws() <= 1);
                assertTrue(Math.abs(now.yoke() - last.yoke()) < .12 && Math.abs(now.jaws() - last.jaws()) < .12, from + " to " + to + " jumps at " + t);
                last = now;
            }
            assertTrue(!Dock.moves(was, to, 1e4F), "it rests in the end");
        }
        assertEquals(new Dock(1, 0), Dock.at(Dock.REST, Task.READY, 1e4F), "he is held");
        assertEquals(new Dock(0, 1), Dock.at(Dock.REST, Task.COMES, 1e4F), "it waits for him, open");
        assertEquals(Dock.REST, Dock.at(new Dock(1, 0), Task.AWAY, 1e4F), "put away while he is out");
        assertEquals(new Dock(0, 1), Dock.at(new Dock(1, 0), Task.AWAY, 30), "open when he leaves");
    }

    /** The boots are held before the yoke touches his back. */
    @Test
    void theBootsComeFirst() {
        Dock open = new Dock(0, 1);
        for (float t = 0; t < 20; t += .5F) { Dock d = Dock.at(open, Task.READY, t); assertTrue(1 - d.jaws() >= d.yoke() - 1e-5, "at " + t); }
    }
}
