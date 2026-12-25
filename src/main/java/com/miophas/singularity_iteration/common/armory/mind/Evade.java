package com.miophas.singularity_iteration.common.armory.mind;

import java.util.List;

/** Gets out of the way of what is seen coming: which of the shots will hit, when, and to which side there is room. */
public final class Evade {
    private Evade() {}

    /** Something that flies, with the ground speed it has now ({@code drop}: speed it gains downwards each tick). */
    public record Shot(int id, V3 pos, V3 vel, double drop) {
        public V3 at(double t) { return pos.mad(vel, t).add(0, -0.5 * drop * t * t, 0); }
    }

    /** A shot that will hit: in how many ticks, how far from the middle, and which. */
    public record Hit(Shot shot, double in, double miss) { }

    /** The first of {@code shots} that comes nearer than {@code near} to a body with the middle at {@code at}, within {@code most} ticks. */
    public static Hit first(List<Shot> shots, V3 at, V3 vel, double near, double most) {
        Hit best = null;
        for (Shot s : shots) {
            Hit h = meets(s, at, vel, near, most);
            if (h != null && (best == null || h.in < best.in)) best = h;
        }
        return best;
    }

    /** When and how near {@code s} passes the body, or null when it does not come within {@code near} in time. */
    public static Hit meets(Shot s, V3 at, V3 vel, double near, double most) {
        V3 rel = s.vel.sub(vel);
        double v2 = rel.len2();
        if (v2 < 0.01) return null;
        double t = at.sub(s.pos).dot(rel) / v2;
        if (t <= 0 || t > most) return null;
        // once more with the drop up to there
        V3 there = s.at(t);
        double miss = there.dist(at.mad(vel, t));
        return miss < near ? new Hit(s, t, miss) : null;
    }

    /**
     * The way (unit) to dodge {@code h}, or null when there is no room or it is not to dodge: whoever has {@code behind} (the owner)
     * in the line of the shot right behind it stays and takes it.
     */
    public static V3 dodge(Terrain ground, Hit h, V3 feet, V3 middle, V3 vel, V3 behind, boolean takes) {
        V3 dir = h.shot.vel.unit();
        if (takes && behind != null) {
            V3 past = behind.sub(middle);
            double along = past.dot(dir);
            if (along > 0 && along < 14 && past.mad(dir, -along).len() < 1.4) return null;
        }
        V3 side = dir.cross(V3.UP).unitOr(new V3(1, 0, 0)), up = side.cross(dir).unit();
        V3 off = middle.sub(h.shot.at(h.in));
        V3 best = null;
        double top = 0;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            V3 d = side.mul(Math.cos(a)).mad(up, Math.sin(a) * 0.8).unit();
            double w = 1 + 0.6 * d.dot(off.unit()) + 0.5 * d.dot(vel.unit()) * Math.min(1, vel.len()) - (d.y() < -0.3 ? 0.4 : 0);
            if (w <= top) continue;
            if (ground.sweep(feet, d, 2.2) < 2.0) continue;
            top = w;
            best = d;
        }
        return best;
    }
}
