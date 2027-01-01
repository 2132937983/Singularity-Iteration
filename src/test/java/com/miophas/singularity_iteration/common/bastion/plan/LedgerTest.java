// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Ledger.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Nothing is lost and nothing is doubled, whatever comes twice, comes late, is called off, or is cut short by a restart. */
class LedgerTest {
    @Test void allOrNothing() {
        Ledger l = new Ledger();
        long a = l.number(), b = l.number();
        assertEquals(Answer.TAKEN, l.open(a, 1, 1, 9, 0, 100, List.of(1L, 2L)));
        assertEquals(Answer.SPOKEN_FOR, l.open(b, 2, 1, 9, 0, 100, List.of(2L, 3L)));
        assertNull(l.of(3), "what was free has not been touched");
        assertEquals(Answer.ALREADY_OPEN, l.open(a, 1, 1, 9, 0, 100, List.of(1L, 2L)));
    }

    @Test void aPersonGoesBeforeTheHouse() {
        Ledger l = new Ledger();
        long house = l.number(), person = l.number(), late = l.number();
        l.open(house, 0, 0, 9, 0, 100, List.of(1L));
        assertEquals(Answer.TAKEN, l.open(person, 5, 1, 8, 0, 100, List.of(1L)));
        assertEquals(person, l.of(1).order);
        assertNull(l.order(house), "the order of the house is over");
        assertTrue(l.leave(person, 1, 3));
        assertEquals(Answer.SPOKEN_FOR, l.open(late, 6, 2, 8, 0, 100, List.of(1L)), "what is under way is not taken from anybody");
    }

    @Test void everyStepHappensOnce() {
        Ledger l = new Ledger();
        long o = l.number();
        l.open(o, 1, 1, 9, 0, 100, List.of(1L));
        assertFalse(l.arrive(o, 1), "it has not left");
        assertTrue(l.leave(o, 1, 3));
        assertFalse(l.leave(o, 1, 3));
        assertTrue(l.arrive(o, 1));
        assertFalse(l.arrive(o, 1));
        assertEquals(Answer.ALREADY_CLOSED, l.open(o, 1, 1, 9, 0, 100, List.of(1L)));
    }

    @Test void aNumberIsNeverForgotten() {
        Ledger l = new Ledger();
        long first = l.number();
        l.open(first, 1, 1, 9, 0, 1, List.of(1L));
        l.cancel(first);
        for (int i = 0; i < 20000; i++) { long n = l.number(); l.open(n, 1, 1, 9, 0, 1, List.of(2L)); l.cancel(n); }
        assertEquals(Answer.ALREADY_CLOSED, l.open(first, 1, 1, 9, 0, 1, List.of(1L)));
        assertEquals(3, l.save().length, "and it costs nothing to remember");
    }

    /** A world of pieces, and a ledger that alone decides what may be moved. Messages come twice, late or not at all; at any moment the server stops. */
    @Test void aWorldWhereEverythingGoesWrong() {
        for (int seed = 0; seed < 60; seed++) {
            Random r = new Random(seed);
            int pieces = 12, places = 5;
            Map<Long, Long> at = new HashMap<>();                    // where each piece is; 0: in the air, in the hands of its carrier
            for (long p = 1; p <= pieces; p++) at.put(p, 1L + r.nextInt(places));
            Ledger l = new Ledger();
            List<long[]> mail = new ArrayList<>();                   // {what, order, piece}
            long now = 0;
            for (int step = 0; step < 1500; step++) {
                now++;
                switch (r.nextInt(9)) {
                    case 0, 1 -> {
                        List<Long> want = new ArrayList<>();
                        for (long p = 1; p <= pieces; p++) if (r.nextInt(4) == 0) want.add(p);
                        long id = l.number();
                        if (l.open(id, r.nextInt(3), r.nextInt(3), 1 + r.nextInt(places), now, now + 20 + r.nextInt(100), want) != Answer.TAKEN) l.unused(id);
                        else for (long p : want) mail.add(new long[]{0, id, p});
                    }
                    case 2 -> { var open = List.copyOf(l.open()); if (!open.isEmpty()) l.cancel(open.get(r.nextInt(open.size())).id); }
                    case 3 -> l.expire(now, x -> { });
                    case 4 -> { if (r.nextInt(12) == 0) l = restart(l, at, places, r); }
                    default -> {
                        if (mail.isEmpty()) break;
                        long[] m = r.nextInt(3) == 0 ? mail.get(r.nextInt(mail.size())) : mail.remove(r.nextInt(mail.size()));     // some are read twice
                        long p = m[2];
                        if (m[0] == 0) { long from = at.get(p); if (from != 0 && l.leave(m[1], p, from)) { at.put(p, 0L); mail.add(new long[]{1, m[1], p}); } }
                        else {
                            Order o = l.order(m[1]);
                            long to = o == null ? 0 : o.to;
                            if (l.arrive(m[1], p)) { assertEquals(0L, at.get(p), "put down twice"); at.put(p, to); }
                        }
                    }
                }
                l.check();
                for (long p = 1; p <= pieces; p++) {
                    Hold h = l.of(p);
                    boolean air = at.get(p) == 0;
                    assertEquals(air, h != null && h.phase() != Phase.CLAIMED, "in the air without an order, or the other way round: " + p);
                }
            }
            // and in the end everything is brought home
            for (Order o : List.copyOf(l.open())) for (Hold h : l.cancel(o.id)) { long home = h.from(); if (l.home(h.asset)) at.put(h.asset, home); }
            assertEquals(0, l.size());
            assertTrue(at.values().stream().allMatch(x -> x >= 1 && x <= places), "a piece that is nowhere");
        }
    }

    /** The ledger was written a little before or after the places were; what the places say is the truth. */
    private static Ledger restart(Ledger l, Map<Long, Long> at, int places, Random r) {
        Ledger n = Ledger.load(l.save());
        assertArrayEquals(l.save(), n.save());
        for (long place = 1; place <= places; place++) {
            List<Long> here = new ArrayList<>();
            for (var e : at.entrySet()) if (e.getValue() == place) here.add(e.getKey());
            n.seen(place, here);
        }
        return n;
    }

    @Test void thePlacesAreRightAfterARestart() {
        Ledger l = new Ledger();
        long o = l.number();
        l.open(o, 1, 1, 9, 0, 100, List.of(1L, 2L, 3L));
        for (long p = 1; p <= 3; p++) l.leave(o, p, 4);
        Ledger n = Ledger.load(l.save());
        n.seen(4, List.of(1L));                                      // the store was written before it was taken out
        n.seen(9, List.of(2L));                                      // the goal was written after it had come
        assertEquals(Phase.CLAIMED, n.of(1).phase());
        assertNull(n.of(2));
        assertEquals(Phase.MOVING, n.of(3).phase(), "nobody has seen it: it is still with its carrier");
        n.check();
    }

    @Test void aDamagedFileMakesNoSecondPromise() {
        Random r = new Random(3);
        for (int k = 0; k < 4000; k++) {
            Ledger l = new Ledger();
            for (int i = 0; i < 4; i++) { long id = l.number(); if (l.open(id, 1, r.nextInt(3), 9, 0, 50, List.of(1L + r.nextInt(5), 6L + r.nextInt(5))) != Answer.TAKEN) l.unused(id); else if (r.nextBoolean()) for (Hold h : List.copyOf(l.order(id).holds())) l.leave(id, h.asset, 2); }
            long[] v = l.save();
            v[r.nextInt(v.length)] = r.nextInt(4) == 0 ? r.nextLong() : r.nextInt(12);
            Ledger.load(java.util.Arrays.copyOf(v, r.nextInt(v.length + 1)));
            Ledger n = Ledger.load(v);
            for (Order o : n.open()) for (Hold h : o.holds()) assertSame(h, n.of(h.asset));
        }
    }
}
