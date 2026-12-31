package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Shares out the squad's work. Every enemy that matters gets a few seats, each worth less than the one before (the second blade on a
 * weak zombie is worth little, on a strong one nearly as much as the first), guarding the owner gets as many as the posture asks,
 * and then all Wingmen are matched to all seats at once ({@link Assign}). Because the match is made for the squad and not by each
 * for itself, no two pick the same work by accident and nothing urgent is left because everybody thought another had it.
 *
 * <p>What a Wingman does already counts for it, more so right after it began ({@link Ally#pledged}): so the work changes hands when
 * that gains something, and not for a hair's breadth. Only something clearly worse than what it does pulls it away at once.
 */
public final class Tactics {
    /** Ticks between two plans, and at least after something happened. */
    public static final int EVERY = 10, SOON = 2;
    /** Enemies a plan looks at, the most worth first; ranged seats on one enemy. */
    static final int LOOKS = 9, SHOTS_ON_ONE = 3;
    /** Ticks a new job is new; ticks the owner stays threatened after the last sign of it. */
    static final int PLEDGED = 34, THREATENED = 60;

    /**
     * What things weigh against each other. The numbers were found with the laboratory ({@code tools/wingman_lab}), not by feel: a
     * change to them belongs there first.
     *
     * @param enemy     any enemy at all
     * @param atOwner   it goes for the owner, and {@code nearOwner} more the nearer it is
     * @param struck    it has just struck the owner
     * @param archer    it shoots at the owner
     * @param weak      it is nearly down
     * @param fromGuard lost for each block it is from what is guarded
     * @param travel    lost for each tick it takes to get at it
     * @param guard     keeping by the owner, and {@code danger} more when the owner is in danger
     * @param keep      the work in hand, and {@code pledge} more while it is new
     * @param downIn    seconds in which the squad wants an enemy down
     */
    public record Weights(double enemy, double atOwner, double nearOwner, double struck, double archer, double weak, double fromGuard, double travel,
                          double guard, double danger, double keep, double pledge, double downIn) {
        public static final Weights TUNED = new Weights(18, 25, 28, 34, 21, 13, 1.1, 1.6, 16, 36, 9, 34, 3.8);
    }

    private final Weights w;

    public Tactics() { this(Weights.TUNED); }
    public Tactics(Weights w) { this.w = w; }

    /** An enemy this near the owner is by the owner; a blast weapon keeps its shots this far from the owner. */
    public static final double BY_OWNER = 6, SPLASH_CLEAR = 5.5;
    /** The enemy of a search that follows a blow out of the dark. */
    public static final int HUNCH = -2;

    private long plannedAt = Long.MIN_VALUE / 2, threatenedAt = Long.MIN_VALUE / 2;
    private boolean stirred = true, urged;
    private int plans, changes;

    /** Something happened that the next tick should answer. */
    public void stir() { stirred = true; }
    /** The owner called: that is answered now, whenever the last plan was. */
    public void urge() { plannedAt = Long.MIN_VALUE / 2; urged = true; }

    public boolean due(long now) { return now - plannedAt >= EVERY || stirred && now - plannedAt >= SOON || now < plannedAt; }

    public int plans() { return plans; }
    public int changes() { return changes; }

    /** An enemy and what it is worth now. */
    record Mark(Contact c, V3 at, double worth, Job.Why why, boolean mate, int pack) { }

    /** One place in the plan; {@code spare}: it waits its turn on an enemy that has all the blades it has room for. */
    private record Seat(Job.Kind kind, Mark mark, int n, double share, boolean close, boolean spare, Errand errand) {
        Seat(Job.Kind kind, Mark mark, int n, double share, boolean close, boolean spare) { this(kind, mark, n, share, close, spare, null); }
        Seat(Job.Kind kind, Mark mark, int n, double share, boolean close) { this(kind, mark, n, share, close, false, null); }
        Seat(Errand e) { this(e.kind(), null, 0, 1, true, false, e); }
    }

    /** Makes the plan and gives every free Wingman its job. */
    public void plan(Picture picture, Nerve nerve, List<Ally> squad, Owner owner, double leash, long now) { plan(picture, nerve, squad, List.of(), false, owner, leash, now); }

    /** 0.1.11.450: since when nothing threatens. */
    private long quietSince = Long.MAX_VALUE;

    /** The same with the {@code strays} of the squad and with {@code open} sky over the owner: what there is to do besides the fight ({@link Errand}). */
    public void plan(Picture picture, Nerve nerve, List<Ally> squad, List<Errand.Stray> strays, boolean open, Owner owner, double leash, long now) {
        plannedAt = now;
        stirred = false;
        plans++;
        List<Ally> free = new ArrayList<>();
        for (Ally a : squad) {
            if (a.job.kind() == Job.Kind.PICKET) a.watched = now;
            if (a.free && a.tows == Contact.NOBODY) free.add(a);
            else if (a.tows != Contact.NOBODY) { if (a.job.kind() != Job.Kind.TOW || a.job.on() != a.tows) { a.job = new Job(Job.Kind.TOW, a.tows, 0, 0, Job.Why.MATE_FALLS); a.since = now; } }
            else if (a.job != Job.ESCORT) a.job = Job.ESCORT;
        }
        if (free.isEmpty()) return;
        List<Mark> marks = marks(picture, nerve, squad, owner, leash, free.size() == 1, now);
        List<Seat> seats = new ArrayList<>();
        double danger = 0;
        for (Mark m : marks) {
            Contact.Sight s = m.c.sight();
            // a guard is worth its place when something is about to arrive, not while all is still far off
            double near = 1 - Math.max(0, m.at.dist(owner.guard()) - BY_OWNER) / 9;
            if (s.prey() == Owner.ID || s.is(Contact.Sight.STRUCK_OWNER) || near >= 1) {
                danger = Math.max(danger, Math.min(1, m.worth / 90) * Math.max(0, near));
                threatenedAt = now;
            } else if (owner.wearer().closing()) threatenedAt = now;      // what is there at all will come for one who is bare
            seats(m, free, seats, now);
        }
        Picture.Hunch h = picture.hunch(now);
        if (!owner.quiet() && h != null && h.at().dist(owner.guard()) < leash)
            seats.add(new Seat(Job.Kind.SEARCH, null, 0, 1, true));
        if (!marks.isEmpty() || h != null || quietSince > now) quietSince = now;
        List<Errand> errands = Errand.all(squad, strays, owner, danger, quietSince, open, now);
        for (Errand e : errands) seats.add(new Seat(e));
        // nobody stands guard over an owner whom nothing threatens: there is work elsewhere
        int guards = h == null && (marks.isEmpty() || now - threatenedAt > THREATENED) ? 0 : nerve.guards(free.size()), told = 0;
        for (Ally a : free) if (a.only == Job.Kind.GUARD) told++;
        for (int i = 0; i < Math.max(guards, told); i++) seats.add(new Seat(Job.Kind.GUARD, null, i, Math.pow(owner.wearer().dark() ? 0.92 : 0.8, i), true));
        for (int i = 0; i < free.size(); i++) seats.add(new Seat(Job.Kind.ESCORT, null, i, 1, true));
        double[][] gain = new double[free.size()][seats.size()];
        double stay = stay(nerve.posture(), owner);
        for (int i = 0; i < free.size(); i++)
            for (int j = 0; j < seats.size(); j++) {
                Seat s = seats.get(j);
                Ally a = free.get(i);
                gain[i][j] = s.kind == Job.Kind.ESCORT ? stay : s.errand != null ? a.only != null || !a.linked ? Double.NEGATIVE_INFINITY : errand(a, s.errand, strays, now)
                    : gain(a, s, owner, danger, stay, h, now);
            }
        int[] pick = Assign.best(gain);
        weighed = new Weighed(free, seats, gain);
        urged = false;
        for (int i = 0; i < pick.length; i++) give(free.get(i), pick[i] < 0 ? null : seats.get(pick[i]), pick[i] < 0 ? 0 : gain[i][pick[i]], owner, now);
    }

    /** The last plan as it was weighed, for {@link #options}. */
    private record Weighed(List<Ally> free, List<Seat> seats, double[][] gain) { }
    private Weighed weighed;

    /** 0.1.11.450: something {@code a} could have done, and what that was worth to it. */
    public record Option(Job.Kind kind, int on, double gain) { }

    /** For whoever asks why: the {@code n} things that were worth most to {@code a} in the last plan, the best first. The squad gives each place once. */
    public List<Option> options(Ally a, int n) {
        List<Option> out = new ArrayList<>();
        int i = weighed == null ? -1 : weighed.free.indexOf(a);
        if (i < 0) return out;
        for (int j = 0; j < weighed.seats.size(); j++) {
            Seat s = weighed.seats.get(j);
            double g = weighed.gain[i][j];
            int on = s.errand != null ? s.errand.on() : s.mark != null ? s.mark.c.id : Contact.NOBODY;
            if (!Double.isFinite(g)) continue;
            int same = -1;
            for (int k = 0; k < out.size(); k++) if (out.get(k).kind == s.kind && out.get(k).on == on) same = k;
            if (same < 0) out.add(new Option(s.kind, on, g));
            else if (out.get(same).gain < g) out.set(same, new Option(s.kind, on, g));
        }
        out.sort((x, y) -> Double.compare(y.gain, x.gain));
        return out.size() > n ? out.subList(0, n) : out;
    }

    /** What an errand is worth to {@code a}, its own part in it and the way there counted. */
    private double errand(Ally a, Errand e, List<Errand.Stray> strays, long now) {
        double g = e.gain(a, strays, way(a, e.at(), 2, 0), now), trust = a.setbacks.trust(e.kind(), e.on(), now);
        if (g == Double.NEGATIVE_INFINITY) return g;
        return g - NO_USE * (1 - trust) + (a.job.kind() == e.kind() && a.job.on() == e.on() ? keep(a, now) : 0);
    }

    private static final double HUNT = -48;

    /**
     * What it is worth to do nothing but fly along. A squad that holds the field hunts whatever is within its reach; one that is
     * pressed, or whose owner is on the way somewhere, leaves alone what does not pay.
     */
    static double stay(Nerve.Posture p, Owner owner) {
        double least = switch (p) { case PRESS -> HUNT; case FIGHT -> -18; default -> 0; };
        return least * (1 - Math.max(0, Math.min(1, (owner.vel().len() - 0.3) / 0.35)));
    }

    private void give(Ally a, Seat s, double gain, Owner owner, long now) {
        Job j = s == null || s.kind == Job.Kind.ESCORT ? Job.ESCORT
            : s.kind == Job.Kind.GUARD ? new Job(Job.Kind.GUARD, Contact.NOBODY, s.n, gain, owner.health() < Nerve.OWNER_LOW ? Job.Why.OWNER_HURT : owner.wearer().closing() ? Job.Why.OWNER_BARE : Job.Why.AT_OWNER)
            : s.errand != null ? new Job(s.kind, s.errand.on(), 0, gain, s.errand.why())
            : s.mark == null ? new Job(Job.Kind.SEARCH, HUNCH, 0, gain, Job.Why.LOST_SIGHT)
            : new Job(s.kind, s.mark.c.id, s.n, gain, s.kind == Job.Kind.SEARCH ? Job.Why.LOST_SIGHT : s.mark.why == Job.Why.NOTHING ? Job.Why.NEAR : s.mark.why);
        if (!j.same(a.job)) {
            a.since = now;
            a.pledged = now + Math.round(PLEDGED * a.trait.patience());
            changes++;
        }
        a.job = j;
    }

    // ---- what the enemies are worth

    /** What a way that was tried and led nowhere costs. */
    private static final double NO_USE = 90;

    /** How much more it is worth to keep by an owner whose suit is dark. */
    private static final double BARE = 1.1;

    /** Blocks from what is guarded within which a guard with a blade goes at an enemy. */
    static final double WARD = 6.5;

    /**
     * The enemy a guard fights without leaving its post: the most pressing one within its reach there, or null. Two guards do not
     * take the same one while there is another.
     */
    public static Contact ward(Picture picture, List<Ally> squad, Ally a, Owner owner, long now) {
        Contact best = null;
        double top = 0, wide = a.arm().close() ? WARD : Math.min(16, a.kit.far());
        if (!owner.quiet()) for (Contact c : picture.all()) {
            Contact.Sight s = c.sight();
            if (s.is(Contact.Sight.CALM) && s.prey() != Owner.ID && s.prey() != a.id || c.known(now) != Contact.Known.SEEN || a.never.contains(c.id)) continue;
            V3 at = c.where(now);
            double d = at.dist(owner.guard());
            // called back, it starts nothing itself
            if (a.only == Job.Kind.GUARD && s.prey() != Owner.ID && s.prey() != a.id && !s.is(Contact.Sight.STRUCK_OWNER) && !s.is(Contact.Sight.BLAST)) continue;
            if (d > wide || a.arm() == Kit.Arm.BLAST && at.dist(owner.pos()) < SPLASH_CLEAR || a.setbacks.fresh(c.id, s.is(Contact.Sight.CALLED), now)) continue;
            double v = 30 * (1 - d / (wide + 1)) + (s.prey() == Owner.ID ? 22 : s.prey() == a.id ? 14 : 4) + (s.is(Contact.Sight.FUSED) ? 40 : 0) + Math.min(10, s.hurt())
                - 0.8 * at.dist(a.pos) + (a.ward == c.id ? 9 : 0);
            v *= c.works(a.arm(), now);
            for (Ally o : squad) if (o != a && o.job.kind() == Job.Kind.GUARD && o.ward == c.id) v -= 25;
            if (v > top) { top = v; best = c; }
        }
        a.ward = best == null ? Contact.NOBODY : best.id;
        return best;
    }

    /**
     * The enemy {@code a} fights by the post it was sent to ({@code owner.guard()}), or null when there is none within {@code wide}
     * blocks: what the squad would think most of there, but not where as many are at it already as have room.
     */
    public Contact post(Picture picture, List<Ally> squad, Ally a, Owner owner, double wide, long now) {
        Contact best = null;
        double top = Double.NEGATIVE_INFINITY;
        if (!owner.quiet()) for (Contact c : picture.all()) {
            Contact.Sight s = c.sight();
            if (a.never.contains(c.id) || c.known(now) == Contact.Known.FADED || c.where(now).dist(owner.guard()) > wide || a.setbacks.fresh(c.id, s.is(Contact.Sight.CALLED), now)) continue;
            Mark m = mark(c, squad, owner, wide, wide, true, now);
            if (m == null || a.arm() == Kit.Arm.BLAST && m.at.dist(owner.pos()) < SPLASH_CLEAR) continue;
            double v = m.worth * c.works(a.arm(), now) * a.setbacks.trust(Job.Kind.STRIKE, c.id, now) - way(a, m.at, a.arm().close() ? 2 : a.kit.far(), m.worth)
                + a.lean.to(s) + pack(a, pack(picture.all(), c, m.at, now)) + (s.prey() == a.id ? 14 : 0) + (a.ward == c.id ? w.keep : 0);
            int on = 0;
            for (Ally o : squad) if (o != a && o.ward == c.id && o.arm().close() == a.arm().close()) on++;
            v -= on == 0 ? 0 : on >= room(s) ? 60 : s.is(Contact.Sight.CALLED) ? 0 : 20;
            if (v > top) { top = v; best = c; }
        }
        a.ward = best == null ? Contact.NOBODY : best.id;
        return best;
    }

    /** What {@code s}, seen now, is worth to one Wingman alone; far below nothing when it is none of its business. */
    public double worth(Contact.Sight s, Ally a, List<Ally> squad, Owner owner, double leash) {
        if (a.never.contains(Contact.NOBODY)) return Double.NEGATIVE_INFINITY;
        Mark m = mark(new Contact(Contact.NOBODY, s, 0), squad, owner, leash, leash, true, 0);
        if (m == null || a.arm() == Kit.Arm.BLAST && m.at.dist(owner.pos()) < SPLASH_CLEAR) return Double.NEGATIVE_INFINITY;
        return m.worth + a.lean.to(s) + (s.prey() == a.id ? 14 : 0) - way(a, m.at, a.arm().close() ? 2 : a.kit.far(), m.worth);
    }

    private List<Mark> marks(Picture picture, Nerve nerve, List<Ally> squad, Owner owner, double leash, boolean alone, long now) {
        List<Mark> out = new ArrayList<>();
        if (owner.quiet()) return out;
        double reach = nerve.reach(leash);
        for (Contact c : picture.all()) {
            Mark m = mark(c, squad, owner, reach, leash, alone, now);
            if (m != null) out.add(new Mark(c, m.at, m.worth, m.why, m.mate, pack(picture.all(), c, m.at, now)));
        }
        out.sort(Comparator.comparingDouble((Mark m) -> -m.worth).thenComparingInt(m -> m.c.id));
        return out.size() > LOOKS ? new ArrayList<>(out.subList(0, LOOKS)) : out;
    }

    /** What the owner's call is worth more to a Wingman that has nobody to share the work with: it is answered before all else. */
    private static final double ANSWER = 140;

    /** What {@code c} is worth, or null when it is none of the squad's business now. */
    Mark mark(Contact c, List<Ally> squad, Owner owner, double reach, double leash, boolean alone, long now) {
        Contact.Sight s = c.sight();
        if (s.is(Contact.Sight.APART)) return null;
        boolean called = s.is(Contact.Sight.CALLED), atOwner = s.prey() == Owner.ID, struck = s.is(Contact.Sight.STRUCK_OWNER);
        if (s.is(Contact.Sight.CALM) && !called && !atOwner && !struck) return null;
        // 0.1.11.450: who goes unseen does not want a fight begun over their head
        if (owner.wearer().hidden() && !called && !atOwner && !struck && s.prey() == Contact.NOBODY) return null;
        V3 at = c.where(now);
        double far = at.dist(owner.guard());
        Ally mate = null;
        if (s.prey() >= 0) for (Ally a : squad) if (a.id == s.prey()) mate = a;
        if (far > leash && !called) return null;
        if (far > reach && !called && !atOwner && !struck && mate == null) return null;
        double[] part = new double[Job.Why.values().length];
        if (called) part[Job.Why.CALLED.ordinal()] = alone ? 105 + ANSWER : 105;
        if (s.is(Contact.Sight.BLAST)) part[Job.Why.FUSE.ordinal()] = 34 * Math.max(0, 1 - far / 9) + (s.is(Contact.Sight.FUSED) ? 130 * Math.max(0, 1 - far / 10) : 0);
        // what hits hard is the greater danger to the owner
        double hurt = (owner.health() < Nerve.OWNER_LOW ? 1.5 : 1) * (0.8 + Math.min(0.8, s.hurt() / 15));
        if (atOwner) part[Job.Why.AT_OWNER.ordinal()] = (w.atOwner + w.nearOwner * Math.max(0, 1 - far / 12)) * hurt;
        if (struck) part[Job.Why.STRUCK_OWNER.ordinal()] = w.struck * hurt;
        if (atOwner && s.is(Contact.Sight.RANGED)) part[Job.Why.ARCHER.ordinal()] = w.archer;
        if (mate != null) part[Job.Why.AT_MATE.ordinal()] = mate.health < 0.45 ? 34 : 10;
        if (s.is(Contact.Sight.BOSS)) part[Job.Why.BOSS.ordinal()] = 26;
        part[Job.Why.WEAK.ordinal()] = w.weak * (1 - s.health() / Math.max(1, s.maxHealth()));
        double worth = w.enemy;
        int top = Job.Why.NEAR.ordinal();
        double most = 6;
        for (int i = 0; i < part.length; i++) {
            worth += part[i];
            if (part[i] > most) { most = part[i]; top = i; }
        }
        worth = (worth - w.fromGuard * far) * c.sure(now);
        if (s.is(Contact.Sight.SHUT)) worth *= 0.3;
        // 0.1.11.450: in the totality the owner takes the middle and the squad what stands round it: the archers, and what has yet to come
        if (owner.wearer().surging() && worth > 0) worth *= far < 5 && !s.is(Contact.Sight.FUSED) ? 0.7 : s.is(Contact.Sight.RANGED) ? 1.35 : 1.1;
        return new Mark(c, at, worth, Job.Why.values()[top], mate != null && mate.health < 0.45, 0);
    }

    /** Blocks within which others stand in a pack with an enemy, and how many of them count. */
    private static final double PACK = 4.5;
    private static final int PACKED = 4;

    /** How many others of {@code all} stand round {@code at}. */
    private static int pack(Iterable<Contact> all, Contact c, V3 at, long now) {
        int n = 0;
        for (Contact o : all) if (o != c && !o.sight().is(Contact.Sight.APART) && o.known(now) != Contact.Known.FADED && o.where(now).dist(at) < PACK && ++n == PACKED) break;
        return n;
    }

    /** 0.1.11.450: what a pack of {@code n} round its mark is worth to {@code a}: a blast reaches them too, and who holds the others down slows them together. */
    static double pack(Ally a, int n) { return n * ((a.lean == Ally.Lean.SUPPRESS ? 3 : 0) + (a.arm() == Kit.Arm.BLAST ? 4 : 0)); }

    /** The seats on one enemy: as many as it takes to bring it down soon, and no more blades than have room round it. */
    private void seats(Mark m, List<Ally> free, List<Seat> out, long now) {
        Contact.Sight s = m.c.sight();
        Contact.Known known = m.c.known(now);
        if (known == Contact.Known.FADED) { out.add(new Seat(Job.Kind.SEARCH, m, 0, 0.6, true)); return; }
        double dps = 0;
        for (Ally a : free) dps += a.kit.dps();
        dps /= Math.max(1, free.size());
        double need = s.health() / Math.max(1, dps * w.downIn);
        Job.Kind kind = m.mate ? Job.Kind.RELIEVE : Job.Kind.STRIKE;
        boolean called = s.is(Contact.Sight.CALLED);
        int room = room(s);
        for (int i = 0; i < room; i++) out.add(new Seat(kind, m, i, share(i, need, called), true));
        for (int i = 0; i < SHOTS_ON_ONE; i++) out.add(new Seat(kind, m, i, share(i, need, called) * (i == 0 ? 0.99 : 1), false));
        // the rest may stand by there, when nothing else needs them
        for (int i = room; i < free.size(); i++) out.add(new Seat(kind, m, i, 1, true, true));
        for (int i = SHOTS_ON_ONE; i < free.size(); i++) out.add(new Seat(kind, m, i, 1, false, true));
    }

    /** What the seat {@code i} is worth of the whole, when {@code need} Wingmen would do. */
    static double share(int i, double need, boolean called) {
        double full = Math.pow(called ? 0.93 : 0.8, i);
        return i == 0 || need >= i + 1 ? full : full * (0.22 + 0.5 * Math.max(0, need - i));
    }

    /** How many blades have room round it. */
    public static int room(Contact.Sight s) { return s.width() >= 1.35 || s.is(Contact.Sight.BOSS) ? 3 : 2; }

    // ---- what one Wingman gains by one seat

    /**
     * What the way costs: the ticks until {@code a} is where it can do something about {@code at}. Every tick costs more the more
     * there is to be done there ({@code worth}), so the nearest go where it matters and the farther ones take the rest.
     */
    private double way(Ally a, V3 at, double reach, double worth) {
        return w.travel * (1 + Math.max(0, Math.min(1.5, worth / HURRY))) * Math.max(0, a.pos.dist(at) - reach) / Math.max(0.3, a.kit.top());
    }

    private static final double HURRY = 80;

    private double gain(Ally a, Seat s, Owner owner, double danger, double stay, Picture.Hunch h, long now) {
        double keep = 0;
        Job had = a.job;
        switch (s.kind) {
            case GUARD -> {
                if (a.only != null && a.only != Job.Kind.GUARD) return Double.NEGATIVE_INFINITY;
                double g = (w.guard + w.danger * danger) * (1 + BARE * owner.bare()) * a.trait.loyalty() * s.share;
                g += 8 * (1 - a.health) + (a.arm().close() ? 4 : 0) + (a.kit.core() == Kit.Core.GRAVITY || a.kit.core() == Kit.Core.SOLAR ? 4 : 0);
                g += a.lean == Ally.Lean.GUARD ? 9 : 0;
                g -= way(a, owner.guard(), 2, 0);
                if (had.kind() == Job.Kind.GUARD) keep = keep(a, now);
                return a.only == Job.Kind.GUARD ? g + 500 : g + keep;
            }
            default -> { }
        }
        if (a.only == Job.Kind.GUARD) return Double.NEGATIVE_INFINITY;
        if (s.mark == null) {
            double g = 20 * a.trait.boldness() * Math.min(1, a.health * 1.5) - way(a, h.at(), 4, 0);
            return had.kind() == Job.Kind.SEARCH && had.on() == HUNCH ? g + keep(a, now) : g;
        }
        Kit.Arm arm = a.arm();
        if (s.kind != Job.Kind.SEARCH && arm.close() != s.close) return Double.NEGATIVE_INFINITY;
        Contact.Sight e = s.mark.c.sight();
        boolean atMe = e.prey() == a.id;
        // cut off from the others it does not go hunting: it defends itself, its owner and what it is told to
        if (!a.linked && !atMe && e.prey() != Owner.ID && !e.is(Contact.Sight.CALLED)) return Double.NEGATIVE_INFINITY;
        if (a.never.contains(s.mark.c.id) || arm == Kit.Arm.BLAST && s.mark.at.dist(owner.pos()) < SPLASH_CLEAR) return Double.NEGATIVE_INFINITY;
        if (!s.close && !a.kit.splashSafe(s.mark.at, a.pos)) return Double.NEGATIVE_INFINITY;
        double trust = a.setbacks.trust(s.kind == Job.Kind.SEARCH ? Job.Kind.SEARCH : Job.Kind.STRIKE, s.mark.c.id, now);
        // it could not get at it: that is no work, however little else there is to do
        double failed = NO_USE * (1 - trust);
        // what a Wingman gains that is not needed there, but nowhere else either: to stand by, or better to strike where there is room.
        // The more it is worth to stay by the owner, the less that is
        double idle = (s.spare ? 1 : 6) + 0.03 * s.mark.worth - 0.25 * way(a, s.mark.at, s.close ? 4 : a.kit.far(), 0) - failed - 0.4 * (stay - HUNT);
        if (s.spare) return idle + (had.on() == s.mark.c.id ? 3 : 0);
        double fit = s.mark.c.works(arm, now) * trust;
        // a hurt Wingman leaves the hard ones to the others
        if (a.health < 0.6) fit *= 1 - (0.6 - a.health) * Math.min(1, e.hurt() / 8) / a.trait.boldness();
        if (e.is(Contact.Sight.FLIES)) fit *= arm.close() ? 0.85 : 1.15;
        if (e.is(Contact.Sight.BLAST)) fit *= arm.close() ? 0.9 : 1.2;
        if (e.is(Contact.Sight.RANGED) && arm.close()) fit *= 1 + 0.12 * (a.kit.top() / Kit.PLAIN.top() - 1) + 0.06 * a.trait.guile();
        if (e.is(Contact.Sight.HEAVY)) fit *= 0.9 + 0.1 * a.trait.boldness();
        if (e.prey() == Owner.ID) fit *= 0.85 + 0.15 * a.trait.loyalty();
        double g = s.mark.worth * s.share * fit - way(a, s.mark.at, s.close ? 2 : a.kit.far(), s.mark.worth) - failed + (atMe ? 14 : 0) + a.lean.to(e) + (s.kind == Job.Kind.SEARCH ? 0 : pack(a, s.mark.pack));
        if (s.n > 0 && s.kind != Job.Kind.SEARCH) g = Math.max(g, idle);
        if (had.on() == s.mark.c.id && had.kind() != Job.Kind.ESCORT) keep = keep(a, now);
        return g + keep;
    }

    /** What the work in hand has for it, for being in hand; nothing when the owner has just called. */
    private double keep(Ally a, long now) { return urged ? 0 : (w.keep + (now < a.pledged ? w.pledge : 0)) * a.trait.patience(); }
}
