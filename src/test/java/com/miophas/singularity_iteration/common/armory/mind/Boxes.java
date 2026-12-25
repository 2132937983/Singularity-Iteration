package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.List;

/** A world of boxes for the tests: exact sweeps of a body 0.6 wide and 1.8 high. */
final class Boxes implements Terrain {
    record Box(V3 lo, V3 hi) { }

    static final double HALF = 0.3, HIGH = 1.8;
    final List<Box> boxes = new ArrayList<>();
    int sweeps;

    Boxes box(double x0, double y0, double z0, double x1, double y1, double z1) { boxes.add(new Box(new V3(x0, y0, z0), new V3(x1, y1, z1))); return this; }

    /** Where the ray enters the box {@code lo..hi}, or {@code far}. */
    private static double enter(V3 p, V3 d, V3 lo, V3 hi, double far) {
        double in = 0, out = far;
        double[] o = {p.x(), p.y(), p.z()}, v = {d.x(), d.y(), d.z()}, a = {lo.x(), lo.y(), lo.z()}, b = {hi.x(), hi.y(), hi.z()};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(v[i]) < 1.0E-9) { if (o[i] <= a[i] || o[i] >= b[i]) return far; continue; }
            double s = (a[i] - o[i]) / v[i], e = (b[i] - o[i]) / v[i];
            in = Math.max(in, Math.min(s, e));
            out = Math.min(out, Math.max(s, e));
            if (in >= out) return far;
        }
        return in;
    }

    @Override public double sweep(V3 feet, V3 dir, double far) {
        sweeps++;
        double best = far;
        for (Box b : boxes) best = Math.min(best, enter(feet, dir, b.lo.add(-HALF, -HIGH, -HALF), b.hi.add(HALF, 0, HALF), far));
        return best;
    }

    @Override public boolean sees(V3 a, V3 b) {
        V3 d = b.sub(a);
        double l = d.len();
        if (l < 1.0E-6) return true;
        for (Box x : boxes) if (enter(a, d.mul(1 / l), x.lo, x.hi, l) < l) return false;
        return true;
    }

    @Override public boolean fits(V3 f) {
        for (Box b : boxes)
            if (f.x() + HALF > b.lo.x() && f.x() - HALF < b.hi.x() && f.z() + HALF > b.lo.z() && f.z() - HALF < b.hi.z() && f.y() + HIGH > b.lo.y() && f.y() < b.hi.y()) return false;
        return true;
    }

    @Override public double above(V3 f, double far) { return sweep(f, V3.UP, far); }
    @Override public double below(V3 f, double far) { return sweep(f, V3.UP.neg(), far); }
}
