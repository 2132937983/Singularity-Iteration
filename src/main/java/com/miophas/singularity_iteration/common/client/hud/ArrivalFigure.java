// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

/**
 * 0.1.11.467: the suit on its way, as a figure of four plates: each comes in from the side as its piece comes near, fills as the piece
 * closes, and stands when it is home. It stands where the self-check of the suit begins, so the check grows out of it. What flies into
 * a hand draws the frame of the slot it goes to. No words; the one number is the seconds until all is closed.
 */
public final class ArrivalFigure {
    private ArrivalFigure() {}

    /** What one plate shows. */
    public static final class Plate {
        /** Not worn and not called; worn; on its way; closing; going away. */
        public static final int NONE = 0, WORN = 1, COMES = 2, CLOSES = 3, GOES = 4;
        public int state;
        /** 0 it sets out .. 1 it is there (or gone); while it closes: the share of its parts that are home. */
        public float done;
        /** 1 when it came home just now, dying away; below 0: it was lost just now. */
        public float fresh;

        public void set(int state, float done, float fresh) {
            this.state = state;
            this.done = done;
            this.fresh = fresh;
        }
    }

    /** Half widths of the four plates, feet first. */
    public static final float[] WIDTH = {10, 8, 14, 5.5F};
    /** Left edge, middle of the figure from there, one row, the size of the words beside it, and how far out a plate sets out. */
    public static final float X = 18, MIDDLE = 14, ROW = 10, SIZE = 5.6F, FAR = 74;

    /** Where the head of the figure stands. */
    public static float top(HudInk ink, float height) { return height * 0.19F + ink.height(SIZE) + 12; }

    /**
     * @param plates  feet, legs, chest, head
     * @param seconds until the last of them is closed; below 0 to say nothing
     */
    public static void draw(HudInk ink, float y, Plate[] plates, int order, float seconds, float alpha) {
        if (alpha <= 0) return;
        float mx = X + MIDDLE;
        ink.push();
        ink.fade(alpha);
        for (int i = 3; i >= 0; i--, y += ROW) {
            Plate p = plates[i];
            float w = WIDTH[i], far = (1 - ease(p.done)) * FAR;
            int edge = p.fresh < 0 ? HudInk.AMBER : HudInk.DIM;
            if (p.state != Plate.WORN) ink.line(mx - w, y, mx + w, y, 0.8F, edge, p.fresh < 0 ? 0.4F - 0.6F * p.fresh : p.state == Plate.NONE ? 0.35F : 0.6F, 2.4F, 0.5F, 0);
            switch (p.state) {
                case Plate.WORN -> ink.band(mx - w, y, mx + w, y, 3, order, 1, 1, 1, 0, HudInk.REST, 0.9F);
                case Plate.COMES -> {      // the nearer, the more of it there is
                    float half = w * (0.3F + 0.35F * p.done), x = mx + far;
                    ink.line(x - half, y, x + half, y, 1.6F, HudInk.REST, 0.35F + 0.6F * p.done);
                    if (far > half + w + 4) ink.hair(mx + w + 2, y, x - half - 2, y, 0.5F, HudInk.DIM, 0.3F);
                }
                case Plate.CLOSES -> {      // from the spine to both sides
                    ink.band(mx, y, mx - w, y, 3, order, p.done, 1, 1, 0, HudInk.REST, 0.9F);
                    ink.band(mx, y, mx + w, y, 3, order, p.done, 1, 1, 0, HudInk.REST, 0.9F);
                }
                case Plate.GOES -> {
                    float x = mx + FAR * p.done * p.done;
                    ink.line(x - w, y, x + w, y, 1.6F, HudInk.DIM, 0.9F * (1 - p.done));
                }
                default -> { }
            }
            if (p.fresh > 0) {
                float out = w + 5 * (1 - p.fresh);
                ink.line(mx - out, y, mx - w + 1, y, 1, HudInk.REST, p.fresh);
                ink.line(mx + w - 1, y, mx + out, y, 1, HudInk.REST, p.fresh);
            }
        }
        if (seconds >= 0) {
            float end = ink.digits(tenths(seconds), mx, y - 2, 6, 0.5F, HudInk.DIM, 0.95F);
            ink.text("s", end + 1.5F, y - 2 + 3 - ink.height(SIZE) / 2, SIZE, 0, HudInk.DIM, 0.7F);
        }
        ink.pop();
    }

    /** One digit behind the point, and no other words: it is read, not studied. */
    public static String tenths(float seconds) {
        int t = Math.round(Math.max(0, seconds) * 10);
        return t / 10 + "." + t % 10;
    }

    /**
     * The frame of a slot of the hotbar, in GUI pixels: it closes round the slot as what belongs there comes near.
     *
     * @param done  0..1 of the way
     * @param fresh 1 when it was caught just now, dying away
     */
    public static void slot(HudInk ink, float x, float y, float size, float done, float fresh, float alpha) {
        if (alpha <= 0) return;
        ink.push();
        ink.gui();
        int rgb = fresh > 0 ? FlightRing.mix(HudInk.REST, 0xFFFFFF, fresh) : HudInk.REST;
        float a = alpha * (0.55F + 0.4F * Math.max(done, fresh)), wide = 1.2F + 1.2F * Math.max(0, fresh);
        // from the top to both sides, and it meets below
        float left = Math.max(0, Math.min(1, done)) * 2 * size, half = size / 2, mx = x + half;
        float[] leg = {half, size, half};
        for (int side = -1; side <= 1; side += 2) {
            float rest = left;
            for (int k = 0; k < 3 && rest > 0; k++) {
                float go = Math.min(rest, leg[k]);
                float x0 = k == 0 ? mx : mx + side * half, y0 = k == 2 ? y + size : y;
                float x1 = k == 0 ? mx + side * go : k == 1 ? x0 : x0 - side * go, y1 = k == 1 ? y + go : y0;
                ink.line(x0, y0, x1, y1, wide, rgb, a);
                rest -= go;
            }
        }
        ink.pop();
    }

    private static float ease(float u) {
        u = Math.max(0, Math.min(1, u));
        return u * u * (3 - 2 * u);
    }
}
