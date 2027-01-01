// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.rig;

import static com.miophas.singularity_iteration.common.client.rig.Rig.*;

import com.miophas.singularity_iteration.common.menu.MergedSlots;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the processing machines, each drawn as the machine it is, round the slots of {@link MergedSlots}.
 * Everything that moves takes its speed from {@link Motion#drive} (the share of the power that the machine really gets), its
 * position from the synced progress, and its colour from a synced temperature. Panel coordinates, x 4..172, y 15..99.
 */
public final class ProcessRigs {
    private ProcessRigs() { }

    public static final int FLOOR = 92;
    /** What the machine works on when nothing says its colour. */
    public static final int ROCK = 0xFF9A8C7A;
    private static final double TAU = 2 * Math.PI;

    // ---- hammer mill ------------------------------------------------------------------------------------------------------

    /**
     * The macerator: a hammer mill from the front. The hammers hang down while it stands and swing out as it comes up to
     * speed; the lumps fall from the hopper, go round with the hammers, get smaller and leave by the chute.
     */
    public static void mill(Rig r, Motion m, int stuff) {
        int cx = 81, cy = 66;
        r.cable(m.on, m.turn * 22, 28, 83, 33, 83);
        r.shadow(30, FLOOR, 82);
        r.box(28, 87, 26, 5, CAST);                                                    // the motor's bed
        r.motor(30, 68, 21, 18, m.angle(3), BLUE);
        r.shaft(50, 56, 77, m.angle(3));
        r.casting(54, 41, 54, 48, 5, GREEN);
        r.fill(55, 72, 58, 82, GREEN[1]);                                              // the bearing on the shaft
        r.box(52, 72, 6, 11, CAST);
        r.box(50, 88, 62, 4, CAST);
        r.ring(cx, cy, 20.5, 23.5, CAST);
        chamber(r, cx, cy, 20.5);
        for (int k = 0; k < 20; k++) {                                                 // the liner, ribbed below
            double a = k * TAU / 20;
            if (Math.sin(a) > -0.72) r.bar(cx, cy, a, 18.2, 20.4, 1.0, 1.3, CAST);
        }
        if (m.on) for (int k = 0; k < 9; k++) {                                        // the charge
            double t = m.cycle(0.9, k / 9.0);
            int tone = k % 3 == 0 ? Bay.shade(stuff, 1.2) : k % 3 == 1 ? stuff : Bay.shade(stuff, 0.72);
            if (t < 0.18) r.fill(cx - 3 + k % 5, 46 + t * 60, cx - 1 + k % 5, 48 + t * 60, tone);
            else {
                double a = -1.2 + (t - 0.18) / 0.82 * 4.3, rad = 14.5 + 2.6 * Math.sin(k * 2.4 + t * 9);
                double x = cx + Math.cos(a) * rad, y = cy + Math.sin(a) * rad, size = t < 0.5 ? 2 : 1;
                r.fill(x, y, x + size, y + size, tone);
            }
        }
        double out = Math.clamp(m.drive * 3, 0, 1), spin = m.angle(1.15);
        if (m.drive > 0.5) for (int k = 0; k < 4; k++)                                 // the sweep behind a fast hammer
            r.poly(0x26D8E4EA, cx, cy, cx + Math.cos(spin + k * TAU / 4 - 0.5) * 17, cy + Math.sin(spin + k * TAU / 4 - 0.5) * 17,
                cx + Math.cos(spin + k * TAU / 4) * 17, cy + Math.sin(spin + k * TAU / 4) * 17);
        for (int k = 0; k < 4; k++) {
            double a = spin + k * TAU / 4, px = cx + Math.cos(a) * 9, py = cy + Math.sin(a) * 9;
            double dx = Math.cos(a) * out, dy = Math.sin(a) * out + (1 - out), hang = Math.atan2(dy, dx);
            r.bar(px, py, hang, -1, 5, 1.0, 1.0, STEEL);
            r.bar(px, py, hang, 4, 9.5, 2.6, 2.9, CHROME);
        }
        r.disc(cx, cy, 10.5, STEEL[0]);
        r.ring(cx, cy, 3, 10, STEEL);
        for (int k = 0; k < 4; k++) r.bolt((int) Math.round(cx - 1 + Math.cos(spin + k * TAU / 4) * 8), (int) Math.round(cy - 1 + Math.sin(spin + k * TAU / 4) * 8), STEEL);
        r.disc(cx, cy, 3.2, CAST[0]); r.disc(cx - 0.3, cy - 0.3, 2, CHROME[2]);
        r.line(66, 58, 73, 51, 1, 0x30FFFFFF); r.line(68, 60, 76, 52, 1, 0x20FFFFFF);  // the glass
        r.hopper(MergedSlots.Mill.IN_X, MergedSlots.Mill.IN_Y, 43, 12, GREEN);
        r.dial(61, 47, 4, m.drive, 0.9);
        r.lamp(100, 46, m);
        r.bolt(57, 84, GREEN); r.bolt(103, 84, GREEN);
        // the chute: open at its end, the meal running out of it
        r.poly(CAST[0], 104, 68, 118, 72, 118, 84, 104, 82);
        r.poly(CAST[2], 105, 69, 117, 73, 117, 83, 105, 81);
        r.fill(112, 74, 117, 82, HOLE);
        if (m.on) for (int k = 0; k < 6; k++) { double t = m.cycle(2.2, k / 6.0); r.px((int) (108 + t * 9), (int) (77 + k % 3 + t * 3), Bay.shade(stuff, k % 2 == 0 ? 1.25 : 0.85)); }
        r.tray(MergedSlots.Mill.OUT_X, MergedSlots.Mill.OUT_Y, STEEL);
        r.leg(146, 86, FLOOR, STEEL); r.leg(162, 86, FLOOR, STEEL);
    }

    /** The inside of a housing: darker towards the wall. */
    private static void chamber(Rig r, double cx, double cy, double rad) {
        r.disc(cx, cy, rad, 0xFF0C0E10);
        r.disc(cx, cy, rad - 2, 0xFF15181B);
        r.disc(cx - 1, cy + 1, rad - 6, 0xFF1E2226);
    }

    // ---- ring mill and cyclone --------------------------------------------------------------------------------------------

    /** The advanced macerator: rollers in a ring, a classifier wheel, a cyclone in which the flour goes round and down. */
    public static void cycloneMill(Rig r, Motion m, double speed, int stuff) {
        int cx = 79, cy = 66, qx = 141;
        r.cable(m.on, m.turn * 22, 28, 83, 33, 83);
        r.shadow(30, FLOOR, 78);
        r.box(28, 87, 26, 5, CAST);
        r.motor(30, 67, 21, 19, m.angle(4), SLATE);
        r.shaft(50, 55, 77, m.angle(4));
        r.casting(53, 41, 52, 48, 7, CERAMIC);
        r.box(49, 88, 60, 4, CAST);
        r.ring(cx, cy, 19.5, 22.5, STEEL);
        chamber(r, cx, cy, 19.5);
        r.ring(cx, cy, 15.5, 19, CAST);
        double spin = m.angle(0.45), fine = m.angle(1.8);
        if (speed > 0.05) for (int k = 0; k < 14; k++) {                               // the bed under the rollers
            double a = k * TAU / 14 + spin * 0.6;
            r.px((int) Math.floor(cx + Math.cos(a) * 14.6), (int) Math.floor(cy + Math.sin(a) * 14.6), Bay.shade(stuff, 0.8 + 0.5 * (k % 3) / 2.0));
        }
        for (int k = 0; k < 3; k++) {
            double a = spin + k * TAU / 3, x = cx + Math.cos(a) * 10.8, y = cy + Math.sin(a) * 10.8;
            r.bar(cx, cy, a, 0, 10, 1.2, 1.2, CAST);
            r.disc(x, y, 5.2, STEEL[0]); r.ring(x, y, 1.6, 4.8, CHROME);
            r.bar(x, y, -fine, 0, 3.6, 0.6, 0.6, CAST);
            r.disc(x, y, 1.4, CAST[0]);
        }
        for (int k = 0; k < 10; k++) r.bar(cx, cy, fine + k * TAU / 10, 2.5, 5.6, 0.5, 0.8, k % 2 == 0 ? BLUE : CHROME);
        r.disc(cx, cy, 2.6, CAST[0]); r.disc(cx - 0.3, cy - 0.3, 1.5, CHROME[2]);
        r.line(65, 58, 72, 51, 1, 0x38FFFFFF);
        r.hopper(MergedSlots.Cyclone.IN_X, MergedSlots.Cyclone.IN_Y, 43, 12, CERAMIC);
        r.lamp(97, 46, m); r.dial(59, 47, 3, speed, 2);
        // the air duct over to the cyclone, under the progress arrow
        r.fill(103, 55, 131, 63, STEEL[0]); r.barrel(103, 56, 28, 6, STEEL);
        for (int x = 108; x < 130; x += 8) r.fill(x, 55, x + 1, 63, STEEL[0]);
        r.column(qx - 11, 19, 22, 29, STEEL);                                          // the cyclone: barrel, window, cone
        r.box(qx - 12, 17, 24, 4, CAST);
        r.hole(qx - 7, 24, 14, 20, 0xFF14181B);
        if (speed > 0.02) for (int k = 0; k < 22; k++) {                               // the flour winding down the wall
            double t = m.cycle(0.7, k / 22.0), a = t * TAU * 3 + k;
            if (Math.cos(a) > -0.2) r.px((int) (qx + Math.sin(a) * 6.2), (int) (25 + t * 18), Bay.shade(stuff, Math.cos(a) > 0.5 ? 1.35 : 0.95));
        }
        r.fill(qx - 6, 25, qx - 5, 43, 0x30FFFFFF);
        for (int y = 48; y < 63; y++) {
            int half = (int) Math.round(11 - 7.5 * (y - 48) / 15.0);
            for (int x = -half; x < half; x++) {
                double v = (x + half + 0.5) / (2.0 * half);
                r.px(qx + x, y, STEEL[x == -half || x == half - 1 ? 0 : v < 0.2 ? 3 : v < 0.4 ? 4 : v < 0.6 ? 3 : v < 0.8 ? 2 : 1]);
            }
        }
        r.box(qx - 4, 62, 8, 6, CAST);
        r.tray(MergedSlots.Cyclone.OUT_X, MergedSlots.Cyclone.OUT_Y, STEEL);
        r.leg(131, 90, FLOOR, STEEL); r.leg(147, 90, FLOOR, STEEL);
    }

    // ---- presses ----------------------------------------------------------------------------------------------------------

    /** Ram travel 0 (up) .. 1 (on the charge) for an operation share: down for 70 %, back up for 30 %. */
    public static double stroke(double p) { return p < 0.7 ? p / 0.7 : 1 - (p - 0.7) / 0.3; }

    private static void frame(Rig r, Motion m, double travel) {
        r.shadow(50, FLOOR + 3, 76);
        r.column(58, 30, 8, 58, CHROME);                                               // the columns, the nuts on them
        r.column(110, 30, 8, 58, CHROME);
        r.box(52, 85, 72, 10, BLUE);                                                  // the bed
        for (int x = 56; x < 122; x += 8) r.bolt(x, 90, BLUE);
        r.box(68, 76, 40, 10, CAST);                                                   // the die
        r.fill(70, 77, 106, 78, CAST[4]);
        int face = 35 + (int) Math.round(Math.clamp(travel, 0, 1) * 15);
        r.column(83, 30, 10, face - 30, CHROME);                                       // the ram
        r.box(57, face, 62, 6, BLUE);                                                 // the crosshead sliding on the columns
        r.box(56, face - 1, 12, 8, CAST); r.box(108, face - 1, 12, 8, CAST);
        for (int x = 69; x < 107; x++) if (Math.floorMod(x, 6) < 3) r.fill(x, face + 4, x + 1, face + 6, 0xFFE2B53A); else r.fill(x, face + 4, x + 1, face + 6, 0xFF1C1E20);
        r.casting(54, 21, 68, 11, 3, BLUE);                                     // the crown with the cylinder on it
        r.barrel(76, 15, 24, 7, STEEL);
        r.bolt(58, 25, BLUE); r.bolt(116, 25, BLUE);
        r.fill(82, 25, 94, 29, 0xFFE8E2CC); r.fill(83, 26, 93, 27, 0xFF8A8470);         // its plate
        if (m.on && travel > 0.9) { r.glow(70, 78, 7, 0xFFC26A, 0.25); r.glow(106, 78, 7, 0xFFC26A, 0.25); }
    }

    /** The compressor: a four-column press; the pump's wheel turns with the power, the gauge climbs as the ram bears down. */
    public static void press(Rig r, Motion m) {
        double travel = m.on ? stroke(m.work) : 0;
        r.cable(m.on, m.turn * 22, 28, 83, 34, 83);
        r.shadow(30, FLOOR, 22);
        r.pipe(COPPER, 41, 50, 41, 20, 76, 20);
        r.box(31, 74, 20, 18, BLUE);                                                   // the oil tank under the pump
        r.hole(34, 78, 5, 10, HOLE_LIT); r.fill(35, 81, 39, 88, OIL); r.fill(35, 81, 39, 82, 0xFFE0B45C);
        r.lamp(44, 81, m);
        r.box(35, 50, 13, 6, CAST);
        r.disc(41, 65, 9.5, CAST[0]); r.wheel(41, 65, 9, m.angle(1.4), 5, STEEL);       // the pump's wheel
        r.belt(41, 65, 5, 41, 79, 2, m.turn * 30);
        frame(r, m, travel);
        r.dial(66, 26, 3, m.on ? Math.pow(travel, 3) : 0, 0.8);
        r.tray(MergedSlots.Press.OUT_X, MergedSlots.Press.OUT_Y, STEEL);
        r.leg(148, 77, FLOOR, STEEL); r.leg(164, 77, FLOOR, STEEL);
    }

    /**
     * The advanced compressor (0.1.11.460: the four rams of its block, not the one of the compressor): a ring with a ram on each side,
     * all four closing on the charge in the middle. An accumulator feeds them; its oil stands at the stored pressure, the red line at
     * what the stroke needs.
     */
    public static void accumulatorPress(Rig r, Motion m, double pressure, double needed) {
        double travel = m.on ? stroke(m.work) : 0;
        r.cable(m.on, m.turn * 22, 28, 83, 33, 83);
        r.shadow(30, FLOOR, 22); r.shadow(56, FLOOR + 3, 64);
        r.pipe(STEEL, 40, 24, 40, 19, 88, 19, 88, 34);
        r.column(33, 26, 14, 62, SLATE);
        r.box(31, 23, 18, 5, CAST); r.box(31, 86, 18, 6, CAST);
        r.hole(37, 31, 6, 52, HOLE_LIT);
        int top = (int) Math.round(82 - 50 * Math.clamp(pressure, 0, 1));
        r.fill(38, top, 43, 83, OIL); r.fill(38, top, 43, top + 1, 0xFFF3CF7E); r.fill(38, top, 39, 83, 0x40FFFFFF);
        if (m.drive > 0) for (int k = 0; k < 4; k++) r.px(39 + k % 3, (int) (82 - m.cycle(0.8, k / 4.0) * Math.max(1, 82 - top)), 0xFFE3BC6C);
        int need = (int) Math.round(82 - 50 * Math.clamp(needed, 0, 1));
        r.fill(33, need, 47, need + 1, 0xFFD0402E);
        r.box(60, 88, 14, 7, CAST); r.box(102, 88, 14, 7, CAST);                        // the feet of the ring
        r.disc(RING_X, RING_Y, RING + 1.5, SLATE[0]); r.ring(RING_X, RING_Y, RING - 5, RING + 1, SLATE); r.disc(RING_X, RING_Y, RING - 5, HOLE);
        for (int k = 0; k < 8; k++) {
            double a = TAU * (k + 0.5) / 8;
            r.bolt((int) Math.round(RING_X + Math.cos(a) * (RING - 2) - 1), (int) Math.round(RING_Y + Math.sin(a) * (RING - 2) - 1), SLATE);
        }
        for (int side = 0; side < 4; side++) ram(r, side, (int) Math.round(travel * 5), m.on && travel > 0.9);
        r.dial(66, 26, 3, pressure, Math.clamp(needed, 0.2, 1));
        r.lamp(107, 26, m);
        r.tray(MergedSlots.Press.OUT_X, MergedSlots.Press.OUT_Y, STEEL);
        r.leg(148, 77, FLOOR, STEEL); r.leg(164, 77, FLOOR, STEEL);
    }

    /** The ring of the four rams: its middle, which is the input slot, and its radius. */
    private static final int RING_X = 88, RING_Y = 65, RING = 30;

    /** One of the four rams, {@code in} cells out of its cylinder; {@code hot} when it bears on the charge. */
    private static void ram(Rig r, int side, int in, boolean hot) {
        int head = RING - 9 - in;                                                       // the head's outer end, from the middle
        int[] rod = {1, 3, 4, 3, 2, 1};
        for (int k = -3; k < 3; k++) radial(r, side, k, head, k + 1, RING - 2, CHROME[rod[k + 3]]);
        for (int k = -6; k < 6; k++) radial(r, side, k, head - 6, k + 1, head, STEEL[k == -6 ? 1 : k < -2 ? 3 : k < 3 ? 4 : k == 5 ? 0 : 2]);
        for (int k = -4; k < 4; k++) radial(r, side, k, head - 8, k + 1, head - 6, hot ? 0xFFF0A040 : STEEL[k < 0 ? 4 : 2]);
        radial(r, side, -8, RING - 5, 8, RING + 1, CAST[1]);                            // the cylinder in the ring
        radial(r, side, -7, RING - 4, 7, RING, CAST[2]);
        radial(r, side, -7, RING - 4, 7, RING - 3, CAST[4]);
    }

    /** Cells of one side of the ring (0 up, 1 right, 2 down, 3 left), by their place across it and their distance from the middle. */
    private static void radial(Rig r, int side, int a0, int d0, int a1, int d1, int colour) {
        switch (side) {
            case 0 -> r.fill(RING_X + a0, RING_Y - d1, RING_X + a1, RING_Y - d0, colour);
            case 1 -> r.fill(RING_X + d0, RING_Y + a0, RING_X + d1, RING_Y + a1, colour);
            case 2 -> r.fill(RING_X + a0, RING_Y + d0, RING_X + a1, RING_Y + d1, colour);
            default -> r.fill(RING_X - d1, RING_Y + a0, RING_X - d0, RING_Y + a1, colour);
        }
    }

    // ---- screw press ------------------------------------------------------------------------------------------------------

    /** The extractor: a screw in a barrel. The flights walk towards the outlet, the juice drips through the screen, the cake leaves. */
    public static void screw(Rig r, Motion m, int stuff) {
        r.cable(m.on, m.turn * 22, 28, 83, 37, 83, 37, 68);
        r.shadow(46, FLOOR, 74);
        r.leg(50, 68, FLOOR, CAST); r.leg(108, 68, FLOOR, CAST);
        r.motor(29, 45, 20, 20, m.angle(3), OCHRE);
        r.barrel(48, 41, 68, 28, OCHRE);
        for (int x : new int[] {48, 113}) r.box(x, 39, 4, 32, CAST);
        r.hole(54, 46, 57, 18, 0xFF17140F);
        r.shaft(53, 112, 55, m.angle(1.2));
        double walk = m.cycle(1.2, 0) * 10;
        for (int k = -1; k < 6; k++) {                                                 // the flights: half in front, half behind the shaft
            double x = 55 + k * 10 + walk;
            if (x < 55 || x > 109) continue;
            double rad = 8 - 2.5 * (x - 54) / 57;
            r.line(x + 2, 55 - rad, x, 55, 1.6, STEEL[3]); r.line(x, 55, x - 2, 55 + rad, 1.6, STEEL[4]);
            r.line(x + 3, 55 - rad, x + 1, 55, 0.8, STEEL[1]);
        }
        if (m.on) for (int k = 0; k < 16; k++) {                                       // the pulp between them, drier to the right
            double t = m.cycle(0.24, k / 16.0), x = 56 + t * 52;
            r.px((int) x, 58 + (k * 7) % 5, Bay.shade(stuff, 1.15 - 0.4 * t));
            r.px((int) x, 48 + (k * 5) % 5, Bay.shade(stuff, 1.0 - 0.3 * t));
        }
        r.fill(54, 46, 111, 47, 0x40FFFFFF);
        r.hopper(MergedSlots.Screw.IN_X, MergedSlots.Screw.IN_Y, 43, 12, OCHRE);
        r.lamp(104, 42, m);
        for (int x = 70; x < 108; x += 3) r.fill(x, 68, x + 1, 71, STEEL[4]);           // the screen under the barrel
        int liquid = 0xFFD9A441;
        if (m.on) for (int k = 0; k < 6; k++) {
            double t = m.cycle(1.1, k * 0.37 % 1);
            r.fill(74 + k * 5, 71 + t * t * 13, 75 + k * 5, 73 + t * t * 13, liquid);
        }
        r.box(66, 82, 46, 10, STEEL); r.hole(68, 82, 42, 7, HOLE_LIT);
        r.fill(69, 85, 110, 89, liquid); r.fill(69, 85, 110, 86, 0xFFF2CC78);
        if (m.on) for (int k = 0; k < 6; k++) { double t = m.cycle(1.1, k * 0.37 % 1); if (t > 0.85) r.fill(72 + k * 5, 85, 77 + k * 5, 86, 0xFFFFE9B0); }
        if (m.on) { int out = (int) Math.round(2 * m.cycle(0.8, 0)); r.fill(117, 51, 118 + out, 60, Bay.shade(stuff, 0.75)); }
        r.tray(MergedSlots.Screw.OUT_X, MergedSlots.Screw.OUT_Y, STEEL);
        r.leg(146, 69, FLOOR, STEEL); r.leg(162, 69, FLOOR, STEEL);
    }

    // ---- furnaces ---------------------------------------------------------------------------------------------------------

    /** The electric furnace, its door slid up: the rods glow with the chamber's temperature and light the brick, the hearth and the floor. */
    public static void oven(Rig r, Motion m, double celsius) {
        double hot = Math.clamp((celsius - 250) / 850, 0, 1);
        int glow = heat(celsius);
        r.cable(m.on, m.turn * 22, 28, 83, 33, 83);
        r.shadow(44, FLOOR + 2, 82);
        r.box(30, 58, 15, 33, SLATE);                                                  // the controller
        r.hole(32, 61, 11, 7, 0xFF1B2A20);
        int bars = (int) Math.round(9 * hot);
        for (int k = 0; k < 9; k++) r.fill(33 + k, 66 - Math.min(4, 1 + k / 2), 34 + k, 67, k < bars ? 0xFFFFA23A : 0xFF33503C);
        r.lamp(33, 73, m); r.fill(38, 72, 42, 76, CAST[1]); r.px(39, 73, CAST[4]);
        for (int y = 80; y < 88; y += 2) r.fill(33, y, 42, y + 1, SLATE[0]);
        r.casting(46, 18, 74, 76, 3, STEEL);                               // the steel shell
        r.box(49, 21, 68, 70, BRICK);
        for (int y = 24; y < 90; y += 5) {
            r.fill(50, y, 116, y + 1, BRICK[1]);
            for (int x = 52 + (y / 5) % 2 * 6; x < 116; x += 12) r.fill(x, y + 1, x + 1, y + 5, BRICK[1]);
        }
        r.hole(56, 27, 54, 60, 0xFF120E0D);
        r.fill(57, 28, 109, 86, 0xFF1E1614);
        if (hot > 0) {                                                                 // the light of the rods on the lining
            r.glow(83, 34, 34, glow, 0.55 * hot); r.glow(83, 80, 34, glow, 0.55 * hot);
        }
        for (int row = 0; row < 2; row++) {                                            // silicon carbide rods in their sockets
            int y = row == 0 ? 32 : 79;
            for (int k = 0; k < 6; k++) {
                int x = 60 + k * 8;
                r.fill(x, y, x + 6, y + 4, Bay.shade(glow, 0.7));
                r.fill(x, y + 1, x + 6, y + 3, glow);
                r.fill(x + 1, y + 1, x + 5, y + 2, Bay.mix(glow, 0xFFF6DC, 0.35 * hot));
                r.fill(x + 6, y + 1, x + 8, y + 3, CERAMIC[1]);
            }
        }
        if (celsius > 420) for (int k = 0; k < 7; k++) {                               // the air shimmers over the hearth
            double t = (m.time * 0.5 + k / 7.0) % 1;
            r.px((int) (62 + k * 7 + Math.sin(t * 9 + k) * 1.6), (int) (66 - t * 26), 0x50FFD9A0);
        }
        r.fill(62, 67, 104, 71, CERAMIC[0]); r.fill(62, 67, 104, 68, Bay.mix(CERAMIC[3], glow, 0.5 * hot)); r.fill(62, 68, 104, 70, Bay.mix(CERAMIC[1], glow, 0.3 * hot));
        r.fill(66, 71, 69, 79, CERAMIC[1]); r.fill(97, 71, 100, 79, CERAMIC[1]);
        r.box(54, 20, 58, 6, STEEL);                                                   // the door in its guide
        r.fill(56, 22, 110, 23, 0xFFE2B53A); for (int x = 57; x < 110; x += 5) r.fill(x, 22, x + 2, 23, 0xFF1C1E20);
        if (hot > 0.15) { r.glow(83, 97, 30, glow, 0.35 * hot); r.glow(122, 60, 14, glow, 0.16 * hot); }
        r.tray(MergedSlots.Oven.OUT_X, MergedSlots.Oven.OUT_Y, STEEL);
        r.leg(148, 70, FLOOR, STEEL); r.leg(164, 70, FLOOR, STEEL);
    }

    /** The induction furnace, from above: the field runs through the copper turns, the melt in the crucible takes their heat. */
    public static void induction(Rig r, Motion m, double celsius, boolean heating) {
        int cx = 85, cy = 67;
        double hot = Math.clamp((celsius - 250) / 1000, 0, 1);
        int glow = heat(celsius);
        r.cable(m.on, m.turn * 22, 28, 83, 57, 83);
        r.casting(56, 41, 58, 53, 4, CERAMIC);
        r.hole(59, 44, 52, 47, 0xFF23272B);
        for (int k = 0; k < 4; k++) {                                                  // the turns: tubes with water in them
            double rad = 23 - k * 3.1;
            double wave = heating ? Math.max(0, Math.cos((m.time * 1.6 - k * 0.25) * TAU)) * Math.max(0.3, m.drive) : 0;
            for (int j = (int) (cy - rad - 1); j <= cy + rad + 1; j++) for (int i = (int) (cx - rad - 1); i <= cx + rad + 1; i++) {
                double d = Math.hypot(i + 0.5 - cx, j + 0.5 - cy) - rad;
                if (Math.abs(d) > 1.25) continue;
                int tone = COPPER[d < -0.5 ? 3 : d > 0.5 ? 1 : lit(Math.atan2(j - cy, i - cx))];
                r.px(i, j, wave > 0 ? Bay.mix(tone, 0xFFF0C0, 0.65 * wave) : tone);
            }
        }
        r.ring(cx, cy, 9.6, 12.4, CERAMIC);
        r.disc(cx, cy, 9.8, Bay.shade(glow, 0.65)); r.disc(cx, cy, 8.4, glow);
        if (celsius > 700) for (int k = 0; k < 3; k++) {                               // the melt is stirred by the field
            double a = m.time * 1.3 + k * TAU / 3;
            for (int s = 0; s < 6; s++) { double b = a + s * 0.22, q = 2 + s; r.px((int) Math.floor(cx + Math.cos(b) * q), (int) Math.floor(cy + Math.sin(b) * q), Bay.mix(glow, 0xFFF6DC, 0.5)); }
        }
        r.glow(cx, cy, 26, glow, 0.5 * hot);
        r.hopper(MergedSlots.Induction.IN_A_X, MergedSlots.Induction.IN_Y, 42, 10, CERAMIC);
        r.hopper(MergedSlots.Induction.IN_B_X, MergedSlots.Induction.IN_Y, 42, 10, CERAMIC);
        for (int iy : new int[] {MergedSlots.Induction.OUT_A_Y, MergedSlots.Induction.OUT_B_Y}) {
            r.box(112, iy + 4, 6, 9, CAST);                                            // the tap, a thread of metal in it at work
            r.fill(113, iy + 7, 118, iy + 10, m.on && hot > 0.3 ? glow : HOLE);
            r.tray(MergedSlots.Induction.OUT_X, iy, STEEL);
        }
        r.lamp(60, 88, m);
    }

    // ---- saw --------------------------------------------------------------------------------------------------------------

    /** The block cutter: the wheel comes down into the block by the synced progress; {@code blade} is its hardness, 0 for none. */
    public static void saw(Rig r, Motion m, int blade, int stuff) {
        int sx = 96, by = 38 + (int) Math.round((m.on ? m.work : 0) * 8);
        double a = m.angle(2.2);
        r.cable(m.on, m.turn * 22, 28, 83, 33, 83, 33, 68, 54, 68);
        r.shadow(34, FLOOR + 2, 108);
        r.box(28, 76, 114, 8, CAST);                                                   // the table with its slots
        for (int x = 34; x < 140; x += 10) r.fill(x, 80, x + 5, 81, CAST[0]);
        r.leg(36, 84, FLOOR + 2, CAST); r.leg(132, 84, FLOOR + 2, CAST);
        r.box(60, 84, 52, 7, STEEL);                                                   // the swarf drawer
        r.column(53, 20, 10, 57, SLATE);                                               // the column with its rack
        for (int y = 36; y < 74; y += 3) r.fill(54, y, 57, y + 1, SLATE[0]);
        r.box(60, by - 4, 36, 8, SLATE);                                               // the arm
        r.motor(58, 18, 28, 13, a, SLATE);
        r.belt(73, 28, 2, 73, by, 2, m.turn * 40);
        if (blade > 0) {
            int[] metal = blade == 8 ? new int[] {0xFF1E5E63, 0xFF3F9BA0, 0xFF66C8CC, 0xFF9DE8EA, 0xFFE4FFFF} : blade == 5 ? CHROME : STEEL;
            r.ring(sx, by, 5, 17.4, metal);
            for (int k = 0; k < 18; k++) r.bar(sx, by, a + k * TAU / 18, 16.5, 19.4, 1.4, 0.3, metal);
            for (int k = 0; k < 3; k++) { double b = a + k * TAU / 3; r.disc(sx + Math.cos(b) * 11, by + Math.sin(b) * 11, 1.8, metal[1]); }
            if (m.drive > 0.4) for (int k = 0; k < 6; k++) r.bar(sx, by, a + k * TAU / 6, 8, 16, 0.4, 0.8, metal);
        }
        r.disc(sx, by, 5.4, CAST[0]); r.ring(sx, by, 1.8, 5, BRASS); r.bar(sx, by, a, 0, 4, 0.6, 0.6, CAST);
        if (m.on && m.work > 0.12) for (int k = 0; k < 9; k++) {                       // sparks off the rim into the drawer
            double t = m.cycle(2.6, k / 9.0), vx = 9 + k % 4 * 4;
            r.px((int) (sx + 12 + vx * t), (int) (by + 15 - 9 * t + 26 * t * t), t < 0.4 ? 0xFFFFF0B0 : t < 0.7 ? 0xFFFBAA36 : Bay.shade(stuff, 0.9));
        }
        r.box(MergedSlots.Cutter.BLADE_X - 4, MergedSlots.Cutter.BLADE_Y - 6, 24, 4, STEEL);   // the blade's peg
        r.fill(MergedSlots.Cutter.BLADE_X + 7, MergedSlots.Cutter.BLADE_Y - 2, MergedSlots.Cutter.BLADE_X + 9, MergedSlots.Cutter.BLADE_Y, CAST[0]);
        r.box(MergedSlots.Cutter.IN_X - 6, 75, 28, 3, STEEL);                            // the vice
        r.lamp(106, 78, m);
        r.tray(MergedSlots.Cutter.OUT_X, MergedSlots.Cutter.OUT_Y, STEEL);
        r.leg(148, 78, FLOOR + 2, STEEL); r.leg(164, 78, FLOOR + 2, STEEL);
    }

    // ---- metal former -----------------------------------------------------------------------------------------------------

    /** The metal formers' bench with the tool of its mode; {@code advanced} machines are the slate ones with two pairs of guides. */
    public static void former(Rig r, Motion m, String mode, boolean advanced, int stuff) {
        int[] paint = advanced ? SLATE : GREEN;
        int hot = Bay.mix(stuff, 0xE86A22, 0.55);
        r.cable(m.on, m.turn * 22, 28, 83, 110, 83);
        r.shadow(30, FLOOR + 2, 140);
        r.box(28, 71, 36, 8, paint); r.box(96, 71, 74, 8, paint);
        r.leg(34, 79, FLOOR + 2, CAST); r.leg(160, 79, FLOOR + 2, CAST);
        for (int x = 32; x < 62; x += 7) { r.disc(x, 71, 2, STEEL[0]); r.px(x - 1, 70, STEEL[4]); }        // the roller tables
        for (int x = 102; x < 146; x += 7) { r.disc(x, 71, 2, STEEL[0]); r.px(x - 1, 70, STEEL[4]); }
        r.motor(108, 79, 30, 12, m.angle(3), paint);
        r.lamp(98, 74, m);
        switch (mode) {
            case "CUTTING" -> {
                double p = m.on ? m.work : 0, travel = p < 0.8 ? p / 0.8 : 1 - (p - 0.8) / 0.2;
                int edge = (int) Math.round(34 + travel * 25);
                r.fill(53, 62, 118, 66, Bay.shade(stuff, 0.6)); r.fill(53, 62, 118, 64, stuff); r.fill(53, 62, 118, 63, Bay.shade(stuff, 1.3));
                r.box(62, 66, 36, 13, CAST);
                r.column(57, 24, 7, 43, CHROME); r.column(96, 24, 7, 43, CHROME);
                r.box(78, 26, 5, edge - 30, CHROME);
                r.box(56, edge - 11, 48, 6, paint);
                r.poly(STEEL[0], 65, edge - 6, 95, edge - 6, 95, edge - 1, 65, edge + 3);
                r.poly(STEEL[3], 66, edge - 5, 94, edge - 5, 94, edge - 2, 66, edge + 2);
                r.line(66, edge + 1.5, 94, edge - 2.5, 0.8, 0xFFFFFFFF);
                r.casting(54, 17, 52, 9, 3, paint);
                if (m.on && travel > 0.95) for (int k = 0; k < 4; k++) r.px(70 + k * 6, 61 - k % 2, 0xFFFFF0B0);
                r.dial(80, 21, 3, m.drive, 0.9);
            }
            case "EXTRUDING" -> {
                double push = m.on ? m.work : 0;
                int ram = (int) Math.round(58 + push * 12);
                r.box(52, 48, 34, 24, paint); r.box(62, 71, 36, 8, CAST);
                r.hole(57, 54, 25, 12, 0xFF1A1210);
                r.fill(48, 57, ram, 63, CHROME[0]); r.fill(48, 58, ram, 60, CHROME[4]); r.fill(48, 60, ram, 62, CHROME[2]);
                r.box(ram, 54, 5, 12, STEEL);
                if (m.on && ram + 5 < 82) { r.fill(ram + 5, 55, 82, 65, hot); r.fill(ram + 5, 55, 82, 57, Bay.shade(hot, 1.3)); r.glow(78, 60, 12, 0xE86A22, 0.3); }
                r.box(82, 42, 11, 34, CAST); r.disc(88, 60, 4, STEEL[1]); r.disc(88, 60, 2, HOLE);
                int wire = 93 + (int) Math.round(push * 25);
                if (wire > 93) for (int x = 93; x < wire; x++) r.fill(x, 59, x + 1, 61, Bay.mix(hot, Bay.shade(stuff, 1.1), (x - 93) / 20.0));
                r.barrel(30, 32, 34, 12, STEEL); r.pipe(COPPER, 46, 44, 46, 55);        // the cylinder over the infeed
                r.dial(68, 38, 4, push, 0.85); r.box(63, 44, 11, 5, CAST);
            }
            default -> {
                double a = m.angle(0.9);
                r.fill(53, 57, 72, 64, Bay.shade(stuff, 0.6)); r.fill(53, 57, 72, 62, stuff); r.fill(53, 57, 72, 58, Bay.shade(stuff, 1.3));
                r.fill(84, 59, 118, 62, Bay.shade(stuff, 0.6)); r.fill(84, 59, 118, 61, Bay.shade(stuff, 1.15));
                r.column(61, 24, 8, 70, paint); r.column(91, 24, 8, 70, paint);
                for (int side = -1; side <= 1; side += 2) {
                    double y = 60.5 + side * 11, b = side * -a;
                    r.disc(80, y, 10.4, CAST[0]); r.ring(80, y, 7.5, 10, CHROME); r.ring(80, y, 3, 7.5, STEEL);
                    for (int k = 0; k < 6; k++) r.disc(80 + Math.cos(b + k * TAU / 6) * 5.4, y + Math.sin(b + k * TAU / 6) * 5.4, 1, CAST[0]);
                    r.disc(80, y, 3, CAST[0]); r.disc(79.7, y - 0.3, 1.8, BRASS[3]);
                }
                r.casting(58, 17, 44, 9, 3, paint);
                r.column(76, 24, 8, 16, CHROME);                                       // the screw that sets the gap
                for (int y = 27; y < 39; y += 2) r.fill(77, y, 83, y + 1, STEEL[1]);
                r.dial(66, 21, 3, m.drive, 0.9);
                if (m.on) for (int k = 0; k < 5; k++) r.fill(53 + (m.cycle(0.9, 0) * 7 + k * 7) % 18, 58, 54 + (m.cycle(0.9, 0) * 7 + k * 7) % 18, 59, 0x50FFFFFF);
            }
        }
        r.tray(MergedSlots.Former.OUT_X, MergedSlots.Former.OUT_Y, STEEL);
    }

    // ---- shredder ---------------------------------------------------------------------------------------------------------

    /** The recycler: two shafts of hooked discs pull everything down; the bin fills to the share of the next scrap. */
    public static void shredder(Rig r, Motion m, double bin) {
        double a = m.angle(0.8);
        r.cable(m.on, m.turn * 22, 28, 83, 38, 83, 38, 70);
        r.shadow(48, FLOOR + 2, 68);
        r.motor(28, 47, 22, 20, m.angle(3), RUST);
        r.casting(49, 40, 66, 33, 3, RUST);
        r.hole(54, 44, 56, 25, HOLE);
        int[] junk = {0xFF8C9AA2, 0xFFB56A38, 0xFF5E8A5A, 0xFFB9A46A, 0xFF7E5A7C};
        if (m.on) for (int k = 0; k < 8; k++) { double t = m.cycle(0.8, k / 8.0); r.fill(74 + (k * 5) % 15, 44 + t * 10, 77 + (k * 5) % 15, 46 + t * 10, junk[k % 5]); }
        for (int side = -1; side <= 1; side += 2) {
            double x = 82 + side * 12.5, b = -side * a;
            for (int k = 0; k < 7; k++) {                                              // the hooks, hungry to the middle
                double c = b + k * TAU / 7;
                r.poly(STEEL[lit(c)], x + Math.cos(c) * 6, 56.5 + Math.sin(c) * 6, x + Math.cos(c - side * 0.35) * 11.5, 56.5 + Math.sin(c - side * 0.35) * 11.5,
                    x + Math.cos(c + side * 0.5) * 7, 56.5 + Math.sin(c + side * 0.5) * 7);
            }
            r.disc(x, 56.5, 8, STEEL[0]); r.ring(x, 56.5, 3.4, 7.6, STEEL);
            r.gear(x, 56.5, 4.2, 8, b, CAST);
        }
        r.hopper(MergedSlots.Shredder.IN_X, MergedSlots.Shredder.IN_Y, 42, 18, RUST);
        r.lamp(107, 41, m); r.bolt(51, 69, RUST); r.bolt(111, 69, RUST);
        r.fill(56, 73, 108, 76, CAST[0]); r.fill(57, 73, 107, 75, CAST[1]);              // the throat over the bin
        r.box(52, 77, 60, 17, STEEL); r.hole(55, 77, 54, 15, HOLE_LIT);
        int h = (int) Math.round(12 * Math.clamp(bin, 0, 1));
        for (int x = 56; x < 109; x++) {
            int bump = (x * 7919 >> 3) % 3, top = 92 - h - (h > 0 ? bump : 0);
            for (int y = Math.max(78, top); y < 92; y++) r.px(x, y, h == 0 ? HOLE_LIT : Bay.shade(junk[(x * 31 + y * 17 >> 2) % 5], y == top ? 1.0 : 0.62));
        }
        if (m.on) for (int k = 0; k < 9; k++) { double t = m.cycle(1.7, k / 9.0); r.px(70 + (k * 11) % 25, (int) (72 + t * t * (18 - h)), junk[k % 5]); }
        r.tray(MergedSlots.Shredder.OUT_X, MergedSlots.Shredder.OUT_Y, STEEL);
    }

    // ---- washer -----------------------------------------------------------------------------------------------------------

    /** The ore washer: water from the tank through the drum; ore and mud part in the pond under it. */
    public static void washer(Rig r, Motion m, double tank, int stuff) {
        int dx = 86, dy = 57;
        double a = m.angle(0.45);
        boolean flow = m.on && tank > 0;
        r.cable(m.on, m.turn * 22, 28, 83, 50, 83);
        r.shadow(46, FLOOR + 2, 68);
        r.gauge(34, 22, 9, 66, tank, WATER);
        if (tank > 0) for (int k = 0; k < 3; k++) r.px(35 + k * 3, (int) (87 - (m.time * 0.4 + k * 0.4) % 1 * 60 * tank), 0x70FFFFFF);
        r.sight(flow ? WATER_LIGHT : 0, m.turn * 26, 28, 27, 31, 27);
        r.sight(flow ? WATER_LIGHT : 0, m.turn * 26, 46, 50, 62, 50);
        r.motor(46, 76, 16, 14, m.angle(3), BLUE);
        r.casting(60, 40, 52, 35, 5, BLUE);
        r.ring(dx, dy, 13.5, 16.4, CHROME);
        r.disc(dx, dy, 13.5, 0xFF101A22);
        for (int j = 0; j < 27; j++) for (int i = 0; i < 27; i++) {                     // the water in the drum, dragged up on one side
            double x = i - 13, y = j - 13;
            if (x * x + y * y > 13 * 13 || tank <= 0) continue;
            double level = 2 - x * 0.30 * m.drive + 0.9 * Math.sin(x * 0.8 + m.time * 8) * m.drive;
            if (y > level) r.px(dx - 13 + i, dy - 13 + j, y < level + 1.4 ? 0xFFB6D9EE : Bay.mix(WATER, stuff, m.on ? 0.25 : 0));
        }
        for (int k = 0; k < 6; k++) r.bar(dx, dy, a + k * TAU / 6, 8, 13, 0.8, 1.2, STEEL);
        if (m.on) for (int k = 0; k < 8; k++) { double b = a * 1.0 + k * TAU / 8 + 0.3, q = 9.5 + k % 3; if (Math.sin(b) > -0.4) r.fill(dx + Math.cos(b) * q, dy + Math.sin(b) * q, dx + 2 + Math.cos(b) * q, dy + 2 + Math.sin(b) * q, Bay.shade(stuff, 0.8 + 0.2 * (k % 3))); }
        r.disc(dx, dy, 3, CAST[0]); r.disc(dx - 0.4, dy - 0.4, 1.8, BRASS[3]);
        r.line(77, 52, 82, 47, 1, 0x50FFFFFF);
        r.hopper(MergedSlots.Washer.IN_X, MergedSlots.Washer.IN_Y, 42, 12, BLUE);
        r.lamp(104, 45, m);
        r.box(62, 77, 50, 17, STEEL); r.hole(64, 78, 46, 14, HOLE_LIT);                  // the pond
        if (tank > 0 || m.on) {
            r.fill(65, 81, 110, 92, WATER); r.fill(65, 81, 110, 82, 0xFF9CC8E4); r.fill(65, 88, 110, 92, 0xFF6B5236); r.fill(65, 88, 110, 89, 0xFF8C6E4A);
            if (m.on) for (int k = 0; k < 10; k++) { double t = m.cycle(0.5, k / 10.0); r.px(68 + (k * 13) % 38, (int) (82 + t * 6), Bay.shade(stuff, 1.1)); }
        }
        if (flow) for (int k = 0; k < 3; k++) r.fill(84 + k * 2, 73, 85 + k * 2, 82, k == 1 ? 0xFFB6D9EE : WATER_LIGHT);
        r.rack(MergedSlots.Washer.OUT_X, MergedSlots.Washer.OUT_TOP_Y, 3, MergedSlots.Washer.OUT_STEP, STEEL);
        r.leg(148, 82, FLOOR + 2, STEEL); r.leg(164, 82, FLOOR + 2, STEEL);
    }

    // ---- centrifuge -------------------------------------------------------------------------------------------------------

    /**
     * The thermal centrifuge, its lid open: six buckets hang on their trunnions and lie flat as the synced speed grows; the
     * heater round them glows with the synced heat.
     */
    public static void centrifuge(Rig r, Motion m, double speed, double celsius) {
        int cx = 80, cy = 66;
        double hot = Math.clamp((celsius - 250) / 1000, 0, 1), a = m.angle(1.5);
        int glow = heat(celsius);
        r.cable(m.on, m.turn * 22, 28, 83, 50, 83);
        r.shadow(48, FLOOR + 2, 64);
        for (int x : new int[] {52, 102}) { r.fill(x, 88, x + 7, 94, RUBBER[0]); r.fill(x + 1, 89, x + 6, 90, RUBBER[3]); }   // rubber feet
        r.casting(48, 38, 64, 52, 6, CREAM);
        r.disc(cx, cy, 25, CREAM[1]); r.ring(cx, cy, 23.5, 25.4, STEEL);
        r.disc(cx, cy, 23.5, 0xFF15110F);
        for (int k = 0; k < 28; k++) {                                                 // the heater, turn by turn
            double b = k * TAU / 28;
            r.bar(cx, cy, b, 20.4, 23.2, 1.7, 1.9, new int[] {glow, Bay.shade(glow, 0.72), glow, glow, Bay.mix(glow, 0xFFF6DC, 0.4 * hot)});
        }
        r.disc(cx, cy, 19.6, 0xFF14171A); r.disc(cx, cy, 17, 0xFF1C2024);
        r.glow(cx, cy, 24, glow, 0.35 * hot);
        double out = Math.clamp(speed * 1.6, 0, 1);
        if (speed > 0.55) r.ring(cx, cy, 14, 18, new int[] {0x30DDE6EA, 0x30DDE6EA, 0x30DDE6EA, 0x30DDE6EA, 0x50FFFFFF});
        for (int k = 0; k < 6; k++) {
            double b = a + k * TAU / 6, px = cx + Math.cos(b) * 9.5, py = cy + Math.sin(b) * 9.5;
            r.bar(cx, cy, b, 2, 9.5, 1.3, 1.1, STEEL);
            // hanging buckets are short from above, flying ones long
            double len = 3 + 5 * out;
            r.bar(px, py, b, 0, len, 2.7, 2.7, CHROME);
            r.bar(px, py, b, len - 1.2, len, 2.7, 2.7, new int[] {glow, OCHRE[1], OCHRE[2], OCHRE[3], OCHRE[4]});
            r.disc(px, py, 1.1, CAST[0]);
        }
        r.disc(cx, cy, 4.4, CAST[0]); r.ring(cx, cy, 1.4, 4, BRASS); r.bar(cx, cy, a, 0, 3.4, 0.5, 0.5, CAST);
        r.hopper(MergedSlots.Centrifuge.IN_X, MergedSlots.Centrifuge.IN_Y, 41, 12, CREAM);
        r.dial(56, 46, 4, speed, 0.92); r.lamp(103, 45, m);
        r.box(100, 82, 9, 5, SLATE); for (int k = 0; k < 6; k++) r.fill(101 + k, 84, 102 + k, 86, k < Math.round(6 * hot) ? 0xFFFFA23A : 0xFF20262B);
        r.rack(MergedSlots.Centrifuge.OUT_X, MergedSlots.Centrifuge.OUT_TOP_Y, 3, MergedSlots.Centrifuge.OUT_STEP, STEEL);
        r.leg(148, 82, FLOOR + 2, STEEL); r.leg(164, 82, FLOOR + 2, STEEL);
    }

    // ---- canner -----------------------------------------------------------------------------------------------------------

    /**
     * The canning machine: a filling head over the turning table of its block (0.1.11.460; it was a carriage), a tank at each end. The
     * can under the head is the slot itself; when it is full the table turns on by one place. Mode 0 cans food, 1 empties a cell into the right
     * tank, 2 fills one from the left tank, 3 mixes. The fluids in the tanks are textures, drawn over it by the window.
     */
    public static void cannery(Rig r, Motion m, int mode, int stuff, boolean left, boolean right) {
        boolean fromLeft = mode == 2 || mode == 3, toRight = mode == 1 || mode == 3;
        double run = m.turn * 26;
        r.shadow(54, FLOOR + 1, 74);
        for (int x : new int[] {34, 152}) {                                            // the two tanks
            r.box(x - 2, 17, 16, 77, STEEL); r.hole(x, 20, 12, 70, HOLE_LIT);
            r.fill(x - 2, 54, x, 56, STEEL[0]); r.fill(x + 12, 54, x + 14, 56, STEEL[0]);
        }
        int in = m.on && fromLeft && left ? WATER_LIGHT : 0, out = m.on && toRight ? WATER_LIGHT : 0;
        r.sight(in, run, 48, 25, 62, 25, 62, 43, 70, 43);
        r.sight(out, run, 104, 43, 150, 43);
        r.column(64, 38, 6, 42, SLATE);                                                // the stand of the filler
        table(r, m, mode == 0 ? stuff : STEEL[3]);
        r.casting(66, 36, 42, 13, 3, CERAMIC);
        r.dial(74, 42, 3, m.drive, 2); r.lamp(99, 41, m);
        double dip = m.on ? Math.sin(Math.PI * Math.clamp(m.work * 1.25, 0, 1)) * 3 : 0;  // the nozzle goes down into the can
        int tip = 51 + (int) Math.round(dip);
        r.column(85, 48, 6, tip - 48, CHROME); r.fill(86, tip, 90, tip + 1, STEEL[0]);
        if (m.on && m.work > 0.15 && m.work < 0.85) for (int k = 0; k < 4; k++) {
            double t = m.cycle(3, k / 4.0);
            r.fill(87, tip + t * 4, 89, tip + 2 + t * 4, mode == 0 ? Bay.shade(stuff, 0.8 + 0.1 * k) : WATER_LIGHT);
        }
        if (mode == 1 || mode == 2) { r.box(77, 22, 22, 16, CERAMIC); r.fill(80, 29, 96, 31, CERAMIC[1]); }   // the hopper is shut in the cell modes
        else r.box(75, 15, 26, 24, CERAMIC);
    }

    /** The turning table, seen a little from above, with four places for cans. */
    private static void table(Rig r, Motion m, int label) {
        int cx = 88, cy = 80, wide = 32, deep = 6;
        r.box(78, 84, 20, 8, CAST); r.box(66, 90, 44, 4, CAST);
        for (int y = -deep; y <= deep; y++) {
            double w = wide * Math.sqrt(1 - y * y / (deep * (deep + 1.0)));
            r.fill(cx - w, cy + y, cx + w, cy + y + 1, STEEL[y < -3 ? 2 : y < 3 ? 3 : 4]);
        }
        for (int x = -wide; x < wide; x++) {
            double y = deep * Math.sqrt(1 - x * x / (double) (wide * wide));
            r.fill(cx + x, cy + y, cx + x + 1, cy + y + 4, CAST[x < -10 ? 3 : x < 12 ? 4 : 2]);
        }
        double turned = m.on ? Math.clamp((m.work - 0.86) / 0.14, 0, 1) * TAU / 4 : 0;
        for (boolean front : new boolean[] {false, true}) for (int k = 0; k < 4; k++) {
            double a = turned + k * TAU / 4, near = Math.cos(a), across = Math.sin(a);
            if (near > 0.1 != front || Math.abs(across) < 0.35) continue;                 // the place under the head is the slot, the one behind it is hidden
            can(r, (int) Math.round(cx + across * 23), cy + 2 + (int) Math.round(near * 4), 1.05 + 0.12 * near, label, 0.92 + 0.08 * near);
        }
    }

    /** A can on the table, {@code size} times the usual and {@code light} times as bright. */
    private static void can(Rig r, int x, int base, double size, int label, double light) {
        int w = (int) Math.round(6 * size), h = (int) Math.round(13 * size);
        for (int i = -w; i < w; i++) {
            double v = (i + w + 0.5) / (2.0 * w);
            r.fill(x + i, base - h, x + i + 1, base, Bay.shade(STEEL[v < 0.1 ? 1 : v < 0.3 ? 3 : v < 0.5 ? 4 : v < 0.75 ? 3 : 2], light));
            r.fill(x + i, base - h * 0.7, x + i + 1, base - h * 0.3, Bay.shade(label, light * (v < 0.3 ? 1.1 : v < 0.6 ? 1.2 : 0.85)));
        }
        r.fill(x - w, base - h, x + w, base - h + 1, Bay.shade(0xFFF4F7F8, light)); r.fill(x - w, base - 1, x + w, base, Bay.shade(STEEL[1], light));
    }
}
