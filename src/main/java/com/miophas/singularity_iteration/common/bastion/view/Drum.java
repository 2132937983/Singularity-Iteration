// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.plan.Bays;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.470 (BASTION): the drum of a magazine: six suits on a circle, and one of them at the front. It turns the short way round. Places are counted from 0, the way of a yaw of the
 * kit (from +z to +x); what stands at the front is a number too, and between two numbers it is between two suits.
 */
public final class Drum {
    /** Ticks for the first place that it turns, and for each further one. */
    private static final int FIRST = 12, FURTHER = 5;
    /** Half the width of a suit, as one aims at it, blocks. */
    private static final double WIDE = .55;
    public static final float STEP = 360F / Kit.PLACES;

    private Drum() { }

    /** From {@code from} to {@code to}, the short way: -3 to 3 places. */
    public static float way(float from, float to) {
        float n = Kit.PLACES, w = (to - from) % n;
        return w > n / 2 ? w - n : w <= -n / 2 ? w + n : w;
    }

    public static float ticks(float way) { return FIRST + FURTHER * Math.max(0, Math.abs(way) - 1); }

    /** What is at the front {@code age} ticks after it was told to turn. */
    public static float at(float from, int to, float age) {
        float way = way(from, to);
        return from + way * Curve.glide(Curve.clamp(age / ticks(way)));
    }

    /** 0.1.11.484: ticks until the place that was asked for is at the front; 0: it is. */
    public static float left(float from, int to, float age) {
        float way = way(from, to);
        return way == 0 ? 0 : Math.max(0, ticks(way) - age);
    }

    public static boolean turns(float from, int to, float age) {
        float way = way(from, to);
        return way != 0 && age >= 0 && age < ticks(way);
    }

    /** 0.1.11.486: how fast it turns, 0..1 of what it does on half a turn. */
    public static float pace(float from, int to, float age) {
        float way = way(from, to), t = ticks(way), most = ticks(Kit.PLACES / 2F);
        return turns(from, to, age) ? Curve.pace(age / t) * Math.abs(way) / t * most / (Kit.PLACES / 2F) : 0;
    }

    /** Ticks after which its last place begins: from there on it sounds like one place, however far it came. */
    public static float last(float way) { return ticks(way) - FIRST; }

    /**
     * Who is to be at the front while nobody is here, where the service is {@code boost} times as fast ({@link Bays}).
     *
     * @param work  ticks of the usual service that each suit still takes; below 0: it is not here, or well served where it is
     * @param first the suit that its owner wants before the others, or -1
     */
    public static int next(int front, int first, double[] work, double boost) {
        List<Bays.Suit> suits = new ArrayList<>();
        for (int i = 0; i < work.length; i++) if (work[i] >= 0) suits.add(new Bays.Suit(i, work[i], Double.MAX_VALUE, i == first ? 2 : 0, i == front ? 1 : 0, false));
        for (Bays.Move m : Bays.plan(suits, List.of(new Bays.Bay(1, 20 * boost, ticks(Kit.PLACES / 2F) / 20, true)), 20)) if (m.to() == 1) return (int) m.suit();
        return front;
    }

    /** The yaw of place {@code i}, degrees from the front. */
    public static float yaw(int i, float at) { return STEP * (i - at); }

    /**
     * The place one points at: the first suit on the way of the eye, or else the one that it passes nearest. ex ez: the eye, counted from the axis; dx dz: where it looks;
     * front: the yaw of the front, degrees.
     */
    public static int pick(double ex, double ez, double dx, double dz, float front, float at) {
        double l = Math.hypot(dx, dz), nearest = Double.MAX_VALUE, first = Double.MAX_VALUE;
        int near = 0, hit = -1;
        for (int i = 0; i < Kit.PLACES && l > 1e-6; i++) {
            double a = Math.toRadians(front + yaw(i, at)), x = Math.sin(a) * Kit.DRUM - ex, z = Math.cos(a) * Kit.DRUM - ez, along = (x * dx + z * dz) / l, aside = Math.abs(x * dz - z * dx) / l;
            if (along <= 0) continue;
            if (aside < WIDE && along < first) { first = along; hit = i; }
            if (aside < nearest) { nearest = aside; near = i; }
        }
        return hit >= 0 ? hit : near;
    }
}
