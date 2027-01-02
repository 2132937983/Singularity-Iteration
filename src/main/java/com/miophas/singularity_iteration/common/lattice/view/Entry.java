// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;

/**
 * 0.1.11.482: how the lattice comes over the world, and how it goes. A front runs out from the eye, a flat wave along the axes of the blocks; what it has passed is read. How long that takes
 * depends on what the player needs just now: the first time he sees each number come to rest, in a fight the picture is there at once. Nothing ever waits for it: what is read can be used.
 * It knows no game; times are milliseconds of any clock.
 */
public final class Entry {
    /** How the view opens. */
    public enum Pace {
        /** The first time since he came into the world. */
        FIRST(1600),
        EVERY_DAY(750),
        /** Hurt or fighting a moment ago. */
        FIGHT(250),
        /** The answers came back after they had stayed away. */
        AGAIN(900);

        public final int ms;
        Pace(int ms) { this.ms = ms; }
    }

    private static final float SHUT_MS = 320, FADE_MS = 400;
    /** As far as the world is read at all. */
    public static final float EVERYWHERE = 1e6F;

    private boolean open, met;
    private long since = Long.MIN_VALUE / 2;
    private Pace pace = Pace.EVERY_DAY;
    private float reach = EVERYWHERE;

    public boolean isOpen() { return open; }
    public Pace pace() { return pace; }

    /** reach: blocks that the front runs at most; fight: he was hurt or struck a moment ago. */
    public void open(long now, float reach, boolean fight) {
        float was = amount(now);
        pace = fight ? Pace.FIGHT : met ? Pace.EVERY_DAY : Pace.FIRST;
        met = true;
        open = true;
        this.reach = reach;
        since = now - (long) (was * pace.ms);
    }

    public void shut(long now) {
        if (!open) return;
        float was = amount(now);
        open = false;
        since = now - (long) ((1 - was) * SHUT_MS);
    }

    /** At once; {@code forget}: another world, the next time is the first again. */
    public void end(boolean forget) {
        open = false;
        since = Long.MIN_VALUE / 2;
        if (forget) met = false;
    }

    /** The answers are back: the world is read anew. */
    public void again(long now) {
        if (!open) return;
        pace = Pace.AGAIN;
        since = now;
    }

    /** The view looks farther or less far now, for example because he put the helmet on. */
    public void reach(float blocks) { reach = blocks; }
    public float reach() { return reach; }

    /** 0..1: how far it is open. */
    public float amount(long now) {
        float k = (now - since) / (open ? (float) pace.ms : SHUT_MS);
        return open ? Math.max(0, Math.min(1, k)) : Math.max(0, 1 - Math.max(0, k));
    }

    public boolean shows(long now) { return amount(now) > 0; }

    /** Blocks from the eye to which the world is read. calm: no front runs through the picture, it all comes up at once. */
    public float front(long now, boolean calm) {
        float k = amount(now);
        if (k <= 0) return 0;
        if (calm || open && k >= 1) return reach;
        float run = run(k);
        return Math.min(reach, run);
    }

    /** 24 k² / (1 - k): slowly at first, where the numbers can be read, then faster than the eye; the way back is the same. */
    private static float run(float k) { return k >= 1 ? EVERYWHERE : Math.min(EVERYWHERE, 24 * k * k / (1 - k)); }

    /** How strongly the world is drawn back. With a front it is whole from the start, the front carries it. */
    public float strength(long now, boolean calm) {
        float k = amount(now);
        if (!calm) return open ? 1 : Math.min(1, k * SHUT_MS / FADE_MS * 1.25F);
        return k * k * (3 - 2 * k);
    }

    /** 1 while the front runs, then it fades: how much the blocks say of themselves. Nothing in a fight, and nothing on the way back. */
    public float speak(long now) {
        if (!open || pace == Pace.FIGHT) return 0;
        long over = now - since - pace.ms;
        return over <= 0 ? 1 : Math.max(0, 1 - over / 600F);
    }

    /** How much there is of something {@code away} blocks from the eye, counted along the axes: it comes when the front has passed it. */
    public float shown(long now, float away, boolean calm) {
        float k = Math.max(0, Math.min(1, (front(now, calm) - away) / 1.5F + .5F));
        return calm ? k * strength(now, true) : k * (open ? 1 : strength(now, false));
    }

    /** How far the answers have faded: a reading that is {@code silent} ms old, of at most {@code stale}. 1: as new; 0: gone. */
    public static float fresh(long silent, long stale) {
        if (silent <= stale / 2) return 1;
        return Math.max(0, 1 - (silent - stale / 2) / (stale / 2F));
    }
}
