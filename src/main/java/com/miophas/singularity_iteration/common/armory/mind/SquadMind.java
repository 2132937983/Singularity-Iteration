package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The common mind of one owner's squad. The game (or the lab) tells it what is seen and who is there, then calls {@link #tick} once a
 * tick; afterwards each {@link Ally} has its {@link Job}. Everything between ticks is kept here, nothing in statics.
 */
public final class SquadMind {
    public final Picture picture = new Picture();
    public final Nerve nerve = new Nerve();
    public final Tactics tactics;
    public final Turns turns = new Turns();
    public final Trail trail = new Trail();

    private final Map<Integer, Ally> allies = new HashMap<>();
    private final List<Ally> present = new ArrayList<>();
    private int[] ranks;
    private List<Integer> rankedIds = List.of();
    private Owner owner = Owner.at(V3.ZERO);
    private long time = Long.MIN_VALUE / 2;
    private Nerve.Posture before = Nerve.Posture.FIGHT;

    public SquadMind() { this(new Tactics()); }
    public SquadMind(Tactics tactics) { this.tactics = tactics; }

    /** What a guard fights from its post now ({@link Tactics#ward}), or null. */
    public Contact ward(Ally a) { return Tactics.ward(picture, present, a, owner, time); }

    /** What {@code a} fights by the post {@code o.guard()} it was sent to, within {@code wide} blocks of it ({@link Tactics#post}), or null. */
    public Contact post(Ally a, Owner o, double wide) { return tactics.post(picture, present, a, o, wide, time); }

    /** What changed, for the owner's display and the observer: the newest last. */
    public record Note(long at, int who, Job from, Job to, Nerve.Posture posture) { }

    private final Deque<Note> notes = new ArrayDeque<>();
    private static final int NOTES = 64;

    /** The Wingman {@code id}, made on first use. */
    public Ally ally(int id) { return allies.computeIfAbsent(id, Ally::new); }

    /** 0.1.11.450: those of the squad that take no jobs: they fall, hang on a line or fly home. Told each tick; and whether there is sky over the owner. */
    private List<Errand.Stray> strays = List.of();
    private boolean open;
    private Wearer.Stage stage = Wearer.Stage.STEADY;

    public void strays(List<Errand.Stray> now, boolean open) {
        if (now.size() != strays.size()) tactics.stir();
        else for (int i = 0; i < now.size(); i++) if (now.get(i).id() != strays.get(i).id() || now.get(i).state() != strays.get(i).state()) tactics.stir();
        strays = List.copyOf(now);
        this.open = open;
    }

    public List<Errand.Stray> strays() { return strays; }

    /** The one {@code a} goes to catch, where they meet: null when there is none or it comes too late. */
    public Fall.Meet meet(Ally a) {
        Job j = a.job;
        return j.kind() != Job.Kind.CATCH ? null : new Errand(j.kind(), j.on(), a.pos, 0, j.why()).meet(a, strays);
    }

    public Collection<Ally> squad() { return present; }
    public Owner owner() { return owner; }
    public Deque<Note> notes() { return notes; }

    /** This tick's squad: those not named any more are gone. */
    public void muster(List<Ally> here) {
        if (!present.equals(here)) tactics.stir();
        present.clear();
        present.addAll(here);
        for (Iterator<Ally> it = allies.values().iterator(); it.hasNext(); ) if (!here.contains(it.next())) it.remove();
    }

    /** 0.1.11.450: somebody goes for the owner now, near enough to matter: whoever is busy with something else should be quick about it. */
    public boolean pressed() {
        for (Contact c : picture.all()) if (c.sight().prey() == Owner.ID && c.known(time) == Contact.Known.SEEN && c.where(time).dist(owner.pos()) < 10) return true;
        return false;
    }

    /** One tick: the picture fades, the odds are weighed, and when it is time the work is shared out. True when it was. */
    public boolean tick(Owner o, double leash, long now) {
        if (now < time) { picture.clear(); ranks = null; }                    // another world's clock
        time = now;
        owner = o;
        trail.walk(o.pos());
        picture.tick(now);
        // 0.1.11.450: the suit changed: the squad answers that now, not at its next plan
        if (o.wearer().stage() != stage) { stage = o.wearer().stage(); if (o.wearer().closing() || o.wearer().surging()) tactics.urge(); else tactics.stir(); }
        for (Ally a : present) if (a.job.kind().hunts() && a.job.on() >= 0 && picture.get(a.job.on()) == null) { lose(a, now); tactics.stir(); }
        if (!tactics.due(now)) return false;
        Nerve.Posture p = nerve.weigh(picture, present, o.guard(), o.health(), o.wearer(), now);
        Job[] had = new Job[present.size()];
        for (int i = 0; i < had.length; i++) had[i] = present.get(i).job;
        tactics.plan(picture, nerve, present, strays, open, o, leash, now);
        for (int i = 0; i < had.length; i++) if (!had[i].same(present.get(i).job)) note(new Note(now, present.get(i).id, had[i], present.get(i).job, p));
        before = p;
        return true;
    }

    private void lose(Ally a, long now) {
        note(new Note(now, a.id, a.job, Job.ESCORT, before));
        a.job = Job.ESCORT;
        a.since = now;
        a.pledged = now;
    }

    private void note(Note n) {
        notes.addLast(n);
        if (notes.size() > NOTES) notes.removeFirst();
    }

    /**
     * {@code a} could not do its work on {@code on}: it leaves that to the others for a while, and they hear of it. {@code much}: 1 for
     * a plain failure.
     */
    public void failed(Ally a, Job.Kind kind, int on, double much, long now) {
        for (Ally o : present) o.setbacks.add(kind, on, o == a ? much : much * 0.35, now);
        tactics.stir();
    }

    /** An enemy is gone for good. */
    public void down(int id) {
        picture.drop(id);
        for (Ally a : present) a.setbacks.clear(Job.Kind.STRIKE, id);
        tactics.stir();
    }

    /**
     * The place in the formation of the Wingman {@code id} (0 first), when all who follow are to take {@code places}: dealt out once
     * a tick for all of them.
     */
    public int rank(int id, List<Ally> following, List<V3> places) {
        List<Integer> ids = new ArrayList<>(following.size());
        List<V3> at = new ArrayList<>(following.size());
        for (Ally a : following) { ids.add(a.id); at.add(a.pos); }
        int i = ids.indexOf(id);
        if (i < 0) return -1;
        if (ranks == null || !ids.equals(rankedIds)) { ranks = Shape.ranks(at, places, null); rankedIds = ids; rankedAt = time; }
        else if (time - rankedAt >= 10) { ranks = Shape.ranks(at, places, ranks); rankedAt = time; }
        return ranks[i];
    }

    private long rankedAt = Long.MIN_VALUE / 2;
}
