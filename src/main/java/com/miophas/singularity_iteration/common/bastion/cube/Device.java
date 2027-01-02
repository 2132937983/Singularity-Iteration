// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import static com.miophas.singularity_iteration.common.bastion.cube.Cell.*;

/** 0.1.11.488 (BASTION IV): the sides of the blocks that do something, where these sides are not a piece of a larger surface. */
final class Device {
    private Device() { }

    private static final Paint[] WHITE = {Paint.LIP, Paint.EDGE, Paint.FALL, Paint.FOOT}, DARK = {Paint.D_LIP, Paint.D_EDGE, Paint.D_FALL, Paint.D_FOOT};

    static void face(Pen pen, int cell, int side, Skin skin) {
        switch (what(cell)) {
            case BAY -> stand(pen);
            case DRIVE -> { if (Cell.face(cell) == side) head(pen); else back(pen); }
            case CORE -> core(pen, cell, side);
            default -> { }
        }
    }

    private static void frame(Pen pen, float in, Paint sheet, Paint[] edge) {
        pen.rim(0, 0, 16, 16, 1, 0, edge);
        pen.flat(1, 1, 15, in, 0, sheet); pen.flat(1, 16 - in, 15, 15, 0, sheet);
        pen.flat(1, in, in, 16 - in, 0, sheet); pen.flat(16 - in, in, 15, 16 - in, 0, sheet);
    }

    /** Where a suit stands: a dark plate for two boots, and a well in each corner, full of units. */
    private static void stand(Pen pen) {
        frame(pen, 1, Paint.WHITE, WHITE);
        pen.pit(1, 1, 15, 15, 0, .5F, Paint.PIT, .8F);
        pen.flat(1, 1, 15, 15, .5F, Paint.DARK);
        for (int i = 0; i < 2; i++) {      // heel to the south, as one who looks to the front of the bay stands in it
            float u = i == 0 ? 4.75F : 8.25F;
            pen.flat(u, 4.5F, u + 3, 11.5F, .49F, Paint.D_PIT);
            pen.flat(u + .5F, 5, u + 2.5F, 7, .48F, Paint.D_LIP);
            pen.flat(u + .5F, 8, u + 2.5F, 11, .48F, Paint.D_LIP);
        }
        for (int i = 0; i < 4; i++) { float u = (i & 1) == 0 ? 1.15F : 11.6F, v = i < 2 ? 1.15F : 11.6F; pen.shade(.3F).flat(u, v, u + 3.25F, v + 3.25F, .47F, Paint.D_PIT); pen.shade(1); }
    }

    /** A linear motor seen from its front: three teeth and the gaps the field works in. */
    private static void head(Pen pen) {
        frame(pen, 3, Paint.DARK, DARK);
        pen.pit(3, 3, 13, 13, 0, 2, Paint.D_PIT, .6F);
        pen.flat(3, 3, 13, 13, 2, Paint.D_PIT);
        for (int i = 0; i < 3; i++) { pen.lump(4, 4 + i * 3, 12, 6 + i * 3, .5F, 2, Paint.STEEL, Paint.STEEL_DARK); }
    }

    private static void back(Pen pen) {
        frame(pen, 3, Paint.DARK, DARK);
        pen.pit(3, 3, 13, 13, 0, 1, Paint.D_FALL, .7F);
        pen.flat(3, 3, 13, 13, 1, Paint.DARK);
        for (int i = 0; i < 4; i++) pen.flat(5, 5 + i * 2, 11, 5.75F + i * 2, .99F, Paint.D_PIT);
    }

    /** Its sides: three windings of copper between poles of iron, one behind the other along the way the plates go. */
    static void coils(Pen pen, int cell, int side, boolean along) {
        frame(pen, 2.5F, Paint.DARK, DARK);
        pen.pit(2.5F, 2.5F, 13.5F, 13.5F, 0, 3, Paint.D_FALL, .5F);
        pen.flat(2.5F, 2.5F, 13.5F, 13.5F, 3, Paint.D_PIT);
        for (int i = 0; i < 4; i++) bar(pen, along, 2.75F + i * 3.2F, 3.65F + i * 3.2F, 3.5F, 12.5F, 1, Paint.STEEL, Paint.STEEL_DARK);
        for (int i = 0; i < 3; i++) {
            float a = 3.9F + i * 3.2F;
            bar(pen, along, a, a + 1.8F, 4, 12, 1.75F, Paint.COPPER, Paint.COPPER_DARK);
            for (int k = 0; k < 4; k++) bar(pen, along, a, a + 1.8F, 4.75F + k * 2, 5.25F + k * 2, 1.7F, Paint.COPPER_DARK, Paint.COPPER_DARK);
        }
    }

    private static void bar(Pen pen, boolean along, float l0, float l1, float w0, float w1, float d, Paint face, Paint rim) {
        if (along) pen.lump(l0, w0, l1, w1, d, 3, face, rim); else pen.lump(w0, l0, w1, l1, d, 3, face, rim);
    }

    /** The front of a rack that is shut: one flap comes down, one goes up. The seams are as fine as those of the wall it stands in. */
    static void shutter(Pen pen, int cell, int left, int right) {
        float l = -left * 16, r = (right + 1) * 16;
        if (gap(cell) >= MOVES) { cavity(pen, l, r); return; }
        pen.shade(.8F).flat(0, 0, 16, 16, 1, Paint.SEAM);
        pen.shade(1);
        for (int k = 0; k < 2; k++) { pen.wallV(k * 16, 0, 16, 0, 1, k == 0, Paint.SEAM, .8F); pen.wallU(k * 16, 0, 16, 0, 1, k == 0, Paint.SEAM, .8F); }
        flap(pen, left, right, 0);
        flap(pen, left, right, 1);
    }

    /** One of its flaps, 0 the lower. */
    static void flap(Pen pen, int left, int right, int i) {
        float a = -left * 16 + .25F, b = (right + 1) * 16 - .25F, c = i * 8 + .25F, d = c + 7.5F, m = (a + b) / 2, w = Math.min(4, (b - a) / 5);
        pen.sheet(left * 16, 8 * i).rim(a, c, b, d, .5F, 0, WHITE);
        pen.flat(a + .5F, c + .5F, b - .5F, d - .5F, 0, Paint.WHITE);
        pen.sheet(0, 0);
        if (i == 0) { pen.flat(m - w, 6.5F, m + w, 7, -.01F, Paint.D_PIT); pen.flat(m - w, 6.25F, m + w, 6.5F, -.01F, Paint.LIP); }      // where a finger would go
    }

    /** What is behind it: a dark trough with the forks that things lie on, units in its floor, light from above. */
    private static void cavity(Pen pen, float l, float r) {
        float a = l + 1, b = r - 1, c = 1, d = 15, deep = Rack.DEEP;
        pen.flat(l, 0, r, c, 0, Paint.DARK); pen.flat(l, d, r, 16, 0, Paint.DARK); pen.flat(l, c, a, d, 0, Paint.DARK); pen.flat(b, c, r, d, 0, Paint.DARK);
        pen.own(.5F, .5F).pit(a, c, b, d, 0, deep, Paint.DARK, 1);
        pen.own(.34F, .8F).flat(a, c, b, d, deep, Paint.STEELS);
        pen.own(.3F, .7F);
        for (float y : new float[]{4, 9}) pen.flat(a, y, b, y + .5F, deep - .01F, Paint.DARK);
        for (float x = -Math.floorMod((int) -l, 16) + 8; x < r; x += 16) if (x > l) pen.lump(x - .5F, 2, x + .5F, 13.5F, deep - .75F, deep, Paint.STEEL, Paint.STEEL_DARK);      // uprights
        pen.own(0, 0).what(Face.LIT).flat(a + 1, d - 1, b - 1, d - .5F, deep - .02F, Paint.LIGHT);
        pen.what(Face.PLAIN);
    }

    // ------------------------------------------------------------------ the Armory
    private static void core(Pen pen, int cell, int side) {
        int f = Cell.face(cell);
        if (side == UP) { if (gap(cell) >= MOVES) shaft(pen); else lid(pen); return; }
        if (side == DOWN) { frame(pen, 3, Paint.DARK, DARK); pen.flat(3, 3, 13, 13, 0, Paint.DARK); return; }
        if (side == f) { window(pen); return; }
        if (side == (f ^ 1)) { port(pen); return; }
        flank(pen);
    }

    /** Two halves of a hatch, its hinges outside. */
    private static void lid(Pen pen) {
        frame(pen, 1.5F, Paint.WHITE, WHITE);
        pen.pit(1.5F, 1.5F, 14.5F, 14.5F, 0, 1, Paint.PIT, .7F);
        pen.flat(1.5F, 1.5F, 14.5F, 14.5F, 1, Paint.SEAM);
        for (int i = 0; i < 2; i++) {
            float a = i == 0 ? 2 : 8.25F, b = a + 5.75F;
            pen.lump(a, 2, b, 14, .25F, 1, Paint.WHITE, Paint.FALL);
            pen.rim(a, 2, b, 14, .5F, .24F, WHITE);
            float k = i == 0 ? a + 3.75F : a;      // the lock in the middle: dark, half on each leaf
            pen.flat(k, 6, k + 2, 10, .23F, Paint.DARK);
            pen.flat(i == 0 ? a + 1.25F : b - 1.75F, 3.5F, i == 0 ? a + 1.75F : b - 1.25F, 12.5F, .23F, Paint.PIT);
        }
        pen.lump(7, 7, 9, 9, -.25F, .25F, Paint.STEEL, Paint.STEEL_DARK);
    }

    /** Under the roof: a shaft with rails in its corners, lit from its own rim. */
    private static void shaft(Pen pen) {
        frame(pen, 2, Paint.WHITE, WHITE);
        pen.own(.3F, .3F).pit(2, 2, 14, 14, 0, 12, Paint.DARK, 1);
        pen.own(.2F, .2F).flat(2, 2, 14, 14, 12, Paint.D_WEB);
        for (int i = 0; i < 4; i++) { float u = (i & 1) == 0 ? 2 : 13, v = i < 2 ? 2 : 13; pen.own(.5F, .5F).lump(u, v, u + 1, v + 1, .5F, 12, Paint.STEEL, Paint.STEEL_DARK); }
        pen.own(0, 0).what(Face.LIT).flat(2, 13.5F, 14, 14, 1, Paint.LIGHT);
        pen.what(Face.PLAIN);
    }

    /** Six cells behind a window, one for each suit. */
    private static void window(Pen pen) {
        frame(pen, 1.5F, Paint.WHITE, WHITE);
        pen.flat(1.5F, 1.5F, 14.5F, 4, 0, Paint.WHITE); pen.flat(1.5F, 13, 14.5F, 14.5F, 0, Paint.WHITE);
        pen.flat(1.5F, 4, 2, 13, 0, Paint.WHITE); pen.flat(14, 4, 14.5F, 13, 0, Paint.WHITE);
        pen.pit(2, 4, 14, 13, 0, 3, Paint.D_FALL, .5F);
        pen.flat(2, 4, 14, 13, 3, Paint.D_PIT);
        pen.rim(2, 4, 14, 13, .5F, -.01F, new Paint[]{Paint.D_FALL, Paint.D_FALL, Paint.D_EDGE, Paint.D_EDGE});
        for (int i = 0; i < 6; i++) {
            float u = 2.9F + i * 1.75F;
            pen.lump(u, 5, u + 1.45F, 12, 1.25F, 3, Paint.STEEL, Paint.STEEL_DARK);
            pen.flat(u + .35F, 6.25F, u + 1.1F, 10, 1.2F, Paint.D_PIT);
            pen.flat(u, 11.25F, u + 1.45F, 12, 1.2F, Paint.LIP);
        }
        pen.pit(4, 2, 12, 3, 0, .75F, Paint.PIT, .7F); pen.flat(4, 2, 12, 3, .75F, Paint.D_PIT);
    }

    /** Where the power comes in. */
    private static void port(Pen pen) {
        frame(pen, 2, Paint.WHITE, WHITE);
        pen.flat(2, 2, 14, 5, 0, Paint.WHITE); pen.flat(2, 11, 14, 14, 0, Paint.WHITE); pen.flat(2, 5, 5, 11, 0, Paint.WHITE); pen.flat(11, 5, 14, 11, 0, Paint.WHITE);
        pen.pit(5, 5, 11, 11, 0, 2, Paint.D_FALL, .6F); pen.flat(5, 5, 11, 11, 2, Paint.D_PIT);
        pen.lump(6.5F, 6.5F, 9.5F, 9.5F, .5F, 2, Paint.COPPER, Paint.COPPER_DARK);
    }

    private static void flank(Pen pen) {
        frame(pen, 2, Paint.WHITE, WHITE);
        pen.pit(2, 2, 14, 14, 0, 1, Paint.FALL, .8F);
        pen.flat(2, 2, 14, 14, 1, Paint.SEAM);
        pen.lump(2.5F, 2.5F, 13.5F, 13.5F, .5F, 1, Paint.WHITE, Paint.FALL);
        pen.rim(2.5F, 2.5F, 13.5F, 13.5F, .5F, .49F, WHITE);
        for (int i = 0; i < 3; i++) { pen.pit(5, 5.5F + i * 2, 11, 6.5F + i * 2, .5F, 1.25F, Paint.PIT, .6F); pen.flat(5, 5.5F + i * 2, 11, 6.5F + i * 2, .48F, Paint.D_PIT); }
    }
}
