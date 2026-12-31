// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.rig;

import com.miophas.singularity_iteration.common.client.suit.PixelCanvas;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the workshop of the machine pictures. Parts of real machines (castings, barrels, shafts, motors,
 * gauges, pipes, wheels) in materials of five tones, lit from the upper left, drawn cell by cell in panel coordinates.
 *
 * <p>A material is {outline, dark, body, light, edge light}. Nothing here knows the game; the offline GUI lab draws with it.
 */
public final class Rig {
    public static final int[] CAST = {0xFF1B1E21, 0xFF33383D, 0xFF4B5258, 0xFF69727A, 0xFF8D979F},
        STEEL = {0xFF22272B, 0xFF535C63, 0xFF7D8890, 0xFFA6B0B6, 0xFFDCE3E6},
        CHROME = {0xFF2A3036, 0xFF6C7880, 0xFFB4C0C6, 0xFFE3EAEC, 0xFFFFFFFF},
        COPPER = {0xFF3A1D0E, 0xFF7E4322, 0xFFB56A38, 0xFFDD9560, 0xFFF9CBA0},
        BRASS = {0xFF3B2C0C, 0xFF7C6224, 0xFFB08D3B, 0xFFD8B65E, 0xFFF6E3A4},
        GREEN = {0xFF14251F, 0xFF27463B, 0xFF3A6453, 0xFF55866F, 0xFF86B39B},
        BLUE = {0xFF131F2E, 0xFF243B55, 0xFF365877, 0xFF52799C, 0xFF87A9C6},
        OCHRE = {0xFF35240B, 0xFF6E4E1A, 0xFF9C7229, 0xFFC4954A, 0xFFE9C488},
        CREAM = {0xFF3A372D, 0xFF8D8772, 0xFFC4BEA8, 0xFFE2DDCB, 0xFFFBF8EE},
        RUST = {0xFF2C140D, 0xFF5B2A1B, 0xFF87412A, 0xFFAE6142, 0xFFD6906C},
        SLATE = {0xFF15191D, 0xFF2A3138, 0xFF414B54, 0xFF5D6973, 0xFF87949E},
        CERAMIC = {0xFF4A4E52, 0xFF9BA2A7, 0xFFCFD5D8, 0xFFEDF1F2, 0xFFFFFFFF},
        BRICK = {0xFF2D1711, 0xFF693729, 0xFF8E4D3A, 0xFFAF6A54, 0xFFCB8C76},
        RUBBER = {0xFF0E0F10, 0xFF1A1C1E, 0xFF2A2D30, 0xFF3D4145, 0xFF565B60},
        CARBON = {0xFF0B0D11, 0xFF171B22, 0xFF252B35, 0xFF3A4352, 0xFF5E6B80},
        GOLD = {0xFF41300B, 0xFF8A6A1C, 0xFFC79E35, 0xFFEFCC67, 0xFFFFF1B8};
    /** The dark of an opening, and glass over it. */
    public static final int HOLE = 0xFF101214, HOLE_LIT = 0xFF23272B, GLASS_EDGE = 0xFF6F8088;
    public static final int WATER = 0xFF2F6FA8, WATER_LIGHT = 0xFF66A5D3, OIL = 0xFFB07A22;

    private final PixelCanvas c;

    public Rig(PixelCanvas canvas) { c = canvas; }

    // ---- cells ------------------------------------------------------------------------------------------------------------

    public void px(int x, int y, int argb) { c.rect(x, y, x + 1, y + 1, argb); }
    public void fill(double x0, double y0, double x1, double y1, int argb) { c.rect((float) x0, (float) y0, (float) x1, (float) y1, argb); }
    public void line(double x0, double y0, double x1, double y1, double width, int argb) { c.line((float) x0, (float) y0, (float) x1, (float) y1, (float) width, argb); }
    public void disc(double x, double y, double r, int argb) { c.disc((float) x, (float) y, (float) r, argb); }
    public void poly(int argb, double... xy) {
        float[] xs = new float[xy.length / 2], ys = new float[xs.length];
        for (int i = 0; i < xs.length; i++) { xs[i] = (float) xy[2 * i]; ys[i] = (float) xy[2 * i + 1]; }
        c.convex(xs, ys, argb);
    }
    /** Light added round (x, y), {@code k} at the centre, nothing at {@code r}. */
    public void glow(double x, double y, double r, int rgb, double k) {
        if (k <= 0) return;
        for (int j = (int) Math.floor(y - r); j <= y + r; j++) for (int i = (int) Math.floor(x - r); i <= x + r; i++) {
            double d = Math.hypot(i + 0.5 - x, j + 0.5 - y) / r;
            // steps with a checkered edge between them: light in the same grain as the rest of the picture
            if (d < 1) c.light(i, j, rgb, k * Math.floor((1 - d) * (1 - d) * 10 + ((i + j & 1) == 0 ? 0.25 : 0.75)) / 10);
        }
    }
    /** A soft dark patch on the floor under a machine. */
    public void shadow(int x, int y, int w) {
        fill(x, y, x + w, y + 1, 0x70000000);
        fill(x + 2, y + 1, x + w - 2, y + 2, 0x40000000);
    }

    // ---- castings ---------------------------------------------------------------------------------------------------------

    /** A solid block: outline, lit upper left, shaded lower right. */
    public void box(int x, int y, int w, int h, int[] m) {
        fill(x, y, x + w, y + h, m[0]);
        if (w < 3 || h < 3) return;
        fill(x + 1, y + 1, x + w - 1, y + h - 1, m[2]);
        fill(x + 1, y + 1, x + w - 1, y + 2, m[4]);
        fill(x + 1, y + 2, x + 2, y + h - 1, m[3]);
        fill(x + 2, y + h - 2, x + w - 1, y + h - 1, m[1]);
        fill(x + w - 2, y + 2, x + w - 1, y + h - 1, m[1]);
    }
    /** A block with cut corners: a casting. The wall shows past the corners. */
    public void casting(int x, int y, int w, int h, int cut, int[] m) {
        for (int j = 0; j < h; j++) {
            int in = Math.max(0, cut - j), x0 = x + in, x1 = x + w - in;
            if (j == 0 || j == h - 1) { fill(x0, y + j, x1, y + j + 1, m[0]); continue; }
            px(x0, y + j, m[0]); px(x1 - 1, y + j, m[0]);
            fill(x0 + 1, y + j, x1 - 1, y + j + 1, j == 1 ? m[4] : j == h - 2 ? m[1] : m[2]);
            if (j == 1 || j == h - 2) continue;
            px(x0 + 1, y + j, in > 0 ? m[4] : m[3]); px(x1 - 2, y + j, m[1]);
        }
    }
    public void bolt(int x, int y, int[] m) { fill(x, y, x + 2, y + 2, m[0]); px(x, y, m[4]); }
    /** A recess, dark, with its lit lower edge. */
    public void hole(int x, int y, int w, int h, int fill) {
        fill(x, y, x + w, y + h, fill);
        fill(x, y, x + w, y + 1, 0xFF000000);
        fill(x, y, x + 1, y + h, 0xFF000000);
    }
    /** A cylinder lying down: bright a third below its top. */
    public void barrel(int x, int y, int w, int h, int[] m) {
        for (int j = 0; j < h; j++) fill(x, y + j, x + w, y + j + 1, m[tone((j + 0.5) / h, j == 0 || j == h - 1)]);
    }
    /** A cylinder standing: bright a third from its left. */
    public void column(int x, int y, int w, int h, int[] m) {
        for (int i = 0; i < w; i++) fill(x + i, y, x + i + 1, y + h, m[tone((i + 0.5) / w, i == 0 || i == w - 1)]);
    }
    private static int tone(double v, boolean rim) { return rim ? 0 : v < 0.16 ? 2 : v < 0.30 ? 3 : v < 0.42 ? 4 : v < 0.55 ? 3 : v < 0.78 ? 2 : 1; }

    // ---- turning parts ----------------------------------------------------------------------------------------------------

    /** A bar from radius r0 to r1 at {@code angle}, half widths w0 and w1, its tone by which way it faces the light. */
    public void bar(double x, double y, double angle, double r0, double r1, double w0, double w1, int[] m) {
        double co = Math.cos(angle), si = Math.sin(angle);
        poly(m[lit(angle)], x + co * r0 - si * w0, y + si * r0 + co * w0, x + co * r1 - si * w1, y + si * r1 + co * w1,
            x + co * r1 + si * w1, y + si * r1 - co * w1, x + co * r0 + si * w0, y + si * r0 - co * w0);
    }
    /** 1..4: the tone of a face that looks along {@code angle}. */
    public static int lit(double angle) { return (int) Math.clamp(Math.round(2.5 + 1.5 * Math.cos(angle + 0.75 * Math.PI)), 1, 4); }

    /** A ring from r0 to r1, lit as a turned part. */
    public void ring(double x, double y, double r0, double r1, int[] m) {
        for (int j = (int) Math.floor(y - r1); j <= y + r1; j++) for (int i = (int) Math.floor(x - r1); i <= x + r1; i++) {
            double dx = i + 0.5 - x, dy = j + 0.5 - y, d = Math.hypot(dx, dy);
            if (d <= r1 && d > r0) px(i, j, d > r1 - 1 ? m[0] : m[lit(Math.atan2(dy, dx))]);
        }
    }
    /** A wheel with spokes. */
    public void wheel(double x, double y, double r, double angle, int spokes, int[] m) {
        ring(x, y, r - 2.2, r, m);
        for (int k = 0; k < spokes; k++) bar(x, y, angle + k * 2 * Math.PI / spokes, 0, r - 1.5, 0.7, 0.7, m);
        disc(x, y, 1.6, m[0]); px((int) x, (int) y, m[4]);
    }
    public void gear(double x, double y, double r, int teeth, double angle, int[] m) {
        for (int k = 0; k < teeth; k++) bar(x, y, angle + k * 2 * Math.PI / teeth, r - 1.5, r + 1.4, 1.1, 0.8, m);
        ring(x, y, r - 2.5, r, m);
        disc(x, y, r - 2.5, m[1]);
        for (int k = 0; k < 3; k++) bar(x, y, angle + k * 2 * Math.PI / 3, 0, r - 2, 0.9, 0.9, m);
        disc(x, y, 1.5, m[0]);
    }
    /** A shaft lying from x0 to x1: a keyway comes round as it turns. */
    public void shaft(int x0, int x1, int y, double angle) {
        fill(x0, y - 2, x1, y + 2, STEEL[0]);
        fill(x0, y - 1, x1, y, STEEL[4]);
        fill(x0, y, x1, y + 1, STEEL[2]);
        double s = Math.sin(angle);
        if (Math.cos(angle) > 0) fill(x0, y - 1 + (s > 0 ? 1 : 0), x1, y + (s > 0 ? 1 : 0), STEEL[1]);
    }
    /** An electric motor lying down, its fan at the left, its shaft at the right. */
    public void motor(int x, int y, int w, int h, double angle, int[] paint) {
        fill(x + 4, y + h - 1, x + w - 3, y + h + 2, CAST[0]);                       // the feet
        fill(x + 5, y + h, x + w - 4, y + h + 1, CAST[2]);
        barrel(x + 4, y, w - 6, h, paint);
        for (int i = x + 6; i < x + w - 4; i += 2) fill(i, y + 1, i + 1, y + h - 1, 0x48000000);   // the fins
        barrel(x, y + 1, 5, h - 2, CAST);                                            // the fan cowl
        for (int k = 0; k < 3; k++) {                                                // the fan behind its slots
            double v = (angle / (2 * Math.PI) + k / 3.0) % 1;
            fill(x + 1, y + 2 + (int) (v * (h - 5)), x + 4, y + 3 + (int) (v * (h - 5)), CAST[4]);
        }
        barrel(x + w - 3, y + 1, 3, h - 2, STEEL);
        box(x + w / 2 - 2, y - 3, 7, 5, CAST);                                       // the terminal box
    }
    /** A belt round two pulleys, its splices running with it. */
    public void belt(double x0, double y0, double r0, double x1, double y1, double r1, double travel) {
        double a = Math.atan2(y1 - y0, x1 - x0), nx = -Math.sin(a), ny = Math.cos(a), len = Math.hypot(x1 - x0, y1 - y0);
        for (int side = -1; side <= 1; side += 2) {
            double ax = x0 + nx * r0 * side, ay = y0 + ny * r0 * side, bx = x1 + nx * r1 * side, by = y1 + ny * r1 * side;
            line(ax, ay, bx, by, 1.4, RUBBER[1]);
            for (double d = ((side * travel) % 7 + 7) % 7; d < len; d += 7) {
                double t = d / len;
                px((int) (ax + (bx - ax) * t), (int) (ay + (by - ay) * t), RUBBER[4]);
            }
        }
    }

    // ---- what runs through pipes ------------------------------------------------------------------------------------------

    /** A pipe along (x, y, x, y ...), 4 thick, with flanges at its ends. */
    public void pipe(int[] m, int... xy) {
        for (int k = 0; k + 3 < xy.length; k += 2) {
            int x0 = Math.min(xy[k], xy[k + 2]), x1 = Math.max(xy[k], xy[k + 2]), y0 = Math.min(xy[k + 1], xy[k + 3]), y1 = Math.max(xy[k + 1], xy[k + 3]);
            if (y0 == y1) { fill(x0 - 1, y0 - 2, x1 + 1, y0 + 2, m[0]); fill(x0, y0 - 1, x1, y0, m[4]); fill(x0, y0, x1, y0 + 1, m[2]); }
            else { fill(x0 - 2, y0 - 1, x0 + 2, y1 + 1, m[0]); fill(x0 - 1, y0, x0, y1, m[4]); fill(x0, y0, x0 + 1, y1, m[2]); }
        }
        for (int k = 2; k + 3 < xy.length; k += 2) { fill(xy[k] - 1, xy[k + 1] - 1, xy[k] + 1, xy[k + 1] + 1, m[3]); px(xy[k] - 1, xy[k + 1] - 1, m[4]); }
    }
    /** A glass pipe with {@code argb} inside, running at {@code travel} cells; 0 inside: empty. */
    public void sight(int argb, double travel, int... xy) {
        for (int k = 0; k + 3 < xy.length; k += 2) {
            int x0 = Math.min(xy[k], xy[k + 2]), x1 = Math.max(xy[k], xy[k + 2]), y0 = Math.min(xy[k + 1], xy[k + 3]), y1 = Math.max(xy[k + 1], xy[k + 3]);
            fill(x0 - 2, y0 - 2, x1 + 2, y1 + 2, GLASS_EDGE);
        }
        double before = 0;
        for (int k = 0; k + 3 < xy.length; k += 2) {
            int x0 = Math.min(xy[k], xy[k + 2]), x1 = Math.max(xy[k], xy[k + 2]), y0 = Math.min(xy[k + 1], xy[k + 3]), y1 = Math.max(xy[k + 1], xy[k + 3]);
            fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, argb == 0 ? HOLE_LIT : argb);
            double len = Math.hypot(xy[k + 2] - xy[k], xy[k + 3] - xy[k + 1]), ux = (xy[k + 2] - xy[k]) / Math.max(1, len), uy = (xy[k + 3] - xy[k + 1]) / Math.max(1, len);
            if (argb != 0) for (double d = ((travel - before) % 6 + 6) % 6; d < len; d += 6) {
                int px = (int) Math.floor(xy[k] + ux * d - (ux == 0 ? 1 : 0)), py = (int) Math.floor(xy[k + 1] + uy * d - (uy == 0 ? 1 : 0));
                fill(px, py, px + (ux == 0 ? 1 : 2), py + (uy == 0 ? 1 : 2), 0x90FFFFFF);
            }
            before += len;
        }
    }
    /** An armoured cable along (x, y, x, y ...); sparks of charge run along it with {@code travel} when {@code live}. */
    public void cable(boolean live, double travel, int... xy) {
        for (int k = 0; k + 3 < xy.length; k += 2) {
            int x0 = Math.min(xy[k], xy[k + 2]), x1 = Math.max(xy[k], xy[k + 2]), y0 = Math.min(xy[k + 1], xy[k + 3]), y1 = Math.max(xy[k + 1], xy[k + 3]);
            fill(x0 - 1, y0 - 1, x1 + 2, y1 + 2, COPPER[0]);
        }
        for (int k = 0; k + 3 < xy.length; k += 2) {
            int x0 = Math.min(xy[k], xy[k + 2]), x1 = Math.max(xy[k], xy[k + 2]), y0 = Math.min(xy[k + 1], xy[k + 3]), y1 = Math.max(xy[k + 1], xy[k + 3]);
            fill(x0, y0, x1 + 1, y1 + 1, COPPER[2]);
        }
        if (!live) return;
        double before = 0;
        for (int k = 0; k + 3 < xy.length; k += 2) {
            double len = Math.abs(xy[k + 2] - xy[k]) + Math.abs(xy[k + 3] - xy[k + 1]);
            int sx = Integer.signum(xy[k + 2] - xy[k]), sy = Integer.signum(xy[k + 3] - xy[k + 1]);
            for (double d = ((travel - before) % 8 + 8) % 8; d <= len; d += 8) for (int t = 0; t < 2; t++) if (d - t >= 0)
                px(xy[k] + sx * (int) (d - t), xy[k + 1] + sy * (int) (d - t), t == 0 ? 0xFFFFF0B0 : 0xFFF5BE52);
            before += len;
        }
    }

    // ---- instruments ------------------------------------------------------------------------------------------------------

    /** A round dial, {@code v} 0..1 over three quarters of a turn; a red field from {@code red}. */
    public void dial(int x, int y, int r, double v, double red) {
        ring(x + 0.5, y + 0.5, r - 0.6, r + 1.2, BRASS);
        disc(x + 0.5, y + 0.5, r - 0.3, 0xFFF3EEDD);
        for (int k = 0; k <= 6; k++) {
            double a = Math.PI * (0.75 + 1.5 * k / 6);
            px((int) Math.floor(x + 0.5 + Math.cos(a) * (r - 1)), (int) Math.floor(y + 0.5 + Math.sin(a) * (r - 1)), k / 6.0 >= red ? 0xFFC63A2A : 0xFF6B6759);
        }
        double a = Math.PI * (0.75 + 1.5 * Math.clamp(v, 0, 1));
        line(x + 0.5, y + 0.5, x + 0.5 + Math.cos(a) * (r - 1.6), y + 0.5 + Math.sin(a) * (r - 1.6), 1, 0xFF1D1B17);
        px(x, y, 0xFFC63A2A);
    }
    /** A signal lamp in a brass ring: green at work, amber held back, red wrong, dark at rest. */
    public void lamp(int x, int y, Motion m) {
        int on = m.fault ? 0xFFFF5A44 : m.limited ? 0xFFFFB43C : m.on ? 0xFF74E88E : 0xFF3A4640;
        fill(x - 1, y, x + 3, y + 2, BRASS[1]); fill(x, y - 1, x + 2, y + 3, BRASS[1]);
        fill(x, y, x + 2, y + 2, on); px(x, y, m.on || m.fault ? 0xFFFFFFFF : 0xFF66756D);
        if (m.on || m.fault) glow(x + 1, y + 1, 5, on, 0.28);
    }
    /** A standing sight glass filled to {@code v}. */
    public void gauge(int x, int y, int w, int h, double v, int argb) {
        box(x - 2, y - 3, w + 4, h + 6, STEEL);
        hole(x, y, w, h, HOLE_LIT);
        int top = (int) Math.round(h * (1 - Math.clamp(v, 0, 1)));
        if (top < h) {
            fill(x, y + top, x + w, y + h, argb);
            fill(x, y + top, x + w, y + top + 1, 0x70FFFFFF);
            fill(x, y + top, x + 1, y + h, 0x40FFFFFF);
        }
        for (int j = 4; j < h; j += 5) fill(x + w - 2, y + j, x + w, y + j + 1, 0x80FFFFFF);
    }

    // ---- where the slots stand (item positions; the 18 x 18 frame starts one cell up and left) -------------------------------

    /** A funnel round the input slot at (ix, iy), its throat {@code throat} wide at row {@code bottom}. */
    public void hopper(int ix, int iy, int bottom, int throat, int[] m) {
        int x0 = ix - 4, x1 = ix + 20, mid = ix + 8;
        box(x0, iy - 4, x1 - x0, 24, m);
        fill(x0 - 1, iy - 4, x1 + 1, iy - 2, m[0]); fill(x0, iy - 4, x1, iy - 3, m[4]);
        for (int y = iy + 19; y < bottom; y++) {
            double t = (y - iy - 19 + 1) / (double) (bottom - iy - 19);
            int half = (int) Math.round(12 - (12 - throat / 2.0) * t);
            fill(mid - half, y, mid + half, y + 1, m[2]); px(mid - half, y, m[0]); px(mid + half - 1, y, m[0]);
            px(mid - half + 1, y, m[4]); px(mid + half - 2, y, m[1]);
        }
    }
    /** A sheet steel tray round the output slot at (ix, iy). */
    public void tray(int ix, int iy, int[] m) {
        box(ix - 4, iy - 2, 24, 22, m);
        fill(ix - 5, iy + 18, ix + 21, iy + 21, m[0]); fill(ix - 4, iy + 18, ix + 20, iy + 19, m[4]); fill(ix - 4, iy + 19, ix + 20, iy + 20, m[2]);
    }
    /** A rack for {@code n} output slots under one another. */
    public void rack(int ix, int iy, int n, int step, int[] m) {
        box(ix - 4, iy - 4, 24, (n - 1) * step + 24, m);
        for (int k = 0; k < n; k++) fill(ix - 3, iy + k * step + 18, ix + 19, iy + k * step + 19, m[4]);
    }
    /** A leg down to the floor at {@code floor}. */
    public void leg(int x, int y, int floor, int[] m) {
        fill(x, y, x + 4, floor, m[0]); fill(x + 1, y, x + 2, floor, m[4]); fill(x + 2, y, x + 3, floor, m[2]);
        fill(x - 1, floor - 2, x + 5, floor, m[0]);
    }

    // ---- fire and steam ---------------------------------------------------------------------------------------------------

    /** The colour of a hot body, from dull red to straw. */
    public static int heat(double celsius) {
        int[][] stops = {{300, 0x3A2320}, {500, 0x5A1B12}, {650, 0x8B2413}, {850, 0xC8431A}, {1050, 0xEE7A24}, {1300, 0xF9B94A}, {1600, 0xFFECB4}};
        if (celsius <= 300) return 0xFF000000 | stops[0][1];
        for (int k = 1; k < stops.length; k++) if (celsius <= stops[k][0])
            return Bay.mix(stops[k - 1][1], stops[k][1], (celsius - stops[k - 1][0]) / (stops[k][0] - stops[k - 1][0]));
        return 0xFFFFECB4;
    }
    /** A bed of flames from x0 to x1 standing on {@code base}, up to {@code high} cells; tongues in three colours. */
    public void flames(int x0, int x1, int base, double high, double time) {
        for (int x = x0; x < x1; x++) {
            double u = x * 0.55, v = 0.55 + 0.25 * Math.sin(u + time * 7.3) + 0.2 * Math.sin(u * 2.3 - time * 11.1);
            double edge = Math.min(1, Math.min(x - x0 + 1, x1 - x) / 3.0);
            int tall = (int) Math.round(high * v * (0.45 + 0.55 * edge));
            for (int k = 0; k < tall; k++) {
                double t = k / (double) Math.max(1, tall);
                px(x, base - 1 - k, t < 0.3 ? 0xFFFFE9A0 : t < 0.62 ? 0xFFFBAA36 : t < 0.86 ? 0xFFE8641E : 0xFFA83412);
            }
        }
    }
    /** A cloud rising from (x, y): {@code strength} 0..1. */
    public void steam(double x, double y, double rise, double strength, double time) {
        if (strength <= 0) return;
        for (int k = 0; k < 5; k++) {
            double t = (time * 0.55 + k / 5.0) % 1, r = 1 + 2.6 * t * strength;
            int a = (int) (0x90 * (1 - t) * Math.min(1, 0.4 + strength));
            disc(x + Math.sin(t * 5 + k * 2.1) * 2.2 * t, y - t * rise, r, a << 24 | 0xF2F6F7);
        }
    }
}
