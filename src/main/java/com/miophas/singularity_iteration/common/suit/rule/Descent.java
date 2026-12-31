// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.rule;

/**
 * The last thousand EU of a flying chestplate (0.1.11.450, reflex {@link Reflex#DESCENT}). They never go into the flight, so a flight
 * without power does not end in a fall: the suit lets its wearer down with them. They last for about eighty blocks; whoever is higher
 * falls the rest, and a Wingman may still be in time.
 */
public final class Descent {
    private Descent() {}

    /** The flight ends at this, and the descent begins. */
    public static final long RESERVE = 1_000;
    /** EU a tick while it holds the wearer. */
    public static final long COST = 5;
    /** Blocks a tick it lets them down with, and the most it takes from a fall in a tick. */
    public static final double SINK = 0.40, PULL = 0.24;
    /** Vanilla: what a tick of falling adds. */
    private static final double GRAVITY = 0.08;

    /** What the flight may take of what it owes. */
    public static long payable(long owed, long stored) { return Math.max(0, Math.min(owed, stored - RESERVE + 1)); }

    /** A flight whose bill was not paid ends, and there is none until the suit has this much: a trickle of sunlight does not carry one on for nothing. */
    public static final long AGAIN = 2 * RESERVE;

    /**
     * It works for somebody in the air who falls faster than it lets them down, and has something left. {@code flies}: they may fly by
     * themselves. A jump on the level ends below that speed.
     */
    public static boolean holds(boolean on, boolean aloft, boolean flies, double fall, long stored) {
        return on && aloft && !flies && fall > SINK * 0.95 && stored > 0;
    }

    /** The vertical velocity for the next move, up positive. */
    public static double velocity(double vy) { return vy >= -SINK ? vy : Math.min(-SINK, vy + PULL); }

    /** The fall in blocks that ends with this speed: what a landing now is worth, whatever the height it began at. */
    public static double worth(double fall) { return fall <= 0 ? 0 : fall * fall / (2 * GRAVITY); }
}
