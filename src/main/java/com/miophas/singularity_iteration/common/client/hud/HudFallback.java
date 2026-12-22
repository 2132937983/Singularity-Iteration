// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import com.miophas.singularity_iteration.common.client.field.FieldMesh;
import java.util.Arrays;

/**
 * The marks of a {@link HudInk} as plain quads (0.1.11.444), for a graphics driver that refuses the shader. Nothing is lost that
 * says something: strokes, digits, glass and gauges are there, only without soft edges, waves and the rim of the view.
 */
public final class HudFallback {
    private HudFallback() {}

    /** Takes a quad: four corners in pixels and a colour. */
    @FunctionalInterface
    public interface Quads { void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int argb); }

    private static final int BOX = 6;

    public static void draw(HudInk ink, Quads out) {
        for (int i = 0; i < ink.layers(); i++) {
            marks(ink.layer(i).under, out);
            marks(ink.layer(i).light, out);
        }
    }

    private static void marks(FieldMesh mesh, Quads out) {
        float[] d = mesh.data();
        int n = mesh.vertices();
        float[] arc = null;
        for (int v = 0; v + BOX <= n; v += BOX) {
            int at = v * FieldMesh.STRIDE, kind = Math.round(d[at + 2]);
            switch (kind) {
                case HudInk.LINE -> line(d, at, out);
                case HudInk.PLATE -> plate(d, at, out);
                case HudInk.GLYPH -> glyph(d, at, out);
                case HudInk.FILL -> quad(out, corner(d, at, 0), corner(d, at, 1), corner(d, at, 2), corner(d, at, 5), color(d, at, 1));
                case HudInk.BAND -> band(d, at, out);
                case HudInk.ARC, HudInk.BOW -> {
                    // one arc is several quads that all carry the whole of it
                    float[] mine = Arrays.copyOfRange(d, at + 9, at + FieldMesh.STRIDE);
                    float mx = d[at] - d[at + 7], my = d[at + 1] - d[at + 8];
                    float[] key = Arrays.copyOf(mine, mine.length + 4);
                    key[mine.length] = Math.round(mx);
                    key[mine.length + 1] = Math.round(my);
                    key[mine.length + 2] = kind;
                    key[mine.length + 3] = d[at + 3] + 2 * d[at + 4] + 4 * d[at + 5] + 8 * d[at + 6];
                    if (!Arrays.equals(key, arc)) {
                        if (kind == HudInk.ARC) arc(d, at, mx, my, out);
                        else bow(d, at, mx, my, out);
                    }
                    arc = key;
                }
                default -> { }
            }
        }
    }

    /** The corners of a box as {@link HudInk} writes them: 0, 1, 3, 0, 3, 2. */
    private static float[] corner(float[] d, int at, int k) { return new float[]{d[at + k * FieldMesh.STRIDE], d[at + k * FieldMesh.STRIDE + 1]}; }

    private static int color(float[] d, int at, float share) {
        int a = Math.max(0, Math.min(255, Math.round(d[at + 6] * share * 255)));
        return a << 24 | Math.round(d[at + 3] * 255) << 16 | Math.round(d[at + 4] * 255) << 8 | Math.round(d[at + 5] * 255);
    }

    private static void quad(Quads out, float[] a, float[] b, float[] c, float[] e, int argb) {
        if (argb >>> 24 > 2) out.quad(a[0], a[1], b[0], b[1], c[0], c[1], e[0], e[1], argb);
    }

    /** Direction of the x axis of a box, and its middle: {ux, uy, mx, my}. */
    private static float[] axes(float[] d, int at) {
        float[] a = corner(d, at, 0), b = corner(d, at, 1), c = corner(d, at, 2);
        float ux = b[0] - a[0], uy = b[1] - a[1], l = (float) Math.sqrt(ux * ux + uy * uy);
        return new float[]{ux / l, uy / l, (a[0] + c[0]) / 2, (a[1] + c[1]) / 2};
    }

    private static void stroke(Quads out, float x0, float y0, float x1, float y1, float half, int argb) {
        float dx = x1 - x0, dy = y1 - y0, l = (float) Math.sqrt(dx * dx + dy * dy);
        if (argb >>> 24 <= 2) return;
        half = Math.max(0.5F, half);
        if (l < 0.01F) {
            out.quad(x0 - half, y0 - half, x0 + half, y0 - half, x0 + half, y0 + half, x0 - half, y0 + half, argb);
            return;
        }
        float nx = -dy / l * half, ny = dx / l * half;
        out.quad(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, argb);
    }

    private static void line(float[] d, int at, Quads out) {
        float[] a = axes(d, at);
        float half = d[at + 9], wide = d[at + 10], dash = d[at + 11], duty = d[at + 12], run = d[at + 13];
        int argb = color(d, at, 1);
        if (dash <= 0.5F) {
            stroke(out, a[2] - a[0] * half, a[3] - a[1] * half, a[2] + a[0] * half, a[3] + a[1] * half, wide, argb);
            return;
        }
        float from = -run - dash * (float) Math.ceil(-run / dash);   // the first dash that may reach in
        for (float s = from + dash * (1 - duty) / 2; s < 2 * half; s += dash) {
            float s0 = Math.max(0, s) - half, s1 = Math.min(2 * half, s + dash * duty) - half;
            if (s1 > s0) stroke(out, a[2] + a[0] * s0, a[3] + a[1] * s0, a[2] + a[0] * s1, a[3] + a[1] * s1, wide, argb);
        }
    }

    private static void plate(float[] d, int at, Quads out) {
        float[] a = axes(d, at);
        float hx = d[at + 9], hy = d[at + 10], dark = d[at + 13];
        int glass = Math.max(0, Math.min(255, Math.round(d[at + 6] * dark * 0.85F * 255))) << 24 | 0x04070B;
        float ex = a[0] * hx, ey = a[1] * hx, fx = -a[1] * hy, fy = a[0] * hy;
        if (glass >>> 24 > 2) out.quad(a[2] - ex - fx, a[3] - ey - fy, a[2] + ex - fx, a[3] + ey - fy, a[2] + ex + fx, a[3] + ey + fy, a[2] - ex + fx, a[3] - ey + fy, glass);
        stroke(out, a[2] - ex - fx, a[3] - ey - fy, a[2] - ex + fx, a[3] - ey + fy, 0.8F, color(d, at, 0.9F));
    }

    private static void glyph(float[] d, int at, Quads out) {
        float[] a = axes(d, at), strokes = HudGlyphs.uniform();
        // the first corner knows its place in the axes of the digit
        float ox = d[at] - a[0] * d[at + 7] + a[1] * d[at + 8], oy = d[at + 1] - a[1] * d[at + 7] - a[0] * d[at + 8], wide = d[at + 9], tall = d[at + 10];
        int first = Math.round(d[at + 11]), count = Math.round(d[at + 12]), argb = color(d, at, 1);
        for (int i = 0; i < count; i++) {
            int s = (first + i) * 4;
            float x0 = strokes[s] * tall, y0 = strokes[s + 1] * tall, x1 = strokes[s + 2] * tall, y1 = strokes[s + 3] * tall;
            stroke(out, ox + a[0] * x0 - a[1] * y0, oy + a[1] * x0 + a[0] * y0, ox + a[0] * x1 - a[1] * y1, oy + a[1] * x1 + a[0] * y1, wide, argb);
        }
    }

    /** Lit as far as the value goes, faint to the end; cells and relays keep their gaps. */
    private static void band(float[] d, int at, Quads out) {
        float[] a = axes(d, at);
        float size = d[at + 9], wide = d[at + 10];
        gauge(d, at, size, wide, (s0, s1, argb, thick) -> stroke(out, a[2] + a[0] * (s0 - size / 2), a[3] + a[1] * (s0 - size / 2),
            a[2] + a[0] * (s1 - size / 2), a[3] + a[1] * (s1 - size / 2), thick, argb));
    }

    @FunctionalInterface
    private interface Piece { void put(float from, float to, int argb, float thick); }

    private static void gauge(float[] d, int at, float size, float wide, Piece out) {
        float order = d[at + 14], full = d[at + 15], next = d[at + 16], pace = order > 1.5F ? size : 2.4F * wide;
        int n = Math.max(1, Math.round(size / pace));
        pace = size / n;
        float gap = n == 1 ? 0 : pace * 0.22F;
        for (int i = 0; i < n; i++) {
            float s0 = i * pace + gap / 2, s1 = (i + 1) * pace - gap / 2, lit = Math.min(s1, full * size), wanted = Math.min(s1, next * size);
            out.put(s0, s1, color(d, at, 0.22F), wide);
            if (wanted > Math.max(s0, lit)) out.put(Math.max(s0, lit), wanted, color(d, at, 0.5F), wide);
            if (lit > s0) out.put(s0, lit, color(d, at, 0.95F), wide);
        }
    }

    private static void arc(float[] d, int at, float mx, float my, Quads out) {
        float r = d[at + 9], wide = d[at + 10], mid = d[at + 11], span = d[at + 12];
        curve(mx, my, r, mid - span, mid + span, wide, color(d, at, 1), out);
    }

    private static void bow(float[] d, int at, float mx, float my, Quads out) {
        float r = d[at + 9], wide = d[at + 10], from = d[at + 11], way = d[at + 12], size = Math.abs(way) * r;
        gauge(d, at, size, wide, (s0, s1, argb, thick) -> curve(mx, my, r, from + way * s0 / size, from + way * s1 / size, thick, argb, out));
    }

    private static void curve(float mx, float my, float r, float from, float to, float half, int argb, Quads out) {
        int n = Math.max(1, (int) Math.ceil(Math.abs(to - from) * Math.max(1, Math.min(8, Math.sqrt(r) * 0.6))));
        for (int i = 0; i < n; i++) {
            double a = from + (to - from) * i / (double) n, b = from + (to - from) * (i + 1) / (double) n;
            stroke(out, mx + (float) Math.sin(a) * r, my - (float) Math.cos(a) * r, mx + (float) Math.sin(b) * r, my - (float) Math.cos(b) * r, half, argb);
        }
    }
}
