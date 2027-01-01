// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.rig;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.screen.VanillaFrame;
import com.miophas.singularity_iteration.common.client.suit.PixelCanvas;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the machine room behind a machine's picture. Where the picture used to stand on the grey of the
 * panel, it now stands in a room of its age: a brick forge, an enamelled switch room, a clean production cell, a concrete
 * power hall, a vacuum chamber, a lensed void. The rooms carry no information but one: they are lit while the machine works.
 *
 * <p>One cell is one GUI pixel. A room is painted once for its size and light and then copied; the slots, the texts and the
 * machine stay where they were.
 */
public final class Bay {
    private Bay() { }

    /** The ages of the mod's technology, in the order a player meets them. */
    public enum Era {
        /** Hand-fed machines: fired brick, a riveted beam, chequer plate. */
        FORGE,
        /** Wired machines: enamel paint over a green dado, a copper busbar on porcelain. */
        ELECTRIC,
        /** Machines that run a line by themselves: slate panels, a light strip, a safety line. */
        AUTOMATION,
        /** Steam, engines, turbines, sun: board-marked concrete and a crane rail. */
        PLANT,
        /** Under the sky: hills, grass, clouds; what lives on wind and water. */
        FIELD,
        /** Molecules and quanta: the inside of a vacuum vessel. */
        VACUUM,
        /** What bends space: darkness with the stars drawn round it. */
        HORIZON
    }

    private static final int LIGHTS = 6;
    private static final int KEPT = 48;
    private static final Map<Long, int[]> ROOMS = ClientState.perReload(new LinkedHashMap<Long, int[]>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, int[]> eldest) { return size() > KEPT; }
    });

    /** The room as cells, {@code light} 0 (standing) .. 1 (working). Do not change the array. */
    public static int[] room(Era era, int w, int h, double light) {
        int step = (int) Math.round(LIGHTS * Math.clamp(light, 0, 1));
        long key = (long) era.ordinal() << 48 | (long) step << 40 | (long) w << 20 | h;
        return ROOMS.computeIfAbsent(key, k -> paint(era, w, h, step / (double) LIGHTS));
    }

    /** A canvas at (x, y) that already holds the room; the machine is drawn into it. */
    public static PixelCanvas canvas(Era era, int x, int y, int w, int h, double light) {
        return new PixelCanvas(x, y, w, h, 0, 0, 1F, 0xFF4A4A4A).flat().over(room(era, w, h, light));
    }

    /** The empty room on the panel, for a window that draws its machine without a canvas. */
    public static void draw(GuiGraphics g, Era era, int x, int y, int w, int h, double light) {
        canvas(era, x, y, w, h, light).draw(g);
    }

    // ---- painting ------------------------------------------------------------------------------------------------------

    private static int[] paint(Era era, int w, int h, double light) {
        int[] c = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) c[y * w + x] = switch (era) {
            case FORGE -> forge(x, y, w, h);
            case ELECTRIC -> electric(x, y, w, h);
            case AUTOMATION -> automation(x, y, w, h, light);
            case PLANT -> plant(x, y, w, h);
            case FIELD -> field(x, y, w, h);
            case VACUUM -> vacuum(x, y, w, h);
            case HORIZON -> horizon(x, y, w, h);
        };
        double level = switch (era) { case FORGE -> 0.80 + 0.20 * light; case ELECTRIC, PLANT, FIELD -> 0.92 + 0.08 * light; default -> 0.84 + 0.16 * light; };
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int k = y * w + x, out = shade(c[k], level);
            // sunk into the panel as a slot is
            if (y == 0 || x == 0) out = VanillaFrame.SLOT_DARK;
            else if (y == h - 1 || x == w - 1) out = VanillaFrame.LIGHT;
            else if (y == 1 || x == 1) out = shade(out, 0.72);
            c[k] = out | 0xFF000000;
        }
        return c;
    }

    private static int forge(int x, int y, int w, int h) {
        int floor = h - 9;
        if (y >= floor) {
            if (y == floor) return 0x6C7074;
            // chequer plate: short raised strokes, turned every other cell
            int u = x % 8, v = (y - floor) % 4;
            boolean tilted = (x / 8 + (y - floor) / 4) % 2 == 0;
            return (tilted ? u == v + 2 : u == 5 - v) ? 0x5F6468 : 0x44484C;
        }
        if (y <= 6) {
            if (y == 6) return 0x26282B;
            if (y == 1 || y == 2 && x % 14 == 7) return 0x6E7377;
            return (y == 3 || y == 4) && x % 14 >= 6 && x % 14 <= 7 ? y == 3 ? 0x8A9095 : 0x33363A : 0x4C5054;
        }
        int row = (y - 7) / 6, at = (y - 7) % 6, shift = row % 2 * 7, col = (x + shift) / 14;
        if (at == 5 || (x + shift) % 14 == 13) return 0x3F342E;
        int brick = mix(0x63503F, 0x7A5A45, noise(col, row, 1));
        if (noise(col, row, 5) > 0.86) brick = 0x4F453E;                      // a burnt one
        if (at == 0) brick = shade(brick, 1.12);
        return shade(brick, 0.96 + 0.08 * noise(x, y, 2));
    }

    private static int electric(int x, int y, int w, int h) {
        int floor = h - 7, dado = h * 3 / 5;
        if (y >= floor) return y == floor ? 0x5E5B52 : noise(x, y, 3) > 0.82 ? 0xB3AC9B : noise(x, y, 4) > 0.86 ? 0x6E695E : 0x8F897B;
        if (y == 5 || y == 6) {                                                // the busbar on its porcelain
            int u = x % 34;
            if (u >= 15 && u <= 18) return y == 5 ? 0xF1EDE2 : 0xCFC9BA;
            return y == 5 ? 0xD08A52 : 0x9A5B30;
        }
        if ((y == 3 || y == 4 || y == 7) && x % 34 >= 16 && x % 34 <= 17) return y == 7 ? 0x9C978A : 0xE4DFD2;
        if (y == dado) return 0x3D4A44;
        if (y == dado + 1) return 0x8FA096;
        if (y > dado) return shade(0x73847A, 0.97 + 0.05 * noise(x / 3, y / 2, 6));
        return shade(0xB9B5A6, 0.975 + 0.04 * noise(x / 4, y / 3, 7));
    }

    private static int automation(int x, int y, int w, int h, double light) {
        int floor = h - 7;
        if (y >= floor) {
            if (y <= floor + 1) return Math.floorMod(x + (y - floor), 8) < 4 ? 0xD9AE32 : 0x2A2C2E;
            return (x + y) % 6 == 0 ? 0x464D53 : 0x363C41;
        }
        if (y == 3 || y == 4) {                                                // the light strip, in tubes
            if (x < 6 || x > w - 7) return 0x3E454B;
            return x % 40 < 2 ? 0x2C3135 : light > 0 ? mix(0x8E9BA1, 0xF2F7F5, light) : 0x7B868C;
        }
        if (y == 5) return 0x343A3F;
        int u = x % 28, v = (y - 6) % 26;
        if (u == 0 || v == 0) return 0x3C4349;
        if (u == 1 || v == 1) return 0x646E76;
        if ((u == 4 || u == 25) && (v == 4 || v == 23)) return 0x394045;
        return shade(0x555F67, y < 14 ? 1.08 : 1.0);
    }

    private static int plant(int x, int y, int w, int h) {
        int floor = h - 6;
        if (y >= floor) return y == floor ? 0x8C8F90 : (x + (y - floor) * 2) % 4 == 0 ? 0x33373A : 0x5F6466;
        if (y == 3 || y == 4) return y == 3 ? 0xD9A441 : 0x9E7226;             // the crane rail
        if (y == 5) return 0x7F7C74;
        int bay = 42, u = x % bay;
        if (u >= bay - 6) {                                                    // a column
            if (u == bay - 6) return 0xC2BFB6;
            return u == bay - 1 ? 0x827F77 : 0xA9A69D;
        }
        int v = (y - 6) % 15;
        if (v == 14) return 0xA3A097;                                          // the joints of the formwork
        if (v == 7 && (u == 6 || u == 29)) return 0x8F8C84;
        double board = noise(x / 40, (y - 6) / 3, 8);
        return shade(0xB6B3AA, 0.965 + 0.05 * board + 0.015 * noise(x, y, 9));
    }

    private static int field(int x, int y, int w, int h) {
        double far = h * 0.62 - 5 * Math.sin(x * 0.045 + 1) - 3 * Math.sin(x * 0.11), near = h * 0.80 - 4 * Math.sin(x * 0.03 + 4) - 1.5 * Math.sin(x * 0.13 + 2);
        if (y >= h - 6) return y == h - 6 ? 0x8FBF63 : noise(x, y, 13) > 0.7 ? 0x5C8A42 : 0x6B9A4C;
        if (y >= near) return y < near + 1 ? 0x86B05F : noise(x, y, 14) > 0.88 ? 0x648F48 : 0x709D52;
        if (y >= far) return y < far + 1 ? 0x9DBBA0 : 0x86A88E;
        // flat clouds, their bellies grey
        double cloud = Math.sin(x * 0.06 + 0.5) + Math.sin(x * 0.17 + 2) * 0.5, deck = h * 0.22 - cloud * 2.6;
        if (cloud > 0.25 && y > deck && y < h * 0.24 + 1) return y > h * 0.24 - 1 ? 0xC9D9E2 : 0xF4F8FA;
        return mix(0x7FB2DB, 0xCFE4EF, y / (h * 0.65));
    }

    private static int vacuum(int x, int y, int w, int h) {
        // the rim of the vessel with its flange bolts, a scale engraved along it
        int edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
        if (edge <= 4) {
            if (edge == 4) return 0x0E1119;
            boolean bolt = edge == 2 && (y < 5 || y > h - 6 ? x % 12 == 6 : y % 12 == 6);
            return bolt ? 0xC5CED6 : edge == 1 ? 0x7D8994 : edge == 2 ? 0x65707B : 0x4A545E;
        }
        boolean top = y == 6 || y == h - 7, second = y == 7 || y == h - 8;
        if (x > 8 && x < w - 9 && (top && x % 4 == 0 || second && x % 20 == 0)) return 0x46536B;
        double dx = (x + 0.5 - w / 2.0) / (w / 2.0), dy = (y + 0.5 - h / 2.0) / (h / 2.0), r = Math.sqrt(dx * dx * 0.7 + dy * dy);
        int wall = mix(0x232B40, 0x10141F, Math.min(1, r));
        // drawn metal: faint rings about the axis
        double ring = Math.hypot(x + 0.5 - w / 2.0, y + 0.5 - h / 2.0);
        return (int) ring % 9 == 0 ? shade(wall, 1.18) : wall;
    }

    private static int horizon(int x, int y, int w, int h) {
        int edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
        if (edge == 2) return 0x8E7138;
        if (edge == 3) return 0x4A3B1E;
        double px = x + 0.5 - w / 2.0, py = (y + 0.5 - h * 0.46) * 1.25, r = Math.hypot(px, py) + 1e-3, hole = h * 0.30;
        if (r < hole) return 0x050507;
        if (r < hole + 1.6) return 0x3A3340;
        // the sky as a lens at the centre bends it: each ray comes from r - hole^2 / r
        double from = r - hole * hole / r, sx = px / r * from, sy = py / r * from;
        double star = noise((int) Math.floor(sx / 1.6) + 400, (int) Math.floor(sy / 1.6) + 400, 11);
        if (star > 0.985) return star > 0.995 ? 0xD8D3E4 : 0x77718A;
        double band = Math.exp(-Math.pow((sy + sx * 0.22) / 13, 2));
        return mix(0x0C0B12, 0x2A2436, band * (0.6 + 0.4 * noise((int) sx / 3 + 90, (int) sy / 2 + 90, 12)));
    }

    // ---- colour ----------------------------------------------------------------------------------------------------------

    /** 0..1, the same for the same cell for ever. */
    private static double noise(int x, int y, int salt) {
        int n = x * 374761393 + y * 668265263 + salt * 1274126177;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
    }

    static int shade(int c, double f) {
        return 0xFF000000 | clamp((c >> 16 & 255) * f) << 16 | clamp((c >> 8 & 255) * f) << 8 | clamp((c & 255) * f);
    }

    public static int mix(int a, int b, double t) {
        return 0xFF000000 | clamp((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t) << 16
            | clamp((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t) << 8 | clamp((a & 255) + ((b & 255) - (a & 255)) * t);
    }

    private static int clamp(double v) { return (int) Math.max(0, Math.min(255, Math.round(v))); }
}
