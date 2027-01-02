// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.bastion.plan.Berthing.Task;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BerthingTest {
    @Test
    void whatComesIsSaidFirst() {
        assertEquals(Task.NONE, Berthing.task(false, true, false, false));
        assertEquals(Task.READY, Berthing.task(true, false, false, false));
        assertEquals(Task.TENDS, Berthing.task(true, true, false, false));
        assertEquals(Task.AWAY, Berthing.task(false, false, true, false));
        assertEquals(Task.COMES, Berthing.task(false, false, true, true));
        assertTrue(Task.COMES.works() && Task.TENDS.works() && !Task.AWAY.works() && !Task.READY.works());
    }

    /** Bays and docks of one base share the six suits out, and none has one of another. */
    @Test
    void theyMeetInTheMiddle() {
        Set<Integer> taken = new HashSet<>();
        StringBuilder order = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            boolean dock = i % 2 == 1;
            int set = Berthing.pick(6, dock, s -> s != 2, s -> !taken.contains(s));
            if (set >= 0) assertTrue(taken.add(set));
            order.append(set).append(' ');
        }
        assertEquals("0 5 1 4 3 -1 -1 -1 ", order.toString());
    }
}
