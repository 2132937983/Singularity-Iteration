// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import static com.miophas.singularity_iteration.common.bastion.cube.Cell.*;

import java.util.function.Consumer;

/**
 * 0.1.11.488 (BASTION IV): what a block of a base looks like where it stands. One block is a whole, good looking cube. Beside others of its kind it is a piece of a larger plate: the
 * edges between them are gone, and the seams are laid over the whole run of blocks, evenly from both of its ends and not every block. Small things are framed; a wall has a foot, large
 * plates, a dark line at the height of a man's hips and plates of another width above it.
 *
 * <p>A surface is the blocks of one group whose sides look the same way and are seen. Each block finds its place in it by itself: how many there are to its left, right, below and above.
 */
public final class Skin {
    private static final Paint[] WHITE = {Paint.LIP, Paint.EDGE, Paint.FALL, Paint.FOOT}, DARK = {Paint.D_LIP, Paint.D_EDGE, Paint.D_FALL, Paint.D_FOOT}, GREY = {Paint.F_LIP, Paint.F_EDGE, Paint.F_FALL, Paint.F_FOOT};
    /** How far a block looks along a wall and up it. */
    private static final int WIDE = 8, HIGH = 32;
    /** Where the seams of a run of so many blocks are, pixels; and those above the line. Longer ones have one every three blocks of the world. */
    private static final int[][] A = {{}, {}, {}, {}, {32}, {24, 56}, {48}, {32, 80}, {48, 80}}, B = {{}, {}, {}, {24}, {16, 48}, {40}, {24, 72}, {56}, {32, 64, 96}};
    private static final int EVERY = 48;
    /** Of a wall: how high its foot is, where the line runs, how high it is, how far it is to the next one. */
    private static final float FOOT = 3, LINE = 32, LINE_HIGH = 2, AGAIN = 48, SEAM = .25F;

    private final Field f;
    private final Pen pen;
    private int x, y, z, cell, side, group;
    /** How many more of the surface are on each side: left, right, below, above. */
    private int left, right, low, high;

    public Skin(Field field, Consumer<Face> out) { f = field; pen = new Pen(out); }

    /** Everything that is seen of the block at this place. */
    public void draw(int x, int y, int z) {
        this.x = x; this.y = y; this.z = z;
        cell = f.at(x, y, z);
        if (!base(cell) || gone(cell)) return;
        for (side = 0; side < 6; side++) if (seen(x, y, z, side)) face();
    }

    /** One flap of a rack, 0 the lower, as it lies in the wall. */
    void flap(int x, int y, int z, int i) {
        this.x = x; this.y = y; this.z = z;
        cell = f.at(x, y, z); side = Cell.face(cell);
        pen.on(x, y, z, side);
        pen.soft(1, 1, 1, 1);
        int[] q = Rack.row(f, x, y, z);
        Device.flap(pen, q[0], q[1], i);
    }

    /** A plate of a leaf that is not in its place: somebody else draws it. What opens otherwise stays where it is and shows what is in it. */
    private static boolean gone(int cell) { return leaf(cell) && gap(cell) >= MOVES; }

    private boolean seen(int x, int y, int z, int side) {
        int[] n = STEP[side];
        int b = f.at(x + n[0], y + n[1], z + n[2]);
        return !hides(b) && !(what(b) == GLASS && what(f.at(x, y, z)) == GLASS);
    }

    /** 0: it stands for itself. */
    private static int group(int cell, int side) {
        int shut = gap(cell) == SHUT ? 16 : 0;
        if (white(cell, side)) return 1 + shut;
        return switch (what(cell)) {
            case FRAME -> 2;
            case DECK -> (side == UP ? 3 : 4) + shut;
            case GLASS -> 5;
            case LAMP -> 6;
            case UNIT -> 7;
            case DRIVE -> Cell.face(cell) == side || Cell.face(cell) == (side ^ 1) ? 0 : 8;
            case RACK -> 9;
            default -> 0;
        };
    }

    private boolean kin(int x, int y, int z) {
        int c = f.at(x, y, z);
        return base(c) && !gone(c) && group(c, side) == group && seen(x, y, z, side) && gap(f.at(x + STEP[side][0], y + STEP[side][1], z + STEP[side][2])) == PLAIN;
    }

    private int run(int x, int y, int z, int[] d, int sign, int most) {
        int n = 0;
        while (n < most && kin(x + d[0] * sign * (n + 1), y + d[1] * sign * (n + 1), z + d[2] * sign * (n + 1))) n++;
        return n;
    }

    private boolean at(int u, int v, int n) {      // a block hides light there, counted in the axes of the side
        int[] a = Pen.U[side], b = Pen.V[side], c = STEP[side];
        return hides(f.at(x + a[0] * u + b[0] * v + c[0] * n, y + a[1] * u + b[1] * v + c[1] * n, z + a[2] * u + b[2] * v + c[2] * n));
    }

    private void soft() {
        boolean l = at(-1, 0, 1), r = at(1, 0, 1), d = at(0, -1, 1), u = at(0, 1, 1);
        pen.soft(corner(l, d, -1, -1), corner(r, d, 1, -1), corner(r, u, 1, 1), corner(l, u, -1, 1));
    }

    private float corner(boolean a, boolean b, int u, int v) { return 1 - (a ? .2F : 0) - (b ? .2F : 0) - (a && b || at(u, v, 1) ? .2F : 0); }

    private void face() {
        pen.on(x, y, z, side);
        soft();
        group = group(cell, side);
        int c = f.at(x + STEP[side][0], y + STEP[side][1], z + STEP[side][2]);
        if (gone(c) && hollow(cell)) {
            int n = axisOf(Cell.face(c));
            if (axis(c) == axisOf(side)) { jamb(Pen.U[side][n] != 0); return; }
            if (n != axisOf(side)) { track(Pen.U[side][n] != 0); return; }
        }
        if (group == 0) { Device.face(pen, cell, side, this); return; }
        int[] a = Pen.U[side], b = Pen.V[side];
        if ((group & 15) == 1) { plates(WHITE, Paint.WHITE, Paint.SEAM, Paint.PIT, true); return; }
        if ((group & 15) == 3) { plates(GREY, Paint.DECK, Paint.F_SEAM, Paint.D_PIT, false); return; }
        if ((group & 15) == 4) { plates(GREY, Paint.STEELS, Paint.F_SEAM, Paint.D_PIT, false); return; }
        left = run(x, y, z, a, -1, WIDE); right = run(x, y, z, a, 1, WIDE); low = run(x, y, z, b, -1, WIDE); high = run(x, y, z, b, 1, WIDE);
        switch (group & 15) {
            case 2 -> frame();
            case 5 -> glass();
            case 6 -> lamp();
            case 7 -> units();
            case 8 -> Device.coils(pen, cell, side, along(Cell.face(cell)));
            case 9 -> { int[] q = Rack.row(f, x, y, z); Device.shutter(pen, cell, q[0], q[1]); }
            default -> { }
        }
    }

    /** True when the axis of a side runs along u here. */
    private boolean along(int of) { return Pen.U[side][axisOf(of)] != 0; }

    // ------------------------------------------------------------------ where the seams are
    /** What takes part in the order of a wall, or of a floor: windows, lamps and doors stand in it, and the seams run on behind them. */
    private boolean plane(int x, int y, int z) {
        int c = f.at(x, y, z), w = what(c);
        if (!base(c) || w == FRAME || (group & 15) == 4 && w != DECK || (group & 15) == 1 && w == DECK && side > UP) return false;
        int[] n = STEP[side];
        int b = f.at(x + n[0], y + n[1], z + n[2]);
        return !hides(b) && gap(b) == PLAIN;      // what an opening covers, or uncovers, is no part of it
    }

    private int span(int[] d, int sign, int most) {
        int n = 0;
        while (n < most && plane(x + d[0] * sign * (n + 1), y + d[1] * sign * (n + 1), z + d[2] * sign * (n + 1))) n++;
        return n;
    }

    private boolean next(int u, int v) {
        int[] a = Pen.U[side], b = Pen.V[side];
        return kin(x + a[0] * u + b[0] * v, y + a[1] * u + b[1] * v, z + a[2] * u + b[2] * v);
    }

    /**
     * Borders of the plates that lie in this block, pixels from it: the first is at or before 0, the last at or after 16. before, after: how many more blocks there are.
     */
    private float[] borders(int before, int after, int[] d, int[][] table, int shift) {
        int n = before + 1 + after;
        float from = -before * 16, to = (after + 1) * 16;
        float[] out = new float[8];
        int k = 1;
        out[0] = from;
        if (n < table.length) { for (int c : table[n]) { float at = c - before * 16; if (at <= 0) out[0] = at; else if (at < 16) out[k++] = at; else if (at < to) to = at; } }
        else {
            int w = along(d);
            for (int c = Math.floorDiv(w - shift, EVERY) * EVERY + shift; c < w + 16 + EVERY; c += EVERY) {
                float at = c - w;
                if (at <= from + 15 || at >= (after + 1) * 16 - 15) continue;
                if (at <= 0) out[0] = at; else if (at < 16) out[k++] = at; else { to = Math.min(to, at); break; }
            }
        }
        out[k++] = to;
        return java.util.Arrays.copyOf(out, k);
    }

    /** Where this block begins on a line through the world, pixels. */
    private int along(int[] d) { return (d[0] * x + d[1] * y + d[2] * z - (d[0] + d[1] + d[2] < 0 ? 1 : 0)) * 16; }

    private Opening leaf;

    /** 0.1.11.491: other blocks may stand at the same places now. */
    public void begin() { leaf = null; }

    /** Where the plates of a leaf part, if they go along d. */
    private float[] parting(int[] d) {
        if (leaf == null || !leaf.holds(x, y, z)) leaf = Opening.of(f, x, y, z);
        int i = axis(cell), place = i == 0 ? x : i == 1 ? y : z;
        if (leaf == null) return new float[]{0, 16};
        float[] p = leaf.parts(), out = new float[p.length];
        boolean back = d[i] < 0;
        float begin = back ? (place + 1 - leaf.cell(0, 0, i)) * 16 : (place - leaf.cell(0, 0, i)) * 16;
        int m = 0;
        for (int k = 0; k < p.length; k++) {
            float at = back ? begin - p[p.length - 1 - k] : p[k] - begin;
            if (at <= 0) { out[0] = at; m = 1; } else { out[m++] = at; if (at >= 16) break; }
        }
        return java.util.Arrays.copyOf(out, m);
    }

    /** How the surface ends on a side: 0 it goes on, 1 in the air, 2 against something. */
    private int end(int u, int v) { return next(u, v) ? 0 : at(u, v, 0) || at(u, v, 1) || plane(x + Pen.U[side][0] * u + Pen.V[side][0] * v, y + Pen.U[side][1] * u + Pen.V[side][1] * v, z + Pen.U[side][2] * u + Pen.V[side][2] * v) ? 2 : 1; }

    // ------------------------------------------------------------------ plates
    private static final float GAP = .5F;
    private int endL, endR, endD, endU;

    private void plates(Paint[] edge, Paint sheet, Paint seam, Paint pit, boolean wall) {
        int[] a = Pen.U[side], b = Pen.V[side];
        left = span(a, -1, WIDE); right = span(a, 1, WIDE);
        low = span(b, -1, wall && side > UP ? HIGH : WIDE); high = span(b, 1, wall && side > UP ? HIGH : WIDE);
        endL = end(-1, 0); endR = end(1, 0); endD = end(0, -1); endU = end(0, 1);
        int nu = left + 1 + right, nv = low + 1 + high;
        boolean leaf = gap(cell) == SHUT, cutU = leaf && a[axis(cell)] != 0, cutV = leaf && b[axis(cell)] != 0;
        float[] u0 = cutU ? parting(a) : borders(left, right, a, A, 0), u1 = cutU ? u0 : borders(left, right, a, B, 24);
        if (!wall || side <= UP || nv < 3) {
            float[] v = cutV ? parting(b) : side > UP && nv < 3 ? new float[]{-low * 16, (high + 1) * 16} : borders(low, high, b, A, 0);
            band(u0, v, edge, sheet, seam, !leaf && nu <= 3 && nv <= (side > UP ? 2 : 3));
            return;
        }
        // the bands of a wall, from below
        float base = -low * 16, top = (high + 1) * 16, from = base;
        if (low > 0 || at(0, -1, 1)) { recess(base, base + FOOT, 1.25F, pit, edge, sheet, true); from += FOOT; }
        int turn = 0;
        for (float line = base + LINE; ; line += AGAIN, turn ^= 1) {
            boolean last = top - line - LINE_HIGH < 8;
            float to = last ? top : line;
            float[] v = {from, to};
            if (cutV) { float[] q = parting(b), w = {from, to, to, to}; int k = 1; for (float c : q) if (c > from + .1F && c < to - .1F && k < 3) { w[k++] = c; } w[k++] = to; v = java.util.Arrays.copyOf(w, k); }
            if (to > 0 && from < 16) band(turn == 0 ? u0 : u1, v, edge, sheet, seam, false);
            if (last) break;
            recess(line, line + LINE_HIGH, 1.25F, pit, edge, sheet, false);
            from = line + LINE_HIGH;
        }
    }

    /** How wide the gap is there: between a leaf and the wall it is cut from it is a seam like the others. */
    private float joint(int u, int v) {
        int[] a = Pen.U[side], b = Pen.V[side];
        int c = f.at(x + a[0] * u + b[0] * v, y + a[1] * u + b[1] * v, z + a[2] * u + b[2] * v);
        return base(c) && (group(c, side) & 15) == (group & 15) ? SEAM : GAP;
    }

    /** Plates between these borders, as far as they lie in this block. What is not plate is the gap between them: one dark sheet under all of it. */
    private void band(float[] u, float[] v, Paint[] edge, Paint sheet, Paint seam, boolean framed) {
        float l = endL == 2 ? joint(-1, 0) : endL == 1 ? 0 : -99, r = endR == 2 ? 16 - joint(1, 0) : endR == 1 ? 16 : 999, d = endD == 2 ? joint(0, -1) : endD == 1 ? 0 : -999, t = endU == 2 ? 16 - joint(0, 1) : endU == 1 ? 16 : 999;
        float u9 = u[u.length - 1], v9 = v[v.length - 1], c0 = Math.max(0, v[0]), c1 = Math.min(16, v9);
        boolean open = u.length > 2 || v.length > 2 || endL == 2 || endR == 2 || endD == 2 && v[0] <= 0 || endU == 2 && v9 >= 16 || u[0] == 0 && left > 0 || u9 == 16 && right > 0 || v[0] == 0 && low > 0 || v9 == 16 && high > 0;
        if (open) {
            pen.shade(.8F).flat(0, c0, 16, c1, 1, seam);
            pen.shade(1);
            if (endU > 0 && v9 >= 16) pen.wallV(16, 0, 16, 0, 1, false, seam, .8F);      // where a gap runs out at an edge one would look into the block
            if (endD > 0 && v[0] <= 0) pen.wallV(0, 0, 16, 0, 1, true, seam, .8F);
            if (endL > 0) pen.wallU(0, c0, c1, 0, 1, true, seam, .8F);
            if (endR > 0) pen.wallU(16, c0, c1, 0, 1, false, seam, .8F);
        }
        float from = -left * 16, to = (right + 1) * 16, base = -low * 16, top = (high + 1) * 16;
        for (int i = 0; i + 1 < u.length; i++) for (int j = 0; j + 1 < v.length; j++) {
            float a = Math.max(l, u[i] + (u[i] == from ? 0 : SEAM)), b = Math.min(r, u[i + 1] - (u[i + 1] == to ? 0 : SEAM));
            float c = Math.max(d, v[j] + (v[j] == base || v[j] % 16 != 0 && j == 0 ? 0 : SEAM)), e = Math.min(t, v[j + 1] - (v[j + 1] == top || j + 2 == v.length && v[j + 1] % 16 != 0 ? 0 : SEAM));
            int h = hash(Math.round(u[i] + along(Pen.U[side])), Math.round(v[j] + along(Pen.V[side])));
            pen.shade(1 - (h & 3) * .012F).sheet((left + (h >> 2 & 3)) * 16, (low + (h >> 4 & 3)) * 16);
            if (framed) let(a, c, b, e, edge, sheet, seam);
            else { pen.rim(a, c, b, e, .5F, 0, edge); pen.flat(a + .5F, c + .5F, b - .5F, e - .5F, 0, sheet); }
            pen.shade(1).sheet(0, 0);
        }
    }

    /** A small thing: a frame, and a plate let into it. */
    private void let(float a, float c, float b, float d, Paint[] edge, Paint sheet, Paint seam) {
        pen.rim(a, c, b, d, 1, 0, edge);
        pen.flat(a + 1, c + 1, b - 1, c + 2, 0, sheet); pen.flat(a + 1, d - 2, b - 1, d - 1, 0, sheet);
        pen.flat(a + 1, c + 2, a + 2, d - 2, 0, sheet); pen.flat(b - 2, c + 2, b - 1, d - 2, 0, sheet);
        pen.pit(a + 2, c + 2, b - 2, d - 2, 0, 1, edge[2], .8F);
        pen.flat(a + 2, c + 2, b - 2, d - 2, 1, seam);
        pen.lump(a + 2.5F, c + 2.5F, b - 2.5F, d - 2.5F, .5F, 1, sheet, edge[2]);
        pen.rim(a + 2.5F, c + 2.5F, b - 2.5F, d - 2.5F, .5F, .49F, edge);
        bolts(a + 4, c + 4, b - 4, d - 4, .48F, edge == DARK ? Paint.D_BOLT : Paint.BOLT);
    }

    private void bolts(float u0, float v0, float u1, float v1, float d, Paint p) {
        for (int i = 0; i < 4; i++) { float u = (i & 1) == 0 ? u0 : u1 - 1, v = i < 2 ? v0 : v1 - 1; pen.flat(u, v, u + 1, v + 1, d, p); }
    }

    /** A dark channel across the whole wall. foot: it lies under the wall, and the wall stands on its ends. */
    private void recess(float v0, float v1, float deep, Paint pit, Paint[] edge, Paint sheet, boolean foot) {
        if (v1 <= 0 || v0 >= 16) return;
        float a = endL == 1 ? foot ? 2 : 1 : endL == 2 ? GAP : 0, b = endR == 1 ? foot ? 14 : 15 : endR == 2 ? 16 - GAP : 16;
        pen.shade(.7F).flat(a, v0, b, v1, deep, pit);
        pen.shade(1).pit(a, v0, b, v1, 0, deep, pit, .6F);
        if (endL > 0) { pen.flat(0, v0, a, v1, 0, endL == 1 ? sheet : Paint.SEAM); if (endL == 1) pen.flat(0, v0, .5F, v1, -.005F, edge[1]); }
        if (endR > 0) { pen.flat(b, v0, 16, v1, 0, endR == 1 ? sheet : Paint.SEAM); if (endR == 1) pen.flat(15.5F, v0, 16, v1, -.005F, edge[2]); }
    }

    private int hash(int a, int b) { int h = a * 0x2545F491 ^ b * 0x1B873593 ^ side * 0x9E3779B9; h ^= h >>> 15; h *= 0x85EBCA6B; return h ^ h >>> 13; }

    // ------------------------------------------------------------------ the frame
    /** One: a knot. In a row: a beam, two flanges and a web with a rail in it. Where rows meet: a knot again. Where they cover an area: dark plates. */
    private void frame() {
        boolean u = left + right > 0, v = low + high > 0;
        if (u && v && area()) { plates(DARK, Paint.DARK, Paint.D_PIT, Paint.D_PIT, false); return; }
        if (u == v) { knot(u); return; }
        int[] d = v ? Pen.V[side] : Pen.U[side], c = v ? Pen.U[side] : Pen.V[side];
        int before = length(d, c, -1), after = length(d, c, 1);
        beam(v, before, after);
    }

    /** How far a beam goes on: to the next knot. */
    private int length(int[] d, int[] c, int sign) {
        int n = 0;
        while (n < WIDE) {
            int px = x + d[0] * sign * (n + 1), py = y + d[1] * sign * (n + 1), pz = z + d[2] * sign * (n + 1);
            if (!kin(px, py, pz) || kin(px + c[0], py + c[1], pz + c[2]) || kin(px - c[0], py - c[1], pz - c[2])) break;
            n++;
        }
        return n;
    }

    private boolean area() {
        int[] a = Pen.U[side], b = Pen.V[side];
        for (int i = -1; i < 2; i += 2) for (int j = -1; j < 2; j += 2)
            if (kin(x + a[0] * i, y + a[1] * i, z + a[2] * i) && kin(x + b[0] * j, y + b[1] * j, z + b[2] * j) && kin(x + a[0] * i + b[0] * j, y + a[1] * i + b[1] * j, z + a[2] * i + b[2] * j)) return true;
        return false;
    }

    private void knot(boolean joined) {
        pen.rim(0, 0, 16, 16, .5F, 0, DARK);
        ring(.5F, 3, 0, Paint.DARK);
        pen.pit(3, 3, 13, 13, 0, 2, Paint.D_WEB, .6F);
        pen.flat(3, 3, 13, 13, 2, Paint.D_WEB);
        pen.lump(4.5F, 4.5F, 11.5F, 11.5F, joined ? .5F : 1, 2, Paint.DARK, Paint.D_FALL);
        pen.rim(4.5F, 4.5F, 11.5F, 11.5F, .5F, joined ? .49F : .99F, DARK);
        bolts(6, 6, 10, 10, joined ? .48F : .98F, Paint.D_BOLT);
    }

    /** What lies between two squares. */
    private void ring(float a, float b, float d, Paint p) {
        pen.flat(a, a, 16 - a, b, d, p); pen.flat(a, 16 - b, 16 - a, 16 - a, d, p);
        pen.flat(a, b, b, 16 - b, d, p); pen.flat(16 - b, b, 16 - a, 16 - b, d, p);
    }

    private void beam(boolean upright, int before, int after) {
        int n = before + 1 + after;
        float from = -before * 16, to = (after + 1) * 16;
        turn = upright;
        // the flanges
        strip(from, to, 0, 3.5F, 0, Paint.DARK); strip(from, to, 12.5F, 16, 0, Paint.DARK);
        strip(from, to, 0, .5F, -.004F, upright ? Paint.D_EDGE : Paint.D_FOOT); strip(from, to, 15.5F, 16, -.004F, upright ? Paint.D_FALL : Paint.D_LIP);
        // the web between them, and the rail in it
        strip(from, to, 3.5F, 12.5F, 3, Paint.D_WEB);
        walls(from, to, 3.5F, 12.5F, 0, 3);
        strip(from, to, 7, 9, 2.25F, Paint.RAIL);
        edges(from, to, 7, 9, 2.25F, 3);
        // stiffeners: at both ends and every two blocks between
        for (float[] r : ribs(n, upright ? Pen.V[side] : Pen.U[side], before, after)) {
            float a = r[0], b = r[1];
            if (b <= 0 || a >= 16) continue;
            float d = b - a > 2.5F ? 0 : .5F;      // the ends close the beam
            strip(a, b, 3.5F, 12.5F, d, Paint.DARK);
            edges2(a, b, 3.5F, 12.5F, d, 3);
            if (b - a > 2.5F) for (float w : new float[]{5, 10}) strip((a + b) / 2 - .5F, (a + b) / 2 + .5F, w, w + 1, -.01F, Paint.D_BOLT);
        }
    }

    private float[][] ribs(int n, int[] d, int before, int after) {
        java.util.List<float[]> out = new java.util.ArrayList<>();
        float from = -before * 16, to = (after + 1) * 16;
        if (before < WIDE) out.add(new float[]{from, from + 3});
        if (after < WIDE) out.add(new float[]{to - 3, to});
        int w = along(d);
        if (n <= 8) { float middle = (from + to) / 2; for (int k = 0; k * 32 < to - from; k++) for (int s = -1; s < 2; s += 2) { float at = middle + s * (k * 32 + (n % 4 == 0 || n < 4 ? 0 : 16)); if (at - from > 12 && to - at > 12 && (k > 0 || s > 0 || n % 4 != 0 && n >= 4)) out.add(new float[]{at - 1, at + 1}); } }
        else for (int c = Math.floorDiv(w, 32) * 32; c <= w + 32; c += 32) { float at = c - w; if (at - from > 12 && to - at > 12) out.add(new float[]{at - 1, at + 1}); }
        return out.toArray(new float[0][]);
    }

    /** What follows is drawn along a beam: l along it, w across. */
    private boolean turn;
    private void strip(float l0, float l1, float w0, float w1, float d, Paint p) { if (turn) pen.flat(w0, l0, w1, l1, d, p); else pen.flat(l0, w0, l1, w1, d, p); }
    private void walls(float l0, float l1, float w0, float w1, float d0, float d1) {
        if (turn) { pen.wallU(w0, l0, l1, d0, d1, true, Paint.D_FALL, .6F); pen.wallU(w1, l0, l1, d0, d1, false, Paint.D_FALL, .6F); }
        else { pen.wallV(w0, l0, l1, d0, d1, true, Paint.D_FALL, .6F); pen.wallV(w1, l0, l1, d0, d1, false, Paint.D_FALL, .6F); }
    }
    private void edges(float l0, float l1, float w0, float w1, float d0, float d1) {
        if (turn) { pen.wallU(w0, l0, l1, d0, d1, false, Paint.STEEL_DARK, .8F); pen.wallU(w1, l0, l1, d0, d1, true, Paint.STEEL_DARK, .8F); }
        else { pen.wallV(w0, l0, l1, d0, d1, false, Paint.STEEL_DARK, .8F); pen.wallV(w1, l0, l1, d0, d1, true, Paint.STEEL_DARK, .8F); }
    }
    private void edges2(float l0, float l1, float w0, float w1, float d0, float d1) {
        if (turn) { pen.wallV(l0, w0, w1, d0, d1, false, Paint.D_FALL, .6F); pen.wallV(l1, w0, w1, d0, d1, true, Paint.D_LIP, .6F); }
        else { pen.wallU(l0, w0, w1, d0, d1, false, Paint.D_FALL, .6F); pen.wallU(l1, w0, w1, d0, d1, true, Paint.D_EDGE, .6F); }
    }

    // ------------------------------------------------------------------ the inside of an opening
    /** The side the plates go into: a slot between the two skins. across: u goes through the wall. */
    private void jamb(boolean across) {
        boolean dark = what(cell) == FRAME;
        Paint p = dark ? Paint.DARK : what(cell) == DECK ? Paint.STEELS : Paint.WHITE, e = dark ? Paint.D_FALL : Paint.FALL;
        float in = Opening.FIRST - .25F;
        turn = across;
        for (int i = 0; i < 2; i++) { float a = i == 0 ? 0 : 16 - in; across(a, a + in, 0, p); across(i == 0 ? in - .5F : a, i == 0 ? in : a + .5F, -.01F, e); }
        across(in, 16 - in, 5, Paint.D_PIT);
        if (across) { pen.wallU(in, 0, 16, 0, 5, true, Paint.D_WEB, .4F); pen.wallU(16 - in, 0, 16, 0, 5, false, Paint.D_WEB, .4F); }
        else { pen.wallV(in, 0, 16, 0, 5, true, Paint.D_WEB, .4F); pen.wallV(16 - in, 0, 16, 0, 5, false, Paint.D_WEB, .4F); }
        for (int k = -1; k < 2; k += 2) {      // the ends of the slot
            int[] d = across ? Pen.V[side] : Pen.U[side], n = STEP[side];
            if (gap(f.at(x + n[0] + d[0] * k, y + n[1] + d[1] * k, z + n[2] + d[2] * k)) != PLAIN) continue;
            if (across) pen.wallV(k < 0 ? 0 : 16, in, 16 - in, 0, 5, k < 0, Paint.D_WEB, .4F); else pen.wallU(k < 0 ? 0 : 16, in, 16 - in, 0, 5, k < 0, Paint.D_WEB, .4F);
        }
    }

    /** The sides the plates run along: a rail for each skin. */
    private void track(boolean across) {
        boolean dark = what(cell) == FRAME, deck = what(cell) == DECK;
        Paint p = dark ? Paint.DARK : deck ? Paint.STEELS : Paint.WHITE;
        pen.flat(0, 0, 16, 16, 0, p);
        turn = across;
        for (float a : new float[]{Opening.FIRST, 16 - Opening.FIRST - Opening.THICK * Opening.MOST}) {
            float b = a + Opening.THICK * Opening.MOST;
            across(a, b, -.01F, Paint.D_PIT);
            for (int i = 1; i < Opening.MOST; i++) across(a + Opening.THICK * i - .25F, a + Opening.THICK * i + .25F, -.02F, Paint.RAIL);
        }
    }

    private void across(float w0, float w1, float d, Paint p) { if (turn) pen.flat(w0, 0, w1, 16, d, p); else pen.flat(0, w0, 16, w1, d, p); }

    // ------------------------------------------------------------------ what one walks on, looks through, is lit by
    private void glass() {
        float l = -left * 16, r = (right + 1) * 16, d = -low * 16, t = (high + 1) * 16, in = 2, deep = 6;
        pen.rim(l, d, r, t, .5F, 0, DARK);
        for (float[] q : new float[][]{{l, d, r, d + in}, {l, t - in, r, t}, {l, d + in, l + in, t - in}, {r - in, d + in, r, t - in}}) pen.flat(Math.max(q[0], l + .5F), Math.max(q[1], d + .5F), Math.min(q[2], r - .5F), Math.min(q[3], t - .5F), 0, Paint.DARK);
        pen.pit(l + in, d + in, r - in, t - in, 0, deep, Paint.D_WEB, .7F);
        float[] u = borders(left, right, Pen.U[side], A, 0);
        for (int i = 1; i + 1 < u.length; i++) pen.lump(u[i] - .75F, d + in, u[i] + .75F, t - in, deep - 2, deep, Paint.DARK, Paint.D_FALL);
        pen.what(Face.CLEAR).flat(l + in, d + in, r - in, t - in, deep, Paint.GLASS);
        pen.what(Face.PLAIN);
    }

    /** A channel with a line of light in it, as long as the row; an area of them is a sheet of light with ribs. */
    private void lamp() {
        boolean row = high + low == 0 || left + right > 0 && !(high + low > 0);
        boolean area = left + right > 0 && high + low > 0;
        float l = -left * 16, r = (right + 1) * 16, d = -low * 16, t = (high + 1) * 16;
        float a, b, c, e;
        if (area) { a = l + 2; b = r - 2; c = d + 2; e = t - 2; }
        else if (row) { a = l + 3; b = r - 3; c = 5; e = 11; }
        else { a = 5; b = 11; c = d + 3; e = t - 3; }
        pen.sheet(left * 16, low * 16);
        pen.rim(l, d, r, t, .5F, 0, WHITE);
        pen.flat(l + .5F, d + .5F, r - .5F, c, 0, Paint.WHITE); pen.flat(l + .5F, e, r - .5F, t - .5F, 0, Paint.WHITE);
        pen.flat(l + .5F, c, a, e, 0, Paint.WHITE); pen.flat(b, c, r - .5F, e, 0, Paint.WHITE);
        pen.sheet(0, 0).pit(a, c, b, e, 0, 2, Paint.PIT, .8F);
        pen.flat(a, c, b, e, 2, Paint.D_PIT);
        if (Cell.gap(cell) == Cell.PLAIN) pen.what(Face.LIT).flat(a + 1, c + 1, b - 1, e - 1, 1.75F, Paint.LIGHT);
        else {      // at rest: only a thread of it glows
            pen.flat(a + 1, c + 1, b - 1, e - 1, 1.75F, Paint.STEEL);
            float m = row ? (c + e) / 2 : 0, n = row ? 0 : (a + b) / 2;
            if (row) pen.what(Face.LIT).flat(a + 1, m - .25F, b - 1, m + .25F, 1.7F, Paint.LIGHT); else pen.what(Face.LIT).flat(n - .25F, c + 1, n + .25F, e - 1, 1.7F, Paint.LIGHT);
        }
        pen.what(Face.PLAIN);
        if (area) { if (right > 0) pen.lump(15, c, 16, e, .5F, 2, Paint.DARK, Paint.D_FALL); if (high > 0) pen.lump(a, 15, b, 16, .5F, 2, Paint.DARK, Paint.D_FALL); }
    }

    private void units() {
        float l = -left * 16, r = (right + 1) * 16, d = -low * 16, t = (high + 1) * 16, in = 2;
        pen.rim(l, d, r, t, .5F, 0, DARK);
        for (float[] q : new float[][]{{l + .5F, d + .5F, r - .5F, d + in}, {l + .5F, t - in, r - .5F, t - .5F}, {l + .5F, d + in, l + in, t - in}, {r - in, d + in, r - .5F, t - in}}) pen.flat(q[0], q[1], q[2], q[3], 0, Paint.DARK);
        pen.pit(l + in, d + in, r - in, t - in, 0, 1.5F, Paint.D_PIT, .6F);
        pen.flat(l + in, d + in, r - in, t - in, 1.5F, Paint.UNITS);
    }

}
