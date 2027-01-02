// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.view.Grip;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import java.util.Arrays;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.488 (BASTION IV): units that stand together are a thing: posts, jaws, a ring, a tool. A figure is a list of places; to become another one each unit gets the place that makes the
 * sum of all ways the least, and goes there when its turn comes: what is nearest to the work first, in a wave, rolling over its edges as a cube does. Nothing is made and nothing is
 * lost on the way: there are as many units in every figure as lie in their wells when nothing happens.
 *
 * <p>The lattice says where a unit has to be; the unit is what is there. So a figure can be as fine as the lattice, and as strong as what it is made of: it holds and measures, it does
 * not lift a gate.
 */
public final class Swarm {
    private Swarm() { }

    public static final float CELL = Grip.CELL;

    /** For each place of b the unit of a that goes there: the least sum of squares, by exchange until nothing gets better. */
    public static int[] match(float[] a, float[] b) {
        int n = b.length / 3;
        int[] to = order(b), from = order(a), m = new int[n];
        for (int i = 0; i < n; i++) m[to[i]] = from[i];
        for (int pass = 0; pass < 12; pass++) {
            boolean better = false;
            for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) {
                if (way(a, m[i], b, i) + way(a, m[j], b, j) <= way(a, m[j], b, i) + way(a, m[i], b, j) + 1e-6F) continue;
                int k = m[i]; m[i] = m[j]; m[j] = k;
                better = true;
            }
            if (!better) break;
        }
        return m;
    }

    private static float way(float[] a, int i, float[] b, int j) { float x = a[i * 3] - b[j * 3], y = a[i * 3 + 1] - b[j * 3 + 1], z = a[i * 3 + 2] - b[j * 3 + 2]; return x * x + y * y + z * z; }

    private static int[] order(float[] p) {
        Integer[] o = new Integer[p.length / 3];
        for (int i = 0; i < o.length; i++) o[i] = i;
        float[] key = new float[o.length];
        for (int i = 0; i < o.length; i++) key[i] = (p[i * 3] < 0 ? 0 : 1000) + (p[i * 3 + 2] < 0 ? 0 : 2000) + p[i * 3 + 1];
        Arrays.sort(o, (i, j) -> Float.compare(key[i], key[j]));
        int[] out = new int[o.length];
        for (int i = 0; i < out.length; i++) out[i] = o[i];
        return out;
    }

    /** One figure on its way to another. */
    public static final class Morph {
        public final float[] from, to;
        private final int[] unit;
        private final float[] late;
        private final float share;

        /** waves: how much of the time lies between the first that goes and the last. */
        public Morph(float[] from, float[] to, float waves) {
            this.from = from; this.to = to;
            unit = match(from, to);
            share = 1 - waves;
            int n = unit.length;
            late = new float[n];
            float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
            for (int i = 0; i < n; i++) { late[i] = -from[unit[i] * 3 + 1] - .6F * Math.abs(to[i * 3 + 1] - from[unit[i] * 3 + 1]); lo = Math.min(lo, late[i]); hi = Math.max(hi, late[i]); }      // the highest goes first: what lies under it is free then
            for (int i = 0; i < n; i++) late[i] = hi - lo < 1e-4F ? 0 : (late[i] - lo) / (hi - lo) * waves;
        }

        /** Where unit i of the new figure is at k 0..1, and how far it has come. */
        public float at(int i, float k, Vector3f out) {
            float t = Curve.clamp((k - late[i]) / share), g = Curve.glide(t);
            int a = unit[i] * 3, b = i * 3;
            float dx = to[b] - from[a], dy = to[b + 1] - from[a + 1], dz = to[b + 2] - from[a + 2], far = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            // up and down first where it comes from below, along after that: it leaves its well straight
            float up = dy > 0 ? Curve.glide(t, 0, .7F) : Curve.glide(t, .3F, 1), along = dy > 0 ? Curve.glide(t, .22F, 1) : Curve.glide(t, 0, .78F), bow = Math.min(.12F, far * .1F) * (float) Math.sin(Math.PI * g);
            float r = (float) Math.sqrt(to[b] * to[b] + to[b + 2] * to[b + 2]) + 1e-4F;
            out.set(from[a] + dx * along + to[b] / r * bow, from[a + 1] + dy * up, from[a + 2] + dz * along + to[b + 2] / r * bow);
            return t;
        }

        /** All of it, in the space m. */
        public void ink(Ink ink, Matrix4f m, float k, float heart) {
            Vector3f p = new Vector3f(), d = new Vector3f();
            Quaternionf stand = m.getNormalizedRotation(new Quaternionf()), q = new Quaternionf();
            for (int i = 0; i < unit.length; i++) {
                float t = at(i, k, p);
                d.set(to[i * 3] - from[unit[i] * 3], 0, to[i * 3 + 2] - from[unit[i] * 3 + 2]);
                q.set(stand);
                if (t > 0 && t < 1 && d.lengthSquared() > .02F) { d.normalize(); q.rotateAxis((float) Math.PI / 2 * Curve.glide(t), d.z, 0, -d.x); }
                m.transformPosition(p);
                ink.unit(p.x, p.y, p.z, q, Grip.SIZE, 0, Curve.mix(.25F, heart, t > 0 ? 1 : 0));
            }
        }
    }

    public static void still(Ink ink, Matrix4f m, float[] figure, float heart) {
        Vector3f p = new Vector3f();
        Quaternionf q = m.getNormalizedRotation(new Quaternionf());
        for (int i = 0; i < figure.length; i += 3) { m.transformPosition(p.set(figure[i], figure[i + 1], figure[i + 2])); ink.unit(p.x, p.y, p.z, q, Grip.SIZE, 0, heart); }
    }

    // ------------------------------------------------------------------ a flock: units that are always somewhere
    /** A figure that may move in itself once it stands: where its units are after this many ticks. */
    public interface Figure { float[] at(float ticks); }

    /** The units of one block. Whatever it is told to become, it starts from where its units are: a change of mind in the middle of a move is only another move. */
    public static final class Flock {
        private Figure figure;
        private Morph morph;
        private float since, lasts;
        private float heart, was;

        public Flock(float[] rest, float heart) { figure = t -> rest; this.heart = was = heart; lasts = 0; since = -1000; }

        /** At once: nobody saw how it came to that. */
        public void is(Figure to, float now, float heart) {
            figure = to; since = now; lasts = 0;
            morph = null;
            this.heart = was = heart;
        }

        public void go(Figure to, float now, float ticks, float waves, float heart) {
            was = heartAt(now);
            morph = new Morph(at(now), to.at(0), waves);
            figure = to; since = now; lasts = ticks;
            this.heart = heart;
        }

        public boolean busy(float now) { return now < since + lasts; }
        private float heartAt(float now) { return Curve.mix(was, heart, Curve.span(now, since, since + Math.max(1, lasts))); }

        /** Where its units are now, in the order of the figure it goes to. */
        public float[] at(float now) {
            if (!busy(now)) return figure.at(now - since - lasts);
            float k = Curve.span(now, since, since + lasts);
            float[] out = new float[morph.to.length];
            Vector3f p = new Vector3f();
            for (int i = 0; i < out.length / 3; i++) { morph.at(i, k, p); out[i * 3] = p.x; out[i * 3 + 1] = p.y; out[i * 3 + 2] = p.z; }
            return out;
        }

        public void ink(Ink ink, Matrix4f m, float now) {
            float h = heartAt(now);
            if (busy(now)) morph.ink(ink, m, Curve.span(now, since, since + lasts), h); else still(ink, m, figure.at(now - since - lasts), h);
        }
    }

    // ------------------------------------------------------------------ figures. All of them stand on the lattice: along its axes, a whole number of cells thick. 0 0 0: the middle of the top of the block, blocks
    /** Units of one bay: four wells of two by two, eight deep; that is also eight corners of sixteen. */
    public static final int BAY = 128, WELL = 32;
    private static final float CORNER = .33F;

    /** In the wells of the block, the upper ones level with its top, or raised by so many cells. */
    public static float[] wells(float raised) {
        float[] p = new float[BAY * 3];
        int n = 0;
        for (int h = 0; h < 8; h++) for (int c = 0; c < 4; c++) for (int i = 0; i < 4; i++) {
            p[n++] = ((c & 1) * 2 - 1) * CORNER + ((i & 1) - .5F) * CELL;
            p[n++] = (raised - h - .5F) * CELL - .01F;
            p[n++] = ((c >> 1) * 2 - 1) * CORNER + ((i >> 1) - .5F) * CELL;
        }
        return p;
    }

    /** Eight corners hold a box: one unit in each, the others along its three edges. units: of one corner, 1 + 3n. from: the first corner that is meant; 0 1 4 5 are the lower ones. */
    public static void corner(float[] out, int at, int units, Vector3f lo, Vector3f hi, int c) {
        for (int k = 0; k < units; k++) {
            int axis = k == 0 ? -1 : (k - 1) % 3, far = k == 0 ? 0 : (k - 1) / 3 + 1;
            for (int i = 0; i < 3; i++) {
                float in = (axis == i ? far : 0) * CELL - CELL * .6F;
                out[(at + k) * 3 + i] = (c >> i & 1) != 0 ? hi.get(i) - in : lo.get(i) + in;
            }
        }
    }

    /** All units of a bay hold a box by its corners. */
    public static float[] frame(Vector3f lo, Vector3f hi) { float[] p = new float[BAY * 3]; for (int c = 0; c < 8; c++) corner(p, c * 16, 16, lo, hi, c); return p; }

    private static final int[] LOW = {0, 1, 4, 5};
    /** The four lower corners still hold it: half of all units. */
    private static float[] low(Vector3f lo, Vector3f hi) { float[] p = new float[BAY * 3]; for (int c = 0; c < 4; c++) corner(p, c * 16, 16, lo, hi, LOW[c]); return p; }

    /** A band of steps about it, one cell high, whose units walk along it: what looks through a thing slice by slice. turns: how far it has walked, in cells. */
    public static float[] ring(Vector3f lo, Vector3f hi, float x, float y, float z, int r, float turns) {
        float[] p = low(lo, hi);
        int[][] path = path(r);
        int n = path.length, step = (int) Math.floor(turns);
        float k = Curve.glide(turns - step);      // from cell to cell, and a short rest in each
        for (int i = 0; i < 64; i++) {
            int[] a = path[Math.floorMod(i * n / 64 + step, n)], b = path[Math.floorMod(i * n / 64 + step + 1, n)];
            p[(64 + i) * 3] = x + Curve.mix(a[0], b[0], k) * CELL; p[(64 + i) * 3 + 1] = y; p[(64 + i) * 3 + 2] = z + Curve.mix(a[1], b[1], k) * CELL;
        }
        return p;
    }

    /** The cells of an octagon of steps, one after the other: r + c = 16 gives 64 of them. */
    private static int[][] path(int r) {
        int c = 16 - r, n = 0;
        int[][] q = new int[64][];
        int x = -c, z = r, dx = 1, dz = 0;
        for (int s = 0; s < 4; s++) {
            for (int i = 0; i < 2 * c; i++) { q[n++] = new int[]{x, z}; x += dx; z += dz; }
            for (int i = 0; i < r - c; i++) { q[n++] = new int[]{x, z}; x += dx + dz; z += dz - dx; }
            int t = dx; dx = dz; dz = -t;
        }
        return q;
    }

    /** Two heads work on it from two sides, as those of a milling machine do: a block of three by three by three, and a point three cells long. tip: of each, where it touches; turn: which way it comes from, quarters from +x to +z. */
    public static float[] heads(Vector3f lo, Vector3f hi, Vector3f[] tip, float[] turn) {
        float[] p = low(lo, hi);
        for (int h = 0; h < 2; h++) for (int i = 0; i < 32; i++) {
            float sx = (float) Math.cos(turn[h] * Math.PI / 2), sz = (float) Math.sin(turn[h] * Math.PI / 2);
            int l, a = 0, b = 0;
            if (i < 3) l = i; else if (i < 30) { l = 3 + (i - 3) / 9; a = (i - 3) % 3 - 1; b = (i - 3) / 3 % 3 - 1; } else { l = 6; a = (i - 30) * 2 - 1; }
            float d = (l + .5F) * CELL;
            int at = (64 + h * 32 + i) * 3;
            p[at] = tip[h].x + sx * d - sz * a * CELL; p[at + 1] = tip[h].y + b * CELL; p[at + 2] = tip[h].z + sz * d + sx * a * CELL;
        }
        return p;
    }

    /** Nothing touches it: eight rods stand about it and go round it, four to the left and four to the right. turn: radians. */
    public static float[] rods(float x, float y, float z, float r, float turn) {
        float[] p = new float[BAY * 3];
        for (int i = 0; i < 8; i++) {
            float a = (i % 4 + (i < 4 ? 0 : .5F)) * (float) Math.PI / 2 + (i < 4 ? turn : -turn), c = (float) Math.cos(a), s = (float) Math.sin(a), q = r + (i < 4 ? 0 : .22F);
            for (int k = 0; k < 16; k++) {
                int h = k % 8, w = k / 8;
                int at = (i * 16 + k) * 3;
                p[at] = x + c * (q + w * CELL); p[at + 1] = y + (h - 3.5F) * CELL + (i < 4 ? -.45F : .45F); p[at + 2] = z + s * (q + w * CELL);
            }
        }
        return p;
    }
}
