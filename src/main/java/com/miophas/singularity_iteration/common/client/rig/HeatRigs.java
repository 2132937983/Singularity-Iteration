// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.rig;

import static com.miophas.singularity_iteration.common.client.rig.Rig.*;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the machines of heat and chemistry, and the electric ones that only change EU into heat or
 * motion. The same rules as in {@link ProcessRigs}: speed from {@link Motion#drive}, places and levels from the synced
 * numbers, colours from what is in it. Panel coordinates, x 4..172, y 15..{@link #FLOOR} and a little below.
 */
public final class HeatRigs {
    private HeatRigs() { }

    public static final int FLOOR = 77;
    private static final double TAU = 2 * Math.PI;

    private static void holder(Rig r, int ix, int iy, int[] m) { r.box(ix - 3, iy - 3, 22, 22, m); }
    private static double scatter(int k) { double v = Math.sin(k * 12.9898 + 4.1) * 43758.5453; return v - Math.floor(v); }

    /** A full container over an empty one at {@code ix}, and the pipe between them to the tank at {@code tank}. */
    private static void filler(Rig r, int ix, int in, int out, int tank, int argb) {
        r.column(ix + 6, in + 17, 5, out - in - 17, COPPER);
        r.pipe(COPPER, ix + 9, (in + out) / 2 + 8, tank, (in + out) / 2 + 8);
        holder(r, ix, in, STEEL); holder(r, ix, out, STEEL);
        r.fill(ix + 6, in + 19, ix + 11, in + 21, argb);
    }

    /** Bubbles in (x, y, w, h), {@code n} of them, faster with the drive. */
    private static void bubbles(Rig r, Motion m, int x, int y, int w, int h, int n, double speed, int argb) {
        for (int k = 0; k < n; k++) {
            double t = m.cycle(speed * (0.7 + 0.6 * scatter(k + 40)), scatter(k));
            int px = x + (int) (scatter(k + 80) * (w - 2) + Math.sin(t * 9 + k) * 0.8), py = y + h - 1 - (int) (t * (h - 2));
            r.fill(px, py, px + (k % 3 == 0 ? 2 : 1), py + (k % 3 == 0 ? 2 : 1), argb);
        }
    }

    // ---- digester ----------------------------------------------------------------------------------------------------------

    /**
     * The fermenter: a warm tank of biomass with a lift tube in the middle, that the gas itself drives; beside it the bell of
     * a gas holder, which rises with the gas in it. The digested rest leaves below as fertilizer.
     */
    public static void digester(Rig r, Motion m, double biomass, double gas, double heat, boolean heated) {
        int floor = 97, soup = 0xFF6B6B2C, soupLight = 0xFF97923F, air = 0xFFB7C47A;
        r.column(20, 63, 5, 2, COPPER);
        r.pipe(COPPER, 30, 55, 40, 55);
        holder(r, 14, 46, STEEL); holder(r, 14, 64, STEEL);
        r.shadow(38, floor + 1, 50);
        // the tank: a riveted dome over a straight wall
        for (int k = 0; k < 9; k++) {
            int half = (int) Math.round(24 * Math.sqrt(1 - Math.pow((9 - k) / 10.0, 2)));
            r.fill(63 - half, 22 + k, 63 + half, 23 + k, GREEN[0]);
            r.fill(63 - half + 1, 22 + k, 63 + half - 1, 23 + k, GREEN[k < 3 ? 4 : 3]);
        }
        r.column(39, 31, 48, 48, GREEN);
        for (int y : new int[] {32, 76}) for (int x = 42; x < 86; x += 5) r.px(x, y, GREEN[4]);
        r.hole(43, 35, 40, 39, 0xFF1A1E16);
        int top = 73 - (int) Math.round(36 * Math.clamp(biomass, 0, 1));
        if (top < 73) {
            r.fill(44, top, 82, 73, soup);
            for (int x = 44; x < 82; x++) r.px(x, top + (m.on && Math.sin(x * 0.7 + m.time * 4) > 0.4 ? 1 : 0), soupLight);
            for (int k = 0; k < 14; k++) r.px(45 + (int) (scatter(k) * 35), Math.min(72, top + 3 + (int) (scatter(k + 9) * 30)), Bay.shade(soup, k % 2 == 0 ? 0.75 : 1.2));
        }
        if (m.on) {
            bubbles(r, m, 59, Math.min(70, top), 8, Math.max(4, 70 - top), 9, 0.9, 0xFFDDE3A8);
            for (int k = 0; k < 8; k++) {                                                   // round and round: up inside, down outside
                double t = m.cycle(0.22, k / 8.0), side = k % 2 == 0 ? 1 : -1;
                double x = 63 + side * (8 + 9 * Math.sin(t * Math.PI)), y = top + 3 + t * Math.max(2, 62 - top);
                r.px((int) x, (int) y, soupLight);
            }
        }
        for (int x : new int[] {57, 67}) r.fill(x, 43, x + 1, 66, CHROME[3]);               // the lift tube
        r.fill(56, 42, 69, 43, CHROME[4]);
        int coil = heated ? heat(560 + 60 * Math.sin(m.time * 2)) : COPPER[1];              // the heating coil and how warm the run is
        for (int x = 46; x < 80; x += 6) { r.fill(x, 68, x + 4, 70, coil); r.fill(x + 4, 70, x + 6, 71, coil); }
        if (heated) r.glow(63, 70, 18, 0xFF8A3A, 0.25);
        r.dial(28, 30, 6, heat, 1.1);
        r.fill(33, 30, 39, 31, CAST[1]);
        // the gas line and the bell of the holder in its water
        r.pipe(BRASS, 63, 21, 63, 18, 122, 18, 122, 28);
        r.shadow(103, floor + 1, 40);
        int rise = (int) Math.round(26 * Math.clamp(gas, 0, 1)), bell = 62 - rise;
        for (int x : new int[] {104, 138}) { r.fill(x, 24, x + 3, 92, CAST[0]); r.fill(x + 1, 24, x + 2, 92, CAST[4]); }
        r.fill(103, 23, 142, 25, CAST[2]);
        r.barrel(109, bell, 27, 5, BRICK); r.column(108, bell + 4, 29, 84 - bell, BRICK);
        r.fill(108, bell + 4, 137, bell + 5, BRICK[4]);
        for (int y = bell + 9; y < 70; y += 8) for (int x = 111; x < 136; x += 5) r.px(x, y, BRICK[0]);
        r.column(101, 70, 43, 26, STEEL);
        r.fill(102, 71, 143, 73, WATER_LIGHT); r.fill(108, 70, 137, 73, BRICK[2]);
        r.fill(103, 78, 105, 92, STEEL[0]);
        if (m.on) for (int k = 0; k < 5; k++) { double t = m.cycle(0.5, k / 5.0); r.fill(66 + t * 54, 17, 68 + t * 54, 19, air); }
        r.pipe(BRASS, 144, 80, 149, 80, 149, 70);
        holder(r, 148, 43, STEEL); holder(r, 148, 61, STEEL);
        // the outlet of the rest
        r.poly(CAST[0], 72, 78, 84, 78, 104, 84, 84, 98);
        r.tray(86, 83, CAST);
        r.lamp(92, 38, m);
    }

    // ---- distillation ------------------------------------------------------------------------------------------------------

    /** The refinery: the crude boils at the foot of a column in an electric collar, climbs from tray to tray and runs off at the top. */
    public static void column(Rig r, Motion m, double in, int crude, double out, int product) {
        filler(r, 25, 17, 48, 48, in > 0 ? crude : HOLE_LIT);
        r.gauge(50, 20, 8, 44, in, crude);
        r.gauge(110, 20, 8, 44, out, product);
        r.column(133, 34, 5, 14, COPPER); r.pipe(COPPER, 119, 41, 127, 41);
        holder(r, 127, 17, STEEL); holder(r, 127, 48, STEEL);
        r.sight(m.on ? crude : 0, m.time * 12, 62, 50, 74, 50);
        r.shadow(70, 61, 30);
        r.column(75, 17, 19, 43, STEEL);
        r.fill(77, 15, 92, 17, STEEL[0]); r.fill(78, 16, 91, 17, STEEL[3]);
        r.hole(78, 19, 13, 38, 0xFF171C20);
        r.fill(79, 50, 90, 56, in > 0 ? crude : HOLE);
        if (m.on) {
            for (int k = 0; k < 18; k++) {                                                   // the vapour between the trays
                double t = m.cycle(0.5 + 0.2 * scatter(k), scatter(k + 5));
                int y = 50 - (int) (t * 30), x = 80 + (int) (scatter(k + 31) * 9);
                r.px(x, y, Bay.mix(crude, product, t));
            }
            r.glow(84, 58, 14, 0xFF8A3A, 0.3);
        }
        r.fill(74, 56, 95, 61, HOLE);                                                        // 0.1.11.459: the electric collar that boils it (it was a fire, but the refinery runs on EU)
        for (int x = 75; x < 94; x += 3) r.fill(x, 57, x + 2, 60, m.on ? heat(780 + 70 * Math.sin(m.time * 2 + x)) : COPPER[1]);
        for (int k = 0; k < 5; k++) {                                                        // the trays, with their caps and overflow
            int y = 23 + k * 6;
            r.fill(79, y, 90, y + 1, CHROME[2]);
            r.fill(79 + k % 2 * 8, y - 1, 82 + k % 2 * 8, y, m.on ? Bay.mix(product, crude, k / 5.0) : CHROME[1]);
            if (m.on) r.px(k % 2 == 0 ? 89 : 79, y + 1 + (int) (m.cycle(1.6, k * 0.3) * 5), Bay.mix(product, crude, k / 5.0));
        }
        r.pipe(BRASS, 93, 21, 100, 21, 100, 38, 107, 38);
        for (int y = 24; y < 38; y += 3) r.fill(97, y, 104, y + 1, CHROME[3]);               // the condenser's fins
        if (m.on) { double t = m.cycle(1.2, 0); r.fill(99, 22 + t * 15, 102, 24 + t * 15, product); }
        r.box(73, 60, 23, 20, SLATE);
        r.cable(m.on, m.turn * 20, 72, 71, 66, 71, 66, 56, 76, 56);
        r.dial(97, 48, 3, m.drive, 0.95);
        r.lamp(101, 70, m);
    }

    // ---- blast furnace -----------------------------------------------------------------------------------------------------

    /**
     * The shaft furnace cut open: the burden sinks from the throat to the hearth and gets hotter on its way, the blast enters
     * through the tuyeres, the iron gathers below and runs out. {@code heat}: how near it is to its working heat.
     */
    public static void blast(Rig r, Motion m, double air, double heat, double done, boolean blowing) {
        double celsius = 300 + 1250 * Math.clamp(heat, 0, 1);
        r.gauge(12, 24, 7, 46, air, 0xFFB9D7E6);
        holder(r, 26, 56, STEEL); holder(r, 44, 56, STEEL);
        // the charging incline from the ore's slot to the throat
        r.line(49, 48, 84, 20, 4, CAST[0]); r.line(49, 47.5, 84, 19.5, 2, CAST[3]);
        if (m.on) for (int k = 0; k < 3; k++) { double t = m.cycle(0.16, k / 3.0); r.fill(50 + t * 33, 43 - t * 26, 54 + t * 33, 46 - t * 26, BRICK[1]); r.fill(50 + t * 33, 43 - t * 26, 54 + t * 33, 44 - t * 26, 0xFFB08A6A); }
        r.hopper(35, 33, 56, 14, CAST);
        r.shadow(76, FLOOR, 42);
        // the stack: narrow at the throat, wide at the belly, drawn in at the hearth
        for (int y = 17; y < 76; y++) {
            int half = half(y), in = half - 5;
            r.fill(97 - half, y, 97 + half, y + 1, BRICK[0]);
            r.fill(97 - half + 1, y, 97 + half - 1, y + 1, BRICK[y % 4 == 0 ? 1 : 3]);
            r.px(97 + half - 2, y, BRICK[1]); r.px(97 - half + 1, y, BRICK[4]);
            r.fill(97 - in, y, 97 + in, y + 1, HOLE);
            double low = (y - 17) / 58.0;
            if (heat > 0.02) r.fill(97 - in, y, 97 + in, y + 1, Bay.mix(0xFF120E0C, heat(celsius * (0.45 + 0.65 * low)), Math.clamp(heat * (0.25 + low), 0, 1)));
        }
        for (int y : new int[] {24, 38, 52}) { int half = half(y); r.fill(97 - half - 1, y, 97 + half + 1, y + 2, CAST[1]); r.fill(97 - half - 1, y, 97 + half + 1, y + 1, CAST[3]); }
        if (m.on || done > 0) for (int k = 0; k < 40; k++) {                                 // the burden, sinking
            double t = (scatter(k) + m.turn * 0.07) % 1;
            int y = 19 + (int) (t * 38), in = half(y) - 7, x = 97 + (int) ((scatter(k + 50) * 2 - 1) * in);
            int lump = k % 3 == 0 ? 0xFF3A3534 : k % 3 == 1 ? 0xFF9A6A52 : 0xFFC9C2B4;
            r.fill(x, y, x + 2, y + 2, Bay.mix(lump, heat(celsius), Math.clamp(t * 1.1 * heat, 0, 0.9)));
        }
        int melt = (int) Math.round(9 * Math.clamp(done, 0, 1));                             // the iron of this charge
        if (melt > 0) { r.fill(97 - 10, 73 - melt, 97 + 10, 73, 0xFFF9A53A); r.fill(97 - 10, 73 - melt, 97 + 10, 74 - melt, 0xFFFFE9A0); }
        if (heat > 0.3) r.glow(97, 66, 24, 0xFF7A2A, 0.35 * heat);
        // the blast main and its two tuyeres
        r.pipe(STEEL, 62, 64, 74, 64, 74, 60, 80, 60);
        if (blowing) for (int k = 0; k < 6; k++) {
            double t = m.cycle(2.2, k / 6.0);
            r.fill(83 + t * 12, 59 + (k % 3) - t * 3, 86 + t * 12, 60 + (k % 3) - t * 3, t < 0.4 ? 0xFFE6F4FB : 0xFFFFE9A0);
        }
        r.box(94, 13, 7, 5, CAST);
        if (m.on) r.steam(97, 16, 6, 0.4, m.time);
        // the runner to the two moulds
        r.poly(CAST[0], 112, 68, 130, 72, 130, 78, 112, 76); r.poly(CAST[2], 113, 69, 129, 73, 129, 76, 113, 73);
        if (m.on && done > 0.85) r.line(112, 71, 130, 75, 1.4, 0xFFF9A53A);
        r.box(130, 52, 42, 25, CAST);
        r.dial(141, 33, 11, heat * 0.86, 0.86);                                              // the pyrometer: ready in the red
        r.lamp(162, 24, m);
        r.fill(114, 33, 130, 34, CAST[1]);
    }

    private static int half(int y) { return y < 24 ? 11 : y < 50 ? 11 + (y - 24) * 6 / 26 : y < 60 ? 17 : 16; }

    /** The electric nano furnace: three carbon electrodes over a small bath; the arcs burn only while it gets power. */
    public static void arc(Rig r, Motion m, double done, double stored) {
        holder(r, 17, 58, SLATE);
        r.casting(10, 22, 30, 30, 3, BLUE);                                                  // the furnace transformer
        for (int k = 0; k < 6; k++) r.fill(13 + k * 4, 26, 15 + k * 4, 44, BLUE[k % 2 == 0 ? 1 : 0]);
        r.gauge(33, 27, 3, 18, stored, 0xFFE3A634);
        for (int k = 0; k < 3; k++) r.column(14 + k * 6, 16, 3, 6, CREAM);
        r.cable(m.on, m.turn * 26, 25, 56, 25, 51);
        r.shadow(72, FLOOR, 40);
        r.leg(76, 66, FLOOR, CAST); r.leg(104, 66, FLOOR, CAST);
        r.casting(73, 44, 38, 26, 6, STEEL);
        r.hole(78, 48, 28, 17, 0xFF1A1210);
        int bath = m.on || done > 0 ? heat(1250 + 250 * m.drive) : 0xFF4A3A34;
        r.fill(79, 58, 105, 64, bath); r.fill(79, 58, 105, 59, m.on ? 0xFFFFF0B8 : 0xFF6A5A50);
        for (int k = 0; k < 3; k++) {                                                        // the electrodes, hung from their arms
            int x = 83 + k * 8, y = 22 + (m.on ? (int) Math.round(Math.sin(m.time * 5 + k * 2) * 0.8) : -2);
            r.column(x, y, 4, 30, CAST);
            if (m.on) r.fill(x, y + 27, x + 4, y + 30, 0xFFFBAA36);
            r.fill(x - 1, 26, x + 5, 30, COPPER[2]); r.fill(x - 1, 26, x + 5, 27, COPPER[4]);
            r.cable(m.on, m.turn * 26 + k * 3, 16 + k * 6, 17, 16 + k * 6, 16, x + 1, 16, x + 1, 20);
            if (m.on) {
                double fx = x + 2, fy = y + 30;
                int flick = (int) (m.time * 24);
                for (int s = 0; s < 3; s++) { double nx = x + 2 + (scatter(flick * 3 + s + k * 11) - 0.5) * 5, ny = fy + (58 - (y + 30)) / 3.0; r.line(fx, fy, nx, ny, 1.2, s % 2 == 0 ? 0xFFFFFFFF : 0xFFBFD9FF); fx = nx; fy = ny; }
                r.glow(x + 2, 55, 10, 0xBFD9FF, 0.3 + 0.2 * scatter(flick + k));
            }
        }
        r.fill(73, 42, 111, 45, STEEL[0]); r.fill(74, 42, 110, 43, STEEL[4]);
        r.hopper(55, 35, 62, 10, GREEN);
        r.line(62, 62, 74, 52, 3, CAST[2]);
        r.poly(CAST[0], 110, 56, 122, 60, 122, 65, 110, 61);
        if (m.on && done > 0.8) r.line(110, 58, 122, 62, 1.4, 0xFFF9A53A);
        r.leg(118, 54, FLOOR, CAST);
        r.tray(115, 35, CAST);
        r.dial(148, 36, 9, m.drive, 0.95);
        r.lamp(158, 24, m);
        r.box(139, 52, 19, 25, SLATE);
        for (int k = 0; k < 3; k++) r.fill(142, 56 + k * 6, 155, 58 + k * 6, SLATE[0]);
    }

    // ---- electrolysis ------------------------------------------------------------------------------------------------------

    /** The cell of the electrolyzer: gas at both plates while it charges, a quiet blue glow while it gives the energy back. */
    public static void cell(Rig r, Motion m, double stored, int status) {
        r.shadow(70, FLOOR, 42);
        r.box(72, 74, 38, 4, CAST);
        r.box(74, 20, 34, 4, SLATE);
        r.hole(76, 24, 30, 49, 0xFF16242E);
        r.fill(77, 30, 105, 72, Bay.mix(WATER, status == 2 ? 0xFF7ACBE8 : 0xFF3E86B8, Math.clamp(stored, 0, 1)));
        r.fill(77, 30, 105, 31, WATER_LIGHT);
        r.fill(90, 32, 92, 72, 0x60E8EEF0);                                                  // the diaphragm
        for (int x : new int[] {81, 98}) {
            r.fill(x, 24, x + 4, 68, x == 81 ? COPPER[2] : CHROME[2]); r.fill(x, 24, x + 1, 68, x == 81 ? COPPER[4] : CHROME[4]);
            for (int y = 34; y < 66; y += 5) r.fill(x + 1, y, x + 3, y + 2, 0xFF16242E);
        }
        if (status == 1) {
            bubbles(r, m, 78, 31, 11, 38, 14, 1.3, 0xFFE6F4FB);
            bubbles(r, m, 94, 31, 11, 38, 7, 1.0, 0xFFE6F4FB);
        }
        if (status == 2) { r.glow(91, 50, 24, 0x8FE4FF, 0.45 + 0.1 * Math.sin(m.time * 3)); }
        r.fill(76, 24, 77, 73, GLASS_EDGE); r.fill(105, 24, 106, 73, GLASS_EDGE);
        r.line(79, 60, 85, 34, 1, 0x30FFFFFF);
        // the slots: raw cells on the left, charged ones on the right, and how much the bath holds
        r.pipe(COPPER, 70, 43, 76, 43); r.pipe(COPPER, 106, 43, 112, 43);
        r.column(60, 53, 5, 23, CAST); r.column(118, 53, 5, 23, CAST);
        holder(r, 54, 35, STEEL); holder(r, 112, 35, STEEL);
        r.box(12, 22, 28, 54, SLATE);
        for (int k = 0; k < 4; k++) {                                                        // the accumulators
            boolean full = stored > k / 4.0;
            r.column(17, 64 - k * 12, 18, 9, full ? COPPER : CAST);
            r.fill(20, 66 - k * 12, 32, 69 - k * 12, full ? 0xFFE3A634 : HOLE_LIT);
        }
        r.cable(status != 0, status == 2 ? -m.time * 20 : m.time * 20, 40, 28, 48, 28, 48, 18, 83, 18, 83, 23);
        r.cable(status != 0, status == 2 ? m.time * 20 : -m.time * 20, 100, 23, 100, 18, 140, 18, 140, 36);
        r.casting(134, 37, 30, 30, 3, BLUE);
        r.dial(149, 49, 8, status == 0 ? 0 : 0.7, 0.95);
        for (int k = 0; k < 5; k++) r.fill(138 + k * 5, 61, 140 + k * 5, 64, BLUE[0]);
        r.lamp(158, 24, m);
    }

    // ---- heat ---------------------------------------------------------------------------------------------------------------

    /** The bank of ten slots, coils or motors, that both electric converters carry. */
    private static void bank(Rig r, int[] m) {
        r.shadow(38, FLOOR - 4, 102);
        r.box(38, 21, 100, 46, m);
        r.leg(42, 67, FLOOR, CAST); r.leg(130, 67, FLOOR, CAST);
        for (int x = 42; x < 136; x += 12) { r.bolt(x, 22, m); r.bolt(x, 64, m); }
    }

    /** The electric heater: the bank glows with the heat that goes out, and the duct beside it carries it away. */
    public static void resistance(Rig r, Motion m, double out, double stored) {
        holder(r, 8, 62, SLATE);
        r.gauge(12, 24, 7, 26, stored, 0xFFE3A634);
        r.cable(m.on, m.turn * 24, 28, 70, 34, 70, 34, 44, 38, 44);
        bank(r, BRICK);
        int glow = out > 0 ? heat(620 + 500 * out) : 0xFF2A2220;
        r.hole(42, 25, 92, 38, Bay.mix(0xFF181210, glow, 0.35));
        for (int x = 45; x < 132; x += 3) { r.fill(x, 24, x + 1, 27, glow); r.fill(x, 61, x + 1, 64, glow); }
        if (out > 0) r.glow(88, 44, 50, 0xFF7A2A, 0.3 * out);
        duct(r, m, 142, out);
    }

    /** The outlet of a heater: fins that glow, and the warm air before them. */
    private static void duct(Rig r, Motion m, int x, double out) {
        r.casting(x, 26, 14, 40, 2, CAST);
        for (int k = 0; k < 6; k++) r.fill(x + 3, 30 + k * 6, x + 14, 33 + k * 6, out > 0 ? Bay.mix(0xFF5A2A1A, heat(700 + 450 * out), 0.4 + 0.6 * out) : CAST[1]);
        r.lamp(x + 5, 20, m);
        if (out > 0) for (int k = 0; k < 9; k++) {
            double t = m.cycle(0.7, k / 9.0);
            int a = (int) (0xB0 * (1 - t));
            double y = 31 + (k * 7) % 34 + Math.sin(t * 8 + k) * 1.2;
            r.fill(x + 15 + t * 12, y, x + 18 + t * 12, y + 1, a << 24 | 0xFFB06A);
        }
    }

    /** The bank of motors: all on one shaft, and the gears that carry it out of the machine. */
    public static void motors(Rig r, Motion m, double stored) {
        holder(r, 8, 62, SLATE);
        r.gauge(12, 24, 7, 26, stored, 0xFFE3A634);
        r.cable(m.on, m.turn * 24, 28, 70, 34, 70, 34, 44, 38, 44);
        bank(r, BLUE);
        r.hole(42, 25, 92, 38, 0xFF141A20);
        double a = m.angle(1.4);
        r.shaft(40, 150, 28, a); r.shaft(40, 150, 60, a);
        r.casting(140, 20, 30, 52, 3, CAST);
        r.hole(143, 23, 24, 46, HOLE);
        r.gear(149, 32, 7, 10, a, STEEL);
        r.gear(149, 60, 7, 10, a, STEEL);
        r.gear(157, 46, 10, 14, -a * 10 / 14.0, BRASS);
        r.disc(157, 46, 3, CHROME[3]);
        r.lamp(38, 71, m);
    }

    /** The solid fuel stove: the fuel burns over the grate, its heat goes up through the coil and out to the left. */
    public static void stove(Rig r, Motion m, double left) {
        r.shadow(52, FLOOR, 82);
        r.column(118, 15, 9, 24, CAST);
        r.casting(56, 21, 54, 56, 4, BRICK);
        for (int y = 26; y < 75; y += 5) for (int x = 59 + y % 2 * 4; x < 107; x += 8) r.fill(x, y, x + 5, y + 1, BRICK[y % 3 == 0 ? 3 : 1]);
        r.box(56, 21, 72, 5, CAST);
        r.hole(66, 28, 44, 14, m.on ? 0xFF3A1A10 : HOLE);
        if (m.on) { r.flames(68, 108, 42, 9 + 4 * left, m.time); r.glow(88, 38, 28, 0xFF7A2A, 0.35); }
        for (int x = 68; x < 108; x += 6) r.fill(x, 29, x + 4, 31, m.on ? heat(720 + 40 * Math.sin(m.time * 2 + x)) : COPPER[2]);
        holder(r, 80, 45, CAST);
        r.hole(66, 68, 40, 6, HOLE);                                                         // the grate and the embers under it
        for (int x = 68; x < 104; x += 4) r.fill(x, 68, x + 1, 74, CAST[2]);
        if (m.on) for (int k = 0; k < 9; k++) r.px(68 + k * 4, 72 - k % 2, k % 2 == (int) (m.time * 3) % 2 ? 0xFFE8641E : 0xFFA83412);
        r.poly(CAST[0], 106, 66, 116, 64, 116, 72, 106, 74);
        r.tray(113, 45, CAST);
        if (m.on) r.steam(122, 17, 5, 0.5, m.time);
        // the hot water to what stands before it
        r.pipe(COPPER, 66, 30, 40, 30); r.pipe(COPPER, 66, 36, 40, 36);
        r.casting(14, 24, 26, 46, 3, CAST);
        for (int k = 0; k < 5; k++) r.fill(17 + k * 4, 28, 19 + k * 4, 66, m.on ? Bay.mix(CAST[2], heat(760), 0.35 + 0.4 * m.drive) : CAST[1]);
        if (m.on) r.glow(27, 47, 24, 0xFF8A3A, 0.25);
        r.dial(145, 34, 9, m.on ? 0.55 + 0.25 * left : 0, 0.9);
        r.lamp(156, 22, m);
        r.box(140, 60, 28, 17, SLATE);
    }

    /** The liquid fuel heater: a lance sprays the fuel, the flame lies in a tube and heats the jacket round it. */
    public static void burner(Rig r, Motion m, double tank, int fuel) {
        filler(r, 27, 21, 54, 50, tank > 0 ? fuel : HOLE_LIT);
        r.gauge(54, 23, 10, 48, tank, fuel);
        r.sight(m.on ? fuel : 0, m.time * 10, 69, 50, 80, 50);
        r.shadow(80, FLOOR, 84);
        r.leg(94, 66, FLOOR, CAST); r.leg(146, 66, FLOOR, CAST);
        r.barrel(88, 30, 70, 38, GREEN);
        for (int y = 32; y < 67; y += 4) { r.px(92, y, GREEN[4]); r.px(154, y, GREEN[4]); }
        r.hole(96, 37, 55, 24, m.on ? 0xFF33160E : HOLE);
        for (int x = 97; x < 151; x += 6) { int c = m.on ? heat(650 + 250 * m.drive) : COPPER[2]; r.fill(x, 38, x + 3, 40, c); r.fill(x, 58, x + 3, 60, c); }
        r.box(80, 43, 14, 13, CAST);
        r.poly(BRASS[3], 94, 46, 99, 48, 99, 51, 94, 53);
        if (m.on) {
            double len = 20 + 28 * m.drive;
            for (int x = 0; x < len; x++) {
                double t = x / len, w = 6.5 * Math.sin(Math.min(1, t * 1.25 + 0.12) * Math.PI * 0.92) * (0.85 + 0.15 * Math.sin(x * 0.8 - m.time * 18));
                int px = 99 + x;
                r.fill(px, 49.5 - w, px + 1, 49.5 + w, t < 0.3 ? 0xFFFBAA36 : t < 0.7 ? 0xFFE8641E : 0xFFA83412);
                r.fill(px, 49.5 - w * 0.55, px + 1, 49.5 + w * 0.55, t < 0.45 ? 0xFFFFF0B8 : t < 0.75 ? 0xFFFBAA36 : 0xFFE8641E);
            }
            r.glow(116, 49, 28, 0xFF7A2A, 0.35);
        }
        r.column(146, 16, 8, 14, CAST);
        if (m.on) r.steam(150, 17, 4, 0.4, m.time);
        r.dial(108, 23, 5, m.drive, 0.95);
        r.lamp(163, 24, m);
        r.casting(158, 36, 12, 26, 2, CAST);
        for (int k = 0; k < 4; k++) r.fill(160, 40 + k * 5, 170, 42 + k * 5, m.on ? heat(700) : CAST[1]);
    }

    /** The heat exchanger: the hot fluid passes behind the plates from left to right and is cold when it leaves. */
    public static void exchanger(Rig r, Motion m, double in, int hot, double out, int cold, double store, double load) {
        int floor = 119;
        r.shadow(36, 90, 104);
        r.gauge(16, 40, 14, 50, in, hot);
        r.gauge(146, 40, 14, 50, out, cold);
        r.pipe(COPPER, 23, 94, 23, 98); r.pipe(COPPER, 153, 94, 153, 98);
        r.sight(m.on ? hot : 0, m.time * 14, 33, 50, 42, 50);
        r.sight(m.on ? cold : 0, m.time * 14, 134, 84, 143, 84);
        r.casting(38, 42, 100, 50, 4, STEEL);
        r.hole(42, 45, 92, 44, 0xFF1A1614);
        for (int x = 43; x < 133; x++) {                                                     // hot at the left, cold at the right
            double t = (x - 43) / 90.0;
            int c = m.on ? Bay.mix(hot, cold, t) : 0xFF26282A;
            r.fill(x, 46, x + 1, 49, c); r.fill(x, 86, x + 1, 88, c);
            if (m.on && ((x - (int) (m.time * 16)) % 7 + 7) % 7 < 2) { r.fill(x, 47, x + 1, 48, 0x90FFFFFF); r.fill(x, 86, x + 1, 87, 0x90FFFFFF); }
        }
        if (m.on) r.glow(66, 66, 34, 0xFF7A2A, 0.2 + 0.25 * load);
        // the way out of the heat, upwards, and the plate with the figure
        for (int x : new int[] {52, 120}) { r.column(x, 34, 6, 8, COPPER); if (m.on) r.fill(x + 2, 34, x + 4, 42, heat(700 + 300 * load)); }
        r.box(40, 17, 96, 18, SLATE);
        r.hole(43, 36, 90, 4, HOLE);                                                         // the heat in store
        int w = (int) Math.round(88 * Math.clamp(store, 0, 1));
        r.fill(44, 37, 44 + w, 39, heat(760));
        r.box(5, 99, 40, 21, CAST); r.box(131, 99, 40, 21, CAST);
        r.box(59, 99, 58, 21, SLATE);
        r.lamp(162, 22, m); r.dial(18, 26, 6, load, 0.95);
        r.fill(4, floor + 1, 172, floor + 2, 0x30000000);
    }

    // ---- magnetizer ---------------------------------------------------------------------------------------------------------

    /** The magnetizer: a coil on an iron yoke; its field closes over the gap while it holds a charge. */
    public static void yoke(Rig r, Motion m, double stored) {
        holder(r, 8, 44, SLATE);
        r.gauge(33, 24, 5, 46, stored, 0xFFE3A634);
        r.shadow(70, FLOOR, 72);
        r.box(72, 66, 68, 10, CAST);
        r.box(72, 30, 14, 38, CAST); r.box(126, 30, 14, 38, CAST);
        r.box(72, 26, 24, 9, STEEL); r.box(116, 26, 24, 9, STEEL);
        for (int side : new int[] {69, 123}) for (int k = 0; k < 9; k++) {
            r.fill(side, 38 + k * 3, side + 20, 41 + k * 3, COPPER[0]);
            r.fill(side, 38 + k * 3, side + 20, 40 + k * 3, COPPER[2]); r.fill(side + 2, 38 + k * 3, side + 14, 39 + k * 3, COPPER[4]);
        }
        r.cable(m.on, m.turn * 20, 26, 62, 26, 73, 68, 73);
        if (stored > 0) for (int k = 0; k < 4; k++) {                                        // the lines of force over the gap
            double bow = (k - 1.5) * 5 * (1 + 0.06 * Math.sin(m.time * 3 + k)), from = 30.5;
            int a = (int) ((m.on ? 0xE0 : 0x70) * Math.clamp(0.3 + stored, 0, 1));
            for (int x = 97; x < 115; x += 2) {
                double t = (x - 97) / 18.0;
                if (m.on && ((x + (int) (m.time * 22) + k * 3) % 8 + 8) % 8 < 3) r.fill(x, from + bow * Math.sin(t * Math.PI), x + 2, from + 1 + bow * Math.sin(t * Math.PI), a << 24 | 0xFFFFFF);
                else r.fill(x, from + bow * Math.sin(t * Math.PI), x + 2, from + 1 + bow * Math.sin(t * Math.PI), a << 24 | 0x7FB8E8);
            }
        }
        r.fill(100, 45, 112, 47, CHROME[1]); r.fill(98, 47, 114, 63, CHROME[2]); r.fill(98, 47, 114, 48, CHROME[4]);   // the piece in it
        r.lamp(106, 70, m);
        r.box(148, 15, 24, 67, SLATE);
        holder(r, 45, 26, SLATE);
    }
}
