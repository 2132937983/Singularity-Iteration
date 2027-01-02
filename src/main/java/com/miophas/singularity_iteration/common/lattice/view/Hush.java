// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;

/**
 * 0.1.11.486: the lattice says little. Every word of it stands for something that has just happened, none comes twice in a breath, none speaks into a weightier one, and in a fight only
 * that is left which answers the player himself. It knows no game; times are milliseconds of any clock.
 */
public final class Hush {
    /** What there is to say, and how weighty it is. gap: ms until the same may be said again. */
    public enum Say {
        /** The first time in a world; any other time; and the way back. */
        WAKE(9, 0), OPEN(9, 150), SHUT(9, 150),
        /** A click went out; it has to be clicked once more; the next thing to do was chosen. */
        SENT(10, 0), AGAIN(10, 0), NEXT(10, 60),
        /** The answers stay away; they are back. */
        LOST(7, 1000), BACK(7, 1000),
        /** Something stands still that should work. */
        TROUBLE(5, 4000),
        /** The eye rests on something that can be used. */
        FOCUS(3, 700),
        /** The front has reached a machine. */
        NODE(1, 70);

        private final int weight, gap;
        Say(int weight, int gap) { this.weight = weight; this.gap = gap; }
    }

    /** A weightier word is given that long; below that weight nothing is said in a fight. */
    private static final int BREATH = 140, FIGHT = 7;

    private final long[] said = new long[Say.values().length];
    private long last = Long.MIN_VALUE / 2;
    private int weight;

    public Hush() { java.util.Arrays.fill(said, Long.MIN_VALUE / 2); }

    /** True: say it, and it counts as said. */
    public boolean may(Say what, long now, boolean fight) {
        if (fight && what.weight < FIGHT || now - said[what.ordinal()] < what.gap || what.weight < weight && now - last < BREATH) return false;
        said[what.ordinal()] = last = now;
        weight = what.weight;
        return true;
    }

    /** How many machines are heard when the view opens: enough to hear where the works lie, too few to rattle. */
    public static int nodes(Entry.Pace pace) { return switch (pace) { case FIRST -> 5; case EVERY_DAY -> 3; default -> 0; }; }
}
