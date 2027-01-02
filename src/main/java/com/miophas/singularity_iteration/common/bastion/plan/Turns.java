// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

/**
 * 0.1.11.485 (LATTICE): whose turn it is when an Armory charges and mends. What the owner wants first is served first, suit and tools together. After that the suits get what there is, one
 * after the other, so that one is ready and not six half ready; but a quarter is kept for the gear walls as long as they need it. A drill is full in a minute and a suit in an hour:
 * waiting for six suits, it would never have its turn.
 */
public final class Turns {
    private Turns() { }

    private static final int KEPT = 4;
    /** What a suit takes along counts for three that only hang there. */
    private static final double MEANT = 3, HANGS = 1;

    /** What the walls get of {@code budget} before the suits; the rest comes to them anyhow when the suits are done. */
    public static long kept(long budget, long walls) { return Math.max(0, Math.min(walls, budget / KEPT)); }

    public static double weight(boolean meant) { return meant ? MEANT : HANGS; }

    /** Less than this comes in: nothing does. */
    public static final double NOTHING = .5;

    /**
     * Ticks until a suit is ready; -1: not with what comes in. own: what it takes at best; eu: what it needs and all that has its turn before it; budget: what may be spent in a tick;
     * have: what lies there for it; income: what comes in.
     */
    public static int until(long own, long eu, long budget, long have, double income) {
        long t = Math.max(own, Math.ceilDiv(eu, Math.max(1, budget)));
        if (eu > have) {
            if (income < NOTHING) return -1;
            t = Math.max(t, (long) Math.ceil((eu - have) / income));
        }
        return (int) Math.min(Integer.MAX_VALUE, t);
    }

    /** Ticks until {@code open} is done at {@code pace} a tick; -1: nobody knows, it gets nothing now. */
    public static int left(long open, double pace) { return open <= 0 ? 0 : pace <= 0 ? -1 : (int) Math.min(Integer.MAX_VALUE, Math.ceil(open / pace)); }
}
