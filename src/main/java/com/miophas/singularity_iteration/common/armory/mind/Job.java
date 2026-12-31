package com.miophas.singularity_iteration.common.armory.mind;

/**
 * One piece of the squad's work.
 *
 * @param kind   what is to be done
 * @param on     the enemy (or the squadmate of a {@link Kind#RELIEVE}, a {@link Kind#CATCH}, a {@link Kind#FEED}) it is about, or {@link Contact#NOBODY}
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
        SEARCH,
        // 0.1.11.450: what a squad does for each other, and while nothing happens ({@link Errand})
        /** Goes for a squadmate that falls, and takes hold of it before the ground does. */
        CATCH,
        /** Has hold of one and flies it out. */
        TOW,
        /** Gives of its charge to a squadmate, or to the owner. */
        FEED,
        /** Circles wide and high while the others rest: it sees first. */
        PICKET;

        public boolean fights() { return this == STRIKE || this == RELIEVE; }
        /** It is about an enemy. */
        public boolean hunts() { return fights() || this == SEARCH; }
    }

    /** The one reason that weighed most, for the owner's display and the log. */
    public enum Why { NOTHING, CALLED, FUSE, AT_OWNER, STRUCK_OWNER, AT_MATE, AT_ME, ARCHER, WEAK, NEAR, BOSS, LOST_SIGHT, OUTNUMBERED, OWNER_HURT, CROWD,
        /** 0.1.11.450: the owner's suit is dark, or will be in a moment; a mate falls; it runs dry; all is quiet. */
        OWNER_BARE, MATE_FALLS, RUNS_DRY, QUIET }

    public static final Job ESCORT = new Job(Kind.ESCORT, Contact.NOBODY, 0, 0, Why.NOTHING);

    /** The same work: the seat and the worth may differ. */
    public boolean same(Job o) { return kind == o.kind && on == o.on || kind.fights() && o.kind.fights() && on == o.on; }
}
