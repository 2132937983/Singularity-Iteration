// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.mind;

/**
 * 0.1.11.450: whether somebody who falls can be caught, where, and by whom. The body falls by its own law, tick by tick, down to the
 * ground under it; the one who goes for it flies by its {@link FlightLaw.Limits}. So a rescue is judged before it is flown, and one
 * that is too far or too low is not begun by the wrong Wingman.
 */
public final class Fall {
    private Fall() {}

    /** How a body falls: speed gained a tick, what is left of it up and down and to the side, the most it reaches. */
    public record Law(double pull, double drag, double side, double most) {
        /** A player, and a Wingman that was shot down ({@code WingmanHomeward.tickDowned}). */
        public static final Law PLAYER = new Law(0.08, 0.98, 0.91, 3.92), WRECK = new Law(0.07, 1, 0.92, 1.6);

        public V3 next(V3 v) { return new V3(v.x() * side, Math.max(-most, (v.y() - pull) * drag), v.z() * side); }
    }

    /**
     * Where they meet.
     *
     * @param at    where the falling one is then, {@code vel} how it falls there
     * @param in    ticks until then
     * @param spare ticks from then to the ground; the fewer, the closer it is
     * @param room  blocks from there to the ground
     */
    public record Meet(V3 at, V3 vel, int in, int spare, double room) {
        /** The speed at which both come down when he who caught slows the two by {@code brake} a tick; 0 when they stop above the ground. */
        public double lands(double brake) {
            double v = Math.max(0, -vel.y()), left = v * v - 2 * brake * Math.max(0, room);
            return left <= 0 ? 0 : Math.sqrt(left);
        }
    }

    /** Ticks {@code most} at the longest a fall is looked ahead. */
    public static final int AHEAD = 120;

    /** Ticks until the body at {@code at} is on the ground at {@code floor}, or {@code most} when it is not before that. */
    public static int ticks(V3 at, V3 vel, Law law, double floor, int most) {
        for (int t = 1; t <= most; t++) {
            vel = law.next(vel);
            at = at.add(vel);
            if (at.y() <= floor) return t;
        }
        return most;
    }

    /**
     * The first moment {@code who} at {@code pos} gets within {@code reach} of the body, or null when the ground is there first.
     * The way is counted straight: a way round costs time that {@link Meet#spare} has to have.
     */
    public static Meet meet(V3 pos, V3 vel, FlightLaw.Limits l, V3 at, V3 fall, Law law, double floor, double reach, int most) {
        int ground = ticks(at, fall, law, floor, most + 40);
        for (int t = 0; t < Math.min(ground, most); t++) {
            if (there(pos, vel, l, at, t) >= pos.dist(at) - reach) return new Meet(at, fall, t, ground - t, Math.max(0, at.y() - floor));
            fall = law.next(fall);
            at = at.add(fall);
        }
        return null;
    }

    /** Blocks it gets towards {@code to} in {@code t} ticks: what it flies aside now it has to lose first. */
    static double there(V3 pos, V3 vel, FlightLaw.Limits l, V3 to, int t) {
        V3 dir = to.sub(pos).unit();
        double v = vel.dot(dir), across = vel.mad(dir, -v).len();
        double lost = across * across / (2 * Math.max(0.02, l.side()));
        double gain = l.thrust(), up = v < 0 ? l.brake() : gain, run = 0;
        for (int i = 0; i < t; i++) {
            v = Math.min(l.top(), v + (v < 0 ? up : gain));
            run += v;
        }
        return run - lost;
    }
}
