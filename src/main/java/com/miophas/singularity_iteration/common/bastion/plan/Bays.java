// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.armory.mind.Assign;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 0.1.11.470 (BASTION): which suit stands in which bay. Every suit gets its service in the armory too, only slowly; a bay is worth what time it saves. A move that saves
 * little is not made. Who is being served is served to the end, unless the player waits for another one; who is finished stays until somebody needs the place. So nothing is
 * carried to and fro.
 */
public final class Bays {
    /** How much the house may do by itself. Each level does what the ones before it do. */
    public enum Auto { /** Nothing. */ HAND, /** It says what it would do. */ HINT, /** It charges and mends what stands in a bay. */ TEND, /** It brings suits to the bays. */ CARRY, /** It also swaps worn tools and fills up supplies. */ RUN }

    /** What a move must save at least, seconds. */
    public static final double WORTH = 15;

    /**
     * @param need what it still takes, EU (mending counted in EU)
     * @param can  how fast it can take it, EU per second
     * @param rank 0 nobody waits for it, 1 on the list of favourites, 2 the player has asked for it
     * @param bay  where it stands, 0: in the armory
     * @param fixed the player wants it where it is
     */
    public record Suit(long id, double need, double can, int rank, long bay, boolean fixed) { }

    /** travel: seconds it takes to bring a suit there from the armory. */
    public record Bay(long id, double rate, double travel, boolean awake) { }

    public enum Why { /** saves the most time */ SAVES_TIME, /** the player waits for it */ ORDERED, /** it makes room */ MAKES_ROOM }

    /** to 0: back into the armory. seconds: what it saves. */
    public record Move(long suit, long from, long to, Why why, double seconds) { }

    private static final int MOST = 96;

    /** slow: how fast the armory itself serves a suit, EU per second. */
    public static List<Move> plan(List<Suit> suits, List<Bay> bays, double slow) {
        List<Bay> free = new ArrayList<>();
        for (Bay b : bays) if (b.awake) free.add(b);
        List<Suit> in = new ArrayList<>();
        for (Suit s : suits) {
            boolean asleep = s.bay != 0 && free.stream().noneMatch(b -> b.id == s.bay);
            if (asleep) continue;                                                        // nobody can get at it now
            if (s.fixed) { if (s.bay != 0) free.removeIf(b -> b.id == s.bay); continue; }
            in.add(s);
        }
        // those that matter most, if there are too many to weigh all of them
        in.sort(Comparator.<Suit>comparingInt(s -> s.bay != 0 ? 0 : 1).thenComparingInt(s -> -s.rank).thenComparingDouble(s -> -s.need).thenComparingLong(Suit::id));
        if (in.size() > MOST) in = new ArrayList<>(in.subList(0, MOST));
        if (in.isEmpty() || free.isEmpty()) return List.of();
        int n = in.size(), m = free.size();
        double[][] gain = new double[n][m + n];
        for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) gain[i][j] = value(in.get(i), free.get(j), slow);
        int[] got = Assign.best(gain);
        List<Move> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Suit s = in.get(i);
            long to = got[i] >= 0 && got[i] < m ? free.get(got[i]).id : 0;
            if (to == s.bay) continue;
            if (to != 0) out.add(new Move(s.id, s.bay, to, s.rank >= 2 ? Why.ORDERED : Why.SAVES_TIME, saves(s, free.get(got[i]), slow)));
        }
        // who has no place any more goes back, but only if somebody else really comes; and the way is free before the other one sets out
        List<Move> first = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Suit s = in.get(i);
            if (s.bay != 0 && (got[i] < 0 || got[i] >= m) && out.stream().anyMatch(o -> o.to == s.bay)) first.add(new Move(s.id, s.bay, 0, Why.MAKES_ROOM, 0));
        }
        first.addAll(out);
        return first;
    }

    /** Seconds until it is done: here, in the armory. */
    public static double left(Suit s, double rate) { return s.need <= 0 ? 0 : s.need / Math.max(1e-9, Math.min(rate, s.can)); }

    static double saves(Suit s, Bay b, double slow) { return left(s, slow) - left(s, b.rate) - (s.bay == b.id ? 0 : b.travel); }

    /** Three steps of rank, and within a step the seconds that are saved. Who is being served stands one step higher than those of his own rank who wait. */
    private static double value(Suit s, Bay b, double slow) {
        if (s.bay == b.id) return s.need > 0 ? STEP * (s.rank + 1) : 1;
        double v = saves(s, b, slow);
        return s.bay != 0 || v < WORTH ? Double.NEGATIVE_INFINITY : STEP * s.rank + Math.min(v, STEP - 1);
    }

    private static final double STEP = 10000;

    private Bays() { }
}
