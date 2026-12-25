package com.miophas.singularity_iteration.common.armory.mind;

import java.util.HashMap;
import java.util.Map;

/**
 * Whose turn it is with something only one of the squad should do at a time: a gravity well where one already pulls, a burst, a slam.
 * A turn is for a while and for a place; the same thing far enough away is another turn.
 */
public final class Turns {
    private record Turn(int by, V3 at, double wide, long until) { }

    private final Map<String, Turn> turns = new HashMap<>();

    /** Takes the turn with {@code what} at {@code at} for {@code ticks}; false when another has it there. */
    public boolean take(String what, int by, V3 at, double wide, int ticks, long now) {
        Turn t = turns.get(what);
        if (t != null && now < t.until && t.by != by && t.at.dist(at) < Math.max(t.wide, wide)) return false;
        turns.put(what, new Turn(by, at, wide, now + ticks));
        return true;
    }

    /** Somebody else has the turn there. */
    public boolean taken(String what, int by, V3 at, double wide, long now) {
        Turn t = turns.get(what);
        return t != null && now < t.until && t.by != by && t.at.dist(at) < Math.max(t.wide, wide);
    }
}
