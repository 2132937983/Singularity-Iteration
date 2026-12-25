package com.miophas.singularity_iteration.common.armory.mind;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The squad's lookout. Once a round every creature near is looked at by one of the squad: first by whoever saw it last (mostly it
 * still does), then by the others, the nearest first, at most {@link #TRIES} in all. So a round costs about one line of sight for a
 * creature and not one for each creature and each Wingman, and still nobody is known about whom nobody can see. A round the budget
 * cuts short goes on in the next tick with those not asked about yet; until it is whole, nobody counts as lost.
 */
public final class Watch {
    /** Ticks between two rounds, and how many look for one creature at most. */
    public static final int EVERY = 5, TRIES = 3;
    /** Ticks after which a round is over, whole or not. */
    static final int LONGEST = 20;

    /** Somebody who looks out: their place in the squad ({@code -1}: the owner), their eyes and how far they see. */
    public record Eye(int place, V3 at, double far) { }

    /** A creature that may be seen. What it is like is only read when somebody does. */
    public interface Subject {
        int id();
        V3 middle();
        /** A second place to look at when the middle is hidden (the head over a low wall), or null. */
        default V3 head() { return null; }
        /** Null: none of the squad's business (a pet, a prisoner, a thing with a name). */
        Contact.Sight sight();
        /** It is near enough to somebody it goes for that they know of it without seeing it. */
        default boolean heard() { return false; }
    }

    /** A free line of sight between the two points. */
    public interface Line { boolean sees(V3 eye, V3 middle); }

    private long at = Long.MIN_VALUE / 2, began;
    private int lines;
    private boolean half;
    private final Set<Integer> asked = new HashSet<>();

    public boolean due(long now) { return now - at >= EVERY || now < at; }
    /** When the last whole round began: whoever was seen since then is seen now. */
    public long at() { return at; }
    /** Lines of sight the last round took. */
    public int lines() { return lines; }

    /** One round, or the rest of one. */
    public void round(Picture picture, List<Eye> eyes, List<? extends Subject> near, Line line, Budget budget, long now) {
        if (!half || now < began) {
            began = now;
            asked.clear();
            lines = 0;
        }
        half = now - began < LONGEST;      // unless it comes to its end below
        for (Subject s : near) {
            if (asked.contains(s.id())) continue;
            V3 m = s.middle();
            Contact c = picture.get(s.id());
            int tried = 0, used = -1;
            Eye saw = null;
            if (c != null) for (int i = 0; i < eyes.size(); i++) {
                Eye e = eyes.get(i);
                if (!saw(c, e.place) || e.at.dist2(m) > e.far * e.far) continue;
                used = i;
                tried++;
                int seen = sees(line, e, s, m, budget, now);
                if (seen < 0) { if (half) return; }
                else if (seen > 0) saw = e;
                break;
            }
            for (int a = -1, b; saw == null && tried < TRIES; tried++, a = b) {
                b = nearest(eyes, m, a, used);
                if (b < 0) break;
                int seen = sees(line, eyes.get(b), s, m, budget, now);
                if (seen < 0) { if (half) return; else break; }
                if (seen > 0) saw = eyes.get(b);
            }
            asked.add(s.id());
            Contact.Sight what = saw != null || s.heard() ? s.sight() : null;
            if (what == null) continue;
            if (saw != null) picture.see(s.id(), what, saw.place, now);
            else picture.hear(s.id(), what, now);
        }
        half = false;
        at = began;
    }

    /** 1: {@code e} sees it, 0: it does not, -1: there is no budget to find out. */
    private int sees(Line line, Eye e, Subject s, V3 middle, Budget budget, long now) {
        if (!budget.take(now, 1)) return -1;
        lines++;
        if (line.sees(e.at, middle)) return 1;
        V3 head = s.head();
        if (head == null) return 0;
        if (!budget.take(now, 1)) return -1;
        lines++;
        return line.sees(e.at, head) ? 1 : 0;
    }

    private static boolean saw(Contact c, int place) { return (c.seers() & (place < 0 ? Picture.OWNER_BIT : 1 << Math.min(30, place))) != 0; }

    /** The next eye farther from {@code m} than eye {@code last} (all when it is below 0), that can see so far; without {@code not}. */
    private static int nearest(List<Eye> eyes, V3 m, int last, int not) {
        double than = last < 0 ? -1 : eyes.get(last).at.dist2(m), best = Double.MAX_VALUE;
        int pick = -1;
        for (int i = 0; i < eyes.size(); i++) {
            Eye e = eyes.get(i);
            double d = e.at.dist2(m);
            if (i == not || i == last || d > e.far * e.far || d < than || d == than && i <= last || d >= best) continue;
            best = d;
            pick = i;
        }
        return pick;
    }
}
