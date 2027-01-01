// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.469 (KINESIS): what the wearer does about a piece that closes round the body: the chest opens, an arm is held out, a foot is lifted, the head comes down to the helmet.
 * A limb goes to meet its parts from just before the first of them stands ready until the last of them is home. Like the way of the parts it is a function of the time alone;
 * whether the wearer has a hand or a foot to spare is for the body to know.
 */
public final class Welcome {
    /** The members that go to meet something, as the numbers of {@link #ask}. */
    public static final int HEAD = 0, CHEST = 1, ARM_L = 2, ARM_R = 3, LEG_L = 4, LEG_R = 5;
    private static final int[] OF = {HEAD, CHEST, ARM_R, ARM_L, LEG_R, LEG_L};

    /** A part has just gone home. {@code ahead}: it came from the front; else from behind. */
    public interface Blow { void at(Assembly.Part part, float power, boolean ahead); }

    private final Choreography way;
    private final float[] from = new float[6], to = new float[6];
    private final float rise, much;

    public Welcome(Choreography way) {
        this.way = way;
        float scale = way.schedule.scale;
        rise = 2 + 4 * scale;
        much = Math.min(1, .35F + .8F * scale);                                  // no time for manners in an emergency
        java.util.Arrays.fill(from, Float.POSITIVE_INFINITY);
        java.util.Arrays.fill(to, Float.NEGATIVE_INFINITY);
        for (Assembly.Part p : way.assembly.parts) {
            if (p.kind == Assembly.Kind.LINING) continue;
            int m = OF[p.joint];
            from[m] = Math.min(from[m], way.schedule.stand[p.index] - rise);
            to[m] = Math.max(to[m], way.schedule.lock[p.index]);
        }
    }

    /** How much each member goes to meet its parts, {@code t} ticks after the contact; what is asked for already stays at least as it is. */
    public void ask(float t, float[] meet) {
        for (int m = 0; m < 6; m++) if (t > from[m] && t < to[m] + 4) meet[m] = Math.max(meet[m], much * Curve.glide(t, from[m], from[m] + rise) * (1 - Curve.glide(t, to[m], to[m] + 4)));
    }

    /** What has gone home between two moments is felt. */
    public void land(float was, float t, Blow blow) {
        if (t <= was) return;
        for (Assembly.Part p : way.assembly.parts) {
            float at = way.schedule.lock[p.index];
            if (was < at && t >= at && !way.grows(p)) blow.at(p, .1F + .09F * p.weight, p.ring || p.axis[2] <= 0);
        }
    }
}
