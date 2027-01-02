// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

/**
 * 0.1.11.488 (BASTION IV): a rectangle of a base. Corners counter-clockwise seen from outside.
 *
 * @param p    4 x (x y z), blocks
 * @param uv   4 x (u v), 0..1 of the picture of {@link Paint}
 * @param open how much light reaches each corner, 0..1; above 1: a lamp of its own shines on it, and it is never darker than what is above 1
 * @param side where it looks, a side of {@link Cell}
 * @param what {@link #PLAIN}, {@link #LIT}: gives light itself, {@link #CLEAR}: glass
 */
public record Face(float[] p, float[] uv, float[] open, int side, int what) {
    public static final int PLAIN = 0, LIT = 1, CLEAR = 2;

    /** The part of it between two places on an axis, blocks; null: nothing. Only for what lies along the axes, as all of them do. */
    public Face cut(int axis, float lo, float hi) {
        float a = Float.MAX_VALUE, b = -Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) { a = Math.min(a, p[i * 3 + axis]); b = Math.max(b, p[i * 3 + axis]); }
        if (b - a < 1e-5F) return (side % 2 == 1 ? a > lo + 1e-4F && a <= hi + 1e-4F : a >= lo - 1e-4F && a < hi - 1e-4F) ? this : null;      // it looks along the axis: it belongs to what is behind it
        if (a >= lo - 1e-5F && b <= hi + 1e-5F) return this;
        if (b <= lo + 1e-5F || a >= hi - 1e-5F) return null;
        float from = Math.max(a, lo), to = Math.min(b, hi);
        float[] q = p.clone(), t = uv.clone(), o = open.clone();
        for (int i = 0; i < 4; i++) {
            float at = p[i * 3 + axis], want = Math.max(from, Math.min(to, at));
            if (want == at) continue;
            int j = mate(i, axis);      // the corner at the other end of this edge
            float other = p[j * 3 + axis], k = (want - at) / (other - at);
            q[i * 3 + axis] = want;
            for (int c = 0; c < 2; c++) t[i * 2 + c] = uv[i * 2 + c] + (uv[j * 2 + c] - uv[i * 2 + c]) * k;
            o[i] = open[i] + (open[j] - open[i]) * k;
        }
        return new Face(q, t, o, side, what);
    }

    private int mate(int i, int axis) {
        int a = i + 1 & 3, b = i + 3 & 3;
        return Math.abs(p[a * 3 + axis] - p[i * 3 + axis]) > Math.abs(p[b * 3 + axis] - p[i * 3 + axis]) ? a : b;
    }

    /** The same, counted from another place. */
    public Face from(float x, float y, float z) {
        float[] q = p.clone();
        for (int i = 0; i < 4; i++) { q[i * 3] -= x; q[i * 3 + 1] -= y; q[i * 3 + 2] -= z; }
        return new Face(q, uv, open, side, what);
    }

    public float mid(int axis) { return (p[axis] + p[3 + axis] + p[6 + axis] + p[9 + axis]) / 4; }
}
