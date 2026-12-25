package com.miophas.singularity_iteration.common.armory.mind;

import java.util.HashMap;
import java.util.Map;

/**
 * What did not work lately. Something that failed is worth less for a while, less still when it fails again, and gets its chance back
 * by and by: nobody flies at the same wall for ever, and nobody gives a thing up for good.
 */
public final class Setbacks {
    /** Ticks until half of it is forgotten. */
    static final double HALF = 160;
    private static final int MOST = 32;

    private record Mark(double weight, long at) { }

    private final Map<Long, Mark> marks = new HashMap<>();

    private static long key(Job.Kind what, int on) { return (long) what.ordinal() << 32 | on & 0xFFFFFFFFL; }

    /** {@code what} on {@code on} failed ({@code weight} 1: a plain failure). */
    public void add(Job.Kind what, int on, double weight, long now) {
        if (marks.size() >= MOST) marks.values().removeIf(m -> now - m.at > HALF * 4);
        if (marks.size() >= MOST) marks.clear();
        marks.put(key(what, on), new Mark(Math.min(4, weight(what, on, now) + weight), now));
    }

    /** It worked after all. */
    public void clear(Job.Kind what, int on) { marks.remove(key(what, on)); }

    double weight(Job.Kind what, int on, long now) {
        Mark m = marks.get(key(what, on));
        return m == null ? 0 : m.weight * Math.pow(0.5, (now - m.at) / HALF);
    }

    /** What is left of its worth, 1 when it never failed. */
    public double trust(Job.Kind what, int on, long now) {
        double w = weight(what, on, now);
        return w < 0.05 ? 1 : 1 / (1 + 2.2 * w);
    }

    /** It has failed at {@code on} so lately that it is no use trying again yet; what its owner calls it tries sooner. */
    boolean fresh(int on, boolean called, long now) { return trust(Job.Kind.STRIKE, on, now) < (called ? 0.2 : 0.4); }

    public int size() { return marks.size(); }
}
