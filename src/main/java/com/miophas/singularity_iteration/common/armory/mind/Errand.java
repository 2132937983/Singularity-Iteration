// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.450: work that is not about an enemy: a squadmate falls, one runs dry, the owner's suit is empty, or nothing happens and
 * somebody should keep watch. {@link #all} finds what there is to do; the {@link Tactics} weigh it against the fight in one plan, so
 * nobody leaves the owner to die for a wreck, and nobody lets a mate fall for the sake of a zombie.
 *
 * @param kind  what is to be done
 * @param on    for whom
 * @param at    where they are
 * @param worth what it is worth to the squad
 */
public record Errand(Job.Kind kind, int on, V3 at, double worth, Job.Why why) {

    /** One of the squad that takes no jobs now: it falls, hangs on another's line, or is on its way home. {@code floor}: the height (y) of the ground under it. */
    public record Stray(int id, V3 pos, V3 vel, State state, double floor, int by) {
        public enum State { FALLS, HANGS, HOMEWARD }
    }

    /** Seconds of flight under which one is short, and that another must have to give (and keep). */
    public static final double SHORT = 45, ENOUGH = 120, SPARE = 200;
    /** Charge of the owner's suit under which the squad gives of its own. */
    public static final double OWNER_SHORT = 0.08;
    /** Ticks without an enemy after which one goes on watch, and the most it stays there. */
    static final int CALM = 160, SHIFT = 700, OFF = 900;
    /** Blocks a catcher needs to be near to take hold. */
    public static final double GRASP = 1.7;
    /** Ticks a fall is looked ahead: a wreck comes down after 80 at the latest. */
    static final int SOON = 70;

    /**
     * What there is to do. {@code quietSince}: since when nothing threatens; {@code open}: there is sky over the owner.
     */
    static List<Errand> all(List<Ally> squad, List<Stray> strays, Owner owner, double danger, long quietSince, boolean open, long now) {
        List<Errand> out = new ArrayList<>();
        for (Stray s : strays) {
            if (s.state != Stray.State.FALLS || s.by != Contact.NOBODY) continue;
            // an owner who is bare and under attack comes first: it is less worth then, not worthless
            out.add(new Errand(Job.Kind.CATCH, s.id, s.pos, 175 - 90 * danger * (0.4 + 0.6 * owner.bare()), Job.Why.MATE_FALLS));
        }
        if (owner.wearer().power() < OWNER_SHORT)
            out.add(new Errand(Job.Kind.FEED, Owner.ID, owner.pos(), owner.bare() > 0.9 ? 62 : 40, Job.Why.RUNS_DRY));
        for (Ally a : squad)
            if (a.endurance >= 0 && a.endurance < (fed(squad, a) ? ENOUGH : SHORT)) out.add(new Errand(Job.Kind.FEED, a.id, a.pos, 22, Job.Why.RUNS_DRY));
        int able = 0;
        for (Ally a : squad) if (a.free && a.linked && a.only == null) able++;
        // once somebody is out there, a few steps of the owner do not call them back
        if (open && able >= 2 && now - quietSince > CALM && owner.vel().len() < (out(squad) ? 0.32 : 0.06) && !owner.wearer().hidden())
            out.add(new Errand(Job.Kind.PICKET, Contact.NOBODY, owner.pos().add(0, 6, 0), 14, Job.Why.QUIET));
        return out;
    }

    private static boolean out(List<Ally> squad) {
        for (Ally a : squad) if (a.job().kind() == Job.Kind.PICKET) return true;
        return false;
    }

    private static boolean fed(List<Ally> squad, Ally who) {
        for (Ally a : squad) if (a.job().kind() == Job.Kind.FEED && a.job().on() == who.id) return true;
        return false;
    }

    /** What {@code a} gains by it, or minus infinity when it cannot do it. {@code way}: what the way there costs. */
    double gain(Ally a, List<Stray> strays, double way, long now) {
        boolean has = a.job().kind() == kind && a.job().on() == on;
        return switch (kind) {
            case CATCH -> {
                if (a.stage.ordinal() >= Frame.Stage.GRAVE.ordinal() || a.tows != Contact.NOBODY) yield Double.NEGATIVE_INFINITY;
                Fall.Meet m = meet(a, strays);
                // one on its way does not turn round because the sum says it will be a hair late
                if (m == null) yield has ? 20 : Double.NEGATIVE_INFINITY;
                yield worth - 1.1 * m.in() - (m.spare() < 6 ? 25 : 0) + (a.kit.core() == Kit.Core.GRAVITY ? 12 : a.kit.core() == Kit.Core.PROPULSION ? 6 : 0) - 40 * (1 - a.health)
                    + (a.job().kind().fights() ? 0 : 10);
            }
            case FEED -> {
                boolean free = a.endurance < 0;                                    // its flight costs nothing
                if (a.id == on || !a.gives || !free && a.endurance < (has ? ENOUGH : SPARE) || a.stage.ordinal() >= Frame.Stage.GRAVE.ordinal()) yield Double.NEGATIVE_INFINITY;
                yield worth - way + (a.kit.core() == Kit.Core.SOLAR ? 10 : 0) + (free ? 6 : Math.min(8, a.endurance / 200));
            }
            case PICKET -> {
                if (!a.linked || a.stage.ordinal() >= Frame.Stage.LIMITED.ordinal() || a.endurance >= 0 && a.endurance < SPARE) yield Double.NEGATIVE_INFINITY;
                boolean on = a.job().kind() == Job.Kind.PICKET;
                if (on ? now - a.since() > SHIFT : now - a.watched < OFF) yield -30;     // somebody else's turn
                yield worth - 0.4 * way + (a.kit.eyes() ? 8 : 0) + 4 * a.trait.patience() + (on ? 12 : 0);
            }
            default -> Double.NEGATIVE_INFINITY;
        };
    }

    /** Where {@code a} meets the one that falls, or null when it comes too late. */
    Fall.Meet meet(Ally a, List<Stray> strays) {
        for (Stray s : strays) if (s.id == on) {
            FlightLaw.Limits l = Tow.rush(new FlightLaw.Limits(a.kit.top(), a.kit.thrust(), a.kit.brake(), a.kit.side()));
            return Fall.meet(a.pos, a.vel, l, s.pos, s.vel, Fall.Law.WRECK, s.floor, GRASP, SOON);
        }
        return null;
    }

    /** The round of a watch at {@code now}: a wide circle over the owner, not the same height all the way. */
    public static V3 round(V3 owner, int who, long now, double wide) {
        double a = now * 0.028 + who * 2.4;
        return owner.add(Math.cos(a) * wide, 6.5 + 1.6 * Math.sin(a * 0.5 + who), Math.sin(a) * wide);
    }
}
