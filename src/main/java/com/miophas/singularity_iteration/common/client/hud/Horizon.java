// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import static com.miophas.singularity_iteration.common.client.hud.HudInk.PI;

import java.util.List;

/**
 * The state of the suit (0.1.11.444): one bent line at the foot of the view, broken by the hotbar. Left is what the wearer has,
 * right what it costs, and the two actions stand at the inner ends, where the hands are: the first key left, the second right.
 *
 * <p>The technology is told by the gauge itself: a grating of light for waves, cells that are there or not, relays that are closed or
 * open. No colour and no word is needed for it.
 */
public final class Horizon {
    private Horizon() {}

    /** One value. */
    public static final class Gauge {
        public int order, rgb = HudInk.REST;
        /** 0..1: the value, what it was a moment ago (or what comes next), and how sharp a wave is. */
        public float full, next, coherence = 1, drift;
        /** The number as text ({@link HudGlyphs}) and what it counts. */
        public String number = "";
        public Object name = "";
        /** Danger: it takes its colour everywhere, and pulses unless the wearer wants none of that. */
        public boolean alarm;
        /** Marks along it, 0..1; the prices of the actions. */
        public float[] marks = {};
        /** The marks are limits, not prices: it is bad to be past them. */
        public boolean limits;
        /** A few words at its far end, or null. */
        public Object note;
        public int noteRgb = HudInk.DIM;
    }

    /** One action. */
    public static final class Slot {
        public HudIcon icon = HudIcon.UNIT;
        public int order = HudInk.WAVE, rgb = HudInk.REST;
        public String key = "";
        public Object name = "", refusal;
        public boolean empty, ready, active;
        /** 0..1 of the wait that is over, the seconds left, and while active the share of time left. */
        public float charged = 1, seconds, left = 1;
        /** Seconds since it became ready, was used, was refused; large when never. */
        public float sinceReady = 99, sinceUse = 99, sinceRefusal = 99;
        /** Charges it keeps; {@code more}: how far the next one is. */
        public int charges, chargesMax;
        public float more, sinceCharge = 99;
    }

    /** What stands on one side, from the hotbar outwards. */
    public record Side(List<Slot> slots, List<Gauge> gauges) { }

    static final float RADIUS = 2600, SLOT = 11, ROW = 7.5F;

    /** @param extraLeft the off hand slot is there; @param extraRight the bar of the attack is there; @param names the names of the actions are shown */
    public static void draw(HudInk ink, Side left, Side right, boolean extraLeft, boolean extraRight, boolean names, boolean calm) {
        HudView v = ink.view;
        side(ink, left, -1, v.besideHotbar(extraLeft), v.reach(), names, calm);
        side(ink, right, 1, v.besideHotbar(extraRight), v.reach(), names, calm);
    }

    private static void side(HudInk ink, Side side, int s, float inner, float outer, boolean names, boolean calm) {
        HudView v = ink.view;
        float mid = v.w() / 2, foot = v.h() - 14, x = inner + SLOT + 2;
        // too narrow for a gauge beside the hotbar: everything moves up above the hearts
        if (outer - inner < 24 + 2 * SLOT * side.slots.size()) {
            foot = v.h() - v.gui(64);
            x = 40;
        }
        for (Slot slot : side.slots) {
            slot(ink, slot, mid + s * x, foot - 8 - rise(x), names);
            x += SLOT * 2 + 7;
        }
        if (side.slots.isEmpty()) x -= SLOT;
        int n = side.gauges.size();
        if (n == 0 || outer - x < 20) return;
        float from = x, to = Math.min(outer, x + 190);
        boolean words = to - from > 74;
        float cy = foot - RADIUS, line = foot - 8 - ROW * n - rise(from) - 9.5F, at = from, end = to;
        for (int i = 0; i < n; i++) {
            Gauge g = side.gauges.get(i);
            float beat = g.alarm && !calm ? 0.62F + 0.38F * (float) Math.sin(ink.time * 11) : 1, r = RADIUS - (n - 1 - i) * ROW, thick = i == 0 ? 2.5F : 1.9F;
            float a0 = PI - s * (float) Math.asin(from / r), a1 = PI - s * (float) Math.asin(to / r);
            ink.bow(mid, cy, r, a0, a1, thick, g.order, g.full, g.next, g.coherence, g.drift, g.rgb, 0.96F * beat);
            for (float m : g.marks) {
                float a = a0 + (a1 - a0) * m, sin = (float) Math.sin(a), cos = (float) -Math.cos(a);
                ink.line(mid + sin * (r - thick - 2.2F), cy + cos * (r - thick - 2.2F), mid + sin * (r + thick + 0.6F), cy + cos * (r + thick + 0.6F), 0.8F,
                    g.full >= m == g.limits ? HudInk.RED : g.limits ? HudInk.DIM : HudInk.REST, 0.8F);
            }
            if (!words && i > 0) continue;   // on a narrow screen the first number has to do
            // the numbers stand in one row, the first one largest, each with its word on the far side
            float tall = i == 0 ? 9 : 6.5F, y = line + (9 - tall), wide = ink.digits(g.number, tall), align = s < 0 ? 1 : 0;
            if (at + wide > (words ? end : to + 4)) break;
            ink.digits(g.number, mid + s * at, y, tall, align, i == 0 && !g.alarm ? HudInk.REST : g.rgb, 0.95F * beat);
            at += wide + 4;
            float size = 5.3F, w = ink.width(g.name, size);
            if (at + w < end) {
                ink.text(g.name, mid + s * at, line + 9.6F - ink.height(size), size, align, g.alarm ? g.rgb : HudInk.DIM, 0.9F * beat);
                at += w;
            }
            at += 11;
            Object said = g.note;
            if (said instanceof String long_ && long_.length() > 8 && end - at > 24) said = Roster.fit(ink, long_, size, end + 4 - at);   // a long one is cut, not left out
            float note = said == null ? 0 : ink.width(said, size);
            if (note > 0 && at + note < end + 6) {
                float e = Math.max(at, end - note);
                end = e - 8;
                ink.text(said, mid + s * e, line + 9.6F - ink.height(size) - rise(e) + rise(from), size, align, g.noteRgb, 0.9F);
            }
        }
    }

    /** How much higher the line is {@code x} units from the middle. */
    private static float rise(float x) { return x * x / (2 * RADIUS); }

    // ------------------------------------------------------------------ actions

    static void slot(HudInk ink, Slot s, float x, float y, boolean names) {
        float shake = s.sinceRefusal < 0.4F ? (float) Math.sin(s.sinceRefusal * 62) * (0.4F - s.sinceRefusal) * 6 : 0;
        ink.push();
        ink.move(x + shake, y);
        boolean refused = s.sinceRefusal < 0.55F, on = s.ready || s.active;
        int rgb = refused ? HudInk.RED : s.rgb;
        float r = SLOT;
        if (!s.empty) ink.soften(-r * 0.6F, -r * 0.6F, r * 1.2F, r * 1.2F, 0.5F);
        // the frame: dim all round, bright as far as it is charged
        frame(ink, s.order, r, 0, 1, 0.8F, rgb, s.empty ? 0.22F : 0.30F);
        if (!s.empty) {
            float share = s.active ? s.left : s.charged;
            if (share > 0.004F) frame(ink, s.order, r, 0, share, s.active ? 1.8F : 1.3F, on ? rgb : HudInk.DIM, on ? 0.98F : 0.8F);
            if (s.active) {   // it runs: a second front goes round
                float at = ink.time * 0.45F % 1;
                frame(ink, s.order, r + 3, at, at + 0.16F, 0.9F, rgb, 0.8F);
            }
            if (s.charged < 1 && s.seconds > 0.05F && !s.active) {
                s.icon.draw(ink, 0, 0, 0.95F, HudInk.DIM, 0.22F);
                ink.digits(number(s.seconds), 0, -3.6F, 7.2F, 0.5F, HudInk.REST, 0.95F);
            } else s.icon.draw(ink, 0, 0, 0.98F, on ? rgb : HudInk.DIM, on ? 1 : 0.5F);
        }
        // it came back: the frame falls into place; it was used: a front leaves
        if (s.sinceReady < 0.35F) {
            float k = s.sinceReady / 0.35F;
            frame(ink, s.order, r + 9 * (1 - k) * (1 - k), 0, 1, 1, HudInk.REST, k * (1 - k) * 3.2F);
        }
        if (s.sinceUse < 0.45F) {
            float k = s.sinceUse / 0.45F;
            frame(ink, s.order, r + 13 * (float) Math.sqrt(k), 0, 1, 1.4F * (1 - k) + 0.5F, rgb, 1 - k);
        }
        for (int i = 0; i < s.chargesMax; i++) {
            float mid = (i - (s.chargesMax - 1) * 0.5F) * 0.52F, part = i < s.charges ? 1 : i == s.charges ? s.more : 0;
            ink.arc(0, 0, r + 3.4F, mid - 0.2F, mid + 0.2F, 1.3F, rgb, 0.25F);
            if (part > 0.02F) ink.arc(0, 0, r + 3.4F, mid - 0.2F, mid - 0.2F + 0.4F * part, 1.3F, part < 1 ? HudInk.DIM : rgb, 0.95F);
            if (i == s.charges - 1 && s.sinceCharge < 0.4F) ink.arc(0, 0, r + 3.4F + 6 * s.sinceCharge, mid - 0.2F, mid + 0.2F, 1.6F, HudInk.REST, 1 - s.sinceCharge / 0.4F);
        }
        float small = 5, tall = ink.height(small);
        if (!s.key.isEmpty()) ink.text(s.key, 0, r + 9.5F - tall, small, 0.5F, on ? HudInk.REST : HudInk.DIM, s.empty ? 0.4F : 0.9F);
        if (s.sinceRefusal < 1.1F && s.refusal != null) ink.text(s.refusal, 0, -r - 3 - tall, small, 0.5F, HudInk.RED, Math.min(1, (1.1F - s.sinceRefusal) * 3));
        else if (!s.empty && (names || s.sinceUse < 1.2F)) ink.text(s.name, 0, -r - (s.chargesMax > 0 ? 6 : 3) - tall, small, 0.5F, names ? HudInk.DIM : rgb, names ? 0.85F : Math.min(1, (1.2F - s.sinceUse) * 3));
        ink.pop();
    }

    /** Below 10 with one decimal. */
    static String number(float seconds) {
        if (seconds >= 9.95F) return Integer.toString(Math.round(seconds));
        int t = Math.round(seconds * 10);
        return t / 10 + "." + t % 10;
    }

    /** Part of a ring, a hexagon or a square, from the top clockwise; shares may pass 1. */
    static void frame(HudInk ink, int order, float r, float from, float to, float width, int rgb, float alpha) {
        if (order == HudInk.WAVE) {
            ink.arc(0, 0, r, from * HudInk.TAU, to * HudInk.TAU, width, rgb, alpha);
            return;
        }
        int n = order == HudInk.CELL ? 6 : 4;
        float turn = order == HudInk.CELL ? 0 : PI / 4, big = order == HudInk.CELL ? r * 1.06F : r * 1.22F;
        // one side after the other; a square begins at the middle of its top
        float shift = order == HudInk.CELL ? 0 : 0.125F;
        for (int k = (int) Math.floor((from + shift) * n); k < (to + shift) * n; k++) {
            float a = Math.max(0, (from + shift) * n - k), b = Math.min(1, (to + shift) * n - k);
            if (b <= a) continue;
            float t0 = (k * HudInk.TAU / n) - turn, t1 = t0 + HudInk.TAU / n;
            float x0 = (float) Math.sin(t0) * big, y0 = (float) -Math.cos(t0) * big, x1 = (float) Math.sin(t1) * big, y1 = (float) -Math.cos(t1) * big;
            ink.line(x0 + (x1 - x0) * a, y0 + (y1 - y0) * a, x0 + (x1 - x0) * b, y0 + (y1 - y0) * b, width, rgb, alpha);
        }
    }
}
