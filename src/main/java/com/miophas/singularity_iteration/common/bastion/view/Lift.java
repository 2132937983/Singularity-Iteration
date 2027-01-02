// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;

/**
 * 0.1.11.470 (BASTION): how a lift goes from one landing to another. Heights are those of the floor, blocks; times are ticks since it was called. It first stands still for a
 * moment: in that moment the blocks it was made of turn into a thing that moves, and who stands on it has something under his feet all the while.
 */
public record Lift(double from, double to, int ticks) {
    /** It stands still before it goes; it stays what it is for a moment after it came, until everybody has the blocks. */
    public static final int REST = 3, STAYS = 6;
    /** Blocks: two landings less far apart are not two landings; further ones have nothing to do with each other. */
    public static final int LEAST = 3, MOST = 64;
    /** Ticks that a cover is asked to open before it is needed; that it stays open behind. What must be free above a floor that comes: who stands on it. Below: its frame. */
    private static final int AHEAD = 14, BEHIND = 2;
    private static final double HEAD = 2.9, FRAME = 1.2;

    public static Lift of(double from, double to) { return new Lift(from, to, Math.min(70, 8 + (int) Math.round(Math.abs(to - from) * 2.2))); }

    public double at(double t) { return from + (to - from) * Curve.glide((float) Curve.clamp((float) ((t - REST) / ticks))); }

    public boolean moves(double t) { return t > REST && t < REST + ticks; }

    /** It has come. */
    public int arrives() { return REST + ticks; }

    /** 0.1.11.486: how fast it goes, 0..1: a long way goes faster than a short one. */
    public float pace(double t) { return moves(t) ? Curve.pace((float) ((t - REST) / ticks)) * (float) (.55 + .45 * Math.min(1, Math.abs(to - from) / 20)) : 0; }

    /** 0.1.11.484: ticks until the deck is there. */
    public double left(double t) { return Math.max(0, arrives() - t); }

    /** How far under the deck somebody may be and still be lifted; how far from it somebody is who stands on it: one whose steps are made here, and one that is only heard of. */
    public static final double UNDER = .75, EXACT = .08, LATE = 1.3;

    /**
     * Whether the deck, which went from old to now, takes somebody along.
     * @param feet where they are; up: how fast they go by themselves, blocks a tick; near: {@link #EXACT} or {@link #LATE}
     */
    public static boolean takes(double feet, double up, double old, double now, double near, boolean flies) {
        return !flies && Math.abs(feet - old) < near && up <= .01 || feet >= old - UNDER && feet < now;
    }

    /** 0.1.11.491: the same way in the other direction, and which tick of that one the deck is as high as at t of this one. */
    public Lift back() { return new Lift(to, from, ticks); }
    public int turned(int t) { return Math.min(arrives() - 1, 2 * REST + ticks - t); }

    private static final double TALL = 1.9;

    /**
     * 0.1.11.491: ticks that the deck stands still before it starts, so that nobody on it comes to a cover that is not open yet: a large one is slow, and a low storey is short.
     * ahead: ticks the cover takes to open; pass: the part of them after which one may go through; told: it opens at once, and not only when the deck is near.
     */
    public int waits(double floor, int ahead, float pass, boolean told) {
        int opens = (int) Math.ceil(ahead * pass) + 2;
        for (int w = 0; w < 60; w++) {
            int from = -w;
            if (!told) while (from < arrives() && !needs(floor, from, ahead)) from++;
            int hit = -w;
            while (hit <= arrives() && !(to > this.from ? at(hit) + TALL > floor - 1 : at(hit) < floor - .01)) hit++;
            if (hit > arrives() || from + opens <= hit) return w;
        }
        return 60;
    }

    /** The cover of a landing at that height has to be open now. */
    public boolean needs(double floor, int t) { return needs(floor, t, AHEAD); }

    /** 0.1.11.488: the same for a cover that is so many ticks slow. */
    public boolean needs(double floor, int t, int ahead) {
        double a = at(t - BEHIND), b = at(t + ahead);
        return floor > Math.min(a, b) - FRAME && floor < Math.max(a, b) + HEAD;
    }
}
