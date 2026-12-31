package com.miophas.singularity_iteration.common.armory.mind;

import java.util.List;

/**
 * Whether the squad thinks it can win here, and so how it carries itself. The estimate weighs what both sides deal and stand; the
 * posture follows it slowly upwards and quickly downwards, so the squad does not waver at a border.
 */
public final class Nerve {
    /** How the squad carries itself. */
    public enum Posture {
        /** It holds the field: everybody hunts, as far as the leash lets them. */
        PRESS,
        /** An even fight: one stays by the owner when there are three. */
        FIGHT,
        /** Hard pressed, or the owner is hurt: near the owner, first what goes for the owner. */
        COVER,
        /** It loses here: it keeps the enemies off the owner's way out and starts nothing. */
        EXTRACT
    }

    /** Shares of the whole strength at which it gets better or worse from each posture. */
    static final double PRESS_AT = 0.62, FIGHT_AT = 0.4, COVER_AT = 0.2, SLACK = 0.06;
    /** Ticks a better posture must hold before it is taken; a worse one takes a quarter of that. */
    static final int RISE = 40, FALL = 10;
    /** Owner health under which it covers whatever the odds are. */
    static final double OWNER_LOW = 0.4;
    private static final double REACH = 28;

    private Posture posture = Posture.FIGHT, wanted = Posture.FIGHT;
    private int temper;
    private long wantedSince;
    private Wearer wearer = Wearer.PLAIN;
    private double share = 0.5, ours, theirs;

    public Posture posture() { return posture; }
    /** What its owner asks of it: -1 careful, 0 as it sees fit, 1 bold. A bold squad stands longer against odds and hunts farther. */
    public void temper(int t) { temper = Math.max(-1, Math.min(1, t)); }
    /** The squad's part of all the strength here, 0 to 1. */
    public double share() { return share; }

    /** Weighs both sides round {@code owner}; {@code ownerHealth} 0 to 1. */
    public Posture weigh(Picture picture, List<Ally> squad, V3 owner, double ownerHealth, long now) { return weigh(picture, squad, owner, ownerHealth, Wearer.PLAIN, now); }

    /** 0.1.11.450: the same with what the owner's suit does for them. */
    public Posture weigh(Picture picture, List<Ally> squad, V3 owner, double ownerHealth, Wearer wearer, long now) {
        this.wearer = wearer;
        ours = 4 * ownerHealth * (wearer.surging() ? 3 : 1 - 0.8 * wearer.bare());   // the owner fights too, but nobody counts on it
        for (Ally a : squad) if (a.free) ours += a.strength();
        theirs = 0;
        int n = 0;
        for (Contact c : picture.all()) {
            Contact.Sight s = c.sight();
            if (s.is(Contact.Sight.CALM) || s.is(Contact.Sight.APART)) continue;
            double far = c.where(now).dist(owner);
            if (far > REACH * 1.5) continue;
            double near = far < REACH ? 1 : 1 - (far - REACH) / (REACH * 0.5);
            theirs += strength(s) * c.sure(now) * near;
            n++;
        }
        double now0 = theirs <= 0 ? 1 : ours / (ours + theirs * (1 + 0.04 * Math.min(10, n)));
        if (Double.isFinite(now0)) share += (now0 - share) * 0.35;
        Posture want = want(ownerHealth, n);
        if (want != wanted) { wanted = want; wantedSince = now; }
        if (wanted != posture) {
            boolean worse = wanted.ordinal() > posture.ordinal();
            // two steps down at once: no waiting
            int wait = worse ? wanted.ordinal() - posture.ordinal() > 1 ? 0 : FALL : RISE;
            if (now - wantedSince >= wait) posture = wanted;
        }
        return posture;
    }

    /** What an enemy is worth: like a Wingman, what it deals by what it stands. */
    static double strength(Contact.Sight s) {
        double deals = Math.max(1, s.hurt()) * (s.is(Contact.Sight.BLAST) ? 1.6 : s.is(Contact.Sight.RANGED) ? 1.25 : 1);
        return Math.sqrt(deals * Math.max(1, s.health()));
    }

    private Posture want(double ownerHealth, int enemies) {
        if (enemies == 0) return Posture.PRESS;
        Posture p = share >= edge(PRESS_AT, Posture.PRESS) ? Posture.PRESS : share >= edge(FIGHT_AT, Posture.FIGHT) ? Posture.FIGHT
            : share >= edge(COVER_AT, Posture.COVER) ? Posture.COVER : Posture.EXTRACT;
        // a suit that is dark is no wound yet: it keeps near the owner unless it is clearly the stronger side
        boolean bare = wearer.dark() && share < 0.85 || wearer.stage() == Wearer.Stage.WANES && share < 0.7;
        return (ownerHealth < OWNER_LOW || bare) && p.ordinal() < Posture.COVER.ordinal() ? Posture.COVER : p;
    }

    /** The border of {@code p}, a little lower while the squad is in it or in a better one. */
    private double edge(double at, Posture p) { return (posture.ordinal() <= p.ordinal() ? at - SLACK : at + SLACK) - 0.11 * temper; }

    /** Blocks from the owner (or its post) at which it still starts a fight, of {@code leash}. */
    public double reach(double leash) {
        return switch (posture) {
            case PRESS -> temper < 0 ? leash * 0.7 : leash;
            case FIGHT -> leash * (temper < 0 ? 0.6 : temper > 0 ? 1 : 0.85);
            case COVER -> Math.min(leash, 14);
            case EXTRACT -> Math.min(leash, 9);
        };
    }

    /** How many of {@code squad} stay by the owner while something threatens. */
    public int guards(int squad) {
        // 0.1.11.450: half of them for one who is bare, a third as it comes; nobody for one in the totality
        int least = squad < 2 ? 0 : wearer.dark() ? (squad + 1) / 2 : wearer.stage() == Wearer.Stage.WANES ? (squad + 2) / 3 : 0;
        if (wearer.surging() && posture.ordinal() < Posture.COVER.ordinal()) return 0;
        return Math.max(least, usual(squad));
    }

    private int usual(int squad) {
        return switch (posture) {
            case PRESS -> temper > 0 ? 0 : squad >= (temper < 0 ? 2 : 4) ? 1 : 0;
            case FIGHT -> squad >= (temper > 0 ? 4 : temper < 0 ? 2 : 3) ? 1 : 0;
            case COVER -> Math.max(1, (squad + 1) / 3);
            case EXTRACT -> Math.max(1, (squad + 1) / 2);
        };
    }
}
