// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import java.util.Arrays;

/**
 * The digits of the visor (0.1.11.444): strokes, not pixels, so a number is as sharp at 9 units as at 30. One height is 10; every
 * digit is 6 wide, so a value that runs does not shake. Words stay in the font of the game, which knows every language.
 */
public final class HudGlyphs {
    private HudGlyphs() {}

    public static final String SIGNS = "0123456789-+.:/%\u00b0\u25b2\u25bc";
    /** Vectors the shader has room for. */
    public static final int MAX_STROKES = 176;
    private static final float ROUND = 2.1F;

    /** x0, y0, x1, y1 of each stroke. */
    private static final float[] STROKES;
    private static final int[] FIRST = new int[SIGNS.length()], COUNT = new int[SIGNS.length()];
    private static final float[] WIDTH = new float[SIGNS.length()];

    private static float[] list = new float[MAX_STROKES * 4];
    private static int size;

    static {
        String[] paths = {
            "c 0 0 6 0 6 10 0 10",                              // 0
            "o 1 2 3.4 0 3.4 10",                               // 1
            "o 0 2.4 0 0 6 0 6 4.6 0 10 6 10",                  // 2
            "o 0 0 6 0 6 4.8 2 4.8|o 2 4.8 6 4.8 6 10 0 10",    // 3
            "o 4.4 10 4.4 0 0 7 6 7",                           // 4
            "o 5.8 0 0.4 0 0.4 4.4 6 4.4 6 10 0 10",            // 5
            "o 5.4 0 0 0 0 7|c 0 4.4 6 4.4 6 10 0 10",          // 6
            "o 0 0 6 0 2 10",                                   // 7
            "c 0.4 0 5.6 0 5.6 4.7 0.4 4.7|c 0 4.7 6 4.7 6 10 0 10", // 8
            "o 0.6 10 6 10 6 3|c 6 5.6 0 5.6 0 0 6 0",          // 9
            "o 0.8 5 5.2 5",                                    // -
            "o 0.8 5 5.2 5|o 3 2.8 3 7.2",                      // +
            "o 0.6 10 0.6 10",                                  // .
            "o 0.6 3 0.6 3|o 0.6 8 0.6 8",                      // :
            "o 0 10.6 3.6 -0.6",                                // /
            "o 0.4 10 6 0|c 0 0 2.2 0 2.2 2.4 0 2.4|c 4.2 7.6 6.4 7.6 6.4 10 4.2 10", // %
            "c 0 0 2.4 0 2.4 2.4 0 2.4",                        // degree
            "o 0.4 6.6 3 2.8 5.6 6.6",                          // up
            "o 0.4 3.4 3 7.2 5.6 3.4",                          // down
        };
        for (int i = 0; i < paths.length; i++) {
            FIRST[i] = size / 4;
            for (String p : paths[i].split("\\|")) path(p);
            COUNT[i] = size / 4 - FIRST[i];
            float right = 0;
            for (int k = FIRST[i] * 4; k < size; k += 2) right = Math.max(right, list[k]);
            WIDTH[i] = i < 10 ? 6 : right;
        }
        STROKES = Arrays.copyOf(list, size);
        list = null;
    }

    /** "c" closed or "o" open, then the corners; each corner is rounded. */
    private static void path(String text) {
        String[] w = text.split(" ");
        boolean closed = w[0].equals("c");
        int n = (w.length - 1) / 2;
        float[] x = new float[n], y = new float[n];
        for (int i = 0; i < n; i++) {
            x[i] = Float.parseFloat(w[1 + i * 2]);
            y[i] = Float.parseFloat(w[2 + i * 2]);
        }
        float[] at = null, start = null;
        for (int i = 0; i < n; i++) {
            boolean corner = closed || i > 0 && i < n - 1;
            int a = (i + n - 1) % n, b = (i + 1) % n;
            float[][] stops = {{x[i], y[i]}};
            if (corner) {
                float la = (float) Math.hypot(x[a] - x[i], y[a] - y[i]), lb = (float) Math.hypot(x[b] - x[i], y[b] - y[i]);
                float r = Math.min(ROUND, 0.45F * Math.min(la, lb));
                float ax = x[i] + (x[a] - x[i]) * r / la, ay = y[i] + (y[a] - y[i]) * r / la, bx = x[i] + (x[b] - x[i]) * r / lb, by = y[i] + (y[b] - y[i]) * r / lb;
                float mx = 0.25F * ax + 0.5F * x[i] + 0.25F * bx, my = 0.25F * ay + 0.5F * y[i] + 0.25F * by;
                stops = new float[][]{{ax, ay}, {mx, my}, {bx, by}};
            }
            for (float[] s : stops) {
                if (at == null) start = s; else stroke(at, s);
                at = s;
            }
        }
        if (closed) stroke(at, start);
    }

    private static void stroke(float[] a, float[] b) {
        if (size + 4 > list.length) throw new IllegalStateException("too many strokes");
        list[size++] = a[0];
        list[size++] = a[1];
        list[size++] = b[0];
        list[size++] = b[1];
    }

    static int index(char c) { return SIGNS.indexOf(c); }
    static int first(int i) { return FIRST[i]; }
    static int count(int i) { return COUNT[i]; }
    /** In tenths of the height. */
    static float width(int i) { return WIDTH[i]; }
    /** For the shader, filled up with zeros. */
    public static float[] uniform() { return Arrays.copyOf(STROKES, MAX_STROKES * 4); }
    /** One value of a stroke. */
    static float stroke(int i) { return STROKES[i]; }
    static int strokes() { return STROKES.length / 4; }
}
