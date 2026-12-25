package com.miophas.singularity_iteration.common.armory.mind;

/**
 * One piece of the squad's work.
 *
 * @param kind   what is to be done
 * @param on     the enemy (or the squadmate of a {@link Kind#RELIEVE}) it is about, or {@link Contact#NOBODY}
 * @param seat   which of several doing the same (0 first; from {@link Tactics#room} on it waits its turn there)
 * @param worth  what doing it is worth
 * @param why    what made it worth that
 */
public record Job(Kind kind, int on, int seat, double worth, Why why) {
    public enum Kind {
        /** Keeps its place by the owner. */
        ESCORT,
        /** Stays between the owner and what may come. */
        GUARD,
        /** Fights an enemy. */
        STRIKE,
        /** Takes an enemy off a squadmate in trouble. */
        RELIEVE,
        /** Looks where an enemy was last seen. */
        SEARCH;

        public boolean fights() { return this == STRIKE || this == RELIEVE; }
    }

    /** The one reason that weighed most, for the owner's display and the log. */
    public enum Why { NOTHING, CALLED, FUSE, AT_OWNER, STRUCK_OWNER, AT_MATE, AT_ME, ARCHER, WEAK, NEAR, BOSS, LOST_SIGHT, OUTNUMBERED, OWNER_HURT, CROWD }

    public static final Job ESCORT = new Job(Kind.ESCORT, Contact.NOBODY, 0, 0, Why.NOTHING);

    /** The same work: the seat and the worth may differ. */
    public boolean same(Job o) { return kind == o.kind && on == o.on || kind.fights() && o.kind.fights() && on == o.on; }
}
