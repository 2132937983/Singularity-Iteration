// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Net.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Put down is connected; asleep is not gone; only what changed is worked on. */
class NetTest {
    static Node n(long id, long team, Kind k, int x, int z) { return new Node(id, team, k, 0, x, 64, z); }

    @Test void putDownIsConnected() {
        Net net = new Net();
        net.put(n(1, 7, Kind.STORE, 0, 0));
        net.put(n(2, 7, Kind.BAY, 20, 0));
        net.put(n(3, 7, Kind.BAY, 49, 0));
        net.put(n(4, 8, Kind.BAY, 5, 0));
        assertEquals(1, net.hub(2));
        assertEquals(0, net.hub(3), "too far");
        assertEquals(0, net.hub(4), "somebody else's");
        net.put(n(5, 7, Kind.STORE, 40, 0));
        assertEquals(5, net.hub(3), "it stood alone");
        assertEquals(1, net.hub(2), "what has a home keeps it");
        assertTrue(net.assign(2, 5));
        net.remove(5);
        assertEquals(1, net.hub(2));
        assertEquals(0, net.hub(3));
        net.check();
    }

    @Test void asleepIsNotGone() {
        Net net = new Net();
        net.put(n(1, 7, Kind.STORE, 0, 0));
        net.put(n(2, 7, Kind.BAY, 20, 0));
        net.changed();
        net.wake(1, false);
        assertEquals(1, net.hub(2));
        assertFalse(net.awake(1));
        assertEquals(Set.of(1L), net.changed());
        net.wake(1, false);
        assertTrue(net.changed().isEmpty(), "said twice is no news");
    }

    @Test void whateverOrderTheyComeIn() {
        for (int seed = 0; seed < 40; seed++) {
            Random r = new Random(seed);
            Net net = new Net();
            List<Long> in = new ArrayList<>();
            for (int i = 0; i < 400; i++) {
                long id = 1 + r.nextInt(120);
                switch (r.nextInt(4)) {
                    case 0 -> { net.remove(id); in.remove(id); }
                    case 1 -> net.wake(id, r.nextBoolean());
                    case 2 -> net.assign(id, 1 + r.nextInt(120));
                    default -> { net.put(new Node(id, r.nextInt(2), r.nextInt(6) == 0 ? Kind.STORE : Kind.BAY, r.nextInt(2), r.nextInt(300) - 150, r.nextInt(40), r.nextInt(300) - 150)); if (!in.contains(id)) in.add(id); }
                }
                net.check();
                assertEquals(in.size(), net.size());
            }
        }
    }
}
