package com.miophas.singularity_iteration.common.armory.mind;

import java.util.List;

/**
 * Keeps bodies in flight apart. For each other body there is a half of all velocities with which the two meet within the horizon if
 * neither yields; each takes its share of the way out of it, so both move a little and neither has to guess who gives way
 * (reciprocal velocity obstacles: van den Berg, Guy, Lin, Manocha, "Reciprocal n-body collision avoidance", 2011). The wanted
 * velocity is then moved to the nearest one that every half allows (Dykstra's projections; with bodies packed too tight for any,
 * it ends between them).
 *
 * <p>A Wingman is about twice as high as wide, so heights count half.
 */
public final class Deconflict {
    private Deconflict() {}

    /**
     * Another body: its half width as a sphere of the squeezed space, and how much of the avoiding is left to this Wingman (a half
     * towards another Wingman, all of it towards the owner, who does not yield).
     */
    public record Other(V3 pos, V3 vel, double radius, double share) { }

    static final double FLAT = 0.5;
    private static final int ROUNDS = 14;

    private static V3 squeeze(V3 v) { return new V3(v.x(), v.y() * FLAT, v.z()); }
    private static V3 stretch(V3 v) { return new V3(v.x(), v.y() / FLAT, v.z()); }

    /** {@code want}, moved as little as keeps this body clear of {@code others} for the next {@code horizon} ticks. */
    public static V3 clear(V3 pos, V3 vel, double radius, V3 want, double top, List<Other> others, double horizon) {
        int n = others.size();
        if (n == 0) return want;
        V3[] normal = new V3[n], point = new V3[n];
        V3 v0 = squeeze(vel), w0 = squeeze(want), p0 = squeeze(pos);
        boolean bound = false;
        int m = 0;
        for (Other o : others) {
            V3 to = squeeze(o.pos).sub(p0), rel = v0.sub(squeeze(o.vel));
            double r = radius + o.radius, d2 = to.len2();
            V3 u, nrm;
            if (d2 > r * r) {
                if (d2 > sq(r + (top + o.vel.len()) * horizon)) continue;      // out of reach within the horizon
                V3 w = rel.mad(to, -1 / horizon);
                double wl2 = w.len2(), dot = w.dot(to);
                if (dot < 0 && dot * dot > r * r * wl2) {                       // nearest way out: over the round front of the cone
                    double wl = Math.sqrt(wl2);
                    nrm = w.unitOr(away(to));
                    u = nrm.mul(r / horizon - wl);
                } else {                                                       // over its side
                    double a = d2, b = to.dot(rel), c = rel.len2() - to.cross(rel).len2() / (d2 - r * r);
                    double t = (b + Math.sqrt(Math.max(0, b * b - a * c))) / a;
                    V3 s = rel.mad(to, -t);
                    double sl = s.len();
                    nrm = s.unitOr(away(to));
                    u = nrm.mul(r * t - sl);
                }
            } else {                                                           // already too near: apart within about four ticks
                V3 w = rel.mad(to, -0.25);
                double wl = w.len();
                nrm = d2 < 1.0E-6 ? V3.UP : w.unitOr(away(to));
                u = nrm.mul(r * 0.25 - wl);
            }
            normal[m] = nrm;
            point[m] = v0.mad(u, o.share);
            if (w0.sub(point[m]).dot(nrm) < 0) bound = true;
            m++;
        }
        if (!bound) return want;
        V3 x = w0;
        V3[] rest = new V3[m];
        java.util.Arrays.fill(rest, V3.ZERO);
        for (int round = 0; round < ROUNDS; round++) {
            double moved = 0;
            for (int i = 0; i < m; i++) {
                V3 y = x.add(rest[i]);
                double off = y.sub(point[i]).dot(normal[i]);
                V3 z = off >= 0 ? y : y.mad(normal[i], -off);
                rest[i] = y.sub(z);
                moved += z.dist2(x);
                x = z;
            }
            if (moved < 1.0E-10) break;
        }
        V3 out = stretch(x);
        return out.finite() ? out.atMost(Math.max(top, want.len())) : want;
    }

    /** A way off when both fly the same: sideways, always the same side, so that two do not dodge into each other. */
    private static V3 away(V3 to) { return to.cross(V3.UP).unitOr(new V3(1, 0, 0)); }

    private static double sq(double x) { return x * x; }
}
