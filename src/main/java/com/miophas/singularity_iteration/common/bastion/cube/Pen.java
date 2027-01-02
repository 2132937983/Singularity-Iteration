// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import java.util.function.Consumer;

/**
 * 0.1.11.488 (BASTION IV): draws on one side of one block: rectangles at a depth under that side and the walls between two depths. u goes to the right and v up as one looks at the
 * side, both in pixels, 0 to 16; on a floor v goes to the north, on a ceiling to the south.
 */
final class Pen {
    /** For each side: where u goes, where v goes. */
    static final int[][] U = {{1, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, 0, -1}}, V = {{0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}};

    private final Consumer<Face> out;
    private int side, x, y, z;
    /** Where the sheets begin, pixels from this block. */
    private float su, sv;
    /** Light at the four corners of the side: 0 0, 1 0, 1 1, 0 1. */
    private final float[] soft = {1, 1, 1, 1};
    private float shade = 1, ownLow, ownHigh;
    private int what;

    Pen(Consumer<Face> out) { this.out = out; }

    Pen on(int x, int y, int z, int side) {
        this.x = x; this.y = y; this.z = z; this.side = side;
        su = sv = 0;
        shade = 1;
        ownLow = ownHigh = 0;
        what = Face.PLAIN;
        return this;
    }

    void soft(float a, float b, float c, float d) { soft[0] = a; soft[1] = b; soft[2] = c; soft[3] = d; }
    /** The sheets begin so many pixels to the left of and below this block. */
    Pen sheet(float u, float v) { su = u; sv = v; return this; }
    Pen shade(float s) { shade = s; return this; }
    /** The thing has a lamp of its own: it is never darker than this at its foot and at its head, 0..1; 0: no lamp. */
    Pen own(float low, float high) { ownLow = low; ownHigh = high; return this; }
    Pen what(int w) { what = w; return this; }

    private float soft(float u, float v) {
        float a = Math.max(0, Math.min(1, u / 16)), b = Math.max(0, Math.min(1, v / 16));
        if (ownHigh > 0) return 1 + ownLow + (ownHigh - ownLow) * b;
        return ((soft[0] * (1 - a) + soft[1] * a) * (1 - b) + (soft[3] * (1 - a) + soft[2] * a) * b) * shade;
    }

    private void place(float[] to, int i, float u, float v, float d) {
        int[] a = U[side], b = V[side], n = Cell.STEP[side];
        // the corner u 0 v 0 of the side: where u or v goes down, the block begins at its far end
        for (int c = 0; c < 3; c++) {
            float o = n[c] > 0 || a[c] < 0 || b[c] < 0 ? 1 : 0;
            to[i * 3 + c] = (c == 0 ? x : c == 1 ? y : z) + o + (a[c] * u + b[c] * v - n[c] * d) / 16;
        }
    }

    /** A rectangle at depth d that looks out of the side. It is cut at the edge of the block. */
    void flat(float u0, float v0, float u1, float v1, float d, Paint paint) {
        u0 = Math.max(0, u0); v0 = Math.max(0, v0); u1 = Math.min(16, u1); v1 = Math.min(16, v1);
        if (u1 - u0 < 1e-4F || v1 - v0 < 1e-4F) return;
        float[] p = new float[12], t = new float[8], o = new float[4];
        for (int i = 0; i < 4; i++) {
            float u = i == 1 || i == 2 ? u1 : u0, v = i > 1 ? v1 : v0;
            place(p, i, u, v, d);
            t[i * 2] = paint.u(su, u);
            t[i * 2 + 1] = paint.runs() ? paint.v(-sv - 16, 16 - v) : paint.v(0, 0);
            o[i] = soft(u, v);
        }
        out.accept(new Face(p, t, o, side, what));
    }

    /** A wall along v at u, from depth d0 (nearer to who looks) to d1, that looks to larger u or to smaller. deep: how dark it gets at the bottom. */
    void wallU(float u, float v0, float v1, float d0, float d1, boolean larger, Paint paint, float deep) {
        v0 = Math.max(0, v0); v1 = Math.min(16, v1);
        if (v1 - v0 < 1e-4F || d1 - d0 < 1e-4F || u < -1e-4F || u > 16 + 1e-4F) return;
        int[] a = U[side];
        quad(new float[][]{{u, v0, larger ? d0 : d1}, {u, v0, larger ? d1 : d0}, {u, v1, larger ? d1 : d0}, {u, v1, larger ? d0 : d1}}, a, larger, paint, d0, deep);
    }

    /** A wall along u at v that looks up or down. */
    void wallV(float v, float u0, float u1, float d0, float d1, boolean up, Paint paint, float deep) {
        u0 = Math.max(0, u0); u1 = Math.min(16, u1);
        if (u1 - u0 < 1e-4F || d1 - d0 < 1e-4F || v < -1e-4F || v > 16 + 1e-4F) return;
        int[] b = V[side];
        quad(new float[][]{{u0, v, up ? d0 : d1}, {u1, v, up ? d0 : d1}, {u1, v, up ? d1 : d0}, {u0, v, up ? d1 : d0}}, b, up, paint, d0, deep);
    }

    private void quad(float[][] c, int[] along, boolean forward, Paint paint, float top, float deep) {
        float[] p = new float[12], t = new float[8], o = new float[4];
        for (int i = 0; i < 4; i++) {
            place(p, i, c[i][0], c[i][1], c[i][2]);
            t[i * 2] = paint.u(0, 8); t[i * 2 + 1] = paint.v(0, 8);
            if (!paint.runs()) { t[i * 2] = paint.u(0, 0); t[i * 2 + 1] = paint.v(0, 0); }
            o[i] = ownHigh > 0 ? soft(c[i][0], c[i][1]) : soft(c[i][0], c[i][1]) * (c[i][2] > top + 1e-4F ? deep : 1);
        }
        int s = -1;
        for (int k = 0; k < 6; k++) { int[] q = Cell.STEP[k]; int f = forward ? 1 : -1; if (q[0] == along[0] * f && q[1] == along[1] * f && q[2] == along[2] * f) s = k; }
        out.accept(new Face(p, t, o, s, what));
    }

    /** The four walls of a hole, from d0 down to d1. */
    void pit(float u0, float v0, float u1, float v1, float d0, float d1, Paint paint, float deep) {
        wallU(u0, v0, v1, d0, d1, true, paint, deep);
        wallU(u1, v0, v1, d0, d1, false, paint, deep);
        wallV(v0, u0, u1, d0, d1, true, paint, deep);
        wallV(v1, u0, u1, d0, d1, false, paint, deep);
    }

    /** Something that stands up from depth d1 to d0: its face and its four sides. */
    void lump(float u0, float v0, float u1, float v1, float d0, float d1, Paint face, Paint rim) {
        flat(u0, v0, u1, v1, d0, face);
        wallU(u0, v0, v1, d0, d1, false, rim, .6F);
        wallU(u1, v0, v1, d0, d1, true, rim, .6F);
        wallV(v0, u0, u1, d0, d1, false, rim, .6F);
        wallV(v1, u0, u1, d0, d1, true, rim, .6F);
    }

    /** A cut edge round a sheet: light above and on the left, dark below and on the right. w: how wide. */
    void rim(float u0, float v0, float u1, float v1, float w, float d, Paint[] edge) {
        flat(u0, v1 - w, u1, v1, d, edge[0]);
        flat(u0, v0 + w, u0 + w, v1 - w, d, edge[1]);
        flat(u1 - w, v0 + w, u1, v1 - w, d, edge[2]);
        flat(u0, v0, u1, v0 + w, d, edge[3]);
    }
}
