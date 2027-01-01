// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Bays.*;
import com.miophas.singularity_iteration.common.bastion.plan.Status.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The bays serve whom it helps most, and nothing is carried about for nothing. */
class BaysTest {
    static final double SLOW = 1000, FAST = 8000, CAN = 20000;
    static Suit s(long id, double need, int rank, long bay) { return new Suit(id, need, CAN, rank, bay, false); }
    static Bay b(long id) { return new Bay(id, FAST, 5, true); }

    @Test void whoWaitsComesFirst() {
        List<Move> m = Bays.plan(List.of(s(1, 1e6, 0, 0), s(2, 1e6, 2, 0)), List.of(b(10)), SLOW);
        assertEquals(1, m.size());
        assertEquals(2, m.get(0).suit());
        assertEquals(Why.ORDERED, m.get(0).why());
        assertEquals(1e6 / SLOW - 1e6 / FAST - 5, m.get(0).seconds(), 1e-6);
    }

    @Test void littleIsNotWorthAMove() { assertTrue(Bays.plan(List.of(s(1, 15000, 2, 0)), List.of(b(10)), SLOW).isEmpty()); }

    @Test void whoIsServedIsServedToTheEnd() {
        assertTrue(Bays.plan(List.of(s(1, 1000, 1, 10), s(2, 9e9, 1, 0)), List.of(b(10)), SLOW).isEmpty());
        assertEquals(List.of(1L, 2L), Bays.plan(List.of(s(1, 1000, 1, 10), s(2, 1e6, 2, 0)), List.of(b(10)), SLOW).stream().map(Move::suit).toList(), "but the player goes first");
    }

    @Test void aFullSuitStaysUntilThePlaceIsNeeded() {
        assertTrue(Bays.plan(List.of(s(1, 0, 0, 10)), List.of(b(10)), SLOW).isEmpty());
        List<Move> m = Bays.plan(List.of(s(1, 0, 0, 10), s(2, 1e6, 0, 0)), List.of(b(10)), SLOW);
        assertEquals(List.of(1L, 2L), m.stream().map(Move::suit).toList(), "first out, then in");
        assertEquals(0, m.get(0).to());
        assertEquals(Why.MAKES_ROOM, m.get(0).why());
    }

    @Test void whatIsFixedOrAsleepIsLeftAlone() {
        Suit fixed = new Suit(1, 0, CAN, 0, 10, true);
        assertTrue(Bays.plan(List.of(fixed, s(2, 1e6, 2, 0)), List.of(b(10)), SLOW).isEmpty());
        assertTrue(Bays.plan(List.of(s(1, 0, 0, 10), s(2, 1e6, 2, 0)), List.of(new Bay(10, FAST, 5, false)), SLOW).isEmpty());
    }

    /** A day in the base: suits come back empty at random. Everything is charged in the end, and nobody is carried more often than he came back, both ways. */
    @Test void nothingGoesToAndFro() {
        for (int seed = 0; seed < 20; seed++) {
            Random r = new Random(seed);
            int n = 4 + r.nextInt(16), bays = 1 + r.nextInt(6);
            double[] need = new double[n];
            long[] at = new long[n];
            int[] moves = new int[n], trips = new int[n];
            List<Bay> bay = new ArrayList<>();
            for (int i = 0; i < bays; i++) bay.add(b(100 + i));
            for (int t = 0; t < 4000; t++) {
                if (t < 2500 && r.nextInt(40) == 0) { int i = r.nextInt(n); if (at[i] == 0) { need[i] = 2e5 + r.nextInt(2_000_000); trips[i]++; } }
                if (t % 5 == 0) {
                    List<Suit> in = new ArrayList<>();
                    for (int i = 0; i < n; i++) in.add(s(i, need[i], 0, at[i]));
                    for (Move m : Bays.plan(in, bay, SLOW)) { int i = (int) m.suit(); assertEquals(at[i], m.from()); at[i] = m.to(); moves[i]++; }
                    Set<Long> used = new HashSet<>();
                    for (long a : at) assertTrue(a == 0 || used.add(a), "two suits in one bay");
                }
                for (int i = 0; i < n; i++) need[i] = Math.max(0, need[i] - (at[i] == 0 ? SLOW : FAST));
            }
            for (int i = 0; i < n; i++) { assertEquals(0, need[i]); assertTrue(moves[i] <= 2 * trips[i], "carried " + moves[i] + " times for " + trips[i] + " trips"); }
        }
    }

    @Test void powerIsSharedAndNeverInvented() {
        Random r = new Random(2);
        for (int k = 0; k < 20000; k++) {
            int n = 1 + r.nextInt(10);
            long have = r.nextInt(100000), keep = r.nextInt(50000);
            long[] want = new long[n];
            double[] w = new double[n];
            for (int i = 0; i < n; i++) { want[i] = r.nextInt(3) == 0 ? 0 : r.nextInt(40000); w[i] = 1 + r.nextInt(4); }
            long[] got = Share.of(have, keep, want, w);
            long sum = Arrays.stream(got).sum(), all = Arrays.stream(want).sum();
            assertEquals(Math.min(Math.max(0, have - keep), all), sum, "all that may be given is given, and no more");
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (got[i] < want[i] && got[j] < want[j]) assertEquals(got[i] / w[i], got[j] / w[j], n * 2 + 2, "the same for the same weight");
            for (int i = 0; i < n; i++) assertTrue(got[i] >= 0 && got[i] <= want[i]);
        }
    }

    @Test void oneAnswerForEveryWindow() {
        Map<Status, Facts> f = new HashMap<>();
        Facts fine = new Facts(true, 6, 6, false, false, false, false, false, false, false, 1, .2, 100, 50, 0, 0);
        assertEquals(new View(Status.READY, true, 0), Status.of(fine));
        assertEquals(new View(Status.NO_POWER, false, -1), Status.of(new Facts(true, 6, 6, false, false, false, false, false, false, false, 1, .2, 10, 50, 0, 0)));
        assertEquals(new View(Status.CHARGING, true, 40), Status.of(new Facts(true, 6, 6, false, false, false, false, false, false, false, .1, .2, 100, 50, 0, 40)));
        assertEquals(Status.OUT_OF_REACH, Status.of(new Facts(false, 6, 6, true, true, true, true, true, true, true, 0, 1, 0, 1, 9, 9)).status(), "what cannot be seen is not guessed at");
        // whatever the facts: a call is never offered for what is not there
        for (int k = 0; k < 1 << 9; k++) {
            boolean[] x = new boolean[9];
            for (int i = 0; i < 9; i++) x[i] = (k >> i & 1) != 0;
            View v = Status.of(new Facts(x[0], x[1] ? 6 : 0, 6, x[2], x[3], x[4], x[5], x[6], x[7], x[8], .5, .2, 100, 50, 0, 0));
            if (v.call()) assertTrue(x[0] && !x[2] && !x[4] && !x[6] && !x[7]);
        }
    }
}
