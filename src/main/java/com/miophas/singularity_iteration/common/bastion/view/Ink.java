// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;
import java.util.Arrays;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): what the lattice shows at one moment: strokes, and the units that work in it. Whoever shows something writes it here; who paints it ({@code client.bastion})
 * decides how, with a shader pack or without. Places are counted from an origin near the eye, because far from the middle of the world a float is too coarse.
 *
 * <p>Marks are handles: the frame of eight corners that says "this one" lies where the units will take hold ({@link Grip}). White is the rule; another colour has a meaning, the own
 * colour of a suit, or {@link #STOP}.
 */
public final class Ink {
    public static final int WHITE = 0xFFFFFF, STOP = 0xFF5A4A;
    /** Floats of a stroke: from xyz, to xyz, alpha, width in points of the picture (a 720th of its height), dashes to a block (0: none). */
    public static final int STROKE = 9;
    /** Floats of a unit: xyz, turn xyzw, size, how white its body is, how bright its heart is. */
    public static final int UNIT = 10;

    public final double ox, oy, oz;
    private float[] strokes = new float[STROKE * 64], units = new float[UNIT * 64];
    private int[] colours = new int[64];
    private int lines, cubes;
    private final Vector3f p = new Vector3f(), q = new Vector3f();

    public Ink(double ox, double oy, double oz) { this.ox = ox; this.oy = oy; this.oz = oz; }

    public int strokes() { return lines; }
    public int units() { return cubes; }
    public float[] stroke() { return strokes; }
    public float[] unit() { return units; }
    public int colour(int stroke) { return colours[stroke]; }
    public boolean empty() { return lines == 0 && cubes == 0; }

    public void stroke(Vector3f a, Vector3f b, float alpha, float width, int colour, float dashes) {
        if (alpha <= .004F) return;
        if (lines == colours.length) { strokes = Arrays.copyOf(strokes, strokes.length * 2); colours = Arrays.copyOf(colours, lines * 2); }
        int o = lines * STROKE;
        strokes[o] = a.x; strokes[o + 1] = a.y; strokes[o + 2] = a.z;
        strokes[o + 3] = b.x; strokes[o + 4] = b.y; strokes[o + 5] = b.z;
        strokes[o + 6] = Math.min(1, alpha); strokes[o + 7] = width; strokes[o + 8] = dashes;
        colours[lines++] = colour;
    }

    public void unit(float x, float y, float z, Quaternionf turn, float size, float white, float heart) {
        if (cubes * UNIT == units.length) units = Arrays.copyOf(units, units.length * 2);
        int o = cubes++ * UNIT;
        units[o] = x; units[o + 1] = y; units[o + 2] = z;
        units[o + 3] = turn.x; units[o + 4] = turn.y; units[o + 5] = turn.z; units[o + 6] = turn.w;
        units[o + 7] = size; units[o + 8] = white; units[o + 9] = heart;
    }

    /** The eight corners of a box in the space m. close 0..1: they come in from outside; arm: how long their strokes are, in blocks. */
    public void corners(Matrix4f m, Vector3f lo, Vector3f hi, float alpha, float close, float arm, float width, int colour) {
        if (alpha <= 0) return;
        float k = 1 - Curve.clamp(close), out = k * k * k * .5F;
        for (int c = 0; c < 8; c++) for (int i = 0; i < 3; i++) {
            for (int a = 0; a < 3; a++) p.setComponent(a, (c >> a & 1) != 0 ? hi.get(a) + out : lo.get(a) - out);
            float l = Math.min(arm, (hi.get(i) - lo.get(i) + 2 * out) * .4F);
            q.set(p).setComponent(i, p.get(i) + ((c >> i & 1) != 0 ? -l : l));
            stroke(m.transformPosition(p), m.transformPosition(q), alpha, width, colour, 0);
        }
    }

    /** All twelve edges: what a thing takes up. */
    public void box(Matrix4f m, Vector3f lo, Vector3f hi, float alpha, float width, int colour, float dashes) {
        for (int i = 0; i < 3; i++) for (int c = 0; c < 4; c++) {
            int u = (i + 1) % 3, v = (i + 2) % 3;
            p.setComponent(u, (c & 1) != 0 ? hi.get(u) : lo.get(u)).setComponent(v, (c & 2) != 0 ? hi.get(v) : lo.get(v)).setComponent(i, lo.get(i));
            q.set(p).setComponent(i, hi.get(i));
            stroke(m.transformPosition(p), m.transformPosition(q), alpha, width, colour, dashes);
        }
    }

    /** A piece of a way, from and to 0..1 of it: it grows from its start, and what has been done goes out. */
    public void way(Path way, float from, float to, float alpha, float width, int colour, float dashes) {
        if (to <= from || alpha <= 0) return;
        int n = Math.max(1, (int) Math.ceil((to - from) * way.length() / .25F));
        way.on(from, p);
        for (int i = 1; i <= n; i++) {
            way.on(from + (to - from) * i / n, q);
            stroke(p, q, alpha, width, colour, dashes);
            p.set(q);
        }
    }

    /** How near a line from a to b comes to a point. */
    public static float reach(Vector3f from, Vector3f a, Vector3f b) {
        float vx = b.x - a.x, vy = b.y - a.y, vz = b.z - a.z, length = vx * vx + vy * vy + vz * vz;
        float t = length < 1e-9F ? 0 : Math.max(0, Math.min(1, ((from.x - a.x) * vx + (from.y - a.y) * vy + (from.z - a.z) * vz) / length));
        return from.distance(a.x + t * vx, a.y + t * vy, a.z + t * vz);
    }

    /** A point that is meant: three short strokes through it. */
    public void cross(Vector3f at, float reach, float alpha, float width, int colour) {
        for (int i = 0; i < 3; i++) {
            p.set(at).setComponent(i, at.get(i) - reach);
            q.set(at).setComponent(i, at.get(i) + reach);
            stroke(p, q, alpha, width, colour, 0);
        }
    }
}
