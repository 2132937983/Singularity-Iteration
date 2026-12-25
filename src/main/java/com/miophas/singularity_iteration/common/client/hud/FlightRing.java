// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import com.miophas.singularity_iteration.common.util.Quantity;
import static com.miophas.singularity_iteration.common.client.hud.HudInk.PI;

import java.util.Locale;

/**
 * The instrument of maneuver flight (0.1.11.444): one ring round the aim point. Speed on the left, height on the right, heading on
 * top, energy below; the middle belongs to the world. The ring lives with the flight: its light runs with the way flown, its lines
 * crowd before the barrier, it draws together with speed, and it goes blue when the flyer gains and red when they lose speed.
 *
 * <p>The three kinds of core fly differently and look different: the solar arrays have the plain ring, the propulsion core carries
 * its thrust as teeth outside of it, and the graviton core has no thrust at all but a well whose rings are pulled inwards.
 */
public final class FlightRing {
    private FlightRing() {}

    public static final int PLAIN = 0, WELL = 1, THRUST = 2;

    /** What the ring shows; filled by the caller for each picture. */
    public static final class State {
        public int core = PLAIN;
        /** Kilometres an hour; 0..1 of the top speed; where on that scale the barrier stands. */
        public float kmh, share, barrier = 0.6F;
        /** Speed over the speed of the barrier; how much of the slipstream is there; 0..1 throttle. */
        public float phase, slip, throttle;
        /** -1..1: loses or gains speed. */
        public float gain;
        /** Blocks flown (only its change counts), load in g. */
        public float way, load;
        /** Height in the world, over ground (128 and more: far), climb in blocks a second. */
        public float height, ground = 128, climb;
        /** 0..1 left, and for how many seconds at this rate (negative: does not fall). */
        public float energy = 1, lasts = -1;
        /** Degrees, 0 north, clockwise. */
        public float heading;
        public Object[] winds = {"N", "E", "S", "W"};
        public Object mode = "", hold;
        /** 0 none, 1 near, 2 pull up. */
        public int terrain;
        public Object terrainWord;
        /** Seconds since the barrier was passed, since the slipstream caught. */
        public float sinceBreach = 99, sinceSlip = 99;
        /** What belongs to the view of the flyer: only in first person. Places are GUI pixels; NaN: not in view. */
        public boolean inside;
        public float pathX = Float.NaN, pathY, horizonX0 = Float.NaN, horizonY0, horizonX1, horizonY1;
        /** The way the autopilot takes, as x, y pairs in GUI pixels; NaN for one behind. */
        public float[] way_ = {};
    }

    /** Its radius at rest on a normal screen. */
    public static final float LARGEST = 98;

    /** The radius at rest: on a small screen, or with a large visor, it leaves room for what goes round it. */
    public static float base(HudView v) { return Math.min(LARGEST, Math.min(v.h() * 0.275F, v.w() * 0.22F)); }

    /** The radius of the ring in units. */
    public static float radius(HudView v, State s) {
        float r = base(v), hit = s.sinceBreach < 0.7F ? (float) Math.sin(s.sinceBreach * 18) * (float) Math.exp(-s.sinceBreach * 6) : 0;
        return r * (1 - 0.09F * Math.min(1, s.phase) - 0.04F * s.slip + 0.10F * hit);
    }

    public static void draw(HudInk ink, State s, float cx, float cy, float dim, boolean calm) {
        float r = radius(ink.view, s);
        // at rest only its four joints are left: the mode is still on
        if (dim < 0.98F) for (int k = 0; k < 4; k++) ink.arc(cx, cy, r, PI / 4 + k * PI / 2 - 0.05F, PI / 4 + k * PI / 2 + 0.05F, 1.2F, HudInk.REST, 0.42F * (1 - dim));
        ink.push();
        ink.fade(dim);
        int tone = tone(ink, s.gain);
        speed(ink, s, cx, cy, r, tone);
        height(ink, s, cx, cy, r, calm);
        heading(ink, s, cx, cy, r, tone);
        energy(ink, s, cx, cy, r, calm);
        if (s.core == WELL) well(ink, s, cx, cy, r, tone);
        else if (s.core == THRUST) thrust(ink, s, cx, cy, r, calm);
        if (s.slip > 0.02F) {   // in the slipstream the light runs round the whole ring
            for (int k = 0; k < 4; k++) {
                float a = k * PI / 2 + PI / 4;
                ink.bow(cx, cy, r + 5.5F, a - 0.72F, a + 0.72F, 1.2F, HudInk.WAVE, 1, 1, 0.9F, -s.way * 1.7F, k % 2 == 0 ? HudInk.BLUE : HudInk.REST, 0.75F * s.slip);
            }
        }
        for (float since : new float[]{s.sinceBreach, s.sinceSlip}) if (since < 0.6F) {
            float k = since / 0.6F;
            ink.circle(cx, cy, r * (1 + 1.5F * k), 2.4F * (1 - k) + 0.4F, HudInk.REST, (1 - k) * (1 - k));
            ink.circle(cx, cy, r * (1 + 1.1F * k), 1.2F, HudInk.BLUE, 0.7F * (1 - k) * (1 - k));
        }
        ink.pop();
        if (s.terrain > 0) terrain(ink, s, cx, cy, r, calm);
    }

    /** Cold white at rest, bluer the harder it gains, redder the harder it brakes. */
    private static int tone(HudInk ink, float gain) { return ink.blend(HudInk.REST, gain >= 0 ? HudInk.BLUE : HudInk.RED, Math.min(1, Math.abs(gain))); }

    public static int mix(int a, int b, float k) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k), g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k);
        return r << 16 | g << 8 | Math.round((a & 255) + ((b & 255) - (a & 255)) * k);
    }

    /** Half the angle of the side arcs. */
    private static final float HALF = 0.70F;

    private static void speed(HudInk ink, State s, float cx, float cy, float r, int tone) {
        float from = PI * 1.5F - HALF, to = PI * 1.5F + HALF, wall = from + (to - from) * s.barrier;
        // before the barrier the lines lose their order, behind it they are razor sharp
        float near = Math.max(0, 1 - Math.abs(s.phase - 1) / 0.22F), clear = s.phase > 1 ? 1 : 0.92F - 0.5F * near;
        ink.bow(cx, cy, r, from, to, 2.7F, HudInk.WAVE, s.share, s.share, clear, -s.way * 1.3F, tone, 1);
        for (int k = 0; k < 2; k++) {   // the wall: two strokes, open once it is passed
            float w = wall + (k == 0 ? -1 : 1) * (s.phase >= 1 ? 0.030F : 0.012F), sin = (float) Math.sin(w), cos = (float) -Math.cos(w);
            ink.line(cx + sin * (r - 5), cy + cos * (r - 5), cx + sin * (r + 5), cy + cos * (r + 5), 1, HudInk.REST, 0.55F + 0.45F * near);
        }
        if (s.core != WELL && s.throttle > 0.01F) ink.arc(cx, cy, r - 6.5F, from, from + (to - from) * s.throttle, 0.9F, tone, 0.7F);
        float x = cx - r - 10;
        ink.digits(Integer.toString(Math.round(s.kmh)), x, cy - 8, 14, 1, HudInk.REST, 0.98F);
        float size = 5, tall = ink.height(size);
        ink.text("km/h", x, cy + 9, size, 1, HudInk.DIM, 0.85F);
        if (s.phase > 0.35F) {   // the phase number: 1 is the barrier
            int rgb = s.phase >= 1 ? HudInk.BLUE : HudInk.DIM;
            String phi = fixed(s.phase, 2);
            ink.digits(phi, x, cy + 9 + tall * 1.5F - 2, 6, 1, rgb, 0.95F);
            ink.text("\u03c6", x - ink.digits(phi, 6) - 2.5F, cy + 8 + tall, size, 1, rgb, 0.95F);
        }
        if (s.load >= 2.5F) {
            int rgb = s.load >= 6.5F ? HudInk.RED : s.load >= 4 ? HudInk.AMBER : HudInk.REST;
            float g = ink.text("g", x, cy - 13 - tall, size, 1, rgb, 0.9F) - ink.width("g", size) - 2;
            ink.digits(fixed(s.load, 1), g, cy - 13 - tall * 0.5F - 3, 6.5F, 1, rgb, 0.95F);
        }
    }

    /** Doubling heights take equal parts of the arc: what is near the ground counts most. */
    private static float ladder(float blocks) { return Math.max(0, Math.min(1, (float) (Math.log(1 + blocks) / Math.log(129)))); }

    private static void height(HudInk ink, State s, float cx, float cy, float r, boolean calm) {
        float from = PI * 0.5F + HALF, to = PI * 0.5F - HALF;   // from below upwards
        float at = ladder(s.ground);
        int rgb = s.terrain == 2 ? HudInk.RED : s.terrain == 1 || s.ground < 8 && s.kmh > 90 ? HudInk.AMBER : HudInk.REST;
        ink.arc(cx, cy, r, to, from, 0.8F, HudInk.DIM, 0.45F);
        for (int k = 4; k <= 64; k *= 2) {
            float a = from + (to - from) * ladder(k), sin = (float) Math.sin(a), cos = (float) -Math.cos(a);
            ink.line(cx + sin * r, cy + cos * r, cx + sin * (r + (k == 16 ? 5 : 3)), cy + cos * (r + (k == 16 ? 5 : 3)), 0.8F, HudInk.DIM, 0.7F);
        }
        // the ground from below, the flyer as a pointer on it, the climb as a tail
        if (s.ground < 128) ink.arc(cx, cy, r, from + (to - from) * at, from, 2, rgb, 0.85F);
        float a = from + (to - from) * at, sin = (float) Math.sin(a), cos = (float) -Math.cos(a), beat = s.terrain == 2 && !calm ? 0.6F + 0.4F * (float) Math.sin(ink.time * 18) : 1;
        ink.line(cx + sin * (r - 7), cy + cos * (r - 7), cx + sin * (r - 2), cy + cos * (r - 2), 1.8F, rgb, beat);
        float tail = Math.max(-0.42F, Math.min(0.42F, s.climb * 0.011F));
        if (Math.abs(tail) > 0.02F) ink.arc(cx, cy, r - 6.5F, a - tail, a, 0.9F, s.climb < -15 ? HudInk.RED : tone(ink, -0.4F * Math.signum(tail)), 0.8F);
        float x = cx + r + 10;
        ink.digits(Integer.toString(Math.round(s.height)), x, cy - 8, 14, 0, HudInk.REST, 0.98F);
        float size = 5, tall = ink.height(size), y = cy + 9 + tall * 0.5F - 3;
        float end = s.ground < 127.5F ? ink.text("m", ink.digits(Integer.toString(Math.round(s.ground)), x, y, 6, 0, rgb == HudInk.REST ? HudInk.DIM : rgb, 0.95F) + 1.5F,
            cy + 9, size, 0, HudInk.DIM, 0.85F) + 6 : x;
        if (Math.abs(s.climb) > 0.5F) ink.digits((s.climb > 0 ? "\u25b2" : "\u25bc") + Math.round(Math.abs(s.climb)), end, y, 6, 0, s.climb < -15 ? HudInk.RED : HudInk.DIM, 0.95F);
    }

    private static void heading(HudInk ink, State s, float cx, float cy, float r, int tone) {
        float half = 0.46F, view = 50;   // degrees to each side
        for (int d = (int) Math.ceil((s.heading - view) / 10) * 10; d <= s.heading + view; d += 10) {
            float off = (d - s.heading) / view, a = off * half, edge = 1 - off * off, sin = (float) Math.sin(a), cos = (float) -Math.cos(a);
            int turn = Math.floorMod(d, 360);
            boolean wind = turn % 90 == 0;
            float l = wind ? 0 : turn % 30 == 0 ? 4.5F : 2.4F;
            if (l > 0) ink.line(cx + sin * (r - 1), cy + cos * (r - 1), cx + sin * (r - 1 + l), cy + cos * (r - 1 + l), 0.9F, HudInk.REST, 0.85F * edge);
            else {
                float tall = ink.height(5.5F);
                ink.text(s.winds[turn / 90], cx + sin * (r + 3), cy + cos * (r + 3) - tall / 2, 5.5F, 0.5F, HudInk.REST, edge);
            }
        }
        ink.line(cx - 2.6F, cy - r + 7.5F, cx, cy - r + 3.5F, 1.2F, tone, 0.95F);
        ink.line(cx + 2.6F, cy - r + 7.5F, cx, cy - r + 3.5F, 1.2F, tone, 0.95F);
        int h = Math.floorMod(Math.round(s.heading), 360);
        ink.digits((h < 10 ? "00" : h < 100 ? "0" : "") + h, cx, cy - r + 11, 6.5F, 0.5F, HudInk.DIM, 0.95F);
        float size = 5.5F, tall = ink.height(size), y = cy - r - 10 - tall;
        ink.text(s.mode, cx, y, size, 0.5F, tone, 0.95F);
        if (s.hold == null) return;
        ink.text(s.hold, cx, y - tall - 1, size, 0.5F, HudInk.BLUE, 0.95F);
        for (int k = 0; k < 4; k++) {   // held: the four gaps of the ring are closed
            float a = PI / 4 + k * PI / 2;
            ink.arc(cx, cy, r, a - 0.10F, a + 0.10F, 2, HudInk.BLUE, 0.9F);
        }
    }

    private static void energy(HudInk ink, State s, float cx, float cy, float r, boolean calm) {
        float half = 0.46F;
        boolean low = s.energy < 0.2F;
        int rgb = s.energy < 0.08F ? HudInk.RED : low ? HudInk.AMBER : HudInk.REST;
        ink.bow(cx, cy, r, PI + half, PI - half, 1.9F, HudInk.WAVE, s.energy, s.energy, low ? 0.5F : 0.85F, 0, rgb, 0.9F * (low && !calm ? 0.7F + 0.3F * (float) Math.sin(ink.time * 9) : 1));
        String text = s.lasts < 0 || s.lasts > 5999 ? Quantity.percent(s.energy) : (int) s.lasts / 60 + ":" + ((int) s.lasts % 60 < 10 ? "0" : "") + (int) s.lasts % 60;
        ink.digits(text, cx, cy + r + 6, 6.5F, 0.5F, rgb == HudInk.REST ? HudInk.DIM : rgb, 0.95F);
    }

    /** The propulsion core: thrust as teeth, lit one after the other. */
    private static void thrust(HudInk ink, State s, float cx, float cy, float r, boolean calm) {
        for (int side = -1; side <= 1; side += 2) for (int k = 0; k < 7; k++) {
            float a = PI + side * (0.60F + 0.055F * k), on = Math.max(0, Math.min(1, s.throttle * 7 - k)), sin = (float) Math.sin(a), cos = (float) -Math.cos(a), l = 4 + 1.1F * k;
            float flow = on > 0 && !calm ? 0.75F + 0.25F * (float) Math.sin(ink.time * 24 - k * 1.3F) : 1;
            ink.line(cx + sin * (r + 1), cy + cos * (r + 1), cx + sin * (r + 1 + l), cy + cos * (r + 1 + l), 1.5F, on > 0 ? ink.blend(HudInk.REST, HudInk.AMBER, 0.65F) : HudInk.DIM, on > 0 ? on * flow : 0.3F);
        }
    }

    /** The graviton core: rings that fall into the direction of flight. */
    private static void well(HudInk ink, State s, float cx, float cy, float r, int tone) {
        ink.circle(cx, cy, r, 0.6F, HudInk.REST, 0.22F);
        float deep = Math.max(0.08F, s.share), run = s.way * 0.06F;
        for (int k = 0; k < 4; k++) {
            float u = (k + run) / 4 - (float) Math.floor((k + run) / 4), at = r * (1 - 0.42F * deep * u * (2 - u));
            float a = (float) Math.sin(u * PI) * (0.18F + 0.42F * deep);
            for (int q = 0; q < 4; q++) ink.arc(cx, cy, at, PI / 4 + q * PI / 2 - 0.17F, PI / 4 + q * PI / 2 + 0.17F, 0.9F, tone, a);
        }
    }

    private static void terrain(HudInk ink, State s, float cx, float cy, float r, boolean calm) {
        int rgb = s.terrain == 2 ? HudInk.RED : HudInk.AMBER;
        float beat = s.terrain == 2 && !calm ? 0.6F + 0.4F * (float) Math.sin(ink.time * 18) : 0.95F;
        // the ground comes up from below
        for (int k = 0; k < (s.terrain == 2 ? 3 : 1); k++) {
            float y = cy + 30 + k * 6 - (s.terrain == 2 ? 4 * (ink.time * 3 % 1) : 0);
            ink.line(cx - 13 + k * 2, y + 5, cx, y, 1.9F, rgb, beat * (1 - 0.25F * k));
            ink.line(cx + 13 - k * 2, y + 5, cx, y, 1.9F, rgb, beat * (1 - 0.25F * k));
        }
        if (s.terrainWord != null) ink.text(s.terrainWord, cx, cy + 52, 6, 0.5F, rgb, beat);
    }

    /** What lies on the world: the horizon, where the flight goes, the way of the autopilot. It does not swing with the visor. */
    public static void world(HudInk ink, State s, float cx, float cy) {
        if (!s.inside) return;
        HudView v = ink.view;
        float k = v.guiScale() / v.unit();
        if (!Float.isNaN(s.horizonX0)) {
            float x0 = s.horizonX0 * k, y0 = s.horizonY0 * k, x1 = s.horizonX1 * k, y1 = s.horizonY1 * k, dx = x1 - x0, dy = y1 - y0, l = (float) Math.sqrt(dx * dx + dy * dy);
            if (l > 1) {
                dx /= l;
                dy /= l;
                // where it is nearest to the middle; free there
                float t = (cx - x0) * dx + (cy - y0) * dy, mx = x0 + dx * t, my = y0 + dy * t;
                for (int side = -1; side <= 1; side += 2) {
                    ink.line(mx + side * dx * 34, my + side * dy * 34, mx + side * dx * 64, my + side * dy * 64, 0.9F, HudInk.REST, 0.5F);
                    ink.line(mx + side * dx * 34, my + side * dy * 34, mx + side * dx * 34 - dy * 4, my + side * dy * 34 + dx * 4, 0.9F, HudInk.REST, 0.5F);
                }
            }
        }
        float lx = Float.NaN, ly = 0;
        for (int i = 0; i + 1 < s.way_.length; i += 2) {
            float x = s.way_[i] * k, y = s.way_[i + 1] * k, a = 0.85F - 0.06F * i, w = Math.max(2.4F, 7.5F - 0.7F * i);
            if (Float.isNaN(x)) {
                lx = Float.NaN;
                continue;
            }
            if (!Float.isNaN(lx)) ink.line(lx, ly, x, y, 0.8F, HudInk.BLUE, a * 0.6F, 4, 0.5F, ink.time * 10);
            ink.line(x - w, y + w * 0.5F, x, y, 1.2F, HudInk.BLUE, a);
            ink.line(x + w, y + w * 0.5F, x, y, 1.2F, HudInk.BLUE, a);
            lx = x;
            ly = y;
        }
        ink.line(cx - 13, cy, cx - 7, cy, 1.1F, HudInk.REST, 0.85F);
        ink.line(cx + 7, cy, cx + 13, cy, 1.1F, HudInk.REST, 0.85F);
        if (Float.isNaN(s.pathX)) return;
        float x = Math.max(24, Math.min(v.w() - 24, s.pathX * k)), y = Math.max(24, Math.min(v.h() - 24, s.pathY * k)), dx = x - cx, dy = y - cy, far = (float) Math.sqrt(dx * dx + dy * dy);
        int tone = tone(ink, s.gain);
        // how far the flight slides off the nose
        if (far > 22) ink.line(cx + dx / far * 9, cy + dy / far * 9, x - dx / far * 7, y - dy / far * 7, 0.7F, tone, 0.45F, 3, 0.5F, 0);
        ink.circle(x, y, 4.6F, 1.2F, tone, 0.95F);
        ink.line(x - 11, y, x - 4.6F, y, 1.1F, tone, 0.9F);
        ink.line(x + 4.6F, y, x + 11, y, 1.1F, tone, 0.9F);
        ink.line(x, y - 4.6F, x, y - 8.5F, 1.1F, tone, 0.9F);
    }

    static String fixed(float v, int places) { return String.format(Locale.ROOT, places == 1 ? "%.1f" : "%.2f", v); }

}
