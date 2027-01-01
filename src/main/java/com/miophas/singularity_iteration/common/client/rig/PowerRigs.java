// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.rig;

import static com.miophas.singularity_iteration.common.client.rig.Rig.*;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the machines that make power, drawn at work. Panel coordinates, x 4..172 and y 15..79, with the
 * slots of the windows as they were before. A wheel's speed is the share of its full power, a flame's height the heat, a colour
 * the synced temperature, a level the synced tank: nothing moves that does not move on the server.
 */
public final class PowerRigs {
    private PowerRigs() { }

    /** The floor of the lower room (its first row). */
    private static final int FLOOR = 73;
    private static final double TAU = 2 * Math.PI;
    public static final int LAVA = 0xFFE4621C, LAVA_LIGHT = 0xFFFFB04A, DISTILLED = 0xFF86C4EA, HOT_WATER = 0xFFD98068, SCALE = 0xFFE8DDBF;

    // ---- parts that several share ------------------------------------------------------------------------------------------

    /** A holder round a slot at (ix, iy) that stands on the floor or hangs on its pipe. */
    private static void holder(Rig r, int ix, int iy, int[] m) { r.box(ix - 3, iy - 3, 22, 22, m); }

    /** The two container slots of a tank: the full one over the empty one, the filling pipe between them. */
    private static void filler(Rig r, int ix, int in, int out, int tank, int argb) {
        r.column(ix + 6, in + 17, 5, out - in - 17, COPPER);
        r.pipe(COPPER, ix + 9, (in + out) / 2 + 8, tank, (in + out) / 2 + 8);
        holder(r, ix, in, STEEL); holder(r, ix, out, STEEL);
        r.fill(ix + 6, in + 19, ix + 11, in + 21, argb);
    }

    /** 0..1 without a pattern, the same for the same {@code k}. */
    private static double scatter(int k) { double v = Math.sin(k * 12.9898 + 4.1) * 43758.5453; return v - Math.floor(v); }

    /** A steam's or a gas' colour at a temperature. */
    public static int vapour(double celsius) { return Bay.mix(0xD9E2E6, 0xE9A867, Math.clamp((celsius - 120) / 330, 0, 1)); }

    /** A generator cut open: the wound stator, the rotor's poles going round between them. {@code spin} in turns a second at full power. */
    private static void dynamo(Rig r, Motion m, int x, int y, int w, int h, int[] paint, double spin) {
        r.shadow(x - 1, FLOOR + 1, w + 2);
        r.box(x + 2, y + h - 1, w - 4, FLOOR - y - h + 1, CAST);                        // the pedestal
        for (int k = x + 6; k < x + w - 5; k += 6) r.fill(k, y + h + 1, k + 1, FLOOR - 1, CAST[1]);
        r.casting(x, y, w, h, 3, paint);
        r.fill(x + 1, y - 2, x + 9, y + 1, CAST[0]); r.fill(x + 2, y - 1, x + 8, y, CAST[3]);   // the terminal box
        int ix = x + 4, iy = y + 4, iw = w - 8, ih = h - 8, gap = Math.max(4, ih / 4);
        r.hole(ix, iy, iw, ih, HOLE);
        for (int k = 0; k < iw; k++) {                                                  // the laminations and the copper in them
            int c = k % 4 == 3 ? STEEL[0] : COPPER[k % 4 == 0 ? 2 : k % 4 == 1 ? 4 : 3];
            r.fill(ix + k, iy + 1, ix + k + 1, iy + gap, c);
            r.fill(ix + k, iy + ih - gap, ix + k + 1, iy + ih - 1, c);
        }
        int ry = iy + gap + 1, rh = ih - 2 * gap - 2;
        double phase = m.turn * spin * 3 % 1;
        for (int j = 0; j < rh; j++) {                                                  // the rotor: three pole pairs come up its front
            double v = (j + 0.5) / rh, a = Math.asin(2 * v - 1) / Math.PI + 0.5;
            boolean pole = (a * 3 + phase) % 1 < 0.5;
            int[] tones = pole ? COPPER : STEEL;
            r.fill(ix + 3, ry + j, ix + iw - 3, ry + j + 1, tones[v < 0.15 || v > 0.85 ? 1 : v < 0.45 ? 4 : v < 0.65 ? 3 : 2]);
        }
        r.fill(ix, ry + rh / 2 - 2, ix + 3, ry + rh / 2 + 2, STEEL[3]); r.fill(ix + iw - 3, ry + rh / 2 - 2, ix + iw, ry + rh / 2 + 2, STEEL[3]);
        if (m.on) for (int k = 0; k < 4; k++) if (((int) (m.time * 14) + k * 5) % 9 == 0) r.px(ix + 5 + k * (iw - 10) / 3, iy + gap, 0xFFFFF2B0);
        if (m.drive > 0) r.glow(x + w / 2.0, y + h / 2.0, h * 0.7, 0xFFB45A, 0.10 * m.drive);
    }

    /** A heavy disc seen from its edge, the ribs of its rim passing. */
    private static void rim(Rig r, double turns, int x, int y, int w, int radius, int[] m) {
        for (int j = -radius; j < radius; j++) {
            double v = (j + radius + 0.5) / (2.0 * radius), a = Math.asin(2 * v - 1) / Math.PI + 0.5;
            boolean rib = ((a * 4 + turns) % 1 + 1) % 1 < 0.22;
            int tone = j == -radius || j == radius - 1 ? 0 : v < 0.12 ? 2 : v < 0.25 ? 3 : v < 0.4 ? 4 : v < 0.6 ? 3 : v < 0.8 ? 2 : 1;
            r.fill(x, y + j, x + w, y + j + 1, m[rib ? Math.max(0, tone - 2) : tone]);
        }
        r.fill(x, y - radius, x + 1, y + radius, m[0]); r.fill(x + w - 1, y - radius, x + w, y + radius, m[0]);
    }

    /** A bearing block on its pedestal under a shaft at row {@code y}. */
    private static void bearing(Rig r, int x, int y, int[] m) {
        r.fill(x + 1, y + 5, x + 7, FLOOR, m[0]); r.fill(x + 2, y + 5, x + 4, FLOOR, m[3]); r.fill(x + 4, y + 5, x + 6, FLOOR, m[2]);
        r.box(x, y - 5, 8, 11, m); r.bolt(x + 1, y - 4, m); r.bolt(x + 5, y - 4, m);
        r.fill(x - 1, FLOOR - 2, x + 9, FLOOR, m[0]);
    }

    /** The board of a recorder (a chart is drawn on it by the window): the inner area (x, y, w, h). */
    public static void recorder(Rig r, Motion m, int x, int y, int w, int h) {
        r.box(x - 3, y - 3, w + 6, h + 6, SLATE);
        r.bolt(x - 2, y - 2, SLATE); r.bolt(x + w, y - 2, SLATE); r.bolt(x - 2, y + h, SLATE); r.bolt(x + w, y + h, SLATE);
        r.fill(x, y, x + w, y + h, 0xFFF7F4E8);
        for (int k = 4; k < h; k += 5) { r.px(x, y + k, 0xFFB9B29A); r.px(x + w - 1, y + k, 0xFFB9B29A); }
    }

    // ---- steam turbine -----------------------------------------------------------------------------------------------------

    /**
     * The turbine, its upper casing lifted off: the steam goes through a row of fixed blades, a row of running ones, and again,
     * growing and cooling on its way; the exhaust falls into a condenser, or up a stack without one.
     */
    public static void turbine(Rig r, Motion m, double celsius, double tank, boolean steam, boolean condensing, boolean venting) {
        int hot = vapour(celsius), cold = vapour(110), ax = 39;
        filler(r, 10, 17, 47, 36, steam ? hot : HOLE_LIT);
        r.gauge(37, 20, 6, 50, tank, steam ? hot : 0xFFD9E2E6);
        r.shadow(50, FLOOR + 1, 62);
        // the exhaust below: the condenser with its tubes, or the way out to a stack
        r.poly(GREEN[0], 90, 50, 111, 50, 111, 62, 86, 62); r.poly(GREEN[2], 91, 50, 110, 50, 110, 61, 88, 61);
        if (condensing) {
            r.casting(74, 59, 38, 15, 2, BLUE);
            r.hole(77, 62, 32, 9, 0xFF12202C);
            for (int k = 0; k < 3; k++) {
                r.fill(78, 63 + k * 3, 108, 64 + k * 3, COPPER[3]);
                for (int x = 78 + (int) (m.time * 9 + k * 4) % 8; x < 108; x += 8) r.px(x, 63 + k * 3, WATER_LIGHT);
            }
            if (m.on) for (int k = 0; k < 7; k++) { double t = m.cycle(1.4, k / 7.0); r.px(79 + k * 4, 63 + (int) (t * 7), DISTILLED); }
        } else {
            r.pipe(CAST, 98, 62, 98, 69, 64, 69, 64, 58);
            r.fill(60, 55, 68, 59, CAST[0]); r.fill(61, 56, 67, 58, CAST[3]);
        }
        r.leg(60, 48, FLOOR, CAST);
        // the casing: the lower half painted, the cut faces bright, the steam room between them
        for (int x = 53; x < 114; x++) {
            double t = Math.clamp((x - 57) / 54.0, 0, 1), half = 8.5 + 9.5 * t;
            int top = (int) Math.round(ax - half), low = (int) Math.round(ax + half);
            boolean end = x == 53 || x == 113, flange = x == 56 || x == 82 || x == 110;
            r.fill(x, top - 4, x + 1, low + 4, GREEN[0]);
            if (end) continue;
            r.fill(x, top - 3, x + 1, low + 3, GREEN[flange ? 1 : 2]);
            r.px(x, top - 3, GREEN[flange ? 3 : 4]);
            if (x < 56 || x > 110) continue;
            int in = Bay.mix(m.on ? Bay.mix(0x23303A, 0x6A3C1C, Math.clamp((celsius - 120) / 300, 0, 1)) : 0x1A1E22, m.on ? 0x23303A : 0x1A1E22, t);
            r.fill(x, top, x + 1, low, in);
            r.px(x, top - 1, STEEL[4]); r.px(x, low, STEEL[1]);
        }
        if (m.on) for (int k = 0; k < 34; k++) {                                         // the steam itself
            double t = m.cycle(1.5, (k * 0.618) % 1), half = 7.5 + 9 * t, side = scatter(k) * 2 - 1;
            int x = 57 + (int) (t * 53), y = (int) Math.floor(ax + side * half);
            r.fill(x, y, x + 2, y + 1, Bay.mix(hot, 0xFFFFFFFF, 0.35));
        }
        double blades = m.turn * 9;
        for (int stage = 0; stage < 6; stage++) {
            int x = 61 + stage * 8;
            double half = 8.5 + 9.5 * (x + 3 - 57) / 54.0;
            r.fill(x, Math.round(ax - half), x + 1, ax - 3, STEEL[1]); r.fill(x, ax + 3, x + 1, Math.round(ax + half), STEEL[1]);   // the fixed row
            for (int j = (int) Math.round(-half + 1); j < half - 1; j++) {               // the running row: its blades pass upward
                if (Math.abs(j) < 3) continue;
                double v = ((j / 4.0 + blades) % 1 + 1) % 1, far = Math.abs(j) / half;
                r.fill(x + 3, ax + j, x + 6, ax + j + 1, v < 0.5 ? STEEL[far > 0.8 ? 2 : j < 0 ? 4 : 3] : STEEL[0]);
            }
            r.fill(x + 2, ax - 4, x + 7, ax + 4, STEEL[2]); r.fill(x + 2, ax - 4, x + 7, ax - 3, STEEL[4]);
        }
        r.shaft(50, 118, ax, m.angle(7));
        r.box(49, ax - 6, 6, 12, CAST); r.box(110, ax - 6, 5, 12, CAST);
        for (int k = 0; k < 6; k++) r.bolt(63 + k * 9, (int) Math.round(ax + 9.5 + 9.5 * (k * 9 + 6) / 54.0), GREEN);
        r.pipe(CREAM, 46, 24, 57, 24, 57, 29);                                            // the live steam, lagged
        r.wheel(51, 20, 3.6, 0.4, 4, RUST);
        if (m.on && celsius > 200) r.glow(59, 32, 9, 0xFFB070, 0.22);
        dynamo(r, m, 117, 24, 29, 30, BLUE, 1.6);
        r.dial(159, 24, 5, m.drive, 0.95);
        r.cable(m.on, m.turn * 24, 146, 40, 158, 40, 158, 56);
        holder(r, 150, 58, SLATE);
        r.lamp(148, 19, m);
        if (venting) r.steam(64, 55, 18, 0.9, m.time);
    }

    // ---- boiler --------------------------------------------------------------------------------------------------------------

    /** The plate through which a neighbour's heat comes in, as the guards on the blocks: no fire, for the machine burns nothing. */
    private static void heatPlate(Rig r, Motion m, int x, int y, int nx, int ny, boolean heated) {
        r.fill(x - 1, y - 1, x + nx * 3 + 1, y + ny * 3 + 1, HOLE);
        for (int i = 0; i < nx; i++) for (int j = 0; j < ny; j++)
            r.fill(x + i * 3, y + j * 3, x + i * 3 + 3, y + j * 3 + 3,
                (i + j) % 2 == 1 ? CAST[1] : heated ? heat(760 + 70 * Math.sin(m.time * 2 + i * 0.7)) : Bay.mix(COPPER[0], HOLE, 0.35));
    }

    /**
     * A shell boiler cut open. 0.1.11.459: the heat of the neighbour comes in through the plate under it and goes up the fins into the
     * water (there was a fire, but nothing to burn); bubbles where it boils, the scale growing on the tube that holds the fins.
     */
    public static void boiler(Rig r, Motion m, double water, double celsius, boolean heated, boolean feeding, boolean making, int steam, double scale) {
        r.gauge(13, 20, 8, 38, water, WATER);
        r.sight(feeding ? WATER_LIGHT : 0, m.time * 20, 24, 52, 47, 52);
        r.shadow(46, 66, 66);
        r.box(6, 64, 82, 14, SLATE);                                                     // the desk of the feed
        r.box(46, 57, 66, 10, CAST);
        heatPlate(r, m, 54, 59, 17, 2, heated);
        if (heated) r.glow(79, 62, 22, 0xFF8A3A, 0.22);
        r.barrel(46, 17, 66, 41, GREEN);
        for (int x : new int[] {46, 111}) r.fill(x, 18, x + 1, 57, GREEN[0]);
        for (int x : new int[] {50, 107}) for (int y = 19; y < 57; y += 4) r.px(x, y, GREEN[4]);
        r.box(53, 19, 53, 14, BRASS);                                                    // the plate that carries the valve's setter
        r.hole(53, 35, 53, 20, 0xFF1B2226);
        r.fill(54, 41, 105, 54, Bay.mix(WATER, 0x6FA9C8, Math.clamp(celsius / 400, 0, 1)));
        for (int x = 54; x < 105; x++) r.px(x, 41 + (making && Math.sin(x * 0.9 + m.time * 9) > 0.3 ? -1 : 0), WATER_LIGHT);
        r.barrel(54, 45, 51, 6, CAST);
        for (int x = 56; x < 104; x += 6) {
            r.fill(x, 46, x + 2, 54, heated ? heat(Math.max(560, celsius * 1.9)) : COPPER[1]);
            r.px(x, 46, heated ? heat(Math.max(760, celsius * 2.2)) : COPPER[3]);
        }
        int crust = (int) Math.round(3 * Math.clamp(scale, 0, 1));
        if (crust > 0) r.fill(54, 45 - crust, 105, 45, SCALE);
        if (making) for (int k = 0; k < 16; k++) {
            double t = (m.time * 1.3 + k * 0.618) % 1;
            int x = 56 + (k * 29) % 48;
            r.px(x, 45 - (int) (t * 5), 0xFFE6F4FB);
            r.px(x + 1, 40 - (int) (t * 4), 0x80F2F8FA);
        }
        int out = !making ? 0 : steam == 0 ? WATER_LIGHT : vapour(steam == 2 ? 420 : 160);
        r.pipe(CREAM, 112, 25, 116, 25);
        r.sight(out, m.time * 30, 117, 25, 127, 25);
        r.gauge(132, 20, 4, 42, celsius / 500, heat(Math.max(520, celsius * 2.1)));
        r.fill(137, 20 + Math.round(42 * (1 - 374 / 500.0)), 140, 21 + Math.round(42 * (1 - 374 / 500.0)), 0xFF2B4E8C);
        r.fill(137, 20, 140, 21, 0xFFA3231C);
        r.gauge(161, 20, 4, 42, scale, SCALE);
        r.lamp(151, 69, m);
    }

    // ---- condenser -------------------------------------------------------------------------------------------------------------

    /** Steam over cold tubes under four fans; the drops gather in the hot well. */
    public static void condenser(Rig r, Motion m, double steam, double water, int vents, double progress) {
        r.gauge(13, 20, 6, 28, steam, 0xFFDDE5E8);
        holder(r, 10, 58, SLATE);
        r.shadow(30, FLOOR + 1, 86);
        r.leg(36, 62, FLOOR, STEEL); r.leg(104, 62, FLOOR, STEEL);
        for (int k = 0; k < 4; k++) {
            int x = 35 + k * 20;
            r.box(x - 2, 16, 20, 22, STEEL);
            if (m.on && k < vents) for (int p = 0; p < 3; p++) { double t = (m.time * 1.6 + p / 3.0) % 1; r.px(x + 2 + p * 5, 17 - (int) (t * 2) + (int) (t * 20), 0x90E8F6FF); }
        }
        r.casting(28, 36, 88, 30, 4, BLUE);
        r.hole(32, 40, 80, 22, 0xFF13202B);
        for (int k = 0; k < 4; k++) {
            r.fill(33, 41 + k * 4, 111, 43 + k * 4, COPPER[1]); r.fill(33, 41 + k * 4, 111, 42 + k * 4, COPPER[4]);
            for (int x = 34 + (int) (m.time * 12 * (k % 2 == 0 ? 1 : 7) + k * 3) % 8; x < 111; x += 8) r.px(x, 41 + k * 4, WATER_LIGHT);
        }
        if (m.on) for (int k = 0; k < 26; k++) {
            double t = m.cycle(1.1, k * 0.618 % 1);
            r.px(34 + (k * 31) % 77, 43 + (int) (t * 16), DISTILLED);
        }
        r.fill(33, 58, 111, 61, 0xFF0D151C);
        r.fill(33, 58, 33 + (int) Math.round(78 * Math.clamp(progress, 0, 1)), 61, DISTILLED);
        if (m.on) for (int k = 0; k < 9; k++) { double t = m.cycle(0.5, k / 9.0); r.disc(33 + t * 20, 45 + (k % 4) * 4, 1.5, 0x60FFFFFF); }
        r.sight(m.on ? 0xFFE3EAEC : 0, m.time * 22, 22, 44, 27, 44);
        r.sight(m.on ? DISTILLED : 0, m.time * 10, 117, 59, 122, 59);
        r.gauge(125, 20, 5, 42, water, DISTILLED);
        filler(r, 138, 18, 44, 133, DISTILLED);
        r.cable(m.on, m.turn * 20, 32, 69, 44, 69, 44, 65);
        r.lamp(120, 40, m);
    }

    // ---- repressurizer ---------------------------------------------------------------------------------------------------------

    /** Half the width of the repressurizer's passage at column {@code x}: it narrows to a throat, then widens slowly. */
    private static double passage(double x) { return x < 62 ? 8 - (x - 47) * 0.36 : x < 76 ? 2.6 : 2.6 + (x - 76) * 0.15; }

    /**
     * The repressurizer. 0.1.11.459: a jet compressor, cut open (it was a vessel over a fire). The hot steam comes in on the left, the
     * nozzle turns its pressure into speed, the widening tube turns the speed back into pressure: more steam, cooler, and nothing
     * that moves, thus no EU. The plate under it keeps the steam dry with the neighbour's heat.
     */
    public static void repressurizer(Rig r, Motion m, double in, double out, double celsius, boolean heated, boolean steam) {
        int cool = vapour(celsius);
        r.gauge(13, 20, 7, 46, in, cool);
        r.gauge(150, 20, 7, 46, out, vapour(160));
        r.shadow(46, FLOOR + 1, 76);
        r.leg(54, 50, FLOOR, CAST); r.leg(112, 50, FLOOR, CAST);
        r.box(44, 26, 84, 26, STEEL);
        r.hole(47, 29, 78, 20, 0xFF14191D);
        for (int x = 47; x < 125; x++) {                                                   // the bronze body round the passage
            int top = (int) Math.round(39 - passage(x)), low = (int) Math.round(39 + passage(x));
            r.fill(x, 29, x + 1, top, BRASS[2]); r.fill(x, low, x + 1, 49, BRASS[1]);
            r.px(x, top - 1, BRASS[4]); r.px(x, low, BRASS[3]);
        }
        if (steam) for (int k = 0; k < 46; k++) {                                          // the steam: crowded and slow, a jet in the throat, wide again
            double t = m.on ? m.cycle(0.9, k * 0.618 % 1) : k * 0.618 % 1;
            double x = 47 + 76 * (t < 0.3 ? t * 0.65 : t < 0.5 ? 0.195 + (t - 0.3) * 1.6 : 0.515 + (t - 0.5) * 0.97);
            double y = 39 + (scatter(k) * 2 - 1) * (passage(x) - 1.2);
            r.fill(x, y, x + (m.on && x > 60 && x < 80 ? 5 : 2), y + 1, Bay.mix(cool, vapour(160), Math.clamp((x - 62) / 45, 0, 1)));
        }
        heatPlate(r, m, 62, 54, 17, 2, heated);
        if (heated) r.glow(87, 57, 18, 0xFF8A3A, 0.2);
        r.sight(m.on ? cool : 0, m.time * 24, 24, 38, 43, 38);
        r.sight(m.on ? vapour(160) : 0, m.time * 36, 129, 38, 146, 38);
        r.dial(54, 22, 3, in, 0.95); r.dial(118, 22, 3, out, 0.85);
        r.lamp(136, 24, m);
    }

    // ---- kinetic steam engine ----------------------------------------------------------------------------------------------------

    /** The turbine wheel of the slot, its blades round the hub; a gear case passes its turning on. */
    public static void steamWheel(Rig r, Motion m, double tank, int argb, boolean wheel, boolean condensed, double water, boolean venting) {
        int cx = 65, cy = 38;
        r.gauge(13, 20, 6, 38, tank, argb == 0 ? 0xFFD9E2E6 : argb);
        r.shadow(44, FLOOR + 1, 96);
        r.leg(48, 52, FLOOR, CAST); r.leg(78, 52, FLOOR, CAST);
        r.sight(m.on ? argb : 0, m.time * 34, 22, 24, 48, 24);
        r.casting(42, 15, 47, 47, 11, GREEN);
        r.disc(cx, cy, 21.5, HOLE); r.ring(cx, cy, 20.5, 22.5, STEEL);
        double a = m.angle(1.1);
        if (wheel) {
            for (int k = 0; k < 22; k++) { double b = a + k * TAU / 22; r.bar(cx, cy, b + 0.12, 12, 19.8, 0.7, 1.3, k % 2 == 0 ? CHROME : STEEL); }
            r.ring(cx, cy, 11, 13.6, STEEL);
        }
        if (m.on) for (int k = 0; k < 14; k++) {
            double t = m.cycle(1.6, k / 14.0), b = -2.4 + t * 4.4;
            r.px((int) Math.floor(cx + Math.cos(b) * 20), (int) Math.floor(cy + Math.sin(b) * 20), Bay.mix(argb, 0xFFFFFFFF, 0.4));
        }
        r.shaft(89, 113, cy, m.angle(3));
        r.casting(112, 25, 30, 27, 3, OCHRE);
        r.leg(118, 51, FLOOR, OCHRE); r.leg(133, 51, FLOOR, OCHRE);
        r.disc(127, 38, 11, HOLE);
        r.gear(123.5, 39, 6, 10, m.angle(1.2), STEEL); r.gear(132, 35.5, 3, 6, -m.angle(2.2) + 0.3, BRASS);
        r.shaft(142, 152, cy, m.angle(2)); r.box(151, 29, 4, 19, STEEL); r.box(155, 31, 6, 15, STEEL);
        r.gauge(102, 54, 5, 14, water, DISTILLED);
        int exhaust = m.on ? condensed ? DISTILLED : argb : 0;
        r.sight(exhaust, m.time * 26, 70, 62, 70, 70, condensed ? 143 : 163, 70);
        if (condensed) { r.box(142, 60, 26, 14, BLUE); r.hole(145, 63, 20, 8, 0xFF13202B); for (int k = 0; k < 3; k++) r.fill(146, 64 + 3 * k, 164, 65 + 3 * k, COPPER[4]); }
        else { r.column(160, 56, 6, 17, CAST); if (venting) r.steam(163, 55, 22, 0.9, m.time); }
        r.lamp(93, 20, m);
    }

    // ---- Stirling engines ---------------------------------------------------------------------------------------------------------

    /**
     * A hot air engine lying down: the head in the heat, the loose displacer and, a quarter turn behind it, the working piston on
     * the crank of the flywheel. {@code turns}: its speed in turns a second at full power.
     */
    private static void hotAir(Rig r, Motion m, int x, int ax, int len, double fx, double fy, double fr, double hot, double cold, boolean water, double turns) {
        double a = m.angle(turns), throwOf = 5, px = fx + Math.cos(a) * throwOf, py = fy + Math.sin(a) * throwOf;
        int cylinder = x + 10;
        r.poly(CAST[0], fx - 3, fy, fx + 3, fy, fx + 11, FLOOR, fx - 11, FLOOR);          // the trestle of the wheel
        r.poly(CAST[2], fx - 2, fy, fx + 2, fy, fx + 9, FLOOR - 1, fx - 9, FLOOR - 1);
        r.poly(0x60101214, fx - 1, fy + fr * 0.6, fx + 1, fy + fr * 0.6, fx + 5, FLOOR - 3, fx - 5, FLOOR - 3);
        r.leg(x + len - 9, ax + 8, FLOOR, CAST); r.leg(x + 14, ax + 8, FLOOR, CAST);
        r.box(cylinder, ax - 9, len - 10, 18, STEEL);
        int cool = x + len - 16;                                                            // the cooler: a jacket of water, or fins
        if (water) { r.box(cool, ax - 11, 16, 22, BLUE); r.fill(cool + 2, ax - 10, cool + 14, ax - 8, WATER_LIGHT); }
        else for (int k = 0; k < 6; k++) { r.fill(cool + k * 3, ax - 12, cool + k * 3 + 2, ax + 12, STEEL[1]); r.fill(cool + k * 3, ax - 12, cool + k * 3 + 1, ax + 12, STEEL[4]); }
        r.hole(cylinder + 1, ax - 6, len - 12, 12, 0xFF1A1512);
        for (int k = 0; k < 12; k++) r.fill(cylinder + 1 + k, ax - 5, cylinder + 2 + k, ax + 5, Bay.mix(heat(hot), 0xFF1A1512, k / 12.0));
        int travel = len - 34;
        double loose = cylinder + 2 + travel / 2.0 * (1 + Math.cos(a + Math.PI / 2)) * 0.6, piston = x + len - 13 + Math.cos(a) * 4;
        r.fill(loose + 12, ax - 1, piston, ax + 1, STEEL[3]);
        r.box((int) Math.round(loose), ax - 5, 13, 10, CHROME);
        r.box((int) Math.round(piston), ax - 6, 6, 12, CAST);
        r.line(piston + 4, ax, px, py, 2.4, STEEL[0]); r.line(piston + 4, ax - 0.4, px, py - 0.4, 1.2, STEEL[4]);
        r.box(x, ax - 11, 11, 22, new int[] {Bay.shade(heat(hot), 0.45), Bay.shade(heat(hot), 0.75), heat(hot), Bay.mix(heat(hot), 0xFFFFFFFF, 0.15), Bay.mix(heat(hot), 0xFFFFFFFF, 0.4)});
        if (hot > 350) r.glow(x + 4, ax, 17, 0xFF7A2A, Math.min(0.5, (hot - 300) / 900));
        for (int k = 0; k < 5; k++) r.bar(fx, fy, a + 0.6 + k * TAU / 5, 1, fr - 3, 1.2, 0.8, CAST);
        r.ring(fx, fy, fr - 4, fr, CAST); r.ring(fx, fy, fr - 1.4, fr - 0.4, BRASS);
        r.bar(fx, fy, a, -4, throwOf + 1.5, 2, 1.8, STEEL);
        r.disc(px, py, 1.8, BRASS[0]); r.disc(px - 0.3, py - 0.3, 1.1, BRASS[4]);
        r.disc(fx, fy, 2.4, CAST[0]); r.disc(fx - 0.3, fy - 0.3, 1.3, CHROME[3]);
    }

    /** The Stirling generator: the engine, a belt, a generator seen from its end. */
    public static void stirling(Rig r, Motion m, double hot, double cold, boolean water, boolean heated) {
        r.shadow(12, FLOOR + 1, 134);
        r.sight(heated ? heat(Math.max(700, hot)) : 0, m.time * 16, 5, 34, 11, 34);
        if (water) r.sight(WATER_LIGHT, m.time * 14, 54, 52, 54, 68, 6, 68);
        double fx = 95, fy = 39, gx = 134, gy = 53;
        hotAir(r, m, 13, 34, 56, fx, fy, 18, hot, cold, water, 0.8);
        r.casting(121, 40, 27, 27, 5, BLUE);
        r.fill(123, 66, 146, FLOOR, CAST[0]); r.fill(124, 67, 145, FLOOR - 1, CAST[2]);
        r.disc(gx + 0.5, gy + 0.5, 11, HOLE);
        for (int k = 0; k < 12; k++) r.bar(gx + 0.5, gy + 0.5, k * TAU / 12, 7.6, 10.6, 1.4, 1.6, COPPER);
        for (int k = 0; k < 4; k++) r.bar(gx + 0.5, gy + 0.5, m.angle(2.6) + k * TAU / 4, 0, 6.6, 1.4, 2, k % 2 == 0 ? COPPER : STEEL);
        r.belt(fx, fy, 17, gx + 0.5, gy + 0.5, 3.4, m.turn * 90);
        r.disc(gx + 0.5, gy + 0.5, 3.4, CAST[0]); r.disc(gx + 0.2, gy + 0.2, 2.2, STEEL[4]);
        r.gauge(153, 20, 3, 29, hot / 800, heat(Math.max(520, hot))); r.gauge(164, 20, 3, 29, cold / 800, WATER_LIGHT);
        r.cable(m.on, m.turn * 24, 148, 62, 171, 62);
        r.lamp(125, 35, m);
    }

    /** The kinetic Stirling engine: cooled by running water, its wheel on a gear case. */
    public static void stirlingKinetic(Rig r, Motion m, double hot, double cold, double water, double hotWater, boolean cooled) {
        r.box(7, 15, 42, 21, STEEL); r.box(7, 54, 42, 21, STEEL);
        r.pipe(COPPER, 28, 36, 28, 41, 56, 41); r.pipe(COPPER, 56, 49, 28, 49, 28, 54);
        r.gauge(59, 20, 4, 21, water, WATER); r.gauge(59, 50, 4, 20, hotWater, HOT_WATER);
        r.shadow(68, FLOOR + 1, 100);
        r.sight(cooled ? WATER_LIGHT : 0, m.time * 16, 66, 28, 70, 28);
        r.sight(cooled ? HOT_WATER : 0, m.time * -16, 66, 62, 104, 62, 104, 48);
        hotAir(r, m, 70, 35, 46, 134, 38, 17, hot, cold, true, 0.8);
        r.casting(151, 26, 18, 26, 3, OCHRE);
        r.fill(154, 51, 166, FLOOR, OCHRE[0]); r.fill(155, 51, 165, FLOOR - 1, OCHRE[2]);
        r.gear(160, 39, 6, 10, m.angle(1.6), STEEL);
        r.belt(134, 38, 15, 160, 39, 3, m.turn * 75);
        r.lamp(113, 19, m);
    }

    // ---- a generator on a shaft -----------------------------------------------------------------------------------------------------

    /** Any turning shaft makes current: the flange of the drive, the flywheel, on the turbo set a gear case, the generator. */
    public static void shaftSet(Rig r, Motion m, boolean driven, boolean turbo) {
        r.shadow(8, FLOOR + 1, 142);
        r.box(8, 69, 138, 5, CAST);
        r.shaft(4, 108, 40, m.angle(3));
        bearing(r, 12, 40, CAST); bearing(r, turbo ? 66 : 80, 40, CAST);
        rim(r, m.turn * 3, 24, 40, 5, 12, driven ? BRASS : STEEL); rim(r, m.turn * 3 + 0.4, 29, 40, 5, 12, STEEL);
        rim(r, m.turn * 3, turbo ? 44 : 50, 40, 13, 23, CAST);
        if (turbo) {
            r.casting(78, 23, 26, 34, 4, SLATE);
            r.hole(82, 27, 18, 26, HOLE);
            r.gear(91, 45, 5.5, 10, m.angle(1), STEEL); r.gear(91, 33.5, 3.2, 7, -m.angle(1.6), BRASS);
            r.fill(80, 56, 102, 70, CAST[0]); r.fill(81, 57, 101, 69, CAST[2]);
        }
        dynamo(r, m, 106, 22, 42, 36, turbo ? CERAMIC : BLUE, 1.2);
        r.cable(m.on, m.turn * 24, 148, 40, 171, 40);
        r.dial(160, 26, 5, m.drive, 0.95);
        r.lamp(151, 48, m);
    }

    // ---- water -------------------------------------------------------------------------------------------------------------------

    /** A water turbine: the scroll case brings the stream round the runner; the river in front, the tank as a reserve. */
    public static void hydro(Rig r, Motion m, double tank, boolean fromTank, boolean river, double speed) {
        double cx = 66, cy = 46;
        holder(r, 10, 17, STEEL);
        r.column(16, 36, 5, 8, COPPER);
        r.gauge(13, 47, 10, 24, tank, WATER);
        r.sight(fromTank ? WATER_LIGHT : 0, m.time * 22, 28, 60, 46, 60);
        r.shadow(40, FLOOR + 1, 54);
        r.box(50, 66, 32, 8, CAST);
        // the river behind its screen
        r.box(94, 24, 40, 50, STEEL);
        r.hole(97, 27, 34, 44, river ? 0xFF24587F : 0xFFB9C4C2);
        if (river) {
            for (int j = 0; j < 44; j++) if (j % 4 == 0) for (int x = 0; x < 34; x++) if (Math.sin(x * 0.45 + j * 1.3 + m.time * speed * 9) > 0.72) r.px(130 - x, 27 + j, WATER_LIGHT);
            for (int k = 0; k < 9; k++) { double t = (m.time * speed * 0.9 + k * 0.618) % 1; r.fill(130 - t * 33, 30 + k * 4.5, 133 - t * 33, 31 + k * 4.5, 0xFFE2F3FB); }
        }
        for (int x = 101; x < 131; x += 6) r.fill(x, 27, x + 1, 71, STEEL[2]);
        r.pipe(GREEN, 86, 34, 93, 34);
        for (int k = 0; k < 40; k++) {                                                      // the scroll: widest where the water comes in
            double a = -0.6 + k * TAU / 40, w = 26 - 6.0 * k / 40;
            r.bar(cx, cy, a, 14, w, 2.6, 3, GREEN);
        }
        r.disc(cx, cy, 18, m.on ? 0xFF2F6FA8 : 0xFF1B2226);
        if (m.on) for (int k = 0; k < 18; k++) {
            double t = m.cycle(0.9, k * 0.618 % 1), a = -0.6 + t * 5, d = 17.5 - 6 * t;
            r.px((int) Math.floor(cx + Math.cos(a) * d), (int) Math.floor(cy + Math.sin(a) * d), 0xFFD5ECF8);
        }
        for (int k = 0; k < 12; k++) r.bar(cx + Math.cos(k * TAU / 12) * 15.5, cy + Math.sin(k * TAU / 12) * 15.5, k * TAU / 12 + 0.9, -2.2, 2.2, 0.6, 0.6, CHROME);
        double a = m.angle(0.9);
        for (int k = 0; k < 9; k++) {
            double b = a + k * TAU / 9;
            r.bar(cx + Math.cos(b) * 3, cy + Math.sin(b) * 3, b + 0.45, 0, 5, 1.2, 1.5, BRASS);
            r.bar(cx + Math.cos(b) * 7.4 + Math.cos(b + 1.57) * 2, cy + Math.sin(b) * 7.4 + Math.sin(b + 1.57) * 2, b + 0.95, 0, 4.6, 1.4, 1, BRASS);
        }
        r.disc(cx, cy, 4, BRASS[0]); r.disc(cx - 0.4, cy - 0.4, 2.8, BRASS[3]); r.px(65, 44, BRASS[4]);
        r.box(61, 21, 11, 7, CAST);
        r.cable(m.on, m.turn * 24, 66, 21, 66, 18, 154, 18, 154, 56);
        holder(r, 146, 58, SLATE);
        r.lamp(142, 26, m);
    }

    /** The frame of a rotor in the stream (the window draws its disc of cells): a ring of bolts, the board of its gauges. */
    public static void waterwheel(Rig r, Motion m, int cx, int cy) {
        r.disc(cx, cy, 30.5, STEEL[0]); r.ring(cx, cy, 28.5, 30.5, STEEL); r.disc(cx, cy, 28.5, 0xFF1A2B38);
        for (int k = 0; k < 12; k++) r.px((int) Math.floor(cx + Math.cos(k * TAU / 12) * 29.6), (int) Math.floor(cy + Math.sin(k * TAU / 12) * 29.6), BRASS[4]);
        r.box(71, 16, 99, 61, CREAM);
    }

    /** A windmill: a mast with its lattice, three blades that turn with the wind it uses; {@code slot} leaves room for the hub's slot. */
    public static void windmill(Rig r, Motion m, int hx, int hy, double blade, int foot, boolean rotor, boolean slot) {
        r.poly(STEEL[0], hx - 2, hy, hx + 2, hy, hx + 4, foot, hx - 4, foot); r.poly(STEEL[3], hx - 1, hy, hx + 1, hy, hx + 3, foot, hx - 3, foot);
        for (int y = hy + 6; y < foot - 2; y += 5) r.line(hx - 2, y, hx + 2, y + 3, 1, STEEL[1]);
        if (rotor) for (int k = 0; k < 3; k++) {
            double b = m.angle(0.7) + 0.4 + k * TAU / 3, wide = Math.max(1, blade / 13);
            vane(r, hx, hy, b, blade + 0.8, 1.5 * wide + 0.7, 2.9 * wide + 0.7, CERAMIC[0]);
            vane(r, hx, hy, b, blade, 1.5 * wide - 0.2, 2.9 * wide - 0.2, CERAMIC[2]);
            vane(r, hx, hy, b, blade, 1.5 * wide - 0.2, 0.3, CERAMIC[4]);
            for (double e = blade * 0.78; e < blade * 0.92; e += 0.5) r.px((int) Math.floor(hx + Math.cos(b) * e), (int) Math.floor(hy + Math.sin(b) * e), 0xFFC8402C);
        }
        if (!slot) { r.disc(hx, hy, 2.6, STEEL[0]); r.disc(hx - 0.3, hy - 0.3, 1.6, CHROME[4]); }
    }

    /** One blade: its root on the hub, the widest a quarter of the way out ({@code lead} before, {@code trail} behind the line of the blade), then to a point. */
    private static void vane(Rig r, double hx, double hy, double a, double length, double lead, double trail, int argb) {
        double c = Math.cos(a), s = Math.sin(a), at = length * 0.27;
        r.poly(argb, hx + s * 0.7, hy - c * 0.7, hx + c * at + s * lead, hy + s * at - c * lead, hx + c * length, hy + s * length, hx + c * at - s * trail, hy + s * at + c * trail);
    }

    // ---- earth, fire, decay ---------------------------------------------------------------------------------------------------------

    /** Lava gives its heat to a bank of copper: the tank, the hearth, the couples under it. */
    public static void geothermal(Rig r, Motion m, double lava, boolean burning, boolean running) {
        filler(r, 10, 17, 47, 36, LAVA);
        r.gauge(37, 20, 6, 50, lava, LAVA);
        if (lava > 0.01) r.glow(40, 70 - 50 * lava, 10, 0xFF8A3A, 0.3);
        r.shadow(50, FLOOR + 1, 42);
        r.sight(burning ? LAVA : 0, m.time * 8, 46, 48, 52, 48);
        r.casting(51, 41, 40, 33, 2, BRICK);
        r.hole(54, 44, 34, 11, HOLE);
        if (running) {
            r.fill(55, 48, 87, 54, LAVA);
            for (int x = 55; x < 87; x++) { if (Math.sin(x * 0.7 + m.time * 2) > 0.2) r.px(x, 48, LAVA_LIGHT); if ((x * 7 + (int) (m.time * 2)) % 11 == 0) r.px(x, 51, 0xFF8E2A12); }
            for (int k = 0; k < 4; k++) { double t = (m.time * 0.6 + k * 0.3) % 1; r.px(58 + k * 8, 48 - (int) (t * 4), LAVA_LIGHT); }
            r.glow(71, 50, 24, 0xFF7A2A, 0.35);
        }
        r.hole(54, 58, 34, 13, HOLE);
        for (int x = 55; x < 87; x += 4) {                                                   // the couples, warm at the top
            r.fill(x, 59, x + 3, 71, COPPER[1]); r.fill(x, 59, x + 1, 71, COPPER[4]); r.fill(x + 1, 59, x + 2, 71, COPPER[2]);
            if (running) r.fill(x, 59, x + 3, 62, heat(720));
        }
        r.box(50, 16, 42, 24, SLATE); r.fill(52, 18, 90, 38, 0xFF1A1E22);                      // the map of the lava round it
        recorder(r, m, 97, 18, 42, 36);
        r.cable(m.on, m.turn * 24, 91, 66, 148, 66);
        holder(r, 150, 57, SLATE);
        r.lamp(145, 26, m);
    }

    /** A grate furnace: the bars push the fire along, the ash falls into the drawer. */
    public static void incinerator(Rig r, Motion m, double celsius, boolean burning, double ash) {
        r.shadow(8, FLOOR + 1, 56);
        r.casting(8, 17, 56, 57, 3, BRICK);
        for (int y = 21; y < 72; y += 5) for (int x = 10 + y % 2 * 4; x < 62; x += 8) r.fill(x, y, x + 1, y + 1, BRICK[1]);
        r.column(48, 15, 9, 6, CAST);
        r.hole(13, 21, 46, 28, Bay.mix(0x15110F, heat(celsius), Math.clamp(celsius / 1100, 0, 0.75)));
        r.fill(13, 21, 59, 22, BRICK[0]);
        if (burning) { r.flames(15, 57, 47, 6 + 16 * Math.clamp(celsius / 1000, 0, 1), m.time); r.glow(36, 38, 30, 0xFF7A2A, 0.3 + 0.2 * m.drive); }
        else if (celsius > 60) r.fill(15, 46, 57, 47, heat(celsius));
        int push = (int) Math.round(Math.sin(m.time * 1.7) * (burning ? 1.4 : 0));
        for (int k = 0; k < 11; k++) { int x = 14 + k * 4 + (k % 2 == 0 ? push : -push); r.fill(x, 47, x + 3, 50, CAST[1]); r.fill(x, 47, x + 3, 48, CAST[4]); }
        if (burning) for (int k = 0; k < 5; k++) { double t = (m.time * 0.8 + k * 0.618) % 1; r.px(16 + k * 9, 50 + (int) (t * 4), 0xFFB8AFA6); }
        r.box(20, 52, 28, 23, CAST); r.fill(47, 60, 50, 64, BRASS[3]);
        r.hole(52, 54, 4, 18, HOLE); r.fill(53, 71 - (int) Math.round(16 * Math.clamp(ash, 0, 1)), 55, 71, 0xFFA5A19A);
        r.lamp(59, 53, m);
        recorder(r, m, 69, 18, 98, 56);
    }

    /** Experience caught in glass: orbs go round the core as fast as it drinks them. */
    public static void orbs(Rig r, Motion m, double stock) {
        r.shadow(10, FLOOR + 1, 46);
        r.box(12, 64, 42, 10, SLATE); r.box(15, 16, 36, 7, SLATE);
        r.fill(17, 23, 49, 64, 0xFF14201C); r.fill(16, 23, 17, 64, GLASS_EDGE); r.fill(49, 23, 50, 64, GLASS_EDGE);
        r.column(30, 23, 6, 41, GOLD);
        for (int y = 26; y < 63; y += 5) r.fill(28, y, 38, y + 2, GOLD[2]);
        int n = (int) Math.round(6 + 16 * Math.clamp(stock, 0, 1));
        if (stock > 0 || m.on) for (int k = 0; k < n; k++) {
            double a = k * 2.399 + (m.turn * 2.4 + m.time * 0.25), t = (scatter(k) + m.turn * 0.25) % 1, d = 13 - 6 * t;
            if (Math.sin(a) < -0.55 && d < 9) continue;
            double x = 33 + Math.cos(a) * d, y = 62 - t * 37;
            r.disc(x, y, 1.6, k % 3 == 0 ? 0xFFE7F36A : 0xFF7BD648); r.px((int) (x - 0.5), (int) (y - 0.5), 0xFFF6FFD0);
        }
        r.fill(19, 24, 20, 62, 0x38FFFFFF); r.fill(21, 26, 22, 50, 0x20FFFFFF);
        if (m.drive > 0) r.glow(33, 44, 24, 0x9BE85A, 0.28 * m.drive);
        r.lamp(47, 68, m);
        recorder(r, m, 65, 18, 102, 56);
    }

    /** Six pellets in a lead cask; the couples between its hot wall and the cold fins make the current. */
    public static void isotope(Rig r, Motion m, int pellets, double hot, boolean electric) {
        r.shadow(8, FLOOR + 1, 68);
        for (int x = 11; x < 72; x += 4) { r.fill(x, 64, x + 2, 74, STEEL[1]); r.fill(x, 64, x + 1, 74, STEEL[4]); }
        r.casting(7, 15, 68, 50, 4, SLATE);
        int glow = pellets <= 0 ? 0xFF1D2126 : Bay.mix(0x2A2024, heat(Math.max(400, hot * 1.6)), 0.25 + 0.12 * pellets);
        r.hole(11, 19, 60, 42, glow);
        for (int x : new int[] {31, 50}) r.fill(x, 20, x + 2, 60, SLATE[1]);
        r.fill(12, 40, 70, 41, SLATE[1]);
        if (pellets > 0) r.glow(41, 40, 34, 0xFF7A3A, 0.05 * pellets);
        for (int k = 0; k < 8; k++) r.bolt(9 + k * 9, 62, SLATE);
        if (electric) {
            r.gauge(81, 20, 4, 50, hot / 700, heat(Math.max(520, hot * 1.5)));
            r.cable(m.on, m.turn * 24, 75, 71, 96, 71);
        }
        r.lamp(70, 17, m);
    }

    /** A coil as tall as a room listens to the field of the planet. */
    public static void magnetograph(Rig r, Motion m, double field) {
        recorder(r, m, 10, 18, 124, 54);
        r.casting(139, 17, 30, 33, 3, CERAMIC);
        r.hole(143, 21, 22, 25, HOLE);
        for (int y = 23; y < 45; y += 2) { r.fill(145, y, 163, y + 1, COPPER[y % 4 == 3 ? 4 : 3]); r.fill(145, y + 1, 163, y + 2, COPPER[1]); }
        r.column(151, 21, 6, 25, CARBON);
        if (m.on) for (int k = 0; k < 3; k++) { double t = (m.time * (0.4 + field) + k / 3.0) % 1; r.line(144, 45 - t * 22, 164, 45 - t * 22, 1, 0x80B7A4FF); }
        r.glow(154, 33, 18, 0x9A7BFF, 0.3 * Math.min(1, field) * m.drive);
        r.cable(m.on, m.turn * 24, 153, 50, 153, 56);
        holder(r, 145, 58, SLATE);
    }

    // ---- coal -------------------------------------------------------------------------------------------------------------------------

    /** The coal furnace (a taller room): stoked by hand, its steam works a small upright engine. */
    public static void coal(Rig r, Motion m, double heat, double celsius, boolean firing, boolean banked) {
        int floor = 103;
        r.shadow(8, floor + 1, 74);
        r.column(26, 15, 11, 14, CAST);                                                       // the flue and its damper
        r.hole(29, 16, 5, 11, HOLE);
        if (banked) { r.fill(28, 21, 35, 23, BRASS[3]); r.fill(36, 20, 40, 24, BRASS[2]); } else { r.fill(31, 17, 33, 26, BRASS[3]); r.fill(36, 20, 38, 24, BRASS[2]); }
        r.casting(8, 28, 53, 56, 4, BRICK);
        for (int y = 32; y < 82; y += 5) for (int x = 10 + y % 2 * 4; x < 59; x += 8) r.fill(x, y, x + 5, y + 1, BRICK[y % 3 == 0 ? 3 : 1]);
        r.box(8, 28, 53, 3, CAST);
        holder(r, 15, 33, CAST);                                                              // the feed door is the fuel slot
        r.box(35, 31, 23, 24, CAST);
        r.hole(37, 33, 19, 20, Bay.mix(0x130F0D, Rig.heat(Math.max(300, celsius)), Math.clamp(heat, 0, 0.8)));
        if (firing && !banked) { r.flames(38, 55, 52, 6 + 11 * Math.clamp(heat, 0.2, 1), m.time); r.glow(46, 44, 22, 0xFF7A2A, 0.25 + 0.25 * heat); }
        for (int k = 0; k < 6; k++) r.fill(38 + k * 3, 50, 40 + k * 3, 52, firing || heat > 0.1 ? k % 2 == (int) (m.time * 2) % 2 ? 0xFFE8641E : 0xFFA83412 : 0xFF2B2A2A);
        for (int x = 37; x < 56; x += 4) r.fill(x, 33, x + 1, 53, 0x50000000);
        r.hole(13, 60, 43, 9, HOLE);                                                          // the hot water over the grate
        int hw = (int) Math.round(41 * Math.clamp(heat, 0, 1));
        r.fill(14, 61, 14 + hw, 68, Rig.heat(Math.max(420, celsius))); r.fill(14, 61, 14 + hw, 62, 0x50FFFFFF);
        r.hole(35, 73, 21, 7, HOLE);
        if (firing) for (int k = 0; k < 5; k++) r.px(37 + k * 4, 78 - k % 2, 0xFFE8641E);
        // the engine: a cylinder over its crank, the flywheel beside the chart
        double a = m.angle(1.1), cy = 74, px = 71 + Math.cos(a) * 1.5, py = cy + Math.sin(a) * 5;
        r.pipe(COPPER, 61, 36, 71, 36);
        r.box(65, 38, 13, 16, GREEN); r.hole(68, 41, 7, 11, HOLE);
        double piston = 43 + (Math.sin(a) + 1) * 2.5;
        r.fill(68, piston, 75, piston + 3, CHROME[3]); r.fill(68, piston, 75, piston + 1, CHROME[4]);
        r.leg(63, 53, 86, CAST); r.leg(77, 53, 86, CAST);
        r.ring(71.5, cy, 6.5, 9, CAST);
        for (int k = 0; k < 4; k++) r.bar(71.5, cy, a + k * TAU / 4, 1, 7, 0.8, 0.7, CAST);
        r.line(71.5, piston + 3, px + 0.5, py, 1.6, CHROME[3]);
        r.disc(px + 0.5, py, 1.3, BRASS[4]);
        r.box(62, 84, 20, 5, CAST);                                                            // its bed
        r.cable(m.on, m.turn * 24, 62, 87, 25, 87);
        holder(r, 15, 88, SLATE);
        r.box(34, 91, 136, 15, SLATE);                                                         // the plate of the fuel
        r.disc(126, 51, 37.5, BRASS[0]); r.ring(126, 51, 34.5, 37.5, BRASS); r.disc(126, 51, 34.5, 0xFFFBFBF6);   // the case of the round chart
    }

    // ---- internal combustion ----------------------------------------------------------------------------------------------------------

    /** The order in which up to six cylinders fire. */
    private static final int[][] ORDER = {{0}, {0, 1}, {0, 2, 1}, {0, 2, 3, 1}, {0, 1, 3, 4, 2}, {0, 4, 2, 5, 1, 3}};

    /** A long engine cut open: pistons, rods and crank in step, a flash at the top of the working stroke. */
    public static void engine(Rig r, Motion m, int cylinders, double tank, int fuel, boolean firing, double exhaust, double coolant, double rpm) {
        filler(r, 10, 17, 47, 34, fuel);
        r.gauge(35, 20, 6, 50, tank, fuel);
        r.sight(firing ? fuel : 0, m.time * 8, 43, 24, 47, 24);
        r.shadow(47, 57, 66);
        r.fill(50, 15, 109, 18, CAST[0]);                                                      // the exhaust manifold
        r.fill(51, 16, 108, 17, exhaust > 330 ? heat(exhaust + 130) : CAST[3]);
        r.casting(47, 17, 64, 39, 2, GREEN);
        int n = Math.clamp(cylinders, 1, 6), left = 48 + (62 - (n * 10 - 2)) / 2;
        r.hole(49, 40, 60, 13, HOLE_LIT);
        r.shaft(47, 116, 48, m.angle(2.2));
        double a = m.angle(2.2);
        for (int c = 0; c < n; c++) {
            int x = left + c * 10, at = 0;
            for (int k = 0; k < n; k++) if (ORDER[n - 1][k] == c) at = k;
            double phase = a + at * TAU * 2 / n, up = Math.cos(phase);                         // 1 at the top
            int top = 26 + (int) Math.round((1 - up) * 4);
            r.hole(x, 20, 8, 21, HOLE);
            r.fill(x + 1, 21, x + 7, top, firing ? 0xFF2A1A14 : 0xFF1A1C1E);
            double cycle = (((m.turn * 1.1 + at / (double) n) % 1) + 1) % 1;                    // two turns: one flash
            if (firing && cycle < 0.22) {
                r.fill(x + 1, 21, x + 7, top, cycle < 0.08 ? 0xFFFFF0B8 : cycle < 0.15 ? 0xFFFBAA36 : 0xFFC8431A);
                r.glow(x + 4, 24, 7, 0xFF9A3A, 0.45 - cycle * 1.6);
            }
            r.fill(x + 1, top, x + 7, top + 5, CHROME[2]); r.fill(x + 1, top, x + 7, top + 1, CHROME[4]); r.fill(x + 1, top + 2, x + 7, top + 3, CAST[1]);
            double px = x + 4 + Math.sin(phase) * 2.2, py = 48 - up * 4;
            r.line(x + 4, top + 4, px, py, 1.8, STEEL[4]);
            r.disc(px, py, 1.8, STEEL[0]); r.disc(px - 0.2, py - 0.2, 1.1, BRASS[4]);
        }
        r.fill(47, 55, 111, 57, CAST[0]);
        // the generator, low beside it; the two dials over it
        r.casting(115, 36, 30, 21, 3, BLUE);
        r.hole(119, 39, 22, 15, HOLE);
        for (int k = 0; k < 22; k++) { int c = COPPER[k % 4 == 3 ? 0 : k % 4 + 2]; r.fill(119 + k, 40, 120 + k, 43, c); r.fill(119 + k, 50, 120 + k, 53, c); }
        double turn = m.turn * 4.8 % 1;
        for (int j = 0; j < 6; j++) r.fill(121, 44 + j, 139, 45 + j, ((j / 6.0 + turn) * 2 % 1 < 0.5 ? COPPER : STEEL)[j < 1 ? 2 : j < 3 ? 4 : 2]);
        r.dial(125, 25, 7, rpm / 2000, 0.88);
        r.dial(143, 25, 5, coolant / 120, 0.88);
        r.cable(m.on, m.turn * 24, 145, 46, 158, 46, 158, 56);
        holder(r, 150, 58, SLATE);
        r.lamp(159, 24, m);
        r.box(47, 59, 98, 18, SLATE);                                                          // the strip of the load recorder
    }
}
