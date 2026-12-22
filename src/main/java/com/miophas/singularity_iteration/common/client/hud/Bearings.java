// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import static com.miophas.singularity_iteration.common.client.hud.HudInk.PI;
import static com.miophas.singularity_iteration.common.client.hud.HudInk.TAU;

/**
 * Everything that has a direction, on one ring round the aim point (0.1.11.444): who hunts the wearer, what flies at them, what is
 * about to blow, where the squad is. One place to look, and the form says what it is. What lies close together becomes one mark
 * with a number.
 */
public final class Bearings {
    public enum Kind {
        /** It sees the wearer. */ WATCH(HudInk.AMBER),
        /** It comes. */ HUNTER(HudInk.RED),
        /** A shot that will pass. */ SHOT(HudInk.AMBER),
        /** A shot that will hit. */ HIT(HudInk.RED),
        /** A charge. */ BLAST(HudInk.AMBER),
        /** One of the squad, out of view. */ ALLY(0x7FD8FF);

        final int rgb;
        Kind(int rgb) { this.rgb = rgb; }
    }

    private static final int MOST = 40;
    private static final float TOGETHER = 0.17F;

    private final Kind[] kind = new Kind[MOST];
    private final float[] at = new float[MOST], near = new float[MOST], value = new float[MOST];
    private final int[] many = new int[MOST], rgb = new int[MOST];
    private final Object[] word = new Object[MOST];
    private int size;
    /** Where to step to get out of the way of a shot; NaN for nowhere. */
    public float evade = Float.NaN;
    public Object evadeWord;

    public void clear() {
        size = 0;
        evade = Float.NaN;
        evadeWord = null;
    }

    /**
     * Where a place lies round the wearer, clockwise from straight ahead, on the level of the world. Not where it would be on the
     * screen: something right ahead and a step lower is ahead, and the lower half of the ring is behind.
     *
     * @param dx  the way to it, x and z; @param yaw of the view in degrees
     */
    public static float azimuth(double dx, double dz, float yaw) {
        double a = Math.toRadians(yaw), sin = Math.sin(a), cos = Math.cos(a);
        return (float) Math.atan2(-cos * dx - sin * dz, -sin * dx + cos * dz);
    }

    public int size() { return size; }
    public int many(int i) { return many[i]; }

    public void add(Kind k, float bearing, float urgency, float seconds) { add(k, bearing, urgency, seconds, k.rgb, null); }

    /**
     * @param bearing clockwise from the view direction
     * @param urgency 0..1
     * @param seconds shown beside it when not negative
     * @param text    a word beside it, or null; marks with a word stay on their own
     */
    public void add(Kind k, float bearing, float urgency, float seconds, int color, Object text) {
        if (text == null) for (int i = 0; i < size; i++) {
            float d = bearing - at[i];
            d -= TAU * (float) Math.floor((d + PI) / TAU);
            if (kind[i] != k || word[i] != null || Math.abs(d) > TOGETHER) continue;
            many[i]++;
            if (urgency > near[i]) {
                near[i] = urgency;
                at[i] = bearing;
            }
            if (seconds >= 0 && (value[i] < 0 || seconds < value[i])) value[i] = seconds;
            return;
        }
        if (size == MOST) return;
        kind[size] = k;
        at[size] = bearing;
        near[size] = Math.max(0, Math.min(1, urgency));
        value[size] = seconds;
        many[size] = 1;
        rgb[size] = color;
        word[size++] = text;
    }

    /** @param r radius of the ring; @param calm no pulsing (reduced flashes) */
    public void draw(HudInk ink, float cx, float cy, float r, boolean calm) {
        for (int i = 0; i < size; i++) {
            float a = at[i], sin = (float) Math.sin(a), cos = (float) -Math.cos(a), k = near[i];
            // the nearer it is the deeper it beats; the pace stays, or each step nearer would make it jump
            float beat = calm ? 1 : 1 - (0.12F + 0.5F * k) * (0.5F - 0.5F * (float) Math.sin(ink.time * 13));
            ink.push();
            ink.move(cx + sin * r, cy + cos * r);
            ink.turn(a);   // now up is outwards
            float out = 11;
            switch (kind[i]) {
                case WATCH -> ink.arc(0, r, r, -0.035F - 0.03F * k, 0.035F + 0.03F * k, 1.4F, rgb[i], 0.75F);
                case HUNTER -> {
                    ink.arc(0, r, r, -0.07F - 0.06F * k, 0.07F + 0.06F * k, 1.8F + 1.2F * k, rgb[i], 0.95F * beat);
                    ink.line(-4, -4.5F, 0, -8.5F, 1.5F, rgb[i], 0.95F * beat);
                    ink.line(4, -4.5F, 0, -8.5F, 1.5F, rgb[i], 0.95F * beat);
                    out = 17;
                }
                case SHOT, HIT -> {   // a needle that comes in as the shot does
                    boolean hits = kind[i] == Kind.HIT;
                    float in = hits ? 16 * k : 5 * k;
                    ink.line(0, -9 + in, 0, 1 + in, hits ? 2.2F : 1.3F, rgb[i], hits ? beat : 0.8F);
                    ink.line(-2.6F, -1.4F + in, 0, 1.4F + in, hits ? 1.7F : 1.1F, rgb[i], hits ? beat : 0.8F);
                    ink.line(2.6F, -1.4F + in, 0, 1.4F + in, hits ? 1.7F : 1.1F, rgb[i], hits ? beat : 0.8F);
                    out = 16;
                }
                case BLAST -> {
                    ink.circle(0, -7, 5.2F, 0.8F, rgb[i], 0.35F);
                    ink.arc(0, -7, 5.2F, 0, TAU * (1 - k), 1.9F, rgb[i], 0.98F * beat);
                    ink.dot(0, -7, 1.3F, rgb[i], beat);
                    out = 19;
                }
                case ALLY -> {
                    ink.line(-3, 1, 0, -4, 1.3F, rgb[i], 0.9F);
                    ink.line(3, 1, 0, -4, 1.3F, rgb[i], 0.9F);
                    ink.line(-3, 1, 3, 1, 1, rgb[i], 0.5F);
                    out = 9;
                }
            }
            ink.pop();
            float x = cx + sin * (r + out), y = cy + cos * (r + out), align = 0.5F - 0.5F * sin;
            if (word[i] != null) {
                float size_ = 5, tall = ink.height(size_);
                ink.text(word[i], x, y - tall * (0.5F - 0.5F * cos), size_, align, rgb[i], 0.92F);
            } else if (value[i] >= 0) ink.digits(Horizon.number(value[i]), x, y - 3, 6, align, rgb[i], 0.95F);
            else if (many[i] > 1) ink.digits(Integer.toString(many[i]), x, y - 3, 6, align, rgb[i], 0.95F);
        }
        if (Float.isNaN(evade)) return;
        // which way out: the only thing that may stand near the aim point
        float beat = calm ? 1 : 0.7F + 0.3F * (float) Math.sin(ink.time * 22);
        ink.push();
        ink.move(cx, cy);
        ink.turn(evade);
        for (int k = 0; k < 3; k++) {
            float y = -20 - k * 6 - 3 * (ink.time * 2.5F % 1), a = beat * (1 - 0.27F * k);
            ink.line(-5, y + 3.4F, 0, y, 1.7F, HudInk.BLUE, a);
            ink.line(5, y + 3.4F, 0, y, 1.7F, HudInk.BLUE, a);
        }
        ink.pop();
        if (evadeWord != null) {
            float s = (float) Math.sin(evade), c = (float) -Math.cos(evade), tall = ink.height(5);
            ink.text(evadeWord, cx + s * 47, cy + c * 47 - tall * (0.5F - 0.5F * c), 5, 0.5F - 0.5F * s, HudInk.BLUE, beat);
        }
    }
}
