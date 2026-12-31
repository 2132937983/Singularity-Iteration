package com.miophas.singularity_iteration.common.armory.mind;

import java.util.List;

/**
 * The flight of one Wingman, tick by tick: to a place, with the owner, round an enemy. It gives the velocity for the next tick; who
 * calls it moves the body and swings the weapon. One is kept per Wingman, for the way it is on goes on over many ticks.
 */
public final class Flier {
    /** Half a body's width in the squeezed space of {@link Deconflict}, and how far ahead it looks for the others, ticks. */
    public static final double RADIUS = 0.52, OWNER_RADIUS = 0.6;
    static final double HORIZON = 9;

    public final Avoid avoid;
    public final Approach approach = new Approach();
    private V3 spot;
    private int spotFor = Contact.NOBODY;
    private long spotAt = Long.MIN_VALUE / 2;
    private int shut;

    // a run past the enemy
    private boolean running, out;
    private V3 turnAt;
    private long legSince;
    private int runs;

    private final Budget pool;

    public Flier() { this(null); }
    /** {@code pool}: what looking aside and choosing places may cost all Wingmen together in a tick (null: no limit). */
    public Flier(Budget pool) { this.pool = pool; avoid = new Avoid(pool); }

    /** What the flight at an enemy came to this tick. */
    public record Leg(V3 vel, Approach.Way way, boolean out, double contact) { }

    /** The enemy as a flight needs it: where its feet are and will be, how it moves, where it looks, how big it is. */
    public record Foe(int id, V3 feet, V3 vel, V3 look, double width, double height) {
        V3 middle() { return feet.add(0, height * 0.5, 0); }
    }

    // ---- to a place

    /** The velocity for the next tick on the way to {@code g}. */
    public V3 go(Terrain ground, V3 feet, V3 vel, FlightLaw.Goal g, FlightLaw.Limits l, List<Deconflict.Other> others, double upCost, long now) {
        V3 want = FlightLaw.want(feet, vel, g, l);
        return fly(ground, feet, vel, want, l, g.through() ? 16 : feet.dist(g.at()) + 0.3, others, upCost, now);
    }

    /** The velocity for the next tick when it would like to have {@code want}. */
    public V3 fly(Terrain ground, V3 feet, V3 vel, V3 want, FlightLaw.Limits l, double need, List<Deconflict.Other> others, double upCost, long now) {
        want = avoid.steer(ground, feet, vel, want, l, need, upCost, now);
        if (!others.isEmpty()) {
            V3 clear = Deconflict.clear(feet, vel, RADIUS, want, l.top(), others, HORIZON);
            // giving way must not lead into a wall
            double push = clear.dist2(want), len = clear.len();
            if (push > 1.0E-6 && len > 0.05 && ground.sweep(feet, clear.mul(1 / len), len + 0.2) < len) {
                // 0.1.11.450: between two walls it makes room along its way, not beside it: faster for the one behind, slower for the one ahead
                V3 way = want.unit();
                double along = clear.dot(way);
                clear = want.len() < 0.02 ? want.mul(0.4) : way.mul(Math.max(0.25 * want.len(), Math.min(l.top(), along)));
            }
            want = clear;
        }
        return avoid.next(ground, feet, vel, want, l);
    }

    // ---- at an enemy, to strike it

    /**
     * The next tick of closing in on {@code e}, to {@code gap} blocks between the middles. {@code ready}: a blow could be struck now.
     */
    public Leg close(Terrain ground, V3 feet, V3 vel, Foe e, double gap, boolean ready, Approach.Moment m, FlightLaw.Limits l,
                     List<Deconflict.Other> others, V3 owner, double upCost, long now) {
        Approach.Way way = approach.pick(m, now);
        V3 mid = e.middle(), to = mid.sub(feet);
        double d = Math.max(0, to.flatLen()), speed = Math.max(0.5, Math.min(l.top(), 0.4 + vel.len()));
        if (way != Approach.Way.RUN) { running = out = false; turnAt = null; runs = 0; }
        else if (!running) { running = true; legSince = now; }      // the clock of a leg starts with the run
        switch (way) {
            case RUN -> { return run(ground, feet, vel, e, gap, ready, m, l, others, upCost, now); }
            case FLANK -> {
                // round to its back: the nearer, the less there is left to go round
                V3 behind = e.look.flat().neg().unitOr(to.flat().neg().unitOr(new V3(1, 0, 0)));
                V3 from = feet.sub(mid).flat().unitOr(behind);
                double cos = from.dot(behind);
                if (cos > 0.55 || d < gap + 0.7) return straight(ground, feet, vel, e, gap, speed, l, others, upCost, now, way);
                double bear = Math.atan2(from.z(), from.x()), goal = Math.atan2(behind.z(), behind.x()), turn = V3.turn(bear, goal);
                if (Math.abs(Math.abs(turn) - Math.PI) < 0.4) turn = Math.abs(turn) * approach.side();   // right in front: either side
                double a = bear + Math.max(-0.8, Math.min(0.8, turn));
                double r = Math.max(gap + 0.8, Math.min(d, 4.5));
                V3 at = mid.add(Math.cos(a) * r, 0, Math.sin(a) * r).mad(e.vel, 4);
                return new Leg(go(ground, feet, vel, FlightLaw.Goal.through(at), l, others, upCost, now), way, false, d / speed);
            }
            case DIVE -> {
                // in from above: the nearer, the lower, and down on it at the end
                double over = Math.min(4, (d - gap) * 0.8), up = d < gap + 1.5 ? 0 : Math.min(over, Math.max(0, ground.above(feet, over + 0.5) - 0.3));
                return straight(ground, feet, vel, new Foe(e.id, e.feet.add(0, up, 0), e.vel, e.look, e.width, e.height), gap, speed, l, others, upCost, now, way);
            }
            default -> { return straight(ground, feet, vel, e, gap, speed, l, others, upCost, now, way); }
        }
    }

    private Leg straight(Terrain ground, V3 feet, V3 vel, Foe e, double gap, double speed, FlightLaw.Limits l, List<Deconflict.Other> others, double upCost,
                         long now, Approach.Way way) {
        V3 meet = FlightLaw.meet(feet, speed, e.middle(), e.vel, 16);
        V3 off = feet.sub(meet).flat();
        double d = off.len();
        V3 at = d <= gap ? new V3(feet.x(), meet.y(), feet.z()) : meet.mad(off, gap / d);
        return new Leg(go(ground, feet, vel, FlightLaw.Goal.with(at, e.vel), l, others, upCost, now), way, false, Math.max(0, d - gap) / speed);
    }

    /** Past it at full speed, striking on the way, then out and round. */
    private Leg run(Terrain ground, V3 feet, V3 vel, Foe e, double gap, boolean ready, Approach.Moment m, FlightLaw.Limits l, List<Deconflict.Other> others,
                    double upCost, long now) {
        V3 mid = e.middle();
        if (out) {
            boolean there = turnAt == null || feet.dist2(turnAt) < 9 || now - legSince > 28;
            if (there && ready || now - legSince > 50) {
                out = false;
                legSince = now;
                if (++runs >= 2) { runs = 0; approach.done(now); }
            } else {
                V3 at = there ? feet.mad(vel.unit(), 3) : turnAt;
                return new Leg(go(ground, feet, vel, there ? FlightLaw.Goal.stop(at) : FlightLaw.Goal.through(at), l, others, upCost, now), Approach.Way.RUN, true, 99);
            }
        }
        double speed = Math.max(0.6, Math.min(l.top(), vel.len() + l.thrust() * 3));
        V3 meet = FlightLaw.meet(feet, speed, mid, e.vel, 14);
        V3 dir = meet.sub(feet);
        double d = dir.len();
        // past its side, not through its middle
        V3 line = dir.flat().unitOr(new V3(1, 0, 0));
        V3 pass = meet.add(-line.z() * gap * 0.8 * approach.side(), 0, line.x() * gap * 0.8 * approach.side());
        if (now - legSince > 70) { approach.failed(now); legSince = now; }
        return new Leg(go(ground, feet, vel, FlightLaw.Goal.through(pass), l, others, upCost, now), Approach.Way.RUN, false, Math.max(0, d - gap) / Math.max(0.3, vel.len()));
    }

    /** The blow of a run has landed or missed: on past it and away. */
    public void past(Terrain ground, V3 feet, V3 vel, V3 enemy, FlightLaw.Limits l, long now) {
        out = true;
        legSince = now;
        approach.side(-approach.side());
        turnAt = Approach.out(enemy, vel, Math.max(0.6, vel.len()), l.side(), approach.side(), ground.above(feet, 6));
    }

    public boolean outbound() { return out; }

    // ---- at an enemy, to shoot at it

    /** The next tick of a shooter at {@code s.enemy}; {@code blocked}: it could not shoot from where it is this tick. */
    public Leg shoot(Terrain ground, V3 feet, V3 vel, int enemy, Firing.Scene s, Approach.Moment m, FlightLaw.Limits l, List<Deconflict.Other> others,
                     boolean blocked, double upCost, long now) {
        Approach.Way way = approach.pick(m, now);
        shut = blocked ? shut + 1 : 0;
        if (enemy != spotFor) { spot = null; spotFor = enemy; }
        switch (way) {
            case CIRCLE, RUN -> {
                V3 from = feet.sub(s.enemy()).flat();
                double d = from.len(), mid = (s.kit().near() + s.kit().far()) * 0.5;
                double r = way == Approach.Way.RUN ? Math.max(4, s.kit().near()) : Math.max(s.kit().near() + 1, Math.min(mid, s.kit().far() - 1));
                double v = way == Approach.Way.RUN ? l.top() : Math.min(l.top() * 0.8, Math.sqrt(l.side() * 0.8 * r));
                double bear = Math.atan2(from.z(), from.x()), step = Math.min(1.1, (way == Approach.Way.RUN ? 9 : 5) * v / Math.max(2, r));
                double up = Math.max(0.5, Math.min(ground.above(feet, 6) + feet.y() - s.enemy().y(), way == Approach.Way.RUN ? 3.2 : 2.6 + 1.2 * Math.sin(now * 0.05)));
                V3 at = s.enemy().add(Math.cos(bear + step * approach.side()) * r, up, Math.sin(bear + step * approach.side()) * r);
                V3 want = at.sub(feet).unit().mul(v);
                V3 next = fly(ground, feet, vel, want, l.top(Math.max(v, 0.3)), 16, others, upCost, now);
                if (avoid.blocked() || shut > 14) { approach.side(-approach.side()); if (shut > 14) { approach.failed(now); shut = 0; } }
                if (d > s.kit().far() * 2) approach.reset();
                return new Leg(next, way, false, 0);
            }
            default -> {
                boolean again = spot == null || now - spotAt >= 8 || shut > 8;
                if (again && (pool == null || pool.take(now, Firing.LINES))) {
                    V3 next = Firing.place(ground, s, shut > 8 ? null : spot);
                    if (shut > 8) { shut = 0; approach.side(-approach.side()); }
                    if (next != null) spot = next;
                    spotAt = now;
                }
                if (spot == null) return new Leg(fly(ground, feet, vel, V3.ZERO, l, 1, others, upCost, now), way, false, 0);
                // never quite still: a slow drift to both sides of the place
                V3 over = s.enemy().sub(spot).flat().unit();
                V3 at = m.foot() ? spot : spot.mad(new V3(-over.z(), 0, over.x()), 0.8 * Math.sin((now + enemy) * 0.08));
                return new Leg(go(ground, feet, vel, FlightLaw.Goal.stop(at), l, others, upCost, now), way, false, 0);
            }
        }
    }

    public V3 spot() { return spot; }
    /** Another plan: forgets the way it was on. */
    public void reset() { avoid.reset(); approach.reset(); spot = null; running = out = false; turnAt = null; runs = 0; shut = 0; }
}
