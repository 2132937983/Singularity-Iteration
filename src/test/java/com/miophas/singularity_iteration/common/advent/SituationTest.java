// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 0.1.11.469 (KINESIS): whether a fall is a danger, how long it still lasts and which way the parts come are three questions. */
class SituationTest {
    private static final Director.Wish[] WISHES = Director.Wish.values();

    private static Situation fall(double fall, double height, float health, float blow, boolean alarmed) {
        return new Situation((float) Math.abs(fall), (float) fall, (float) height, true, 4, false, 9999, health, 300, 99999, blow, alarmed);
    }

    private static Situation fall(double fall, double height) { return fall(fall, height, 1, 1, false); }

    /** What the game does to somebody in the air in one tick. */
    private static double next(double fall) { return (fall + 0.08) * 0.98; }

    /** Two blocks a tick: the answer at 20 and 8 blocks is the answer at 7, at 6 and at the last one. */
    @Test
    void theLastBlocksOfAFallAreTheWorst() {
        for (double height : new double[] {20, 8, 7.01, 7, 6.99, 6, 5, 3, 2, 1, 0.5, 0.1}) for (Director.Wish wish : WISHES) {
            Situation s = fall(2, height);
            assertTrue(s.endangered(), "no danger at " + height);
            assertEquals(Tempo.EMERGENCY, Director.tempo(s, wish), wish + " at " + height);
        }
    }

    /** What was lost in height was won in speed: the drop is the same number in every tick. */
    @Test
    void aDropKeepsItsWorth() {
        for (double from : new double[] {1, 3, 7, 8, 20, 90, 250}) {
            double v = 0, height = from;
            while (height > 0) {
                assertEquals(from, fall(v, height).drop(), 0.01, from + " blocks, at " + height);
                v = next(v);
                height -= v;
            }
        }
        assertEquals(0, Situation.fallen(-1));
        assertEquals(0, Situation.fallen(0));
        assertTrue(Double.isFinite(Situation.fallen(3.92)) && Double.isFinite(Situation.fallen(50)), "nobody falls that fast by himself, but he may be thrown");
    }

    /** How much of a hurry a tempo is. */
    private static int urgency(Tempo t) {
        return switch (t) {
            case FULL -> 0;
            case STANDARD -> 1;
            case MINIMAL -> 2;
            case QUICK -> 3;
            case COMBAT -> 4;
            case EMERGENCY -> 5;
        };
    }

    /**
     * Every fall from 1/16 block to 300, from rest and thrown down, tick by tick to the ground, for every wish and for a whole and a hurt
     * wearer: a danger stays one, the time left only gets shorter, and no later call is a longer one. It holds for a player who calls for the
     * first time in that tick and for one who called before.
     */
    @Test
    void aDangerLastsUntilTheGround() {
        int falls = 0, dangers = 0;
        for (float health : new float[] {1, 0.5F, 0.2F}) for (int sixteenths = 1; sixteenths <= 300 * 16; sixteenths += sixteenths < 20 * 16 ? 1 : 37) for (double v0 = 0; v0 < 3.9; v0 += 0.35) {
            double v = v0, height = sixteenths / 16D;
            boolean danger = false;
            int left = Integer.MAX_VALUE;
            int[] last = new int[WISHES.length];
            boolean[] alarmed = new boolean[WISHES.length];
            falls++;
            while (height > 0) {
                Situation s = fall(v, height, health, 1, false);
                String at = sixteenths / 16D + " blocks at " + v0 + ", now " + height + " at " + v;
                if (danger) assertTrue(s.endangered(), "no danger any more: " + at);
                if (s.endangered()) {
                    if (!danger) dangers++;
                    danger = true;
                    assertTrue(s.landing() <= left, "more time than before: " + at);
                    left = s.landing();
                }
                for (int w = 0; w < WISHES.length; w++) {
                    Tempo first = Director.tempo(s, WISHES[w]), again = Director.tempo(fall(v, height, health, 1, alarmed[w]), WISHES[w]);
                    if (danger) {
                        assertTrue(urgency(first) >= last[w], WISHES[w] + " takes its time again (" + first + "): " + at);
                        last[w] = urgency(first);
                        if (s.landing() < Director.AT_ONCE) assertEquals(Tempo.EMERGENCY, first, at);
                        if (s.landing() < Director.SOON && WISHES[w] == Director.Wish.ADAPTIVE) assertNotEquals(Tempo.STANDARD, first, at);
                    }
                    if (alarmed[w]) assertEquals(Tempo.EMERGENCY, again, at);
                    alarmed[w] |= danger && again == Tempo.EMERGENCY;
                }
                v = next(v);
                height -= v;
            }
        }
        assertTrue(falls > 10_000 && dangers > falls / 2, falls + " falls, " + dangers + " dangers");
    }

    /** A hop, a hop down a stair, a ledge of four blocks: nobody is hurt badly, and nothing is called in a panic. */
    @Test
    void aHopIsNoFall() {
        for (double down : new double[] {0, 0.5, 1, 1.25, 2, 3, 4}) {
            double v = -0.42, height = down;
            do {
                Situation s = fall(v, height);
                assertFalse(s.endangered(), "a hop down " + down + " at " + height);
                assertEquals(Tempo.STANDARD, Director.tempo(s, Director.Wish.ADAPTIVE));
                height -= v;
                v = next(v);
            } while (height > 0);
        }
        double v = -0.42, height = 0;
        do {
            assertFalse(fall(v, height).falling(), "a hop on the level is no fall");
            height -= v;
            v = next(v);
        } while (height - v > 0);
    }

    /** Whoever flies, glides, floats down or comes down on water is not in danger at any height or speed. */
    @Test
    void whoeverIsHeldIsNotInDanger() {
        for (double height = 0.5; height < 256; height += 1.5) {
            for (double v = 0; v < 3.9; v += 0.3) {
                Situation held = fall(v, height, 1, 0, false);
                assertFalse(held.endangered(), "water below, at " + v);
                assertNotEquals(Tempo.EMERGENCY, Director.tempo(held, Director.Wish.ADAPTIVE));
            }
            assertFalse(new Situation(1.8F, 0.3F, (float) height, true, 4, false, 9999, 1, 300, 9999).endangered(), "a flight that sinks a little");
            assertFalse(new Situation(0.1F, 0.1F, (float) height, true, 4, false, 9999, 1, 300, 9999).endangered(), "a slow fall");
            assertFalse(new Situation(1, -0.9F, (float) height, true, 4, false, 9999, 1, 300, 9999).endangered(), "on the way up");
        }
        assertFalse(new Situation(2, 2, 0, false, 4, false, 9999, 1, 300, 9999).endangered(), "on the ground, in water, in a saddle");
    }

    /** A fall at the edge of a danger stays what it was when the last piece was called; one that is none at all does not. */
    @Test
    void anAlarmIsNotTakenBackForABlock() {
        double v = 0.6, height = 7 - Situation.fallen(v);
        assertFalse(fall(v, height, 1, 1, false).endangered(), "seven blocks: two hearts");
        assertTrue(fall(v, height, 1, 1, true).endangered(), "it was an emergency a moment ago");
        assertFalse(fall(v, 4.5 - Situation.fallen(v), 1, 1, true).endangered(), "a ledge came between");
        assertFalse(fall(v, height, 1, 0, true).endangered(), "and so did water");
        assertTrue(fall(v, height, 0.15F, 1, false).endangered(), "two hearts are all that this one has");
    }

    /** The parts come from below as long as there is a below. */
    @Test
    void theWayGoesByTheRoomAndNotByTheDanger() {
        for (int seed = 0; seed < 50; seed++) {
            assertEquals(Formation.INTERCEPT, way(fall(1.5, 60), seed));
            assertEquals(Formation.EMERGENCY, way(fall(2, 6), seed), "the first piece is there after he is down");
            assertEquals(Formation.INTERCEPT, way(fall(1.5, 200, 1, 0, false), seed), "into water it falls as it falls");
        }
    }

    private static Formation way(Situation s, int seed) { return Director.plan(s, Director.Wish.ADAPTIVE, Route.QUANTUM, new Director.Past(), seed * 7919).formation(); }

    /** The hatch of a hall opens faster for somebody who falls: what was chosen for the time left is on in that time. */
    @Test
    void theHatchDoesNotEatTheTime() {
        int hatch = 14;
        for (Tempo t : Tempo.values()) {
            assertEquals(t.lead, t.lead(0, false));
            assertEquals(t.lead, t.lead(0, true));
            assertTrue(t.lead(hatch, false) >= t.lead && t.lead(hatch, true) >= t.lead && t.lead(hatch, true) <= t.lead(hatch, false));
        }
        assertEquals(hatch, Tempo.QUICK.lead(hatch, false));
        assertEquals(Tempo.HATCH, Tempo.EMERGENCY.lead(hatch, false));
        for (double v = 0.5; v < 3.9; v += 0.1) for (double height = 1; height < 256; height += 1) {
            Situation s = fall(v, height);
            if (!s.endangered() || s.landing() < Director.AT_ONCE) continue;
            Tempo t = Director.tempo(s, Director.Wish.ADAPTIVE);
            assertTrue(t.lead(hatch, true) + t.longest <= s.landing(), t + " at " + height + " and " + v + ": " + s.landing());
        }
    }
}
