// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import java.util.HashMap;
import java.util.Map;

/**
 * 0.1.12 prototype (KINESIS): how a kind of thing is carried, readied and put to work. A frame is where the right palm is (pixels from between the hips, in the
 * direction the body faces) and how the thing lies (degrees: pitch down, yaw to the left, roll). The body follows from it: how far the chest turns, how wide the feet stand.
 */
public record Hold(String name, float[] carry, float[] ready, float[] work, boolean both, float chest, float stance, float mass, Act act, float[] elbows) {
    /** What the body does when the thing works. */
    public enum Act { NONE, BORE, SAW, TWIST, LOOK, SLASH, SHOOT, DRAW, GUARD,
        /** One {@link Stroke} for one click. */
        STROKE }

    private static final Map<String, Hold> ALL = new HashMap<>();

    private static float[] f(float... v) { return v; }

    private static void put(Hold h) { ALL.put(h.name, h); }

    static {
        float[] low = f(.55F, -.5F, -.75F, -.8F, -.6F, -.45F), out = f(.8F, -.7F, -.2F, -.75F, -.7F, -.4F);
        put(new Hold("empty", f(-7, 2, 1, 0, 0, 0), f(-7, 4, 3, 0, 0, 0), f(-3, 9, 9, 0, 0, 0), false, 0, 0, .1F, Act.NONE, low));
        put(new Hold("drill", f(-5.5F, 1.5F, -1, 20, 6, 0), f(-5, 2.5F, -1.5F, 4, 3, 0), f(-4.5F, 3, -.5F, 2, 2, 0), true, -24, 1, 1, Act.BORE, low));
        put(new Hold("saw", f(-5.5F, 1.5F, -1, 24, 8, 0), f(-5, 3, -1, 6, 6, 0), f(-4.5F, 6.5F, 2, 3, 8, 0), true, -24, 1, .8F, Act.SAW, low));
        put(new Hold("wrench", f(-7, 2, 2.5F, 50, 0, 0), f(-5.5F, 5, 5, -12, 10, 0), f(-3.5F, 8, 8, 0, 14, 0), false, -10, .5F, .45F, Act.TWIST, low));
        put(new Hold("scanner", f(-6.5F, 3, 3, 30, 10, 0), f(-4.5F, 2, 7, 10, 10, 0), f(-4, 2.5F, 9, 6, 6, 0), true, -8, .4F, .25F, Act.LOOK, low));
        put(new Hold("saber", f(-7.5F, 1.5F, 2, 62, -12, 0), f(-5.5F, 5, 6, -38, 24, 0), f(-3, 7, 8, 0, 0, 0), false, -22, .9F, .3F, Act.SLASH, low));
        put(new Hold("rifle", f(-5, 2.5F, 1, 34, 30, 0), f(-4, 7.5F, 2.5F, 0, 2, 0), f(-4, 8, 2.5F, 0, 1, 0), true, -30, 1, .9F, Act.SHOOT, out));
        put(new Hold("axe", f(-7.5F, 1, 2, 52, -6, 0), f(-5, 4, 5, -42, 20, 0), f(-5, 4, 5, -42, 20, 0), true, -18, .8F, .6F, Act.STROKE, low));
        put(new Hold("shovel", f(-7.5F, 1, 2, 48, -6, 0), f(-5, 5, 4, 30, -8, 0), f(-5, 5, 4, 30, -8, 0), true, -16, .8F, .5F, Act.STROKE, low));
        put(new Hold("push", f(-7, 2, 2.5F, 42, 0, 0), f(-5, 6, 5, 4, 8, 0), f(-3.5F, 7.5F, 9, 0, 5, 0), false, -8, .4F, .3F, Act.STROKE, low));
        put(new Hold("turn", f(-7, 2, 2.5F, 50, 0, 0), f(-5, 6, 5, 0, 8, 0), f(-5, 6, 5, 0, 8, 0), false, -8, .4F, .4F, Act.STROKE, low));
        put(new Hold("shears", f(-7, 2, 2.5F, 46, 6, 0), f(-3.5F, 5, 5, 0, 10, 0), f(-3.5F, 5, 5, 0, 10, 0), true, -6, .4F, .35F, Act.STROKE, low));
        put(new Hold("till", f(-5.5F, 3.5F, 0, 26, 8, 0), f(-5, 6.5F, 1, 34, 4, 0), f(-5, 5.5F, 3, 41, 4, 0), true, -12, 1, .8F, Act.STROKE, low));
        put(new Hold("throw", f(-7, 2, 2.5F, 10, -6, 0), f(-6, 6.5F, 4, -20, 6, 0), f(-6, 6.5F, 4, -20, 6, 0), false, -14, .6F, .25F, Act.STROKE, low));
        put(new Hold("bear", f(-7, 2, 2.5F, 30, -4, 0), f(-5, 5.5F, 5, -8, 12, 0), f(-5, 5.5F, 5, -8, 12, 0), false, -4, .2F, .35F, Act.STROKE, low));
        put(new Hold("roll", f(-7, 2, 2.5F, 48, -4, 0), f(-5, 5, 5, -12, 8, 0), f(-5, 5, 5, -12, 8, 0), false, -8, .5F, .25F, Act.STROKE, low));
        put(new Hold("pistol", f(-7, 2, 2, 56, -4, 0), f(-4.5F, 8.5F, 8.5F, 0, 5, 0), f(-4.5F, 8.5F, 8.5F, 0, 5, 0), false, -14, .6F, .25F, Act.STROKE, low));
        put(new Hold("gauge", f(-7, 2, 2.5F, 36, -4, 0), f(-4.5F, 5.5F, 6.5F, -34, 14, 0), f(-4.5F, 5.5F, 6.5F, -34, 14, 0), false, -4, .2F, .2F, Act.STROKE, low));
        put(new Hold("card", f(-7, 2, 2.5F, 40, -4, 0), f(-4.5F, 5.5F, 6.5F, -30, 12, 0), f(-4.5F, 5.5F, 6.5F, -30, 12, 0), false, -4, .2F, .1F, Act.STROKE, low));
        put(new Hold("plunger", f(-7.6F, 1, 3, 0, 0, 0), f(-6, -.5F, 7, 0, 0, 0), f(-6, -.5F, 7, 0, 0, 0), true, 0, .5F, .6F, Act.STROKE, out));
        put(new Hold("frame", f(-6, 3, 3, 24, 12, 0), f(-3.5F, 9, 6.5F, 0, 0, 0), f(-3.5F, 9.5F, 6.5F, 0, 0, 0), true, 0, .5F, .4F, Act.STROKE, out));
        put(new Hold("case", f(-7.8F, .6F, 1, 0, -4, 0), f(-6.5F, 3.5F, 5, 6, 20, 0), f(-6.5F, 3.5F, 5, 6, 20, 0), false, -4, .2F, .7F, Act.STROKE, low));
        put(new Hold("rod", f(-7, 2.5F, 3, -44, -4, 0), f(-5, 6, 5, -24, 6, 0), f(-5, 6, 5, -24, 6, 0), false, -10, .5F, .3F, Act.STROKE, low));
        put(new Hold("sword", f(-7.5F, 1.5F, 2, 62, -12, 0), f(-5.5F, 5, 6, -38, 24, 0), f(-3, 7, 8, 0, 0, 0), false, -22, .9F, .45F, Act.STROKE, low));
        put(new Hold("cannon", f(-5.5F, 2.5F, -.5F, 24, 14, 0), f(-5, 5, 1, 0, 3, 0), f(-5, 5, 1, 0, 2, 0), true, -28, 1, 1, Act.SHOOT, low));
        put(new Hold("shoulder", f(-7, 6.5F, 3.5F, -12, 4, 0), f(-7, 7.5F, 5, 0, 2, 0), f(-7, 7.5F, 5, 0, 2, 0), true, -16, 1, .9F, Act.SHOOT, low));
        put(new Hold("spray", f(-5.5F, 2.5F, 0, 20, 12, 0), f(-5, 5.5F, 2, 0, 4, 0), f(-4.5F, 6, 4, 0, 3, 0), true, -22, .8F, .7F, Act.SHOOT, low));
        put(new Hold("bow", f(-6, 3, 3, 20, 40, 0), f(-1, 9, 8, 0, 0, 0), f(1, 10, 9, 0, 0, 0), true, 50, .9F, .3F, Act.DRAW, out));
        put(new Hold("shield", f(-7, 3, 2.5F, 0, -16, 0), f(-3.5F, 7, 6, 0, -4, 0), f(-1, 8, 7, 0, 0, 0), false, 18, .8F, .9F, Act.GUARD, low));
    }

    public static Hold of(String name) { return ALL.getOrDefault(name, ALL.get("empty")); }

    public static java.util.Collection<Hold> all() { return ALL.values(); }

    /** How many strokes of this kind follow each other. */
    public int strokes() { return Stroke.of(this).length; }

    /** When stroke {@code n} is in what it is meant for, a part of it; when the next one may begin; how long it is, in seconds. */
    public float meets(int n) { return Stroke.of(this)[n].meets(); }

    public float over(int n) { return Stroke.of(this)[n].over(); }

    public float seconds(int n) { return Stroke.of(this)[n].seconds(); }

    /** The other hand is there while it is carried, not only while it is used. */
    boolean hauled() { return act != Act.STROKE || mass > .7F; }

    /** The work of the left hand when it holds nothing is to balance; it is never glued to the hip. */
    public float weight() { return 1 - 0.45F * mass; }
}
