// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import com.miophas.singularity_iteration.common.client.field.FieldMesh;
import java.util.ArrayList;
import java.util.List;

/**
 * Records one picture of the visor (0.1.11.444): marks for the shader {@code hud} and words for the font of the game. Places are
 * {@linkplain HudView units}, inside a frame that can be moved, scaled and dimmed. No Minecraft class here, so
 * {@code tools/field_preview} and the unit tests draw the same visor as the game.
 *
 * <p>A picture has layers; in each the shadows and the glass come first and the light after them, so a shadow never falls on a
 * stroke that belongs to the same sign. All words come last.
 */
public final class HudInk {
    /** Kinds of marks, as in hud.fsh. */
    public static final int LINE = 0, LINE_SHADE = 1, ARC = 2, ARC_SHADE = 3, PLATE = 4, GLYPH = 5, GLYPH_SHADE = 6, FILL = 7, BAND = 8, BOW = 9, SOFT = 10;
    /** The technologies: relays, cells, waves. */
    public static final int RELAY = 0, CELL = 1, WAVE = 2;
    /** Kinds of events at the rim of the view, as in rim.fsh. */
    public static final int RIM_WAVE = 0, RIM_DARK = 1, RIM_STREAKS = 2, RIM_LIDS = 3;
    /** 0.1.11.467: after RELAY, CELL and WAVE, for how a visor shuts and comes on, and for nothing else: that of the second quantum shell. */
    public static final int UMBRA = 3;
    /** The colours of the language: at rest, compressed, stretched; care and danger. */
    public static final int REST = 0xDDEBF7, BLUE = 0x6FA8FF, RED = 0xFF5A3C, AMBER = 0xFFB84D, DIM = 0xB9CBDB;
    public static final float PI = (float) Math.PI, TAU = (float) (Math.PI * 2);

    /** How wide the words are, in rows of 16 of the font. */
    @FunctionalInterface
    public interface Measure { float width(Object text); }

    /** Words: a String or whatever the font of the game takes. Place in pixels of the screen, {@code step} pixels for one of the font. */
    public record Word(Object text, float x, float y, float step, int rgb, float alpha) { }

    /** One layer of marks. */
    public static final class Layer {
        public final FieldMesh under = new FieldMesh(), light = new FieldMesh();
        /** Its marks stay in here: x, y, width, height in pixels; width 0: anywhere. */
        public int clipX, clipY, clipW, clipH;
    }

    /** What the rim shows; drawn under everything. */
    public final FieldMesh rim = new FieldMesh();
    private final List<Layer> layers = new ArrayList<>();
    private int used;
    private Layer now;
    public final List<Word> words = new ArrayList<>();

    public HudView view = new HudView(1920, 1080, 3, 3);
    private Measure measure = t -> String.valueOf(t).length() * 8F;
    /** What {@link #REST}, {@link #DIM} and {@link #BLUE} look like: the wearer may choose one phosphor for the calm half of the language. */
    private int rest = REST, dim = DIM, blue = BLUE;
    /** Seconds; stands while the game is paused. */
    public float time;

    // the frame: pixels of one unit, the origin, and how bright; saved in blocks of FRAME floats
    private static final int FRAME = 6;
    private float scale = 3, ox, oy, cos = 1, sin, gain = 1;
    private float[] saved = new float[FRAME * 12];
    private int depth;

    private final float[] color = new float[4], p0 = new float[4], p1 = new float[4], p2 = new float[4];

    public void begin(HudView view, Measure measure, float time) {
        this.view = view;
        this.measure = measure;
        this.time = time;
        for (int i = 0; i < used; i++) {
            layers.get(i).under.clear();
            layers.get(i).light.clear();
            layers.get(i).clipW = 0;
        }
        used = 0;
        rim.clear();
        words.clear();
        depth = 0;
        pitch = PITCH;
        scale = view.unit();
        ox = oy = sin = 0;
        cos = gain = 1;
        over();
    }

    /** The tone of all that is calm; 0 for the colours of the language itself. */
    public void tone(int rgb) {
        rest = rgb == 0 ? REST : rgb;
        blue = rgb == 0 ? BLUE : FlightRing.mix(rgb, 0xFFFFFF, 0.35F);
        dim = rgb == 0 ? DIM : FlightRing.mix(rgb, 0x8A98A4, 0.45F);
    }

    private int toned(int rgb) { return rgb == REST ? rest : rgb == DIM ? dim : rgb == BLUE ? blue : rgb; }

    /** Between two colours of the language, in the tone the wearer has chosen. */
    public int blend(int a, int b, float k) { return FlightRing.mix(toned(a), toned(b), k); }

    public int layers() { return used; }
    public Layer layer(int i) { return layers.get(i); }

    /** What follows lies over what is there. */
    public void over() {
        if (now != null && used > 0 && now.under.isEmpty() && now.light.isEmpty()) return;
        if (used == layers.size()) layers.add(new Layer());
        now = layers.get(used++);
    }

    /** A new layer whose marks stay inside a box; the next {@link #over} ends it. */
    public void clip(float x, float y, float w, float h) {
        over();
        now.clipX = Math.round(px(x, y));
        now.clipY = Math.round(py(x, y));
        now.clipW = Math.max(1, Math.round(w * scale));
        now.clipH = Math.max(1, Math.round(h * scale));
    }

    public boolean isEmpty() {
        if (!rim.isEmpty() || !words.isEmpty()) return false;
        for (int i = 0; i < used; i++) if (!layers.get(i).under.isEmpty() || !layers.get(i).light.isEmpty()) return false;
        return true;
    }

    // ------------------------------------------------------------------ the frame

    public void push() {
        if (depth + FRAME > saved.length) saved = java.util.Arrays.copyOf(saved, saved.length * 2);
        float[] s = saved;
        s[depth] = scale;
        s[depth + 1] = ox;
        s[depth + 2] = oy;
        s[depth + 3] = cos;
        s[depth + 4] = sin;
        s[depth + 5] = gain;
        depth += FRAME;
    }

    public void pop() {
        depth -= FRAME;
        float[] s = saved;
        scale = s[depth];
        ox = s[depth + 1];
        oy = s[depth + 2];
        cos = s[depth + 3];
        sin = s[depth + 4];
        gain = s[depth + 5];
    }

    public void move(float x, float y) {
        ox += (x * cos - y * sin) * scale;
        oy += (x * sin + y * cos) * scale;
    }

    /** Clockwise. Words stay level. */
    public void turn(float radians) {
        float c = (float) Math.cos(radians), s = (float) Math.sin(radians), c0 = cos;
        cos = c0 * c - sin * s;
        sin = sin * c + c0 * s;
    }

    public void zoom(float by) { scale *= by; }
    public void fade(float by) { gain *= Math.max(0, by); }
    public float gain() { return gain; }

    /** From here on places are GUI pixels of the game, for what is projected from the world or placed by the game. */
    public void gui() {
        scale = view.guiScale();
        ox = oy = sin = 0;
        cos = 1;
    }

    /** The frame begins at a place in GUI pixels, but measures in units: a sign of its own size on something in the world. */
    public void at(float guiX, float guiY) {
        scale = view.unit();
        ox = guiX * view.guiScale();
        oy = guiY * view.guiScale();
        sin = 0;
        cos = 1;
    }

    private float px(float x, float y) { return ox + (x * cos - y * sin) * scale; }
    private float py(float x, float y) { return oy + (x * sin + y * cos) * scale; }
    /** Strokes keep their width when the places are GUI pixels. */
    private float stroke(float width) { return Math.max(0.5F, width * view.unit() * 0.5F); }

    private void color(int rgb, float alpha) {
        rgb = toned(rgb);
        color[0] = (rgb >> 16 & 255) / 255F;
        color[1] = (rgb >> 8 & 255) / 255F;
        color[2] = (rgb & 255) / 255F;
        color[3] = Math.min(1, alpha * gain);
    }

    private static void put(float[] p, float a, float b, float c, float d) {
        p[0] = a;
        p[1] = b;
        p[2] = c;
        p[3] = d;
    }

    private void corner(FieldMesh mesh, int kind, float x, float y, float lx, float ly) {
        p0[0] = lx;
        p0[1] = ly;
        mesh.vertex(x, y, kind, color, p0, p1, p2);
    }

    /** A rectangle in its own axes: middle, half sizes and direction of x, all in pixels. */
    private void box(FieldMesh mesh, int kind, float cx, float cy, float hx, float hy, float ux, float uy, float shift) {
        for (int i : TWO_TRIANGLES) {
            float sx = (i & 1) == 0 ? -hx : hx, sy = (i & 2) == 0 ? -hy : hy;
            corner(mesh, kind, cx + ux * sx - uy * sy, cy + uy * sx + ux * sy, sx + shift, sy);
        }
    }

    private static final int[] TWO_TRIANGLES = {0, 1, 3, 0, 3, 2};

    // ------------------------------------------------------------------ marks

    public void line(float x0, float y0, float x1, float y1, float width, int rgb, float alpha) { line(x0, y0, x1, y1, width, rgb, alpha, 0, 1, 0); }

    /** @param dash units of one dash and its gap, 0 for none; @param duty share of the dash; @param run units the dashes have moved */
    public void line(float x0, float y0, float x1, float y1, float width, int rgb, float alpha, float dash, float duty, float run) {
        if (alpha * gain < 0.004F) return;
        float ax = px(x0, y0), ay = py(x0, y0), bx = px(x1, y1), by = py(x1, y1), dx = bx - ax, dy = by - ay;
        float length = (float) Math.sqrt(dx * dx + dy * dy), half = stroke(width);
        if (length < 1.0E-3F) { dx = 1; dy = 0; } else { dx /= length; dy /= length; }
        float reach = half + 3.6F * view.unit();
        color(rgb, alpha);
        put(p1, dash * scale, duty, -run * scale, 0);
        put(p2, 0, 0, 0, 0);
        put(p0, 0, 0, length / 2, half);
        box(now.under, LINE_SHADE, (ax + bx) / 2, (ay + by) / 2, length / 2 + reach, reach, dx, dy, 0);
        box(now.light, LINE, (ax + bx) / 2, (ay + by) / 2, length / 2 + reach, reach, dx, dy, 0);
    }

    /** A thin line without a shadow, for figures of many lines. */
    public void hair(float x0, float y0, float x1, float y1, float width, int rgb, float alpha) {
        if (alpha * gain < 0.004F) return;
        float ax = px(x0, y0), ay = py(x0, y0), bx = px(x1, y1), by = py(x1, y1), dx = bx - ax, dy = by - ay;
        float length = (float) Math.sqrt(dx * dx + dy * dy), half = stroke(width);
        if (length < 0.2F) return;
        color(rgb, alpha);
        put(p1, 0, 1, 0, 0);
        put(p2, 0, 0, 0, 0);
        put(p0, 0, 0, length / 2, half);
        box(now.light, LINE, (ax + bx) / 2, (ay + by) / 2, length / 2 + half + 1, half + 1.5F * view.unit(), dx / length, dy / length, 0);
    }

    public void dot(float x, float y, float radius, int rgb, float alpha) { line(x, y, x, y, radius * 2 * scale / view.unit(), rgb, alpha); }

    /** Part of a circle, angles clockwise from straight up. */
    public void arc(float cx, float cy, float radius, float from, float to, float width, int rgb, float alpha) {
        if (alpha * gain < 0.004F || radius * scale < 0.5F) return;
        color(rgb, alpha);
        float half = stroke(width), span = Math.min(PI, Math.abs(to - from) / 2);
        put(p1, (from + to) / 2 + tilt(), span, 0, 0);
        put(p2, 0, 0, 0, 0);
        put(p0, 0, 0, radius * scale, half);
        float reach = half + 3.6F * view.unit();
        bow(now.under, ARC_SHADE, cx, cy, radius, from, to, reach);
        bow(now.light, ARC, cx, cy, radius, from, to, reach);
    }

    public void circle(float cx, float cy, float radius, float width, int rgb, float alpha) { arc(cx, cy, radius, 0, TAU, width, rgb, alpha); }

    private float tilt() { return (float) Math.atan2(sin, cos); }

    /** The quads that cover part of a ring; {@code reach} pixels to both sides and past the ends. */
    private void bow(FieldMesh mesh, int kind, float cx, float cy, float radius, float from, float to, float reach) {
        float r = radius * scale, x = px(cx, cy), y = py(cx, cy), more = Math.min(1.2F, reach / Math.max(r, 1)), tilt = tilt();
        float a = Math.min(from, to) + tilt - more, b = Math.max(from, to) + tilt + more;
        if (b - a > TAU) b = a + TAU;
        int n = Math.max(1, (int) Math.ceil((b - a) / 0.42F));
        float step = (b - a) / n, outer = (r + reach) / (float) Math.cos(step / 2), inner = Math.max(0, r - reach);
        for (int i = 0; i < n; i++) {
            float a0 = a + i * step, a1 = a0 + step, s0 = (float) Math.sin(a0), c0 = (float) -Math.cos(a0), s1 = (float) Math.sin(a1), c1 = (float) -Math.cos(a1);
            corner(mesh, kind, x + s0 * inner, y + c0 * inner, s0 * inner, c0 * inner);
            corner(mesh, kind, x + s0 * outer, y + c0 * outer, s0 * outer, c0 * outer);
            corner(mesh, kind, x + s1 * outer, y + c1 * outer, s1 * outer, c1 * outer);
            corner(mesh, kind, x + s0 * inner, y + c0 * inner, s0 * inner, c0 * inner);
            corner(mesh, kind, x + s1 * outer, y + c1 * outer, s1 * outer, c1 * outer);
            corner(mesh, kind, x + s1 * inner, y + c1 * inner, s1 * inner, c1 * inner);
        }
    }

    /**
     * A gauge along a line, from its first end.
     *
     * @param thick     half its height
     * @param full      0..1 how far it is lit
     * @param next      0..1 a second value, shown weaker where it goes past the first (what was just lost, or what comes next)
     * @param coherence how sharp a {@link #WAVE} gauge is
     * @param drift     units the pattern has run
     */
    public void band(float x0, float y0, float x1, float y1, float thick, int order, float full, float next, float coherence, float drift, int rgb, float alpha) {
        if (alpha * gain < 0.004F) return;
        float ax = px(x0, y0), ay = py(x0, y0), bx = px(x1, y1), by = py(x1, y1), dx = bx - ax, dy = by - ay, length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 1) return;
        color(rgb, alpha);
        gauge(thick, order, full, next, coherence, drift);
        put(p0, 0, 0, length, p0[3]);
        p1[0] = p1[1] = 0;
        float reach = p0[3] * 1.8F + 2 * view.unit();
        box(now.light, BAND, (ax + bx) / 2, (ay + by) / 2, length / 2 + 2, reach, dx / length, dy / length, length / 2);
    }

    /** A gauge along part of a circle, from {@code from} towards {@code to}. */
    public void bow(float cx, float cy, float radius, float from, float to, float thick, int order, float full, float next, float coherence, float drift, int rgb, float alpha) {
        if (alpha * gain < 0.004F || Math.abs(to - from) < 1.0E-4F) return;
        color(rgb, alpha);
        gauge(thick, order, full, next, coherence, drift);
        put(p0, 0, 0, radius * scale, p0[3]);
        p1[0] = from + tilt();
        p1[1] = to - from;
        bow(now.light, BOW, cx, cy, radius, from, to, p0[3] * 1.8F + 2 * view.unit());
    }

    /** Units from one line of a {@link #WAVE} gauge to the next. */
    public float pitch = PITCH;
    public static final float PITCH = 3.1F;

    private void gauge(float thick, int order, float full, float next, float coherence, float drift) {
        p0[3] = thick * scale;
        put(p1, 0, 0, Math.max(0, Math.min(1, coherence)), order);
        put(p2, Math.max(0, Math.min(1, full)), Math.max(0, Math.min(1, next)), drift * scale, pitch * scale);
    }

    /** Glass under words; its rim is lit from the left. */
    public void plate(float x, float y, float w, float h, int order, int rgb, float alpha) { plate(x, y, w, h, order, rgb, alpha, 0.62F); }

    public void plate(float x, float y, float w, float h, int order, int rgb, float alpha, float dark) {
        if (alpha * gain < 0.004F) return;
        color(rgb, alpha);
        float hx = w * scale / 2, hy = h * scale / 2;
        put(p0, 0, 0, hx, hy);
        put(p1, (order == WAVE ? 2.6F : 3.4F) * view.unit(), 0.85F, dark, order);
        put(p2, 0, 0, 0, 0);
        box(now.under, PLATE, px(x + w / 2, y + h / 2), py(x + w / 2, y + h / 2), hx + 2, hy + 2, cos, sin, 0);
    }

    /** A soft shadow behind words. */
    public void soften(float x, float y, float w, float h, float alpha) {
        if (alpha * gain < 0.004F) return;
        color(0, alpha);
        float hx = w * scale / 2, hy = h * scale / 2, out = 5 * view.unit();
        put(p0, 0, 0, hx, hy);
        put(p1, out, 0, 0, 0);
        put(p2, 0, 0, 0, 0);
        box(now.under, SOFT, px(x + w / 2, y + h / 2), py(x + w / 2, y + h / 2), hx + out, hy + out, cos, sin, 0);
    }

    /** A filled area with up to four corners in order (repeat the last one for a triangle); no shadow. */
    public void fill(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int rgb, float alpha) {
        if (alpha * gain < 0.004F) return;
        float[] x = {px(x0, y0), px(x1, y1), px(x2, y2), px(x3, y3)}, y = {py(x0, y0), py(x1, y1), py(x2, y2), py(x3, y3)};
        float area = 0;
        for (int i = 0; i < 4; i++) area += x[i] * y[(i + 1) % 4] - x[(i + 1) % 4] * y[i];
        if (Math.abs(area) < 0.2F) return;
        float side = Math.signum(area);
        color(rgb, alpha);
        put(p1, 0, 0, 0, 0);
        put(p2, 0, 0, 0, 0);
        for (int c : FILL_CORNERS) {
            for (int e = 0; e < 4; e++) {   // how far this corner is inside each edge
                float ex = x[(e + 1) % 4] - x[e], ey = y[(e + 1) % 4] - y[e], l = (float) Math.sqrt(ex * ex + ey * ey);
                p0[e] = l < 0.01F ? 1.0E4F : side * (ex * (y[c] - y[e]) - ey * (x[c] - x[e])) / l;
            }
            now.light.vertex(x[c], y[c], FILL, color, p0, p1, p2);
        }
    }

    private static final int[] FILL_CORNERS = {0, 1, 2, 0, 2, 3};

    public void rect(float x, float y, float w, float h, int rgb, float alpha) { fill(x, y, x + w, y, x + w, y + h, x, y + h, rgb, alpha); }
    public void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int rgb, float alpha) { fill(x0, y0, x1, y1, x2, y2, x2, y2, rgb, alpha); }

    /** Four corners round a box. */
    public void corners(float x, float y, float w, float h, float length, float width, int rgb, float alpha) {
        float l = Math.min(length, Math.min(w, h) * 0.4F);
        for (int i = 0; i < 4; i++) {
            float cx = (i & 1) == 0 ? x : x + w, cy = (i & 2) == 0 ? y : y + h, sx = (i & 1) == 0 ? l : -l, sy = (i & 2) == 0 ? l : -l;
            line(cx, cy, cx + sx, cy, width, rgb, alpha);
            line(cx, cy, cx, cy + sy, width, rgb, alpha);
        }
    }

    // ------------------------------------------------------------------ digits and words

    /** How wide {@code text} is; only the signs of {@link HudGlyphs}. */
    public float digits(String text, float height) {
        float w = 0;
        for (int i = 0; i < text.length(); i++) {
            int g = HudGlyphs.index(text.charAt(i));
            w += (g < 0 ? 3 : HudGlyphs.width(g)) + SPACE;
        }
        return Math.max(0, w - SPACE) * height / 10;
    }

    private static final float SPACE = 2.4F;

    /**
     * Digits as strokes; returns where they end.
     *
     * @param align 0 from x on, 0.5 round it, 1 up to it
     * @param y     their top
     */
    public float digits(String text, float x, float y, float height, float align, int rgb, float alpha) {
        float at = x - digits(text, height) * align, k = height / 10;
        if (alpha * gain < 0.004F) return at + digits(text, height);
        rgb = legible(toned(rgb));
        float width = stroke(Math.max(0.55F, height * 0.115F) * scale / view.unit()), tall = height * scale / 10, reach = width + 3 * view.unit();
        for (int i = 0; i < text.length(); i++) {
            int g = HudGlyphs.index(text.charAt(i));
            float w = g < 0 ? 3 : HudGlyphs.width(g);
            if (g >= 0) {
                color(rgb, alpha);
                put(p1, HudGlyphs.first(g), HudGlyphs.count(g), 0, 0);
                put(p2, 0, 0, 0, 0);
                float left = px(at, y), top = py(at, y);
                for (FieldMesh m : new FieldMesh[]{now.under, now.light}) {
                    put(p0, 0, 0, width, tall);
                    for (int c : TWO_TRIANGLES) {
                        float lx = (c & 1) == 0 ? -reach : w * tall + reach, ly = (c & 2) == 0 ? -reach - 0.6F * tall : 10.6F * tall + reach;
                        corner(m, m == now.under ? GLYPH_SHADE : GLYPH, left + lx * cos - ly * sin, top + lx * sin + ly * cos, lx, ly);
                    }
                }
            }
            at += (w + SPACE) * k;
        }
        return at - SPACE * k;
    }

    /** The width of words of about {@code size} units, in units of the frame. */
    public float width(Object text, float size) { return measure.width(text) * step(size) / scale; }
    /** The height words of about {@code size} units really have, in units of the frame. */
    public float height(float size) { return 16F * step(size) / scale; }
    private float step(float size) { return view.step(size * scale / view.unit()); }

    /** Words with a soft shadow; {@code align} as in {@link #digits}; returns where they end. */
    public float text(Object text, float x, float y, float size, float align, int rgb, float alpha) {
        float w = width(text, size), left = x - w * align;
        if (alpha * gain < 0.02F || w <= 0) return left + w;
        soften(left + 1, y + height(size) * 0.2F, Math.max(0.1F, w - 2), height(size) * 0.6F, 0.50F * alpha);
        return plain(text, left, y, size, 0, legible(toned(rgb)), alpha);
    }

    /** Blue words before a blue sky: closer to white. */
    static int legible(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        return b <= r + 40 ? rgb : (r + 255) / 2 << 16 | (g + 255) / 2 << 8 | (b + 255) / 2;
    }

    /** Words on glass: no shadow of their own. */
    public float plain(Object text, float x, float y, float size, float align, int rgb, float alpha) {
        float w = width(text, size), left = x - w * align;
        if (alpha * gain >= 0.02F && w > 0) words.add(new Word(text, Math.round(px(left, y)), Math.round(py(left, y)), step(size), toned(rgb), Math.min(1, alpha * gain)));
        return left + w;
    }

    // ------------------------------------------------------------------ the rim of the view

    /**
     * An event at the rim of the view.
     *
     * @param from      where it comes from, clockwise from straight ahead (up)
     * @param sector    half the width of the sector; {@code PI} is all round
     * @param deep      0..1 how far it reaches in from the rim
     * @param age       seconds since it began
     * @param amount    waves: how far they run, in half screens; dark: how much it covers; lids: how far they are open ({@code deep} 1: they shut, 2: they open again)
     */
    public void rim(int kind, int order, float from, float sector, float deep, float coherence, float age, float amount, int rgb, float alpha) {
        if (alpha * gain < 0.004F) return;
        color(rgb, alpha);
        float aspect = view.pxW() / (float) view.pxH();
        put(p1, from, sector, deep, coherence);
        put(p2, order, age, kind, amount);
        for (int c : TWO_TRIANGLES) {
            float sx = (c & 1) == 0 ? 0 : 1, sy = (c & 2) == 0 ? 0 : 1;
            put(p0, (sx * 2 - 1) * aspect, sy * 2 - 1, aspect, 0);
            rim.vertex(sx * view.pxW(), sy * view.pxH(), 0, color, p0, p1, p2);
        }
    }
}
