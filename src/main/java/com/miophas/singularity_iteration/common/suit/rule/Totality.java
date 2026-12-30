// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * The totality of the eclipse suit (0.1.11.447): a full quantum suit with a propulsion or a graviton core does not decohere when
 * its wearer overdraws. For {@link #LENGTH} ticks its actions cost no coherence, cool down in half the time and every discipline
 * resonates; then it is dark for {@link #DARK} ticks. Not again before {@link #RECHARGE} ticks after the start.
 */
public final class Totality {
    public static final int LENGTH = 160, DARK = 240, RECHARGE = 1200;

    private long start = Long.MIN_VALUE / 2;

    public boolean ready(long now) { return now - start >= RECHARGE; }
    public boolean running(long now) { return now >= start && now - start < LENGTH; }
    /** Ticks left of a running totality. */
    public int left(long now) { return running(now) ? (int) (LENGTH - (now - start)) : 0; }
    /** Ticks until it can start again. */
    public int untilReady(long now) { return ready(now) ? 0 : (int) Math.min(RECHARGE, RECHARGE - (now - start)); }

    public boolean begin(long now) {
        if (!ready(now)) return false;
        start = now;
        return true;
    }

    /** The suit came apart: the totality ends, the wait goes on. */
    public void stop(long now) { if (running(now)) start = now - LENGTH; }

    public long start() { return start; }
    public void restore(long value, long now) { start = value > now ? Long.MIN_VALUE / 2 : value; }

    public static int cooldown(int ticks) { return ticks / 2; }
}
