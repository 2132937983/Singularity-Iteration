// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.463: how much time a call takes. All numbers are ticks. A piece counts as worn at its contact (lead + flight + its turn), and
 * the piece it replaces stays on until that very tick; {@link #settle} is only what can still be seen afterwards.
 */
public enum Tempo {
    FULL(14, 30, 70, 11, 30, 2), STANDARD(10, 22, 48, 7, 20, 2), QUICK(4, 14, 28, 4, 12, 2), COMBAT(2, 10, 20, 2, 9, 1),
    EMERGENCY(0, 7, 14, 1, 6, 1), MINIMAL(0, 10, 20, 1, 4, 0);

    /** Warning before the first piece leaves. */
    public final int lead;
    /** The flight to the contact, by distance. */
    public final int shortest, longest;
    /** Ticks between the contacts of two pieces. */
    public final int stagger;
    /** Ticks after the contact until the last part is home. */
    public final int settle;
    /** What moves by itself: 0 the piece, 1 its groups, 2 every part. */
    public final int detail;

    Tempo(int lead, int shortest, int longest, int stagger, int settle, int detail) {
        this.lead = lead;
        this.shortest = shortest;
        this.longest = longest;
        this.stagger = stagger;
        this.settle = settle;
        this.detail = detail;
    }

    static final Tempo[] VALUES = values();

    public static Tempo of(int i) { return VALUES[Math.floorMod(i, VALUES.length)]; }

    /** Ticks in which a hatch lets the first piece out when somebody needs it at once. */
    public static final int HATCH = 6;

    /**
     * 0.1.11.469 (KINESIS): the warning before the first piece leaves a hall whose ring opens in {@code hatch} ticks (0: nothing has to open).
     * {@code danger}: the wearer falls. A call that was chosen for the time that is left must not wait behind a door until it is too late.
     */
    public int lead(int hatch, boolean danger) {
        if (hatch <= 0) return lead;
        return Math.max(lead, danger || this == EMERGENCY || this == COMBAT ? Math.min(hatch, HATCH) : hatch);
    }

    /** Flight ticks for a way of {@code length} blocks. */
    public int flight(double length) {
        return (int) Math.max(shortest, Math.min(longest, Math.round(shortest + Math.max(0, length - 6) * (longest - shortest) / 58.0)));
    }

    /** Ticks from the call to the contact of the last of {@code pieces} that fly {@code flight} ticks. */
    public int last(int pieces, int flight) { return lead + flight + Math.max(0, pieces - 1) * stagger; }
}
