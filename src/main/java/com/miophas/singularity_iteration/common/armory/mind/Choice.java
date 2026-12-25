package com.miophas.singularity_iteration.common.armory.mind;

import java.util.Arrays;

/**
 * One decision among a few ways of doing something. Each way is offered with what it is worth now; the one in use counts for more,
 * it is kept for a while once taken, a way that has just been used rests, and one that failed rests longer each time. So a Wingman
 * neither dithers between two equal ways nor does the same thing over and over.
 */
public final class Choice<A extends Enum<A>> {
    private final A[] all;
    private final double[] worth;
    private final long[] restUntil;
    private final int[] fails;
    private final double inertia;
    private A now;
    private long since;

    /** {@code inertia}: how much more, as a share, another way must be worth to be taken instead. */
    public Choice(Class<A> of, double inertia) {
        all = of.getEnumConstants();
        worth = new double[all.length];
        restUntil = new long[all.length];
        Arrays.fill(restUntil, Long.MIN_VALUE);
        fails = new int[all.length];
        this.inertia = inertia;
    }

    /** Starts a new weighing. */
    public Choice<A> weigh() { Arrays.fill(worth, Double.NEGATIVE_INFINITY); return this; }

    /** {@code a} is worth {@code w} now (0 or less: not at all). */
    public Choice<A> offer(A a, double w) { worth[a.ordinal()] = w; return this; }

    /** Settles the weighing: keeps the way in use for at least {@code atLeast} ticks, unless it is worth nothing any more. */
    public A settle(long time, int atLeast) {
        int best = -1;
        for (int i = 0; i < all.length; i++) {
            if (!(worth[i] > 0) || time < restUntil[i] && all[i] != now) continue;
            double w = worth(i);
            if (best < 0 || w > worth(best)) best = i;
        }
        boolean holds = now != null && worth[now.ordinal()] > 0;
        if (holds && time - since < atLeast) return now;
        A next = best < 0 ? null : all[best];
        if (next != now) { now = next; since = time; }
        return now;
    }

    private double worth(int i) { return all[i] == now ? worth[i] * (1 + inertia) : worth[i]; }

    public A now() { return now; }
    public long since() { return since; }

    /** The way in use is over; it rests {@code ticks} before it is taken again. */
    public void done(long time, int ticks) {
        if (now == null) return;
        restUntil[now.ordinal()] = time + ticks;
        fails[now.ordinal()] = 0;
        now = null;
    }

    /** It did not work: it rests twice as long with each time in a row. */
    public void failed(long time, int ticks) {
        if (now == null) return;
        int i = now.ordinal();
        restUntil[i] = time + ((long) ticks << Math.min(4, fails[i]));
        fails[i]++;
        now = null;
    }

    public void reset() { now = null; }
}
