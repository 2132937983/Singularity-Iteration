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
    public enum Act { NONE, BORE, SAW, TWIST, LOOK, SLASH, SHOOT, DRAW, GUARD }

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
        put(new Hold("bow", f(-6, 3, 3, 20, 40, 0), f(-1, 9, 8, 0, 0, 0), f(1, 10, 9, 0, 0, 0), true, 50, .9F, .3F, Act.DRAW, out));
        put(new Hold("shield", f(-7, 3, 2.5F, 0, -16, 0), f(-3.5F, 7, 6, 0, -4, 0), f(-1, 8, 7, 0, 0, 0), false, 18, .8F, .9F, Act.GUARD, low));
    }

    public static Hold of(String name) { return ALL.getOrDefault(name, ALL.get("empty")); }

    public static java.util.Collection<Hold> all() { return ALL.values(); }

    /** The work of the left hand when it holds nothing is to balance; it is never glued to the hip. */
    public float weight() { return 1 - 0.45F * mass; }
}
