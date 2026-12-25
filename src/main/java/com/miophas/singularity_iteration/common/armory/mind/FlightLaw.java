package com.miophas.singularity_iteration.common.armory.mind;

import java.util.List;

/**
 * How a body with mass gets where it wants to be. The Wingman can push hardest along its flight, brakes harder than it speeds up and
 * turns with a limited side force, so its way has a turning circle ({@code speed^2 / side}) and a braking distance. The law looks
 * at both before it picks a speed: it never flies faster than it can stop or turn in the room that is left.
 *
 * <p>All in blocks and ticks. Nothing here knows of walls ({@link Avoid}) or of the others ({@link Deconflict}).
 */
public final class FlightLaw {
    private FlightLaw() {}

    /** What the body can do: top speed, and the most its speed gains, loses and turns in a tick. */
    public record Limits(double top, double thrust, double brake, double side) {
        public Limits top(double t) { return new Limits(t, thrust, brake, side); }
        public Limits scaled(double k) { return new Limits(top * k, thrust * k, brake * k, side * k); }
    }

    /**
     * Where to: a place, the velocity to have there (a place that moves, or a run that goes on), and whether it stops there or flies
     * {@code through}.
     */
    public record Goal(V3 at, V3 vel, boolean through) {
        public static Goal stop(V3 at) { return new Goal(at, V3.ZERO, false); }
        public static Goal with(V3 at, V3 vel) { return new Goal(at, vel, false); }
        public static Goal through(V3 at) { return new Goal(at, V3.ZERO, true); }
    }

    /** Below this speed it turns on the spot. */
    static final double HOVER = 0.22;

    /** The fastest speed from which it stops within {@code d} blocks, losing {@code brake} a tick (counted in whole ticks). */
    public static double stopFrom(double d, double brake) {
        if (d <= 0) return 0;
        return Math.min(d, Math.sqrt(brake * brake * 0.25 + 2 * brake * d) - brake * 0.5);
    }

    /** Blocks it takes to stop from {@code speed}. */
    public static double stopping(double speed, double brake) { return speed * speed / (2 * Math.max(1.0E-6, brake)) + speed * 0.5; }

    /** The fastest speed at which it can still turn onto something {@code to} away, flying along {@code vel}. */
    public static double turnFor(V3 vel, V3 to, double side) {
        double v = vel.len(), d = to.len();
        if (v < HOVER || d < 1.0E-4) return Double.MAX_VALUE;
        double cos = vel.dot(to) / (v * d);
        double sin = Math.sqrt(Math.max(0, 1 - cos * cos));
        // the circle that touches the flight here and goes through the place
        double r = cos <= 0 ? d * 0.5 : d / Math.max(1.0E-3, 2 * sin);
        return Math.sqrt(side * r);
    }

    /** The velocity it would like to have now, on the way to {@code g}. */
    public static V3 want(V3 pos, V3 vel, Goal g, Limits l) {
        V3 to = g.at.sub(pos);
        double d = to.len();
        if (d < 1.0E-4) return g.vel.atMost(l.top);
        V3 rel = vel.sub(g.vel);
        double s = g.through ? l.top : stopFrom(d, l.brake * 0.85);
        s = Math.min(s, Math.max(HOVER, turnFor(rel, to, l.side * 0.9)));
        return g.vel.mad(to, Math.min(l.top, s) / d).atMost(Math.max(l.top, g.vel.len()));
    }

    /** The velocity after this tick: {@code want} as near as the body gets. */
    public static V3 step(V3 vel, V3 want, Limits l) {
        V3 dv = want.sub(vel);
        double v = vel.len();
        if (v < HOVER) return vel.add(dv.atMost(Math.max(l.thrust, l.side)));
        V3 dir = vel.mul(1 / v);
        double along = dv.dot(dir);
        V3 side = dv.mad(dir, -along).atMost(l.side);
        along = Math.max(-l.brake, Math.min(l.thrust, along));
        V3 next = vel.mad(dir, along).add(side);
        // turning does not make it faster than it was or than it wants to be
        double cap = Math.max(want.len(), v + Math.max(0, along));
        return next.atMost(cap);
    }

    /**
     * The fastest speed now on the way along {@code path} from {@code index}: at each corner it may leave the way by {@code slack}
     * blocks, before each it can brake, and at the end it stops (or not, {@code through}).
     */
    public static double along(List<V3> path, int index, V3 pos, Limits l, double slack, boolean through) {
        double v = l.top, run = pos.dist(path.get(index));
        V3 from = pos;
        for (int i = index; i < path.size(); i++) {
            V3 at = path.get(i);
            if (i == path.size() - 1) {
                if (!through) v = Math.min(v, stopFrom(run, l.brake * 0.85));
                break;
            }
            V3 in = at.sub(from).unit(), out = path.get(i + 1).sub(at).unit();
            double half = Math.sqrt(Math.max(0, (1 + in.dot(out)) * 0.5));   // cosine of half the turn
            if (half < 0.999) {
                double r = slack * half / Math.max(1.0E-3, 1 - half), corner = Math.max(0.12, Math.sqrt(l.side * r));
                v = Math.min(v, Math.sqrt(corner * corner + 2 * l.brake * 0.85 * run));
            }
            if (run > stopping(l.top, l.brake)) break;
            run += at.dist(path.get(i + 1));
            from = at;
        }
        return v;
    }

    /**
     * Where to fly to meet something that moves: the place it will be at when the Wingman gets there at {@code speed}, at most
     * {@code most} ticks ahead.
     */
    public static V3 meet(V3 pos, double speed, V3 target, V3 targetVel, double most) {
        V3 to = target.sub(pos);
        double a = targetVel.len2() - speed * speed, b = 2 * to.dot(targetVel), c = to.len2();
        double t;
        if (Math.abs(a) < 1.0E-6) t = b < -1.0E-6 ? -c / b : most;
        else {
            double q = b * b - 4 * a * c;
            if (q < 0) t = most;
            else {
                double r = Math.sqrt(q), t1 = (-b - r) / (2 * a), t2 = (-b + r) / (2 * a);
                t = t1 > 0 && t2 > 0 ? Math.min(t1, t2) : Math.max(t1, t2);
                if (t < 0) t = most;
            }
        }
        return target.mad(targetVel, Math.min(most, t));
    }
}
