// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import java.util.ArrayList;
import java.util.List;

/** 0.1.11.488 (BASTION IV): boxes for what moves, in pixels of its own space; the faces come out in blocks. A box looks to -z with its front and takes a picture for each side. */
public final class Form {
    public final List<Face> faces = new ArrayList<>();
    private float ox, oy, oz;
    private int what;

    /** The next boxes are counted from here, pixels. */
    public Form from(float x, float y, float z) { ox = x; oy = y; oz = z; return this; }
    public Form what(int w) { what = w; return this; }

    public Form box(float x0, float y0, float z0, float x1, float y1, float z1, Paint all) { return box(x0, y0, z0, x1, y1, z1, all, all, all, all, all, all); }
    /** Lit as a cut piece of metal: bright above, dark below. */
    public Form bar(float x0, float y0, float z0, float x1, float y1, float z1, boolean dark) {
        return dark ? box(x0, y0, z0, x1, y1, z1, Paint.D_FOOT, Paint.D_LIP, Paint.D_EDGE, Paint.D_EDGE, Paint.D_FALL, Paint.D_FALL) : box(x0, y0, z0, x1, y1, z1, Paint.FOOT, Paint.LIP, Paint.EDGE, Paint.EDGE, Paint.FALL, Paint.FALL);
    }
    public Form steel(float x0, float y0, float z0, float x1, float y1, float z1) { return box(x0, y0, z0, x1, y1, z1, Paint.STEEL_DARK, Paint.STEEL_LIT, Paint.STEEL, Paint.STEEL, Paint.STEEL_DARK, Paint.STEEL_DARK); }

    /** Pictures in the order of the sides: down, up, north, south, west, east; null: that side is not seen. */
    public Form box(float x0, float y0, float z0, float x1, float y1, float z1, Paint... p) {
        float[] lo = {x0, y0, z0}, hi = {x1, y1, z1};
        for (int s = 0; s < 6; s++) if (p[s] != null) {
            int n = Cell.axisOf(s);
            int[] u = Pen.U[s], v = Pen.V[s];
            float[] q = new float[12], t = new float[8];
            for (int i = 0; i < 4; i++) {
                boolean far = i == 1 || i == 2, up = i > 1;
                float a = 0, b = 0;
                for (int c = 0; c < 3; c++) {
                    float at = c == n ? (s & 1) == 1 ? hi[c] : lo[c] : u[c] != 0 ? far == u[c] > 0 ? hi[c] : lo[c] : up == v[c] > 0 ? hi[c] : lo[c];
                    q[i * 3 + c] = (at + (c == 0 ? ox : c == 1 ? oy : oz)) / 16;
                    if (u[c] != 0) a = far ? hi[c] - lo[c] : 0;
                    if (v[c] != 0) b = up ? 0 : hi[c] - lo[c];
                }
                t[i * 2] = p[s].runs() ? p[s].u(0, a) : p[s].u(0, 0); t[i * 2 + 1] = p[s].runs() ? p[s].v(0, b) : p[s].v(0, 0);
            }
            faces.add(new Face(q, t, new float[]{1, 1, 1, 1}, s, what));
        }
        return this;
    }
}
