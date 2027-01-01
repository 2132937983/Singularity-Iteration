// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 0.1.11.463: who decides how a suit comes. */
class DirectorTest {
    private static Plan plan(Situation s, Route r) { return Director.plan(s, Director.Wish.ADAPTIVE, r, new Director.Past(), 12345); }

    @Test
    void theSituationDecidesFirst() {
        assertEquals(Formation.INTERCEPT, plan(new Situation(1.5F, 1.5F, 200, true, 4, false, 9999, 1, 300, 9999), Route.QUANTUM).formation());
        assertEquals(Formation.ESCORT, plan(new Situation(1.8F, 0, 60, true, 4, false, 9999, 1, 300, 9999), Route.QUANTUM).formation());
        assertEquals(Formation.EMERGENCY, plan(new Situation(0.1F, 0, 0, false, 4, false, 5, 0.2F, 60, 9999), Route.QUANTUM).formation());
        for (int seed = 0; seed < 200; seed++) {
            Formation f = Director.plan(new Situation(0, 0, 0, false, 1.1F, false, 9999, 1, 300, 9999), Director.Wish.COMPLETE, Route.QUANTUM, new Director.Past(), seed * 7919).formation();
            assertTrue(f == Formation.CLOSE || f == Formation.PHASE, "no room for " + f);
        }
    }

    /** It is never a show that costs a life: a wearer that falls has the chest on before the ground wherever that is possible at all. */
    @Test
    void aFallIsAnsweredInTime() {
        for (Director.Wish wish : Director.Wish.values()) for (float height = 8; height < 250; height += 3) for (float v = 0.5F; v < 3.5F; v += 0.5F) {
            Situation s = new Situation(v, v, height, true, 4, false, 9999, 1, 500, 99999);
            Tempo t = Director.tempo(s, wish);
            int first = t.lead + t.longest;
            if (s.landing() >= 34) assertTrue(first <= s.landing() || t == Tempo.FULL || t == Tempo.STANDARD && wish != Director.Wish.ADAPTIVE, wish + " " + height + " " + v + ": " + first + " after " + s.landing());
            else assertEquals(Tempo.EMERGENCY, t);
        }
    }

    @Test
    void aFightIsShort() {
        Situation s = new Situation(0.1F, 0, 0, false, 4, false, 20, 0.9F, 40, 99999);
        assertEquals(Tempo.COMBAT, Director.tempo(s, Director.Wish.ADAPTIVE));
        assertTrue(Tempo.COMBAT.last(6, Tempo.COMBAT.longest) < 40);
        assertTrue(Tempo.EMERGENCY.last(6, Tempo.EMERGENCY.longest) <= 20);
    }

    /** Hundreds of calls from the same place: no way twice in a row, every way that fits is seen, and hardly two calls are alike. */
    @Test
    void itStaysNew() {
        Director.Past past = new Director.Past();
        Random random = new Random(3);
        Situation s = new Situation(0, 0, 0, false, 4, false, 9999, 1, 30, 9999);
        Map<Formation, Integer> seen = new EnumMap<>(Formation.class);
        Set<Long> kinds = new HashSet<>();
        Formation last = null;
        int same = 0;
        for (int i = 0; i < 400; i++) {
            Plan p = Director.plan(s, Director.Wish.ADAPTIVE, Route.QUANTUM, past, random.nextInt());
            seen.merge(p.formation(), 1, Integer::sum);
            if (p.formation() == last) same++;
            last = p.formation();
            kinds.add(p.pack());
        }
        assertEquals(3, seen.size(), seen.toString());
        assertTrue(same < 20, "the same way again " + same + " times");
        assertTrue(kinds.size() > 390, "different calls: " + kinds.size());
    }

    @Test
    void theSameCallIsTheSameEverywhere() {
        Situation s = Situation.QUIET;
        assertEquals(Director.plan(s, Director.Wish.ADAPTIVE, Route.NANO, new Director.Past(), 99), Director.plan(s, Director.Wish.ADAPTIVE, Route.NANO, new Director.Past(), 99));
    }
}
