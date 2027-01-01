// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine.rig;

import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.Locale;

/**
 * 0.1.11.456 (PROJECT GENESIS): the real goods in the window of a machine. A part with {@code "goods"} in its model file takes its colours,
 * and where it has an {@code "at"} its shape too, from what the machine works on. Every item has such a look, those of other mods as
 * well: it is read from the item's own picture, see {@link #tones}. Numbers only, as all of this package.
 *
 * @param of     whose look it takes
 * @param way    how the piece becomes the product
 * @param at     where the shape stands (pixels, the middle of its foot), or null: the part has boxes of its own and is only coloured
 * @param size   how large the shape is against the one that is written in {@code block/works/goods}
 * @param plain  the colour while nobody has said what it is
 * @param cell   for CELL: which cell of the window, from 0
 */
public record Goods(Of of, Way way, float[] at, float[] size, int plain, int cell) {

    public enum Of { WORK, PIECE, PRODUCT, FLUID, CELL }

    /** HOT glows half way and comes out as the product, COLD is changed by a blow, MELT sinks into the bath, GROW is built up. */
    public enum Way { HOT, COLD, MELT, GROW }

    public enum Form { LUMP, HEAP, CUBE, LOG, BAR, SLAB, SHEET, ROD }

    /** The number of tones of a look, from dark to light. */
    public static final int TONES = 5;

    /**
     * @param food  it browns and does not glow
     * @param shine the light of its own, 0..1 (lava)
     */
    public record Look(Form form, int[] tones, boolean food, float shine) {}

    /** What stands there while nobody has said what it is. */
    public static final Look UNKNOWN = new Look(Form.LUMP, new int[] {0x6E675E, 0x94897B, 0xB3A695, 0xCDC1B0, 0xE5DBCC}, false, 0);

    private static final int[] HOT = {0x96260A, 0xCE3E0E, 0xEE6216, 0xFF8C28, 0xFFBE5C};

    static Goods parse(JsonObject o) {
        float[] size = o.has("size") ? RigDef.floats(o, "size") : new float[] {1, 1, 1};
        return new Goods(Of.valueOf(name(o, "of", "work")), Way.valueOf(name(o, "way", "cold")), o.has("at") ? RigDef.floats(o, "at") : null, size,
            Integer.parseInt(o.has("plain") ? o.get("plain").getAsString() : "ffffff", 16), o.has("cell") ? o.get("cell").getAsInt() : 0);
    }

    private static String name(JsonObject o, String key, String otherwise) { return (o.has(key) ? o.get(key).getAsString() : otherwise).toUpperCase(Locale.ROOT); }

    /** The goods have a shape of their own. */
    public boolean shaped() { return at != null; }

    /**
     * Five tones of a picture from dark to light: the means of five equal parts of its pixels, sorted by brightness. The darkest eighth is
     * left out, in most pictures it is the outline.
     *
     * @param rgb the pixels that are not transparent; sorted here
     */
    public static int[] tones(int[] rgb) {
        int[] out = new int[TONES];
        if (rgb.length == 0) return UNKNOWN.tones().clone();
        long[] sorted = new long[rgb.length];
        for (int i = 0; i < rgb.length; i++) sorted[i] = (long) brightness(rgb[i]) << 32 | rgb[i] & 0xFFFFFF;
        Arrays.sort(sorted);
        int skip = rgb.length / 8, n = rgb.length - skip;
        for (int t = 0; t < TONES; t++) {
            int from = skip + n * t / TONES, to = Math.max(from + 1, skip + n * (t + 1) / TONES);
            long r = 0, g = 0, b = 0;
            for (int i = from; i < to; i++) {
                r += sorted[i] >> 16 & 255;
                g += sorted[i] >> 8 & 255;
                b += sorted[i] & 255;
            }
            int k = to - from;
            out[t] = (int) (r / k) << 16 | (int) (g / k) << 8 | (int) (b / k);
        }
        return out;
    }

    private static int brightness(int c) { return (c >> 16 & 255) * 54 + (c >> 8 & 255) * 183 + (c & 255) * 19; }

    // ------------------------------------------------------------------ one piece on its way; done: 0 .. 1, or -1 when it goes too fast to follow

    /** 0 the piece, 1 what it becomes. Food browns all the time. */
    double turned(double done, boolean food) {
        return switch (of) {
            case PIECE, FLUID, CELL -> 0;
            case PRODUCT -> 1;
            case WORK -> food && done >= 0 ? done : done < 0 || way == Way.MELT ? 0 : way == Way.GROW ? 1 : way == Way.HOT ? smooth(0.55, 0.85, done) : smooth(0.42, 0.58, done);
        };
    }

    /** How much it glows, 0 .. 1. */
    double glow(double done, boolean food) {
        if (food) return 0;
        return switch (way) {
            case HOT -> done < 0 ? 0.7 : 0.8 * smooth(0, 0.42, done) * (1 - 0.78 * smooth(0.74, 1, done));
            case MELT -> done < 0 ? 0.8 : 0.85 * smooth(0, 0.35, done);
            default -> 0;
        };
    }

    /** Its size against the whole one: along the axis (0 x, 1 y, 2 z). */
    float share(int axis, double done) {
        if (done < 0) return 1;
        return switch (way) {
            case GROW -> (float) (0.15 + 0.85 * done);
            case MELT -> axis == 1 ? (float) (1 - 0.9 * smooth(0.25, 1, done)) : 1;
            default -> 1;
        };
    }

    /** The tone that stands for the whole, for a part that has one colour. */
    int main() { return of == Of.FLUID ? TONES - 1 : TONES - 2; }

    /** The colour of one tone now, written as three numbers 0 .. 1. */
    void color(Look piece, Look product, int tone, double done, float[] out, int o) {
        double turned = turned(done, piece.food()), glow = glow(done, piece.food());
        int a = piece.tones()[tone], b = product.tones()[tone], h = HOT[tone];
        for (int i = 0; i < 3; i++) {
            int s = 16 - 8 * i;
            double c = (a >> s & 255) * (1 - turned) + (b >> s & 255) * turned;
            out[o + i] = (float) ((c * (1 - glow) + (h >> s & 255) * glow) / 255);
        }
    }

    private static double smooth(double from, double to, double x) {
        double t = Math.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
