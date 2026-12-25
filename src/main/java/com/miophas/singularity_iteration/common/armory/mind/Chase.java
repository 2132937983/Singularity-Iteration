package com.miophas.singularity_iteration.common.armory.mind;

/**
 * Whether going after an enemy still leads anywhere. It counts the ticks without a blow and without coming nearer; an enemy that
 * cannot be got at, or runs as fast as the Wingman flies, is given up and left to the others for a while ({@link Setbacks}).
 * While nobody asks it does not count: who waits for its turn at an enemy, or has other work, has not failed at it.
 */
public final class Chase {
    /** Ticks without getting nearer, and without a blow landed although near, after which it is given up. */
    static final int NO_NEARER = 50, NO_BLOW = 160;
    /** Ticks without a question after which the count starts anew (a burst aside, or a shot stopped on the way, takes fewer). */
    static final int PAUSE = 12;
    private static final double NEARER = 0.7;

    private int on = Contact.NOBODY;
    private double least;
    private long nearerAt, blowAt, askedAt;

    /** One tick after {@code id}, {@code gap} blocks out of reach (0 in reach). True when it is time to give up. */
    public boolean futile(int id, double gap, long now) {
        if (id != on || now - askedAt > PAUSE) { on = id; least = gap; nearerAt = blowAt = now; }
        askedAt = now;
        if (gap < least - NEARER || gap <= 0) { least = Math.min(least, gap); nearerAt = now; }
        // an enemy that has run a good way off again is chased anew, but not for ever: only the blows count then
        else if (gap > least + 6) least = gap - NEARER;
        if (now - nearerAt < NO_NEARER && now - blowAt < NO_BLOW) return false;
        on = Contact.NOBODY;
        return true;
    }

    public void landed(long now) { blowAt = nearerAt = now; }
    public void reset() { on = Contact.NOBODY; }
}
