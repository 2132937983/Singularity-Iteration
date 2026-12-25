package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where to shoot from. Places round the enemy are weighed by what makes one good (a clear line, the weapon's range, the enemy's
 * flank, height, cover from its friends), what makes one bad (the owner's line of sight and fire, a squadmate's line of fire, other
 * enemies near) and the way there; the lines are looked at only for places that could still win. After the position evaluation of
 * Killzone (Straatman and Beij, GDC Europe 2005), with the squad's lines added.
 */
public final class Firing {
    private Firing() {}

    /** A line somebody shoots along. */
    public record Lane(V3 from, V3 to) { }

    /** All that a choice looks at. */
    public record Scene(V3 self, V3 vel, V3 enemy, V3 enemyLook, V3 owner, V3 ownerLook, boolean ownerAims, List<Lane> lanes, List<V3> mates,
                        List<V3> others, Kit kit, Trait trait, boolean foot, double ceiling) { }

    private static final int ROUND = 12;
    /** A place must be this much better to leave the last one. */
    static final double STAY = 9;
    /** Lines looked at for one choice at most. */
    public static final int LINES = 14;

    /** Somebody at {@code body} (its middle) moving with {@code vel} may be hit by a shot from {@code from} to {@code to} at {@code speed}. */
    public static boolean crosses(V3 body, V3 vel, V3 from, V3 to, double speed) {
        V3 line = to.sub(from);
        double l = line.len();
        if (l < 1.0E-6) return false;
        // where the shot passes nearest, and where the body will be then; the longer that is, the less is certain
        double near = 0, t = 0;
        for (int i = 0; i < 3; i++) {
            near = Math.max(0, Math.min(l, body.mad(vel, t).sub(from).dot(line) / l));
            t = speed <= 0 ? 0 : near / speed;
        }
        return near > 0.01 && body.mad(vel, t).dist(from.mad(line, near / l)) < 0.85 + 0.06 * t || V3.toSegment(body, from, to) < 0.75;
    }

    /** The best place (for the feet), or {@code last} when it is as good; null when there is none with room. */
    public static V3 place(Terrain ground, Scene s, V3 last) {
        List<V3> spots = new ArrayList<>(ROUND * 3 + 1);
        Kit k = s.kit;
        double[] radii = {k.near() + (k.far() - k.near()) * 0.2, (k.near() + k.far()) * 0.5, k.near() + (k.far() - k.near()) * 0.85};
        double[] ups = s.foot ? new double[] {0, 0, 0} : new double[] {0.8, Math.min(2.4, s.ceiling), Math.min(5.0, s.ceiling)};
        double at = Math.atan2(s.self.z() - s.enemy.z(), s.self.x() - s.enemy.x());
        for (int i = 0; i < ROUND; i++) for (int r = 0; r < 3; r++) {
            double a = at + i * Math.PI * 2 / ROUND;
            spots.add(s.enemy.add(Math.cos(a) * radii[r], ups[(i + r) % 3], Math.sin(a) * radii[r]));
        }
        int n = spots.size();
        double[] most = new double[n];
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) { most[i] = worth(s, spots.get(i)); order[i] = i; }
        Arrays.sort(order, (x, y) -> { int c = Double.compare(most[y], most[x]); return c != 0 ? c : Integer.compare(x, y); });
        V3 best = null;
        double top = -1.0E8;
        int lines = 0;
        for (int i : order) {
            if (most[i] <= top || lines >= LINES) break;
            V3 p = spots.get(i);
            if (!ground.fits(p)) continue;
            lines++;
            double w = most[i] + seen(ground, s, p);
            if (w > top) { top = w; best = p; }
        }
        if (last != null && ground.fits(last)) {
            double w = worth(s, last) + seen(ground, s, last);
            if (w > top - STAY) return last;
        }
        return best;
    }

    private static double seen(Terrain ground, Scene s, V3 p) {
        double w = ground.sees(p.add(0, 1.5, 0), s.enemy) ? 0 : -110;
        // out of sight of the others that could shoot back
        int looked = 0;
        for (V3 o : s.others) {
            if (looked++ >= 2) break;
            if (!ground.sees(o, p.add(0, 1.0, 0))) w += 7 * s.trait.guile();
        }
        return w;
    }

    /** All of a place's worth but the lines (a clear line adds nothing, so this is the most it can be). */
    static double worth(Scene s, V3 p) {
        V3 eye = p.add(0, 1.5, 0);
        V3 to = s.enemy.sub(eye).unit();
        double w = 0;
        double d = s.enemy.dist(eye), mid = (s.kit.near() + s.kit.far()) * 0.5, half = Math.max(1, (s.kit.far() - s.kit.near()) * 0.5);
        w -= 12 * Math.max(0, Math.abs(d - mid) / half - 0.7);
        // from the side or behind, away from where it looks
        w += 11 * s.trait.guile() * s.enemyLook.flat().unit().dot(to);
        // across from the owner, so that it cannot face both
        V3 flank = s.enemy.sub(s.owner).flat().unit();
        w += 9 * (1 - Math.abs(flank.dot(to.flat().unit()))) + 5 * -flank.dot(to.flat().unit());
        w += Math.min(5, p.y() - s.enemy.y()) * 1.6;
        // the owner must be in nobody's line, and nobody in the owner's
        if (V3.toSegment(s.owner.add(0, 0.9, 0), eye, s.enemy) < 1.7) w -= 80;
        if (s.ownerAims && V3.toSegment(eye, s.owner.add(0, 1.6, 0), s.owner.add(0, 1.6, 0).mad(s.ownerLook, 32)) < 2.0) w -= 45;
        for (Lane l : s.lanes) if (V3.toSegment(eye, l.from, l.to) < 1.5) w -= 40;
        for (V3 m : s.mates) {
            if (m.dist2(p) < 9) w -= 22;
            if (V3.toSegment(m.add(0, 1, 0), eye, s.enemy) < 1.3) w -= 40;
            // from another side than the others
            double same = s.enemy.sub(m).flat().unit().dot(to.flat().unit());
            if (same > 0.6) w -= 14 * (same - 0.6) / 0.4;
        }
        for (V3 o : s.others) { double q = o.dist(p); if (q < 6) w -= 5 * (6 - q); }
        // the way there: how far, and how much of a turn
        V3 way = p.sub(s.self);
        double len = way.len();
        w -= 0.6 * len;
        double v = s.vel.len();
        if (v > 0.3 && len > 1) w -= 6 * Math.min(1, v) * (1 - s.vel.dot(way) / (v * len)) * 0.5;
        return w;
    }
}
