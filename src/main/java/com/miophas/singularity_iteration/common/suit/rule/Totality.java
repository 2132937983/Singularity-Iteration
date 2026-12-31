// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * The totality of the eclipse suit (0.1.11.447): a full quantum suit with a propulsion or a graviton core does not decohere when
 * its wearer overdraws. For {@link #LENGTH} ticks its actions cost no coherence, cool down in half the time and every discipline
 * resonates; then it is dark for {@link #DARK} ticks. Not again before {@link #RECHARGE} ticks after the start.
 *
 * <p>0.1.11.450: three moments that were one number are now kept apart: when it began, when it really ended, and from these when
 * the suit is awake again and when the next one may begin. An early end used to move the start back to make the length come out
 * right, and the wait, which is counted from the start, moved with it: taking a boot off on the first tick made the next totality
 * ready after 1,041 ticks instead of 1,200.
 */
public final class Totality {
    public static final int LENGTH = 160, DARK = 240, RECHARGE = 1200;
    /** Ticks before the end in which it wanes: what stands by it can get ready for the dark. */
    public static final int WANING = 60;
    private static final long NEVER = Long.MIN_VALUE / 2;

    /** Where a wearer stands with it. */
    public enum Phase {
        /** It could begin. */
        READY,
        /** It runs; its last {@link #WANING} ticks. */
        RUNS, WANES,
        /** The suit is dark: no quantum action, no reflex. */
        DARK,
        /** The suit works as always, the next totality is not ready yet. */
        SPENT;

        public boolean running() { return this == RUNS || this == WANES; }
    }

    private long start = NEVER, end = NEVER;

    public boolean ready(long now) { return now - start >= RECHARGE; }
    public boolean running(long now) { return now >= start && now < end; }
    /** Ticks left of a running totality. */
    public int left(long now) { return running(now) ? (int) (end - now) : 0; }
    /** Ticks the suit stays dark after it, 0 before and later. */
    public int darkLeft(long now) { return now >= end && now - end < DARK ? (int) (DARK - (now - end)) : 0; }
    public boolean dark(long now) { return darkLeft(now) > 0; }
    /** Ticks until it can start again. */
    public int untilReady(long now) { return ready(now) ? 0 : (int) Math.min(RECHARGE, RECHARGE - (now - start)); }

    public Phase phase(long now) {
        return running(now) ? left(now) <= WANING ? Phase.WANES : Phase.RUNS : dark(now) ? Phase.DARK : ready(now) ? Phase.READY : Phase.SPENT;
    }

    public boolean begin(long now) {
        if (!ready(now)) return false;
        start = now;
        end = now + LENGTH;
        return true;
    }

    /** The suit came apart: the totality ends now and the dark begins now; the wait for the next one is what it was. */
    public void stop(long now) { if (running(now)) end = now; }

    public long start() { return start; }
    public long end() { return end; }

    /** As it was saved; {@code ended} before {@code began} (a save before 0.1.11.450 has no end): it ran its full length. */
    public void restore(long began, long ended) {
        start = began;
        end = ended < began || ended > began + LENGTH ? began + LENGTH : ended;
    }

    /** The clock of the world was set back behind the start (a save copied into another world): it never was. */
    public void check(long now) {
        if (start <= now) return;
        start = end = NEVER;
    }

    /** What a client is told: ticks left of it, of the dark, of the wait. */
    public void show(int left, int dark, int wait, long now) {
        if (left > 0) {
            end = now + left;
            start = end - LENGTH;
        } else {
            start = now - (RECHARGE - Math.max(0, wait));
            end = dark > 0 ? now - (DARK - dark) : Math.min(start + LENGTH, now - DARK);
        }
    }

    public static int cooldown(int ticks) { return ticks / 2; }
}
