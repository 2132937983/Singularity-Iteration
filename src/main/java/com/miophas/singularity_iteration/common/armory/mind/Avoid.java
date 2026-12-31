package com.miophas.singularity_iteration.common.armory.mind;

/**
 * Round what is in the way. The body is swept along the way it wants to go, as far as it needs to stop; when that is not free it
 * looks at the ways beside it, the likeliest first, and takes the one that leads on best. It never flies faster than it can stop
 * before what it found, so the worst that happens is that it stands still. The way it took last counts for a little more, or it
 * would swing between left and right in front of a pillar.
 */
public final class Avoid {
    /** Turns off the wanted way (degrees), and how many ways round it at each. */
    private static final double[] OFF = {18, 36, 58, 84, 115, 150};
    private static final int ROUND = 8;
    /** The ways round it as eighths of a turn from the right side, over it before the sides: of two as good, the one over it leads past a wall. */
    private static final int[][] FIRST = {{2, 0, 4, 6}, {1, 3, 5, 7}};
    private static final double LAST = 0.16, MARGIN = 0.3, SAME = 1.0E-9;
    /** Sweeps one call may use after the first. */
    public static final int SWEEPS = 18;
    /** A way worth less than this is none. */
    private static final double NO_WAY = 0.06;

    /** What the looks aside of all Wingmen together may cost in a tick; null: no limit. The look ahead and the brake are never refused. */
    private final Budget pool;

    public Avoid() { this(null); }
    public Avoid(Budget pool) { this.pool = pool; }

    private V3 took = V3.ZERO;
    private long tookAt = Long.MIN_VALUE / 2;
    private int sweeps;
    private boolean blocked;
    /** The velocity the last look ahead found free as far as it needs to stop, or null. */
    private V3 freeAlong;

    /** The last call found no way on. */
    public boolean blocked() { return blocked; }
    /** Sweeps the last call used. */
    public int sweeps() { return sweeps; }
    /** It is going round something. */
    public boolean rounding(long now) { return now - tookAt <= 2; }

    /**
     * {@code want} as it can be flown from {@code feet}; {@code need}: blocks to the goal (what lies behind it does not matter);
     * {@code upCost}: how little it likes to climb here (0 under the open sky).
     */
    public V3 steer(Terrain ground, V3 feet, V3 vel, V3 want, FlightLaw.Limits l, double need, double upCost, long now) {
        sweeps = 0;
        blocked = false;
        freeAlong = null;
        double speed = want.len();
        if (speed < 1.0E-3) return want;
        V3 dir = want.mul(1 / speed);
        double look = Math.min(Math.max(0.6, need), Math.max(1.2, Math.min(16, FlightLaw.stopping(Math.max(speed, vel.len()), l.brake() * 0.85) + speed * 2 + MARGIN)));
        sweeps++;
        double free = ground.sweep(feet, dir, look);
        if (free >= look - 1.0E-6) { freeAlong = want; return want; }
        double straight = free / look;
        double best = Math.max(NO_WAY, straight * 0.62 - 0.12), bestFree = free;
        V3 bestDir = null;
        V3 side = dir.cross(V3.UP).unitOr(new V3(1, 0, 0)), up = side.cross(dir).unit();
        boolean fresh = now - tookAt <= 12;
        // the way it is on already, first: mostly it still is the best one
        if (fresh && took.dot(dir) > -0.4) {
            sweeps++;
            double f = ground.sweep(feet, took, look);
            double w = worth(took, dir, f / look, upCost) + LAST;
            if (w > best) { best = w; bestDir = took; bestFree = f; }
        }
        // level, along a floor or a roof: the way there is in a tunnel
        if (Math.abs(dir.y()) > 0.1 && dir.flatLen() > 0.25) {
            V3 level = dir.flat().unit();
            sweeps++;
            double f = ground.sweep(feet, level, look), w = worth(level, dir, f / look, upCost) + (fresh ? LAST * Math.max(0, level.dot(took)) : 0);
            if (w > best) { best = w; bestDir = level; bestFree = f; }
        }
        // over it, to both sides and under it first; what lies between only when none of them is as good
        search:
        for (int pass = 0; pass < 2; pass++) for (double off : OFF) {
            double a = Math.toRadians(off), c = Math.cos(a), s = Math.sin(a);
            if ((1 + c) * 0.5 + (fresh ? LAST : 0) <= best + SAME) break;      // nothing this far off can be better
            for (int k : FIRST[pass]) {
                double b = k * Math.PI * 2 / ROUND;
                V3 d = dir.mul(c).mad(side, s * Math.cos(b)).mad(up, s * Math.sin(b));
                double near = fresh ? LAST * Math.max(0, d.dot(took)) : 0;
                if (worth(d, dir, 1, upCost) + near <= best + SAME) continue;
                if (sweeps > SWEEPS || pool != null && !pool.take(now, 1)) break search;
                sweeps++;
                double f = ground.sweep(feet, d, look);
                double w = worth(d, dir, f / look, upCost) + near;
                if (w > best + SAME) { best = w; bestDir = d; bestFree = f; }
            }
        }
        if (bestDir == null) {
            if (straight < 0.25) blocked = true;
            return dir.mul(Math.min(speed, FlightLaw.stopFrom(Math.max(0, free - MARGIN), l.brake() * 0.85)));
        }
        took = bestDir;
        tookAt = now;
        return bestDir.mul(Math.min(speed, Math.max(0.1, FlightLaw.stopFrom(Math.max(0, bestFree - MARGIN), l.brake() * 0.85))));
    }

    /**
     * The velocity of the next tick on the way to {@code want}. The body turns on a circle, so a free way ahead does not mean that the
     * way there is free: whatever it does, it must still be able to brake to a stop before it hits something. If the wanted step does
     * not leave that, it brakes while it turns, and if that does not either, it brakes straight on, which always does.
     */
    public V3 next(Terrain ground, V3 feet, V3 vel, V3 want, FlightLaw.Limits l) {
        V3 step = FlightLaw.step(vel, want, l);
        double v = step.len();
        if (v < 1.0E-3) return step;
        // the way of the look ahead: seen already
        if (freeAlong != null && v <= freeAlong.len() + 0.25 && step.dot(freeAlong) > 0.9998 * v * freeAlong.len() || stops(ground, feet, step, l)) return step;
        V3 turn = FlightLaw.step(vel, want.atMost(Math.max(0, vel.len() - l.brake())), l);
        if (stops(ground, feet, turn, l)) return turn;
        return vel.len() <= l.brake() ? V3.ZERO : vel.mad(vel.unit(), -l.brake());
    }

    private boolean stops(Terrain ground, V3 feet, V3 v, FlightLaw.Limits l) {
        double s = v.len();
        if (s < 1.0E-3) return true;
        sweeps++;
        double need = FlightLaw.stopping(s, l.brake()) + 0.05;
        return ground.sweep(feet, v.mul(1 / s), need) >= need - 1.0E-6;
    }

    private static double worth(V3 d, V3 dir, double reach, double upCost) {
        return (1 + d.dot(dir)) * 0.5 * reach - upCost * Math.max(0, d.y());
    }

    public void reset() { tookAt = Long.MIN_VALUE / 2; }
}
