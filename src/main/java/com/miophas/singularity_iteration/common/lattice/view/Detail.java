// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;

/**
 * 0.1.11.482: how much the lattice may draw. "Automatic" starts in the middle and goes one step down when the pictures come too slowly for two seconds, and never up again while the view is open:
 * a picture that changes its looks back and forth is worse than a plain one.
 */
public enum Detail {
    /** The finished picture stays untouched; signs and lines only. For shader packs whose depth does not fit, and for cards that cannot do more. */
    PLAIN(8, false, false),
    /** The dark drawing without numbers and nodes. */
    LEAN(6, true, false),
    NORMAL(12, true, true),
    FULL(20, true, true);

    /** Words at most on the screen. */
    public final int tags;
    /** The world is drawn back; and with nodes and numbers. */
    public final boolean world, numbers;

    Detail(int tags, boolean world, boolean numbers) { this.tags = tags; this.world = world; this.numbers = numbers; }

    public Detail down() { return this == PLAIN ? PLAIN : values()[ordinal() - 1]; }

    /** Watches how long the pictures take. */
    public static final class Watch {
        private static final float SLOW_MS = 25, LONG_MS = 2000;
        private Detail now = NORMAL;
        private float slow;

        public void start(Detail from) { now = from; slow = 0; }
        public Detail now() { return now; }

        /** One picture took {@code ms}. True: it has gone one step down. Single long ones (a chunk, a save) do not count. */
        public boolean frame(float ms) {
            if (ms > 250) return false;
            slow = ms > SLOW_MS ? slow + ms : Math.max(0, slow - 2 * ms);
            if (slow < LONG_MS || now == LEAN || now == PLAIN) return false;      // below LEAN nothing is won that a player would want to pay with the picture
            now = now.down();
            slow = 0;
            return true;
        }
    }
}
