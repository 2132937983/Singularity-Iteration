// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.488 (BASTION IV): the plates of an {@link Opening}: the faces that {@link Skin} draws for the shut wall, cut where the plates part, and what one sees of a plate when it has left
 * its place: its back and its edges. So the wall that opens is the wall that was there.
 *
 * @param part  from the lower end
 * @param face  1: the upper side of the wall, -1: the lower
 */
public record Leaf(Opening of, int part, int face, List<Face> faces) {
    /** All plates, where they are while it is shut. */
    public static List<Leaf> of(Field f, Opening o) {
        Field shut = (x, y, z) -> { int c = f.at(x, y, z); return o.holds(x, y, z) ? c & ~(3 << 7) | Cell.SHUT << 7 : c; };
        int n = o.normal(), a = o.axis(), b = o.across();
        List<Face> all = new ArrayList<>();
        Skin skin = new Skin(shut, all::add);
        for (int i = 0; i < o.wide(); i++) for (int j = 0; j < o.high(); j++) skin.draw(o.cell(i, j, 0), o.cell(i, j, 1), o.cell(i, j, 2));
        float[] parts = o.parts();
        float a0 = o.cell(0, 0, a), b0 = o.cell(0, 0, b), n0 = o.cell(0, 0, n);
        List<Leaf> out = new ArrayList<>();
        for (int s = -1; s < 2; s += 2) {
            int look = Cell.side(n, s > 0);
            for (int p = 0; p + 1 < parts.length; p++) {
                float lo = a0 + parts[p] / 16, hi = a0 + parts[p + 1] / 16;
                List<Face> mine = new ArrayList<>();
                for (Face q : all) {
                    float at = q.mid(n) - n0 - .5F;
                    if (at * s <= 0 || Cell.axisOf(q.side()) == n && q.side() != look) continue;
                    Face c = q.cut(a, lo, hi);
                    if (c != null) mine.add(c);
                }
                float top = n0 + (s > 0 ? 1 : 0), under = top - s * Opening.THICK / 16;
                for (int j = 0; j < o.high(); j++) {      // in lengths of a block, for the sake of the light
                    float c = b0 + j, d = c + 1;
                    mine.add(quad(n, a, b, under, under, lo, hi, c, d, look ^ 1, Paint.D_WEB));
                    mine.add(quad(a, b, n, lo, lo, c, d, Math.min(top, under), Math.max(top, under), Cell.side(a, false), Paint.D_FALL));
                    mine.add(quad(a, b, n, hi, hi, c, d, Math.min(top, under), Math.max(top, under), Cell.side(a, true), Paint.D_FALL));
                }
                mine.add(quad(b, a, n, b0, b0, lo, hi, Math.min(top, under), Math.max(top, under), Cell.side(b, false), Paint.D_FALL));
                mine.add(quad(b, a, n, b0 + o.high(), b0 + o.high(), lo, hi, Math.min(top, under), Math.max(top, under), Cell.side(b, true), Paint.D_FALL));
                out.add(new Leaf(o, p, s, mine));
            }
        }
        return out;
    }

    /** A rectangle across axis n at a place, over two others. */
    static Face quad(int n, int a, int b, float at, float at2, float a0, float a1, float b0, float b1, int side, Paint paint) {
        float[] p = new float[12], t = new float[8];
        boolean turn = (side & 1) == 1 ^ (a + 1) % 3 == b;      // counter-clockwise from outside
        for (int i = 0; i < 4; i++) {
            int k = turn ? 3 - i : i;
            p[i * 3 + n] = at;
            p[i * 3 + a] = k == 1 || k == 2 ? a1 : a0;
            p[i * 3 + b] = k > 1 ? b1 : b0;
            t[i * 2] = paint.u(0, 8); t[i * 2 + 1] = paint.v(0, 8);
        }
        return new Face(p, t, new float[]{1, 1, 1, 1}, side, Face.PLAIN);
    }

    /** Where it is, blocks from where it was. */
    public void at(float q, float[] out) {
        int i = of.order(part);
        out[of.across()] = 0;
        out[of.normal()] = -face * of.deep(i, q) / 16;
        out[of.axis()] = of.way(part) * of.gone(i, q) / 16;
    }

    /** What it fills, pixels from the corner of the opening: along, across the wall; from and to. For those who want to know whether it meets another. */
    public float[] box(float q) {
        int i = of.order(part);
        float[] parts = of.parts();
        float go = of.way(part) * of.gone(i, q), d = of.deep(i, q), top = face > 0 ? 16 - d : d;
        return new float[]{parts[part] + go, parts[part + 1] + go, face > 0 ? top - Opening.THICK : top, face > 0 ? top : top + Opening.THICK};
    }
}
