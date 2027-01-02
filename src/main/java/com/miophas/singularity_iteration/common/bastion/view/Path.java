// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/** 0.1.11.470 (BASTION): a way along the lattice: straight pieces, its corners rounded. What goes along it goes at an even pace round the corners too. */
public final class Path {
    /** corner: null for a straight piece. */
    private record Piece(Vector3f from, Vector3f to, Vector3f corner, float start, float length) { }

    private static final int ARC = 8;

    private final List<Piece> pieces = new ArrayList<>();
    private float length;

    public Path(float round, Vector3f... points) {
        Vector3f from = points[0];
        for (int i = 1; i < points.length; i++) {
            if (i == points.length - 1) { add(from, points[i], null); break; }
            Vector3f in = new Vector3f(points[i]).sub(points[i - 1]), out = new Vector3f(points[i + 1]).sub(points[i]);
            float a = in.length(), b = out.length(), r = Math.min(round, Math.min(a, b) / 2);
            if (a < 1e-5F || b < 1e-5F) continue;
            Vector3f p = new Vector3f(points[i]).fma(-r / a, in), q = new Vector3f(points[i]).fma(r / b, out);
            add(from, p, null);
            add(p, q, points[i]);
            from = q;
        }
        if (pieces.isEmpty()) pieces.add(new Piece(points[0], points[points.length - 1], null, 0, 1e-5F));
    }

    private void add(Vector3f a, Vector3f b, Vector3f corner) {
        float l = 0;
        if (corner == null) l = a.distance(b);
        else {
            Vector3f p = new Vector3f(a), q = new Vector3f();
            for (int i = 1; i <= ARC; i++) { l += bend(a, corner, b, i / (float) ARC, q).distance(p); p.set(q); }
        }
        if (l < 1e-5F) return;
        pieces.add(new Piece(a, b, corner, length, l));
        length += l;
    }

    /** From a to b along the axes of a building. order: which axis comes first, 1 to 3 of x, y and z. high: first up (or down) to this height and over at it; NaN: straight by the order. */
    public static Path steps(float round, Vector3f a, Vector3f b, String order, float high) {
        List<Vector3f> out = new ArrayList<>(List.of(a));
        Vector3f p = new Vector3f(a);
        boolean over = !Float.isNaN(high);
        if (over && Math.abs(high - a.y) > .02F) { p.y = high; out.add(new Vector3f(p)); }
        for (char c : order.toCharArray()) {
            int i = c - 'x';
            if (over && i == 1 || Math.abs(p.get(i) - b.get(i)) < .02F) continue;
            p.setComponent(i, b.get(i));
            out.add(new Vector3f(p));
        }
        out.add(b);
        return new Path(round, out.toArray(new Vector3f[0]));
    }

    public float length() { return length; }

    /** The place after k (0..1) of the way. */
    public Vector3f on(float k, Vector3f out) {
        float d = Math.max(0, Math.min(1, k)) * length;
        Piece at = pieces.get(0);
        for (Piece g : pieces) if (d >= g.start) at = g;
        float t = Math.max(0, Math.min(1, (d - at.start) / at.length));
        return at.corner == null ? out.set(at.from).lerp(at.to, t) : bend(at.from, at.corner, at.to, t, out);
    }

    private static Vector3f bend(Vector3f a, Vector3f c, Vector3f b, float t, Vector3f out) {
        float u = 1 - t;
        return out.set(a).mul(u * u).fma(2 * u * t, c).fma(t * t, b);
    }
}
