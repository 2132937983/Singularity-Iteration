// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.488 (BASTION IV): what a drive opens. There are two ways to say it, and both are said with blocks.
 *
 * <p>A drive that is part of a frame, or of a floor beside it, and looks at what the frame holds: all of that opens. So the size of a door is the size of its frame.
 *
 * <p>A drive that stands behind a plain wall and looks at it: the wall opens below that block, three wide, down to the floor. Several of them side by side, or with one block between them, make it wider. There is no
 * frame, and from outside there is nothing to be seen.
 *
 * @param opening what opens; null: nothing does
 * @param why     what is missing then
 */
public record Finder(Opening opening, Why why) {
    public enum Why { NONE, /** It looks at nothing that could open. */ NOTHING, /** What it looks at has no end: a frame is missing. */ FRAME, /** It is larger than {@link Opening#WIDEST}. */ LARGE, /** The plates have no room beside it. */ ROOM, /** Too low for anybody. */ LOW }

    private static final int TALL = 6;

    public static Finder of(Field f, int x, int y, int z) {
        int c = f.at(x, y, z);
        if (Cell.what(c) != Cell.DRIVE) return new Finder(null, Why.NOTHING);
        int side = Cell.face(c);
        int[] p = {x + Cell.step(side, 0), y + Cell.step(side, 1), z + Cell.step(side, 2)};
        int like = f.at(p[0], p[1], p[2]);
        if (!Cell.leaf(like)) return new Finder(null, Why.NOTHING);
        int own = Cell.axisOf(side);
        Finder best = null;
        int most = 0;
        for (int n = 0; n < 3; n++) {
            if (n == own || Cell.gap(like) != Cell.PLAIN && Cell.axisOf(Cell.face(like)) != n || thick(f, p, n)) continue;      // it opens across what it looks along
            Finder a = framed(f, p, n);
            int size = a.opening == null ? 0 : a.opening.wide() * a.opening.high();
            if (best == null || size > most) { best = a; most = size; }
        }
        if (most > 0) return best;
        if (own != 1) { Finder a = behind(f, x, y, z, side, p); if (a.opening != null || best == null) return a; }
        return best == null ? new Finder(null, Why.NOTHING) : best;
    }

    /** The wall goes on behind it: it is no wall but a mass. */
    private static boolean thick(Field f, int[] p, int n) {
        for (int s = -1; s < 2; s += 2) { int[] q = p.clone(); q[n] += s; if (Cell.what(f.at(q[0], q[1], q[2])) == Cell.what(f.at(p[0], p[1], p[2]))) return true; }
        return false;
    }

    private static boolean same(Field f, int like, int n, int x, int y, int z) {
        int c = f.at(x, y, z);
        return Cell.what(c) == Cell.what(like) && (Cell.gap(c) == Cell.PLAIN || Cell.axisOf(Cell.face(c)) == n);
    }

    private static int run(Field f, int like, int[] p, int n, int axis, int sign) {
        int k = 0;
        int[] q = p.clone();
        while (k <= Opening.WIDEST) { q[axis] += sign; if (!same(f, like, n, q[0], q[1], q[2])) break; k++; }
        return k;
    }

    private static Finder framed(Field f, int[] p, int n) {
        int a = n == 0 ? 2 : 0, b = n == 1 ? 2 : 1, like = f.at(p[0], p[1], p[2]);
        int a0 = run(f, like, p, n, a, -1), a1 = run(f, like, p, n, a, 1), b0 = run(f, like, p, n, b, -1), b1 = run(f, like, p, n, b, 1);
        if (a0 + a1 + 1 > Opening.WIDEST || b0 + b1 + 1 > Opening.WIDEST) return new Finder(null, Math.max(Math.max(a0, a1), Math.max(b0, b1)) > Opening.WIDEST ? Why.FRAME : Why.LARGE);
        int[] o = p.clone();
        o[a] -= a0; o[b] -= b0;
        int w = a0 + a1 + 1, h = b0 + b1 + 1;
        // every block of it, and an edge all around that is something else and not nothing
        for (int i = -1; i <= w; i++) for (int j = -1; j <= h; j++) {
            boolean in = i >= 0 && i < w && j >= 0 && j < h, corner = (i < 0 || i == w) && (j < 0 || j == h);
            if (corner) continue;
            int[] q = o.clone();
            q[a] += i; q[b] += j;
            if (in != same(f, like, n, q[0], q[1], q[2]) || !in && f.at(q[0], q[1], q[2]) == Cell.AIR) return new Finder(null, Why.FRAME);
        }
        if (n != 1 && h < 2) return new Finder(null, Why.LOW);
        return fit(f, o, n, a, b, w, h);
    }

    /** It slides the way that is shorter; where there is no room, the other way. */
    private static Finder fit(Field f, int[] o, int n, int a, int b, int w, int h) {
        Opening one = Opening.plan(f, o[0], o[1], o[2], n, a, w, h), two = Opening.plan(f, o[0], o[1], o[2], n, b, h, w);
        if (n != 1) { if (one != null) return new Finder(one, Why.NONE); }      // a door goes to the sides
        else if (one != null && (two == null || one.way() <= two.way())) return new Finder(one, Why.NONE);
        return two != null ? new Finder(two, Why.NONE) : new Finder(null, Why.ROOM);
    }

    /**
     * 0.1.11.489: the blocks that are missing so that it opens, x y z and what belongs there: {@link Cell#FRAME} at its edge, {@link Cell#SHELL} inside or beside it. None: it opens, or there
     * is more than one way to go on and nobody can tell.
     */
    public static List<int[]> lacks(Field f, int x, int y, int z) {
        Finder is = of(f, x, y, z);
        if (is.opening != null || is.why != Why.FRAME && is.why != Why.ROOM) return List.of();
        int side = Cell.face(f.at(x, y, z)), own = Cell.axisOf(side);
        int[] p = {x + Cell.step(side, 0), y + Cell.step(side, 1), z + Cell.step(side, 2)};
        int like = f.at(p[0], p[1], p[2]);
        List<int[]> best = List.of();
        for (int n = 0; n < 3; n++) {
            if (n == own || Cell.gap(like) != Cell.PLAIN && Cell.axisOf(Cell.face(like)) != n || thick(f, p, n)) continue;
            int a = n == 0 ? 2 : 0, b = n == 1 ? 2 : 1;
            int a0 = run(f, like, p, n, a, -1), a1 = run(f, like, p, n, a, 1), b0 = run(f, like, p, n, b, -1), b1 = run(f, like, p, n, b, 1), w = a0 + a1 + 1, h = b0 + b1 + 1;
            if (w > Opening.WIDEST || h > Opening.WIDEST) continue;
            int[] o = p.clone();
            o[a] -= a0; o[b] -= b0;
            List<int[]> out = new ArrayList<>();
            for (int i = -1; i <= w; i++) for (int j = -1; j <= h; j++) {
                boolean in = i >= 0 && i < w && j >= 0 && j < h;
                if ((i < 0 || i == w) && (j < 0 || j == h)) continue;
                int[] q = o.clone();
                q[a] += i; q[b] += j;
                if (in != same(f, like, n, q[0], q[1], q[2]) || !in && f.at(q[0], q[1], q[2]) == Cell.AIR) out.add(new int[]{q[0], q[1], q[2], in ? Cell.what(like) : Cell.FRAME});
            }
            if (out.isEmpty()) beside(f, o, n, a, b, w, h, out);
            if (!out.isEmpty() && (best.isEmpty() || out.size() < best.size())) best = out;
        }
        return best;
    }

    /** Where the plates of a rectangle would go, and there is no wall. */
    private static void beside(Field f, int[] o, int n, int a, int b, int w, int h, List<int[]> out) {
        int need = (w * 8 + Opening.MOST * 16 - 1) / (Opening.MOST * 16);
        for (int k = 1; k <= need; k++) for (int j = 0; j < h; j++) for (int s = 0; s < 2; s++) {
            int[] q = o.clone();
            q[a] += s == 0 ? -k : w - 1 + k; q[b] += j;
            if (!Cell.hollow(f.at(q[0], q[1], q[2]))) out.add(new int[]{q[0], q[1], q[2], Cell.SHELL});
        }
    }

    private static Finder behind(Field f, int x, int y, int z, int side, int[] p) {
        int n = Cell.axisOf(side), a = n == 0 ? 2 : 0, like = f.at(p[0], p[1], p[2]);
        if (Cell.what(like) != Cell.SHELL || thick(f, p, n)) return new Finder(null, Why.NOTHING);
        int[] d = {x, y, z};
        int lo = 0, hi = 0;
        for (int s = -1; s < 2; s += 2) for (int k = 1; k < Opening.WIDEST; k++) {
            int[] q = d.clone();
            q[a] += s * k;
            int c = f.at(q[0], q[1], q[2]), last = s < 0 ? lo : hi;
            if (Cell.what(c) == Cell.DRIVE && Cell.face(c) == side) { if (s < 0) lo = k; else hi = k; }
            else if (k > last + 1) break;      // with one block between them their doors would share a column: it is one door
        }
        int w = lo + hi + 3, h = 0;
        if (w > Opening.WIDEST) return new Finder(null, Why.LARGE);
        int[] q = p.clone();
        while (h < TALL) { q[1]--; if (!same(f, like, n, q[0], q[1], q[2])) break; h++; }
        if (h < 2) return new Finder(null, Why.LOW);
        int[] o = {p[0], p[1] - h, p[2]};
        o[a] -= lo + 1;
        for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) {
            q = o.clone();
            q[a] += i; q[1] += j;
            if (!same(f, like, n, q[0], q[1], q[2])) return new Finder(null, Why.ROOM);
        }
        return fit(f, o, n, a, 1, w, h);
    }
}
