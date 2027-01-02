// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** 0.1.11.470: a ride on a lift, tick by tick, with the steps that the game makes for a player. */
class LiftTest {
    /** Somebody on the deck: falls as a player falls, stands on what is under him. */
    private static final class Rider {
        double y, up = -.0784;
        boolean ground = true;
        int air;

        /** His own step; the deck is a floor at that height as long as he is not under it. */
        void step(double floor, boolean jumps) {
            if (jumps && ground) up = .42;
            double to = y + up;
            ground = y >= floor - 1e-7 && to <= floor;
            if (ground) { to = floor; up = 0; }
            y = to;
            up = (up - .08) * .98;
            air = ground ? 0 : air + 1;
        }

        void carried(double old, double now) {
            if (!Lift.takes(y, up, old, now, Lift.EXACT, false)) return;
            y = now;
            up = Math.max(up, 0);
            ground = true;
        }
    }

    @Test
    void itTakesItsTimeAndNoMore() {
        for (int d = Lift.LEAST; d <= Lift.MOST; d++) for (int way = -1; way < 2; way += 2) {
            Lift l = Lift.of(70, 70 + d * way);
            assertEquals(70, l.at(0), 1e-9);
            assertEquals(70, l.at(Lift.REST), 1e-9);
            assertEquals(70 + d * way, l.at(l.arrives()), 1e-5);
            assertTrue(l.arrives() < 78, "the server takes who floats for 80 ticks for somebody who flies");
            for (int t = 1; t < l.arrives() + 5; t++) {
                double v = (l.at(t) - l.at(t - 1)) * way;
                assertTrue(v >= -1e-9 && v < 1.75, d + ": " + v);
            }
        }
        assertTrue(Lift.of(0, 8).arrives() <= 30, "a storey in a second and a half");
    }

    /** Whoever stands on it is on it all the way, up and down. */
    @Test
    void whoStandsOnItStaysOnIt() {
        for (int d = Lift.LEAST; d <= Lift.MOST; d++) for (int way = -1; way < 2; way += 2) {
            Lift l = Lift.of(70, 70 + d * way);
            Rider r = new Rider();
            r.y = 70;
            for (int t = 0; t <= l.arrives() + Lift.STAYS; t++) {
                double old = l.at(t - 1), now = l.at(t);
                r.step(old, false);
                assertTrue(r.ground, d * way + " at " + t + ": his feet are in the air");
                r.carried(old, now);
                assertEquals(now, r.y, 1e-9, d * way + " at " + t);
            }
        }
    }

    /** The jump that calls it, and any jump on the way: he comes down on the deck again. */
    @Test
    void whoJumpsLandsOnIt() {
        for (int d = Lift.LEAST; d <= Lift.MOST; d += 3) for (int way = -1; way < 2; way += 2) for (int when = 0; when < Lift.of(0, d).arrives(); when += 2) {
            Lift l = Lift.of(70, 70 + d * way);
            Rider r = new Rider();
            r.y = 70;
            for (int t = 0; t <= l.arrives() + 30; t++) {
                double old = l.at(t - 1), now = l.at(t);
                r.step(old, t == when);
                r.carried(old, now);
                assertTrue(r.y >= now - 1e-6, d * way + ", jumped at " + when + ": below the deck at " + t);
            }
            assertEquals(70 + d * way, r.y, 1e-6);
        }
    }

    /** Going up, a cover is out of the way before a head comes to it, for whoever stands or jumps; and it is free when the deck itself goes through. */
    @Test
    void noHeadMeetsACover() {
        int opens = Math.round(Leaves.of("landing").ticks() * .4F) + 2;      // the cover is no floor any more: told, moved, and one tick for good measure
        for (int d = Lift.LEAST; d <= Lift.MOST; d++) for (int way = -1; way < 2; way += 2) for (int k = Lift.LEAST; k <= d; k++) {
            if (way < 0 && k == d) continue;      // the lowest one never has to open
            Lift l = Lift.of(70, 70 + d * way);
            int floor = 70 + k * way, since = -1;
            for (int t = 0; t <= l.arrives(); t++) {
                if (l.needs(floor, t)) { if (since < 0) since = t; } else since = -1;
                double y = l.at(t), head = y + 1.8 + (t < 12 ? 1.25 : 0);
                boolean passes = floor - .875 < head && floor - .5 > y - .6;
                if (passes) assertTrue(since >= 0 && t - since >= Math.min(opens, t), d * way + ", landing " + k + " at " + t);
                if (passes && k > Lift.LEAST) assertTrue(t - since >= opens, d * way + ", landing " + k + " at " + t + ": open for " + (t - since));
            }
        }
    }

    /** 0.1.11.484: what the lattice says is left of a ride. */
    @Test
    void theTimeThatIsLeftIsTheTimeItTakes() {
        Lift l = Lift.of(64, 75);
        for (int t = 0; t < l.arrives() + 5; t++) {
            org.junit.jupiter.api.Assertions.assertEquals(75, l.at(t + l.left(t)), 1e-4);
            org.junit.jupiter.api.Assertions.assertEquals(l.arrives() > t, l.left(t) > 0);
        }
    }
}
