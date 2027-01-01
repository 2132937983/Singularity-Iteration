// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import java.util.ArrayDeque;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The path of a cutting edge through the air: a thin torn veil, a hair of hot light on its rim and a soft halo. 0.1.11.465: out of
 * {@link WingmanStrikeFx}, for the blades in a player's hand too.
 */
public final class EdgeTrail {
    /** Ticks the path of an edge glows, and blocks of path at most. */
    public static final float LASTS = 4.25F, REACH = 7.2F;

    /** A point of the path: the end of the edge, a point nearer the hand, the light's age when it was there, and how strong it is (0..1). */
    record Point(Vec3 tip, Vec3 grip, float clock, float[] rgb, boolean first, float a) { }

    final ArrayDeque<Point> path = new ArrayDeque<>();
    /** The age of its light, ticks: it may run slower than time. */
    float clock;

    public void clear() { path.clear(); rests(); }

    // ---- a blade whose places are only known from picture to picture
    /** Blocks a second at which an edge begins to show, and is at its brightest. */
    private static final float SLOW = 8, FAST = 20;

    /** The blade as it was seen in one picture. */
    private record Seen(Vec3 tip, Vec3 root, float clock, float a) { }

    private Seen last, before;
    /** Points at the end of the path whose bend is not known before the next picture. */
    private int open;

    /** The blade is not swung now: what comes next does not go on from here. */
    public void rests() { last = before = null; open = 0; }

    /**
     * 0.1.11.465: the blade is here now. It leaves light by how fast its end is. The way from the last picture is straight at first, and is bent
     * as soon as the next one tells where it went on: so a few pictures make a round stroke.
     */
    public void sweep(Vec3 tip, Vec3 root, float[] rgb) {
        float dt = last == null ? 0 : clock - last.clock;
        if (last != null && dt <= 0) return;
        float a = last == null ? 0 : Mth.clamp(((float) tip.distanceTo(last.tip) / dt * 20 - SLOW) / (FAST - SLOW), 0, 1);
        Seen now = new Seen(tip, root, clock, a);
        if (a > 0.02F) {
            Vec3 along = tip.subtract(last.tip), bend = along;
            if (before != null && open > 0) {
                float old = last.clock - before.clock;
                bend = tip.subtract(before.tip).scale(dt / (dt + old));
                for (; open > 0 && !path.isEmpty(); open--) path.removeLast();      // in a slow picture they may have faded already
                way(before, last, lead == null ? last.tip.subtract(before.tip) : lead, bend.scale(old / dt), rgb);
            }
            lead = bend;
            int size = path.size();
            way(last, now, bend, along, rgb);
            open = path.size() - size;
        } else {
            open = 0;
            lead = null;
        }
        before = last;
        last = now;
    }

    /** How the path sets out from the last picture. */
    private Vec3 lead;

    private void way(Seen p, Seen q, Vec3 out, Vec3 in, float[] rgb) {
        int n = Mth.clamp(Mth.ceil(q.tip.distanceTo(p.tip) / 0.06), 1, 16);
        for (int i = p.a > 0.02F ? 1 : 0; i <= n; i++) {
            float u = i / (float) n, u2 = u * u, u3 = u2 * u;
            add(p.tip.scale(2 * u3 - 3 * u2 + 1).add(out.scale(u3 - 2 * u2 + u)).add(q.tip.scale(3 * u2 - 2 * u3)).add(in.scale(u3 - u2)),
                p.root.lerp(q.root, u), clock - Mth.lerp(u, p.clock, q.clock), rgb, i == 0, Mth.lerp(u, p.a, q.a));
        }
    }

    public boolean empty() { return path.isEmpty(); }

    /** The light is older by {@code ticks}; what is out is forgotten. */
    public void age(float ticks) {
        clock += ticks;
        while (!path.isEmpty() && clock - path.peekFirst().clock > LASTS) path.removeFirst();
    }

    /** The edge was there {@code ago} ticks before now; {@code first}: nothing leads to it. */
    public void add(Vec3 tip, Vec3 grip, float ago, float[] rgb, boolean first, float a) {
        path.addLast(new Point(tip, grip, clock - ago, rgb, first, a));
        while (path.size() > 240) path.removeFirst();
    }

    /** Draws it, {@code shift} from where its points are to the eye; {@code wide}: how thick its lines are. */
    public void draw(Pen pen, Vec3 shift, float strength, float wide) {
        Point next = null;
        float len = 0;
        for (var it = path.descendingIterator(); it.hasNext(); ) {
            Point p = it.next();
            if (next != null && !next.first) {
                Vec3 a = next.tip.add(shift), b = p.tip.add(shift);
                float more = len + (float) a.distanceTo(b), qa = Mth.clamp((clock - next.clock) / LASTS, 0, 1), qb = Mth.clamp((clock - p.clock) / LASTS, 0, 1);
                if (more - len < 0.012F && it.hasNext()) continue;
                if (more > REACH) break;
                float fa = (1 - qa) * (1 - len / REACH), fb = (1 - qb) * (1 - more / REACH), sa = strength * next.a, sb = strength * p.a;
                Vec3 ga = a.lerp(next.grip.add(shift), 0.62 * (1 - 0.35 * qa)), gb = b.lerp(p.grip.add(shift), 0.62 * (1 - 0.35 * qb));
                pen.veil(a, ga, qa, sa * 0.85F * (float) Math.pow(1 - qa, 0.8) * (1 - len / REACH), len, b, gb, qb, sb * 0.85F * (float) Math.pow(1 - qb, 0.8) * (1 - more / REACH), more, p.rgb);
                pen.line(Pen.HALO | Pen.ADD, a, wide * (0.15F * fa + 0.02F), p.rgb, sa * 0.42F * fa * fa, b, wide * (0.15F * fb + 0.02F), p.rgb, sb * 0.42F * fb * fb, null);
                pen.line(Pen.LINE, a, wide * (0.026F * (float) Math.pow(fa, 1.4) + 0.002F), Pen.heat(p.rgb, qa), sa * Math.min(1, fa * 1.5F),
                    b, wide * (0.026F * (float) Math.pow(fb, 1.4) + 0.002F), Pen.heat(p.rgb, qb), sb * Math.min(1, fb * 1.5F), null);
                len = more;
            }
            next = p;
        }
    }
}
