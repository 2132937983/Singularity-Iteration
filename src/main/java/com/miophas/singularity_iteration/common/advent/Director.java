// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 0.1.11.463: decides how a suit comes: how long it may take, and which way it comes. What goes on decides first; among the ways that
 * fit, what was not seen lately wins, and the seed settles the rest. The same situation, seed and past give the same answer.
 */
public final class Director {
    private Director() { }

    /** What the player chose once; ADAPTIVE lets the situation decide. */
    public enum Wish { ADAPTIVE, COMPLETE, STANDARD, QUICK, MINIMAL }

    /** The last ways of one player. It is not saved: after a restart everything is new again. */
    public static final class Past {
        private static final int KEEP = 5;
        private final Deque<Integer> ways = new ArrayDeque<>();

        int age(int way) {
            int i = 0;
            for (int w : ways) {
                if (w == way) return i;
                i++;
            }
            return KEEP;
        }

        void add(int way) {
            ways.addFirst(way);
            while (ways.size() > KEEP) ways.removeLast();
        }
    }

    /** Ticks to a hard landing below which only the shortest call is in time, and below which a long one is too late. */
    static final int AT_ONCE = 34, SOON = 75;

    /** 0.1.11.469 (KINESIS): the danger and the time left decide, not the height: whoever is nearer to the ground never gets a longer call. */
    public static Tempo tempo(Situation s, Wish wish) {
        boolean danger = s.endangered();
        if (s.desperate() || danger && (s.alarmed() || s.landing() < AT_ONCE)) return Tempo.EMERGENCY;       // whatever the player likes: first of all it has to be on
        return switch (wish) {
            case COMPLETE -> Tempo.FULL;
            case STANDARD -> Tempo.STANDARD;
            case QUICK -> Tempo.QUICK;
            case MINIMAL -> Tempo.MINIMAL;
            case ADAPTIVE -> s.fighting() ? Tempo.COMBAT : danger && s.landing() < SOON ? Tempo.QUICK : s.since() < 600 ? Tempo.QUICK
                : !s.airborne() && s.distance() < 14 && s.since() > 12000 ? Tempo.FULL : Tempo.STANDARD;
        };
    }

    /** {@code seed}: any number; the plan keeps the part of it that matters. */
    public static Plan plan(Situation s, Wish wish, Route route, Past past, int seed) {
        Tempo tempo = tempo(s, wish);
        Formation best = Formation.FLIGHT;
        float most = -1;
        for (Formation f : Formation.VALUES) {
            if (!f.suits(route)) continue;
            float score = fits(f, s, tempo);
            if (score <= 0) continue;
            score *= 0.45F + 0.55F * past.age(f.ordinal()) / Past.KEEP;
            score *= 0.75F + 0.5F * Plan.pick(seed, 900 + f.ordinal());
            if (score > most) {
                most = score;
                best = f;
            }
        }
        past.add(best.ordinal());
        return new Plan(route, best, tempo, seed ^ seed >>> 16, tempo.settle);
    }

    /** How well a way fits what goes on: 0 not at all. */
    static float fits(Formation f, Situation s, Tempo tempo) {
        boolean hurry = tempo == Tempo.EMERGENCY, calm = !s.fighting() && !s.airborne(), tight = s.space() < 1.9F;
        // 0.1.11.469 (KINESIS): who is on the ground again before the first piece comes has no air below the feet for it to come from
        boolean aloft = s.aloft(tempo), falls = aloft && s.falling(), flies = aloft && s.flying();
        if (tight) return f == Formation.CLOSE ? 3 : f == Formation.GROW || f == Formation.PHASE || f == Formation.UNFOLD ? 1.6F : 0;      // nothing that needs room
        return switch (f) {
            case FLIGHT -> hurry ? 0.2F : falls || flies ? 0.25F : 1;
            case ORBIT -> calm && s.space() >= 3 && s.speed() < 0.15F && (tempo == Tempo.FULL || tempo == Tempo.STANDARD) ? 1.05F : 0;
            case INTERCEPT -> falls ? 3 : 0;
            case ESCORT -> flies ? 3 : s.along() > 0.4F && !hurry ? 0.9F : 0;
            case RACK -> s.distance() < 7 && !s.airborne() ? 2.2F : 0;
            case CLOSE -> s.water() ? 1.2F : 0.1F;
            case EMERGENCY -> hurry && !falls ? 4 : s.fighting() ? 1.1F : 0;
            case GROW -> falls ? 0.4F : 1.5F;
            case PHASE -> falls || flies ? 0.5F : hurry ? 0.6F : 1.05F;
            case UNFOLD -> 2.2F;
            case DRAWING, HATCH, RING -> 0;      // 0.1.11.470: only a suit that hangs in a bay comes that way
        };
    }
}
