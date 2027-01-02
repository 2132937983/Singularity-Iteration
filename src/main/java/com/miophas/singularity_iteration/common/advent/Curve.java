// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/** 0.1.11.463: the few curves that all motion here is made of. */
public final class Curve {
    private Curve() { }

    public static float clamp(float x) { return x < 0 ? 0 : x > 1 ? 1 : x; }

    public static float span(float t, float from, float to) { return to <= from ? t >= to ? 1 : 0 : clamp((t - from) / (to - from)); }

    public static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /** 0 to 1 with no speed and no acceleration at both ends: the way a mass is moved with the least jerk. */
    public static float glide(float x) {
        x = clamp(x);
        return x * x * x * (x * (x * 6 - 15) + 10);
    }

    public static float glide(float t, float from, float to) { return glide(span(t, from, to)); }

    /** 0.1.11.486: how fast {@link #glide} goes at x, 1 in the middle, 0 at both ends. */
    public static float pace(float x) {
        x = clamp(x);
        return 16 * x * x * (1 - x) * (1 - x);
    }

    /** 0 to 1 that starts hard and takes its time to stop: thrust first, then a long brake. */
    public static float brake(float x) {
        x = clamp(x);
        float k = 1 - x;
        return 1 - k * k * k * (1 + 2.2F * x);
    }

    /** A blow that dies away: 1 at 0, through zero after about {@code period} / 4. */
    public static float ring(float t, float period, float decay) {
        return t < 0 ? 0 : (float) (Math.exp(-t / decay) * Math.cos(t * 6.2831853 / period));
    }

    /** The shorter way round from angle {@code a} to {@code b}. */
    public static float turn(float a, float b) {
        float d = (float) ((b - a) % 6.283185307179586);
        return d > 3.1415927F ? d - 6.2831855F : d < -3.1415927F ? d + 6.2831855F : d;
    }

    /** The way round from {@code a} to {@code b} on the side {@code side} (1 or -1) as long as the other way is not much shorter. */
    public static float turn(float a, float b, float side) {
        float d = turn(a, b);
        return d * side < -1.5F ? d + 6.2831855F * side : d;
    }
}
