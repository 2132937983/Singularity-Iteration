// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.mind;

/**
 * 0.1.11.450: the body of the formation. {@link Shape} says where the places are; this says how they get from one shape to the next.
 * The squad turned its places with the owner's heading within a tick: at a right angle in full flight the outermost place moved
 * twelve blocks at once, and nobody can be where that is. Here the formation has an inertia of its own: it swings no faster than its
 * outermost Wingman can fly, opens and closes over half a second, and the inner side of a turn waits for the outer one. So the squad
 * draws one curve instead of six corrections.
 *
 * <p>It has a body, too: a point that flies after the owner with what a Wingman can do, a little less. When the owner turns on the
 * spot at full speed nobody can stay beside them; then all of them swing wide together and come back together, where six places that
 * jumped to the other side made each of them overshoot by itself.
 *
 * <p>In flight every place is beside the way the owner has flown, not beside a line drawn through the owner: round a bend the ones
 * behind come round the bend where it is. And it takes the room there is: between two walls the wedge folds until all fly in a row on
 * the owner's own way, and behind them it opens again. What lies ahead of a place is known, for the owner has been there.
 *
 * <p>The corona is the formation round an owner in the totality: a ring that stands off while they need nobody, and closes like an
 * iris in the last seconds, so that it is shut when the suit goes dark.
 */
public final class Wing {
    /**
     * What the owner does.
     *
     * @param look    where they look, level and unit
     * @param bank    how far they roll, degrees
     * @param still   they stand
     * @param braking they throw themselves against the air: the squad fans out past them
     * @param lee     they tear the phase open: there is a lee to fly in
     * @param tight   1, or less for a squad that keeps closer
     */
    public record Moves(V3 at, V3 vel, V3 look, double bank, boolean still, boolean braking, boolean lee, double tight) { }

    /** Speeds between which the formation takes the way flown for the way looked. */
    public static final double HEADS = 0.4, HEADED = 0.9;
    /** Radians the look may be off, and ticks it is, before a formation round one who stands turns after it. */
    static final double AWAY = Math.toRadians(75);
    static final int AWAY_FOR = 20;
    /** Blocks a tick that a Wingman has to spare for the swing of its place, and what every block a tick of the owner adds. */
    static final double SWING = 0.16, SWING_FLYING = 0.9;
    /** Radians a tick at the most round an owner who walks. */
    static final double ON_FOOT = 0.07;
    /** Radians a tick by which the swing gathers way, so that no turn begins or ends with a jerk. */
    static final double GATHERS = 0.04;
    /** The most of the opening of the wedge that one tick brings. */
    static final double OPENS = 0.045, LEE_IN = 0.05, LEE_OUT = 0.12;
    /** Blocks the squad steps back from an owner who digs or builds: out of the way of the tool and of what they look at. */
    static final double BACK = 1.5;
    /** Blocks off the owner: the corona at its widest, and shut. */
    public static final double WIDE = 7.5, SHUT = 2.5;

    private V3 axis;
    private double swing, spread, scatter, lee, bank, corona, radius = WIDE, phase, tight = 1, back;
    private int away;
    private boolean turning;

    /** The way the owner has flown; 0 to 1: how much the places go by it. */
    private final Trail way = new Trail();
    private double along;
    /** How fast it bends to that way, how fast it folds and opens again (of the whole, a tick), and blocks kept from a wall. */
    static final double BENDS = 0.05, FOLDS = 0.2, UNFOLDS = 0.035, WALL = 0.45;
    /** Ticks it looks ahead for a place, and in how many ticks it has asked for all of them. */
    static final double AHEAD = 11;
    static final int ROUND = 3;
    private final V3[] heads = new V3[Shape.MOST], seats = new V3[Shape.MOST], seen = new V3[Shape.MOST], placed = new V3[Shape.MOST], pace = new V3[Shape.MOST];
    private final double[] room = new double[Shape.MOST], asked = new double[Shape.MOST];
    private final long[] until = new long[Shape.MOST];
    /** How high the upper one of a folded pair flies, and how high it can. */
    static final double STACK = 2.5;
    private final double[] lid = new double[Shape.MOST];
    { open(); }

    /** Nothing is known of what stands in the way: all have the room they want. */
    private void open() {
        java.util.Arrays.fill(heads, null);
        java.util.Arrays.fill(seen, null);
        java.util.Arrays.fill(room, 1);
        java.util.Arrays.fill(asked, 1);
        java.util.Arrays.fill(lid, STACK);
    }
    private long ticks;
    private V3 at = V3.ZERO, look = new V3(0, 0, 1);
    /** The places of those who follow, and all that are taken. */
    private int n = 1, every = 1;
    /** The body of the formation and how it moves; {@code at} is where the owner is. */
    private V3 body, drift = V3.ZERO;
    /** What of a Wingman's push and turn the body uses: the rest is theirs, to keep their places in it. */
    static final double SHARE = 0.9;

    /** The point the places are reckoned from. */
    public V3 body() { return body == null ? at : body; }

    private void follow(Moves m, double speed, Terrain ground) {
        if (body == null || body.dist(m.at) > Escort.JUMP * 2 || m.at.dist(at) > Escort.JUMP) { body = m.at; drift = m.vel; return; }
        double now = drift.len();
        FlightLaw.Limits l = m.lee || speed > Escort.MOST_SPEED ? Escort.wake(speed, now, 0.1, 0.1) : Escort.limits(speed, now, 0.1, 0.1);
        l = new FlightLaw.Limits(l.top(), l.thrust() * SHARE, l.brake() * SHARE, l.side() * SHARE);
        drift = FlightLaw.step(drift, FlightLaw.want(body, drift, FlightLaw.Goal.with(m.at, m.vel), l), l);
        body = body.add(drift);
        V3 off = body.sub(m.at);
        double d = off.len();
        if (d < 0.05 || m.still && d < 0.12) { body = m.at; drift = m.vel; }
        else if (d > 0.6) {      // it is no ghost: a wall between it and the owner brings it back to their way
            double free = ground.sweep(m.at, off.mul(1 / d), d);
            if (free < d - 0.01) { body = m.at.mad(off, Math.max(0, free - WALL) / d); drift = m.vel; }
        }
    }

    /** The way the formation points (unit). */
    public V3 axis() { return axis == null ? look : axis; }
    /** 0 to 1: how much of the formation is the corona; and how far off that is. */
    public double corona() { return corona; }
    public double radius() { return radius; }

    /** 0 to 1: how much of its breadth place {@code i} has. */
    public double room(int i) { return room[Math.floorMod(i, Shape.MOST)]; }

    /** One tick for {@code many} Wingmen, under the open sky. */
    public void step(Moves m, Wearer w, int many) { step(m, w, many, Terrain.OPEN); }

    /** The same between what stands on {@code ground}. */
    public void step(Moves m, Wearer w, int many, Terrain ground) { step(m, w, many, many, ground); }

    /** {@code many} follow in the first places; {@code all} have one: who does something else flies in one of the rest when it has nowhere to be. */
    public void step(Moves m, Wearer w, int many, int all, Terrain ground) {
        n = Math.max(1, many);
        every = Math.min(Shape.MOST, Math.max(n, all));
        double speed = m.vel.len();
        follow(m, speed, ground);
        at = m.at;
        look = m.look.flat().unitOr(look);
        spread = near(spread, Shape.open(speed), OPENS);
        tight += (m.tight - tight) * 0.1;
        bank += (m.bank * Math.max(0.25, Math.min(1, (speed - HEADS) / (HEADED - HEADS))) - bank) * 0.3;
        scatter += ((m.braking ? 1 : 0) - scatter) * (m.braking ? 0.35 : 0.12);
        if (scatter < 0.005) scatter = 0;
        lee = Math.max(0, Math.min(1, lee + (m.lee && !m.braking ? LEE_IN : -LEE_OUT)));
        back = near(back, w.doing() == Wearer.Doing.WORK && speed < HEADS ? 1 : 0, 0.03);
        swing(m, speed);
        ring(w);
        way.walk(body);
        along = near(along, corona >= 1 ? 0 : Math.max(0, Math.min(1, (speed - HEADS) / (HEADED - HEADS))), BENDS);
        ticks++;
        for (int i = 0; i < Shape.MOST; i++) seats[i] = along <= 0 || i >= every ? null : bent(i, speed, ground);
        if (along <= 0) open();
        for (int i = 0; i < Shape.MOST; i++) {
            V3 p = i < every ? reckon(i) : null, was = placed[i];
            // its own way: round a bend the outer ones fly faster than the owner, the inner ones slower
            pace[i] = p == null || was == null || p.dist(was) > speed * 2 + 1 ? m.vel : p.sub(was);
            placed[i] = p;
        }
    }

    /** How place {@code i} moves, blocks a tick. */
    public V3 pace(int i) { return i >= 0 && i < Shape.MOST && pace[i] != null ? pace[i] : V3.ZERO; }

    /** Place {@code i} beside the way the owner has flown, or null when that is not long enough. */
    private V3 bent(int i, double speed, Terrain ground) {
        V3 o = Shape.offset(spread, i, tight, scatter, lee);
        // on the way somewhere nobody flies abreast of the owner: from behind, what comes is known
        o = new V3(o.x(), o.y(), Math.min(o.z(), Shape.wedge(i)[2] * tight * (1 - lee) + o.z() * lee));
        // folded, each pair flies one over the other on the owner's own way; under a low roof all of them one behind the other
        double shut = Math.max(0, Math.min(1, (0.75 - room[i]) / 0.4)), low = Math.max(0, Math.min(1, (STACK - lid[i]) / 1.2)), high = i % 2 == 0 ? 0.4 : Math.max(0.4, Math.min(STACK, lid[i]));
        double back = Math.max(0.3, -o.z()) * (1 - shut * low) + Shape.row(i) * shut * low;
        V3 base = way.back(body, back), to = heading(back);
        if (base == null || to == null) { heads[i] = null; return null; }
        double wide = Math.max(2, Math.sqrt(o.x() * o.x() + o.y() * o.y()));
        heads[i] = heads[i] == null ? to : turned(heads[i], to, Math.min(0.5, (SWING + SWING_FLYING * speed) / wide));
        if ((ticks + i) % ROUND == 0) ask(i, back, speed, o, ground);
        room[i] = asked[i] < room[i] ? Math.max(asked[i], room[i] - FOLDS) : Math.min(asked[i], room[i] + UNFOLDS);
        return base.add(Shape.aside(heads[i], bank * room[i], o.x() * room[i], o.y() + (high - o.y()) * shut));
    }

    /**
     * How much room place {@code i} will have when it is where the owner was not long ago: out to the side from their way, and along
     * the line it will fly since it was asked last, so that no pillar is between two looks. A wall that was seen counts until it is past.
     */
    private void ask(int i, double back, double speed, V3 o, Terrain ground) {
        double there = Math.max(0.3, back - speed * AHEAD);
        V3 base = way.back(body, there), on = heading(there);
        if (base == null || on == null) { seen[i] = null; return; }
        V3 out = Shape.aside(on, bank, o.x(), o.y()), now = base.add(out), was = seen[i];
        double free = room(ground, base, on, o), roof = free >= 1 ? STACK : Math.min(STACK, ground.above(base, STACK + 0.2) - 0.2);
        if (roof < lid[i]) lid[i] = roof; else if (ticks >= until[i]) lid[i] = Math.min(roof, lid[i] + 0.4);
        seen[i] = free >= 1 ? now : null;
        if (free >= 1 && was != null) {
            V3 line = was.sub(now);
            double d = line.len(), clear = d < 0.2 ? d : ground.sweep(now, line.mul(1 / d), d);
            if (clear < d - 0.01) {      // something stands between: how far out is it?
                double at2 = Math.min(back + 4, there + clear + 0.8);
                V3 b = way.back(body, at2), h = heading(at2);
                free = b == null || h == null ? 0.4 : Math.min(0.8, room(ground, b, h, o));
            }
        }
        if (free <= asked[i] || ticks >= until[i]) {
            if (free < 1) until[i] = ticks + (long) AHEAD + ROUND + 2;
            asked[i] = free;
        } else if (free < 1) until[i] = Math.max(until[i], ticks + (long) AHEAD);
    }

    /** The way the owner flew where it is {@code back} blocks behind them, or null. */
    private V3 heading(double back) {
        V3 a = way.back(body, Math.max(0, back - 1.6)), b = way.back(body, back + 1.6);
        return a == null || b == null || a.dist(b) < 0.4 ? null : a.sub(b).unit();
    }

    private static V3 turned(V3 a, V3 to, double most) {
        double off = Math.acos(Math.max(-1, Math.min(1, a.dot(to))));
        return off <= most ? to : round(a, to, most);
    }

    /** How much of the way out to its place, from the owner's own way at {@code base}, a body gets. */
    private double room(Terrain ground, V3 base, V3 head, V3 o) {
        V3 out = Shape.aside(head, bank, o.x(), o.y());
        double d = out.len();
        if (d < 0.1) return 1;
        double free = ground.sweep(base, out.mul(1 / d), d + WALL);
        return free >= d + WALL - 0.01 ? 1 : Math.max(0, (free - WALL) / d);
    }

    private static double near(double a, double to, double most) { return a + Math.max(-most, Math.min(most, to - a)); }

    private void swing(Moves m, double speed) {
        double heads = Math.max(0, Math.min(1, (speed - HEADS) / (HEADED - HEADS)));
        V3 to = heads <= 0 ? look : look.lerp(m.vel.unit(), heads).unitOr(m.vel.unit());
        if (axis == null) { axis = to; return; }
        double off = Math.acos(Math.max(-1, Math.min(1, axis.dot(to))));
        away = off > AWAY ? away + 1 : 0;
        if (m.still) {
            if (away >= AWAY_FOR) turning = true;
            if (off < 0.04) turning = false;
            if (!turning) { swing = 0; return; }
        } else turning = false;
        // as fast as the outermost can follow, and no faster than it can still stop at the end
        double most = Math.min(0.4, (SWING + SWING_FLYING * speed) / reach());
        // on foot a look aside does not swing the squad round
        most = ON_FOOT + Math.max(0, most - ON_FOOT) * heads;
        swing = Math.min(Math.min(most, swing + GATHERS), Math.sqrt(2 * GATHERS * off));
        axis = off <= swing ? to : round(axis, to, swing);
    }

    /** {@code a} turned by {@code much} towards {@code b}; through the level when they are opposite. */
    static V3 round(V3 a, V3 b, double much) {
        V3 across = b.mad(a, -a.dot(b));
        if (across.len() < 1.0E-3) across = Math.abs(a.y()) < 0.9 ? new V3(-a.z(), 0, a.x()) : new V3(1, 0, 0);
        return a.mul(Math.cos(much)).mad(across.unit(), Math.sin(much)).unitOr(a);
    }

    /** Blocks from the owner to the outermost place that is taken. */
    double reach() {
        double most = 2;
        for (int i = 0; i < Math.min(n, Shape.MOST); i++) {
            double[] a = Shape.rest(i), b = Shape.wedge(i), c = Shape.wake(i);
            double s = Math.min(1, spread), x = (a[0] + (b[0] - a[0]) * s) * (1 - lee) + c[0] * lee, z = (a[2] + (b[2] - a[2]) * s) * (1 - lee) + c[2] * lee;
            most = Math.max(most, Math.sqrt(x * x + z * z));
        }
        return most;
    }

    private void ring(Wearer w) {
        boolean on = w.surging() || w.closing();
        corona = near(corona, on ? 1 : 0, 0.05);
        double to = w.surging() ? WIDE : w.stage() == Wearer.Stage.WANES ? SHUT + (WIDE - SHUT) * Math.min(1, w.left() / Wearer.CLOSING) : w.dark() ? SHUT : radius;
        radius = near(radius, to, 0.16);
        if (corona <= 0) radius = WIDE;
        // wide and slow, close and quicker: the same speed for those who fly it
        phase += 0.16 / Math.max(SHUT, radius) * Math.min(1, corona * 2);
        if (phase > Math.PI * 2) phase -= Math.PI * 2;
    }

    /** Place {@code i}, under the open sky. */
    public V3 place(int i) { return i >= 0 && i < Shape.MOST && placed[i] != null ? placed[i] : reckon(i); }

    private V3 reckon(int i) {
        V3 p = corona >= 1 ? null : Shape.flight(body(), axis(), spread, bank, i, tight, scatter, lee);
        if (p != null && back > 0) p = p.mad(axis(), -BACK * back).add(0, 0.4 * back, 0);
        if (p != null && i >= 0 && i < seats.length && seats[i] != null) p = p.lerp(seats[i], along * along * (3 - 2 * along) * (1 - scatter));
        if (corona <= 0) return p;
        V3 c = Shape.corona(at, look, i, i < n ? n : every, radius, phase);
        return p == null ? c : p.lerp(c, corona * corona * (3 - 2 * corona));
    }
}
