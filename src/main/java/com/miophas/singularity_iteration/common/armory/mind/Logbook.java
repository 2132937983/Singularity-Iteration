// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * 0.1.11.450: the service of one suit: its number, the day it first flew, what it did, what was done to it, and how it was when it was
 * put away. The suit carries it (its chest piece does), so it goes where the suit goes: into another row, onto its owner, into another
 * Armory. Before, a row of the Armory had the record, and two suits that changed places changed lives.
 *
 * <p>It gives nothing in a fight. What a suit has been through leans its temper a little ({@link Trait#grown}).
 *
 * <p>Saved as numbers ({@link #pack}) with every length written down: an older version reads what it knows, a newer one finds zeros
 * for what was not counted yet.
 */
public final class Logbook {
    public static final int VERSION = 1;
    /** So many of the last things that happened are kept. */
    public static final int MARKS = 12;
    private static final int CLOCKS = 16;

    public enum Count {
        SORTIES, KILLS,
        /** Shot down; caught by a squadmate before the ground did. */
        DOWNS, CAUGHT,
        /** Squadmates it caught and brought out; times it caught its owner; times it gave of its charge. */
        MATES, OWNER, FED,
        /** Seconds in the air; repairs at home. */
        FLOWN, REPAIRS
    }

    public enum Kind {
        /** First flight; a new rank ({@link Mark#with}: which). */
        COMMISSIONED, RANKED,
        /** Shot down; caught by number {@code with}; it caught number {@code with}; it caught its owner. */
        DOWNED, CAUGHT_BY, CAUGHT, SAVED_OWNER,
        /** It ended a boss; it came home with a part that had failed ({@code with}: the {@link Frame.Part}). */
        FELLED, LIMPED_HOME
    }

    private static final Count[] COUNTS = Count.values();
    private static final Kind[] KINDS = Kind.values();

    /** Something that happened on {@code day}; {@code with}: with whom or what (see {@link Kind}), 0 when nobody knows. */
    public record Mark(Kind kind, int with, int day) {
        long pack() { return (long) kind.ordinal() << 56 | (long) (with & 0xFFFFFF) << 32 | day & 0xFFFFFFFFL; }

        static Mark of(long v) {
            int kind = (int) (v >>> 56);
            return kind >= KINDS.length ? null : new Mark(KINDS[kind], (int) (v >>> 32) & 0xFFFFFF, (int) v);
        }
    }

    /**
     * How it was at game time {@code at}, when it was put away: its parts ({@link Frame#pack}), the share of its health, and the game
     * times its skills are ready at. A suit that lands beaten and leaves again at once is still beaten.
     */
    public record Rest(long at, int wear, double health, long[] clocks) {
        public Rest {
            health = health >= 0 && health <= 1 ? health : 1;
            clocks = clocks == null ? new long[0] : clocks;
        }
    }

    private final int number, day;
    private final long temper;
    private final int[] counts = new int[COUNTS.length];
    private final Deque<Mark> marks = new ArrayDeque<>();
    private Rest rest;

    /** A suit that flies for the first time on {@code day}. {@code temper}: what its own leanings are made from. */
    public Logbook(int number, int day, long temper) {
        this.number = Math.max(1, number) & 0xFFFFFF;
        this.day = Math.max(0, day);
        this.temper = temper;
    }

    public int number() { return number; }
    public int day() { return day; }
    public long temper() { return temper; }
    public Rest rest() { return rest; }
    public void rest(Rest r) { rest = r; }

    public int get(Count c) { return counts[c.ordinal()]; }
    public void add(Count c, int n) { counts[c.ordinal()] = (int) Math.min(Integer.MAX_VALUE, Math.max(0, (long) get(c) + n)); }

    public void mark(Kind kind, int with, int day) {
        marks.addLast(new Mark(kind, Math.max(0, with), day));
        while (marks.size() > MARKS) {
            // the day it came into service is the one that never goes
            Mark first = marks.removeFirst();
            if (first.kind() == Kind.COMMISSIONED) { marks.removeFirst(); marks.addFirst(first); }
        }
    }

    /** What happened, the last first. */
    public List<Mark> marks() {
        List<Mark> out = new ArrayList<>(marks);
        Collections.reverse(out);
        return out;
    }

    // ---- as numbers

    public long[] pack() {
        int clocks = rest == null ? 0 : Math.min(CLOCKS, rest.clocks().length);
        long[] v = new long[6 + counts.length + marks.size() + (rest == null ? 0 : 4 + clocks)];
        int i = 0;
        v[i++] = VERSION;
        v[i++] = number;
        v[i++] = day;
        v[i++] = temper;
        v[i++] = counts.length;
        for (int c : counts) v[i++] = c;
        v[i++] = marks.size();
        for (Mark m : marks) v[i++] = m.pack();
        if (rest == null) return v;
        v[i++] = rest.at();
        v[i++] = rest.wear();
        v[i++] = Math.round(rest.health() * 1000);
        v[i++] = clocks;
        for (int c = 0; c < clocks; c++) v[i++] = rest.clocks()[c];
        return v;
    }

    /** What {@link #pack} wrote, or null when that is no logbook. Whatever is missing at the end was not known then. */
    public static Logbook unpack(long[] v) {
        if (v == null || v.length < 5 || v[0] < 1 || v[1] < 1) return null;
        Logbook b = new Logbook((int) v[1], (int) v[2], v[3]);
        int i = 5, n = size(v[4], v.length - i);
        for (int c = 0; c < n; c++, i++) if (c < b.counts.length) b.counts[c] = (int) Math.max(0, Math.min(Integer.MAX_VALUE, v[i]));
        if (i >= v.length) return b;
        n = size(v[i++], v.length - i);
        for (int m = 0; m < n; m++, i++) {
            Mark mark = Mark.of(v[i]);
            if (mark != null && b.marks.size() < MARKS) b.marks.addLast(mark);
        }
        if (i + 3 >= v.length) return b;
        long at = v[i++];
        int wear = (int) v[i++];
        double health = v[i++] / 1000.0;
        long[] clocks = new long[Math.min(CLOCKS, size(v[i++], v.length - i))];
        System.arraycopy(v, i, clocks, 0, clocks.length);
        b.rest = new Rest(at, wear, health, clocks);
        return b;
    }

    private static int size(long n, int room) { return (int) Math.max(0, Math.min(n, room)); }
}
