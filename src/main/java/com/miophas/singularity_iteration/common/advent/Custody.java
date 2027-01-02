// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.463: who has the item of a piece under way. It changes hands exactly once: whoever asks first gets it, and everybody after him
 * (a contact in the tick in which the chunk unloads, a command that kills what is just being worn) gets nothing. All ways out of the
 * flight go through {@link #pass}.
 */
public final class Custody {
    public enum Holder {
        /** The piece has it and it is saved with the world. */
        PIECE,
        /** It is worn, or in the hand. What is left of the piece is a picture. */
        WEARER,
        /** It went back: to the Armory, else to its owner, else onto the ground. */
        HOME
    }

    private Holder holder = Holder.PIECE;

    public Holder holder() { return holder; }

    /** The piece has it. */
    public boolean carries() { return holder == Holder.PIECE; }

    /** Takes the item out of the piece for {@code to}. False: somebody has it already. */
    public boolean pass(Holder to) {
        if (holder != Holder.PIECE || to == Holder.PIECE) return false;
        holder = to;
        return true;
    }

    /**
     * 0.1.11.469 (KINESIS): whether what lies somewhere is what lay there before. {@code itself}: it is the very stack; {@code alike}: it has
     * everything that stack had then (put down and taken up again it is another stack of the game, and the same thing);
     * {@code elsewhere}: that very stack lies somewhere else, so this one is its double.
     */
    public static boolean same(boolean itself, boolean alike, boolean elsewhere) { return itself || alike && !elsewhere; }

    /**
     * The place in the pack for something that comes into the main hand, or -1 when there is none. {@code called}: the place that was in the
     * hand when it was called, -1 unknown; {@code same}: what lay there then lies there still. Nothing that the player put into his hand
     * in the meantime is pushed away.
     */
    public static int grasp(int called, boolean same, int selected, boolean emptyHand, int free) {
        if (called >= 0 && called < 9 && same) return called;
        return emptyHand ? selected : free;
    }

    /**
     * 0.1.11.485 (LATTICE): the place in the pack for something that comes along and is not for the hand: where it was last when nothing lies there now ({@code open}), else a free place beside
     * the hand, else any free one; -1: none, and it goes home. It never pushes anything away.
     */
    public static int stow(int last, boolean open, int beside, int free) { return last >= 0 && open ? last : beside >= 0 ? beside : free; }
}
