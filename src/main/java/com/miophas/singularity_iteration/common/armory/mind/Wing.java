// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.mind;

/**
 * 0.1.11.450: the body of the formation. {@link Shape} says where the places are; this says how they get from one shape to the next.
 * The squad turned its places with the owner's heading within a tick: at a right angle in full flight the outermost place moved
 * twelve blocks at once, and nobody can be where that is. Here the formation has an inertia of its own: it swings no faster than its
 * outermost Wingman can fly, opens and closes over half a second, and the inner side of a turn waits for the outer one. So the squad
 * draws one curve instead of six corrections.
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
    private V3 at = V3.ZERO, look = new V3(0, 0, 1);
    private int n = 1;

    /** The way the formation points (unit). */
    public V3 axis() { return axis == null ? look : axis; }
    /** 0 to 1: how much of the formation is the corona; and how far off that is. */
    public double corona() { return corona; }
    public double radius() { return radius; }

    /** One tick for {@code many} Wingmen. */
    public void step(Moves m, Wearer w, int many) {
        n = Math.max(1, many);
        at = m.at;
        look = m.look.flat().unitOr(look);
        double speed = m.vel.len();
        spread = near(spread, Shape.open(speed), OPENS);
        tight += (m.tight - tight) * 0.1;
        bank += (m.bank * Math.max(0.25, Math.min(1, (speed - HEADS) / (HEADED - HEADS))) - bank) * 0.3;
        scatter += ((m.braking ? 1 : 0) - scatter) * (m.braking ? 0.35 : 0.12);
        if (scatter < 0.005) scatter = 0;
        lee = Math.max(0, Math.min(1, lee + (m.lee && !m.braking ? LEE_IN : -LEE_OUT)));
        back = near(back, w.doing() == Wearer.Doing.WORK && speed < HEADS ? 1 : 0, 0.03);
        swing(m, speed);
        ring(w);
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
    public V3 place(int i) {
        V3 p = corona >= 1 ? null : Shape.flight(at, axis(), spread, bank, i, tight, scatter, lee);
        if (p != null && back > 0) p = p.mad(axis(), -BACK * back).add(0, 0.4 * back, 0);
        return corona <= 0 ? p : p == null ? Shape.corona(at, look, i, n, radius, phase) : p.lerp(Shape.corona(at, look, i, n, radius, phase), corona * corona * (3 - 2 * corona));
    }
}
