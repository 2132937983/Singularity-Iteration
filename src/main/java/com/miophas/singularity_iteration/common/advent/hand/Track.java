// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

import com.google.gson.JsonObject;
import org.joml.Matrix4f;

/** 0.1.11.464: one number of {@link Channel} moves one thing along or round one axis. */
public final class Track {
    private static final String OPS = "xyzabc";          // along x y z, round a (x), b (y), c (z)

    final int by, op, ease;
    /** This one weakens it: a tremble that only the work brings. -1: none. */
    private final int with;
    final float k, lo, hi;

    Track(JsonObject o) {
        by = Channel.of(o.get("by").getAsString()).ordinal();
        op = OPS.indexOf(o.get("do").getAsString());
        with = o.has("with") ? Channel.of(o.get("with").getAsString()).ordinal() : -1;
        k = o.get("k").getAsFloat();
        lo = o.has("lo") ? o.get("lo").getAsFloat() : Float.NaN;
        hi = o.has("hi") ? o.get("hi").getAsFloat() : Float.NaN;
        ease = o.has("e") ? switch (o.get("e").getAsString()) {
            case "smooth" -> 1; case "sine" -> 2; case "bump" -> 3; case "back" -> 4; case "out" -> 5; case "in" -> 6; case "saw" -> 7; case "strike" -> 8; case "through" -> 9; case "whip" -> 10;
            default -> throw new IllegalArgumentException("ease " + o.get("e"));
        } : 0;
        if (op < 0) throw new IllegalArgumentException("track " + o);
    }

    /** How far: units, or degrees. */
    public float amount(float[] ch) { return (with < 0 ? k : k * ch[with]) * shape(ch[by], lo, hi, ease); }

    static float shape(float x, float lo, float hi, int ease) {
        if (lo == lo) x = Math.max(0, Math.min(1, (x - lo) / (hi - lo)));
        return switch (ease) {
            case 1 -> x * x * (3 - 2 * x);
            case 2 -> (float) Math.sin(x * 2 * Math.PI);
            case 3 -> x <= 0 || x >= 1 ? 0 : (float) Math.sin(Math.PI * Math.pow(x, 0.55));     // out fast, back slowly
            case 4 -> { float u = x - 1; yield 1 + 2.7F * u * u * u + 1.7F * u * u; }
            case 5 -> 1 - (1 - x) * (1 - x) * (1 - x);
            case 6 -> x * x * x;
            case 7 -> x - (float) Math.floor(x);
            // a blow lands at once, since the game counts it at the click, and the way back takes the rest of the time
            case 8 -> x <= 0 || x >= 1 ? 0 : x < 0.22F ? (float) Math.sin(x / 0.22F * Math.PI / 2) : 1 - smooth((x - 0.22F) / 0.78F);
            // the same way and on past it: the weight carries it
            case 9 -> x <= 0 || x >= 1 ? 0 : x < 0.5F ? (float) Math.sin(x / 0.5F * Math.PI / 2) : 1 - smooth((x - 0.5F) / 0.5F);
            // a short way back first, then across: what goes from one side to the other
            case 10 -> x <= 0 || x >= 1 ? 0 : x < 0.1F ? -0.6F * smooth(x / 0.1F) : x < 0.3F ? -0.6F + 1.6F * smooth((x - 0.1F) / 0.2F)
                : x < 0.42F ? 1 + 0.08F * smooth((x - 0.3F) / 0.12F) : 1.08F * (1 - smooth((x - 0.42F) / 0.58F));
            default -> x;
        };
    }

    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    void apply(Matrix4f m, float[] ch) {
        float a = amount(ch);
        if (a == 0) return;
        switch (op) {
            case 0 -> m.translate(a, 0, 0);
            case 1 -> m.translate(0, a, 0);
            case 2 -> m.translate(0, 0, a);
            case 3 -> m.rotateX((float) Math.toRadians(a));
            case 4 -> m.rotateY((float) Math.toRadians(a));
            default -> m.rotateZ((float) Math.toRadians(a));
        }
    }
}
