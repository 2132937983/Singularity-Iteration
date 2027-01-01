// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.469 (KINESIS): what the arms do once for one click. {@code seconds}: how long it is; {@code meets}: when it is in what it is meant for, a part of it; {@code over}:
 * so much of it has to be over before the next one begins. {@code keys}: for who looks at the body; {@code when}, {@code ways}: for the own eye.
 */
record Stroke(float seconds, float meets, float over, float[] keys, float[] when, Place[] ways) {
    /** Before the eye: where the palm is and how the thing lies: ahead is where it points, up is its upper side. */
    record Place(Vector3f at, Quaternionf lie) { }

    private static final Map<String, Stroke[]> ALL = new HashMap<>();
    private static final Stroke[] NONE = {};

    /** What follows each other, click by click; nothing for what does not strike. */
    static Stroke[] of(Hold h) { return ALL.getOrDefault(h.name(), NONE); }

    static Place way(float x, float y, float z, float pitch, float yaw, float roll) { return new Place(new Vector3f(x, y, z), new Quaternionf().rotationYXZ(Pose.rad(yaw), Pose.rad(pitch), Pose.rad(roll))); }

    /** A blade: where it points, and where its edge looks. */
    static Place blade(float x, float y, float z, float px, float py, float pz, float ex, float ey, float ez) {
        Vector3f d = new Vector3f(px, py, pz).normalize(), e = new Vector3f(ex, ey, ez), up = e.fma(-e.dot(d), d).normalize().negate();
        return new Place(new Vector3f(x, y, z), new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(up).cross(d), up, d)));
    }

    private static float[] f(float... v) { return v; }

    private static void put(String hold, Stroke... s) { ALL.put(hold, s); }

    static {
        // keys: time, palm x y z, pitch yaw roll, chest yaw, chest pitch, step. The ways of a blade never point straight ahead: it would hide behind its own grip.
        put("saber",
            new Stroke(.46F, .50F, .62F, f(0, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0, .34F, -8, 13, -2.5F, -128, -18, 0, -46, -8, -1.2F, .50F, -1.5F, 8, 9, -8, -6, -20, 4, 8, 2, .66F, 5, 4, 6, 20, 84, -40, 40, 12, 2.4F, 1, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0),
                f(0, .30F, .39F, .50F, .58F, .70F, 1), new Place[]{null, blade(-13, -6.5F, 17, -.42F, .80F, .42F, .9F, .1F, .4F), blade(-13.5F, -6, 16.5F, -.50F, .78F, .36F, .9F, .1F, .4F), blade(-5.5F, -9, 18.5F, .14F, .50F, .85F, 1, -.35F, 0),
                    blade(2, -10, 17.5F, .72F, .26F, .64F, .8F, -.45F, -.6F), blade(4, -11, 16, .88F, .10F, .46F, .5F, -.45F, -.8F), null}),
            new Stroke(.44F, .475F, .62F, f(0, 4, 5, 5, 10, 70, -30, 30, 6, 1, .30F, 6, 10, 2, -12, 128, 80, 44, 0, 0, .46F, 0, 9.5F, 9, -4, 14, 85, 0, 6, 2, .64F, -8.5F, 9, 2.5F, 0, -92, 90, -44, 4, 2.4F, 1, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0),
                f(0, .28F, .37F, .475F, .56F, .68F, 1), new Place[]{null, blade(1, -9.5F, 17.5F, .66F, .60F, .44F, -.9F, .1F, .5F), blade(1.5F, -9.5F, 17, .72F, .58F, .36F, -.9F, .1F, .5F), blade(-4.5F, -9.5F, 18.5F, .06F, .46F, .88F, -1, -.30F, 0),
                    blade(-11, -9.5F, 17.5F, -.62F, .36F, .69F, -.8F, -.3F, -.6F), blade(-13, -9.5F, 16, -.80F, .32F, .50F, -.6F, -.25F, -.8F), null}),
            new Stroke(.62F, .545F, .62F, f(0, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0, .40F, -2.5F, 17, -1, -152, 0, 0, -12, -16, -1.5F, .54F, -2, 9, 9.5F, -6, 0, 0, -4, 16, 3, .68F, -2, 3, 7.5F, 24, 0, 0, 2, 26, 3.6F, 1, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0),
                f(0, .32F, .45F, .545F, .62F, .74F, 1), new Place[]{null, blade(-9, -6.5F, 18.5F, -.12F, .98F, .06F, .5F, .1F, .9F), blade(-9.5F, -5.5F, 18, -.20F, .97F, -.10F, .5F, .1F, .9F), blade(-6, -9, 19.5F, .14F, .46F, .88F, .55F, -.85F, .3F),
                    blade(-3.5F, -11.5F, 18.5F, .28F, .08F, .95F, .55F, -.9F, 0), blade(-3, -12, 17.5F, .32F, 0, .95F, .55F, -.9F, 0), null}));
        ALL.put("sword", ALL.get("saber"));
        // over the shoulder, and down into it; the second one comes a little more from the side, as nobody hits the same place in the same way twice
        put("axe",
            new Stroke(.46F, .50F, .62F, f(0, -5, 4, 5, -42, 20, 0, -18, 0, 0, .32F, -4, 12, 1, -112, -8, 0, -22, -8, -1, .50F, -2.5F, 7, 8, 2, 2, 0, -2, 12, 1.6F, .66F, -2.5F, 5.5F, 7.5F, 14, 2, 0, 0, 15, 1.8F, 1, -5, 4, 5, -42, 20, 0, -18, 0, 0),
                f(0, .28F, .37F, .50F, .58F, .68F, 1), new Place[]{null, blade(-10, -6, 17, -.02F, .99F, -.10F, .25F, 0, .95F), blade(-10, -5.5F, 16.5F, -.04F, .97F, -.22F, .25F, 0, .95F), blade(-7.5F, -9.5F, 18, .22F, .42F, .88F, .2F, -.9F, .4F),
                    blade(-7, -11, 18, .26F, .24F, .94F, .2F, -.95F, .2F), blade(-7, -11, 17.5F, .26F, .28F, .93F, .2F, -.95F, .2F), null}),
            new Stroke(.46F, .50F, .62F, f(0, -5, 4, 5, -42, 20, 0, -18, 0, 0, .32F, -5, 11, 1, -108, -20, -10, -26, -7, -1, .50F, -2, 7, 8, 2, 12, 16, 4, 10, 1.6F, .66F, -1.5F, 5.5F, 7.5F, 12, 18, 18, 8, 12, 1.8F, 1, -5, 4, 5, -42, 20, 0, -18, 0, 0),
                f(0, .28F, .37F, .50F, .58F, .68F, 1), new Place[]{null, blade(-11, -6.5F, 17, -.24F, .96F, -.08F, .5F, 0, .85F), blade(-11.5F, -6, 16.5F, -.28F, .94F, -.20F, .5F, 0, .85F), blade(-7, -9.5F, 18, .24F, .42F, .87F, .5F, -.8F, .3F),
                    blade(-6, -11, 18, .32F, .24F, .91F, .5F, -.85F, .1F), blade(-6, -11, 17.5F, .32F, .28F, .90F, .5F, -.85F, .1F), null}));
        // in, and up with it
        put("shovel", new Stroke(.50F, .46F, .68F, f(0, -5, 5, 4, 30, -8, 0, -16, 4, 0, .24F, -5.5F, 6.5F, .5F, 26, -10, 0, -26, 0, -.8F, .46F, -4, 3.5F, 8, 38, -4, 0, -4, 16, 2, .70F, -4.5F, 6.5F, 6, -16, -2, 6, -10, 2, 1.4F, 1, -5, 5, 4, 30, -8, 0, -16, 4, 0),
            f(0, .24F, .30F, .46F, .54F, .72F, 1), new Place[]{null, way(-9.5F, -9.5F, 13.5F, 0, 20, 0), way(-9.5F, -9.5F, 13, 0, 20, 0), way(-8, -10, 20, 6, 15, 0), way(-8, -10, 20, 2, 15, 0), way(-8, -8, 18, -26, 16, 10), null}));
        // one hand pushes it in, holds on for a moment and comes back
        put("push", new Stroke(.42F, .42F, .80F, f(0, -5, 6, 5, 4, 8, 0, -8, 0, 0, .18F, -5.5F, 6, 3, 4, 9, 0, -14, 0, -.3F, .42F, -3.5F, 7.5F, 10, 0, 5, 0, 4, 5, .8F, .68F, -3.5F, 7.5F, 9.6F, 0, 5, 0, 4, 5, .8F, 1, -5, 6, 5, 4, 8, 0, -8, 0, 0),
            f(0, .18F, .22F, .42F, .55F, .68F, 1), new Place[]{null, way(-9, -10, 13.5F, 2, 20, 0), way(-9, -10, 13.5F, 2, 20, 0), way(-7.8F, -8.8F, 20, -5, 23, 0), way(-7.8F, -8.8F, 19.8F, -5, 23, 0), way(-7.8F, -8.8F, 19.6F, -5, 23, 0), null}));
        // the jaw takes hold, and the whole arm turns it
        put("turn", new Stroke(.46F, .34F, .80F, f(0, -5, 6, 5, 0, 8, 0, -8, 0, 0, .16F, -4.5F, 7.5F, 8, 0, 6, 26, -4, 2, .4F, .34F, -4.5F, 7.5F, 8.5F, 0, 6, 20, -2, 3, .5F, .70F, -4, 7, 8, 4, 2, -58, 8, 5, .6F, 1, -5, 6, 5, 0, 8, 0, -8, 0, 0),
            f(0, .16F, .22F, .34F, .55F, .72F, 1), new Place[]{null, way(-8, -9, 18, -2, 18, 24), way(-8, -9, 18.5F, -2, 18, 24), way(-8, -9, 19, -2, 18, 20), way(-7.5F, -9.3F, 18.8F, 0, 16, -30), way(-7.5F, -9.5F, 18.5F, 2, 15, -56), null}));
        // the jaws shut by themselves: the arms only give it a short jerk
        put("shears", new Stroke(.34F, .40F, .75F, f(0, -3.5F, 5, 5, 0, 10, 0, -6, 4, 0, .25F, -3.5F, 5.5F, 4, -6, 10, 0, -8, 0, 0, .40F, -3.5F, 5, 7.5F, 2, 8, 0, -2, 7, .6F, .65F, -3.5F, 5, 6.5F, 2, 8, 0, -2, 6, .5F, 1, -3.5F, 5, 5, 0, 10, 0, -6, 4, 0),
            f(0, .22F, .28F, .40F, .55F, .68F, 1), new Place[]{null, way(-9, -9.5F, 15.5F, -14, 24, 62), way(-9, -9.5F, 15.5F, -14, 24, 62), way(-8, -9, 19, -10, 22, 62), way(-8, -9, 18.5F, -10, 22, 62), way(-8, -9, 18, -10, 22, 62), null}));
        // the rotor pulls it into the ground and ahead; whoever holds it leans on it
        put("till", new Stroke(.60F, .35F, .55F, f(0, -5, 6.5F, 1, 34, 4, 0, -12, 6, 0, .20F, -5, 7.5F, .5F, 28, 4, 0, -14, 2, -.2F, .35F, -5, 5.5F, 2.5F, 42, 4, 0, -10, 14, 1, .75F, -5, 5.5F, 4, 40, 4, 0, -10, 15, 2, 1, -5, 6.5F, 1, 34, 4, 0, -12, 6, 0),
            f(0, .18F, .22F, .35F, .55F, .78F, 1), new Place[]{null, way(-13, -11.5F, 15, 4, 26, 0), way(-13, -11.5F, 15, 4, 26, 0), way(-12.5F, -13, 18, 14, 26, 0), way(-12.5F, -13, 19, 13, 26, 0), way(-12.5F, -13, 20, 12, 26, 0), null}));
        // far back, and the hand lets go where it is fastest
        put("throw", new Stroke(.50F, .52F, .85F, f(0, -6, 6.5F, 4, -20, 6, 0, -14, 0, 0, .34F, -7, 13.5F, -2.5F, -100, -10, 0, -40, -8, -1, .52F, -3.5F, 12, 8.5F, 0, 4, 0, 10, 8, 1.8F, .72F, -1, 5, 8, 50, 16, 0, 20, 14, 2, 1, -6, 6.5F, 4, -20, 6, 0, -14, 0, 0),
            f(0, .30F, .38F, .52F, .60F, .74F, 1), new Place[]{null, way(-12, -3, 12, -70, 10, 0), way(-12.5F, -2, 11, -80, 10, 0), way(-7, -4, 19, -5, 12, 0), way(-5, -9, 19, 25, 10, 0), way(-4, -13, 17, 45, 8, 0), null}));
        // from below to above, pressed on
        put("roll", new Stroke(.56F, .30F, .78F, f(0, -5, 5, 5, -12, 8, 0, -8, 0, 0, .22F, -4.5F, 2.5F, 8, 8, 6, 0, -4, 8, .5F, .50F, -4, 8, 9, -12, 5, 0, 0, 3, .9F, .76F, -4, 13, 8, -34, 5, 0, 2, -4, .6F, 1, -5, 5, 5, -12, 8, 0, -8, 0, 0),
            f(0, .20F, .26F, .50F, .64F, .78F, 1), new Place[]{null, way(-8, -13.5F, 18, 2, 20, 0), way(-8, -13.5F, 18.5F, 2, 20, 0), way(-7.5F, -9, 19.5F, -12, 18, 0), way(-7.5F, -6.5F, 19, -24, 18, 0), way(-7.5F, -5, 18, -34, 18, 0), null}));
        // a finger on the trigger; the arm gives way by a hair
        put("pistol", new Stroke(.30F, .12F, .60F, f(0, -4.5F, 8.5F, 8.5F, 0, 5, 0, -14, 0, 0, .16F, -4.5F, 9.2F, 7.6F, -13, 5, 0, -16, -2, 0, .50F, -4.5F, 8.7F, 8.3F, -3, 5, 0, -14, 0, 0, 1, -4.5F, 8.5F, 8.5F, 0, 5, 0, -14, 0, 0),
            f(0, .10F, .16F, .24F, .40F, .60F, 1), new Place[]{null, way(-7.5F, -8.6F, 17.4F, -9, 13, 0), way(-7.5F, -8.5F, 17.2F, -11, 13, 0), way(-7.5F, -8.6F, 17.4F, -9, 13, 0), way(-7.5F, -8.9F, 17.8F, -4, 13, 0), way(-7.5F, -9, 18, -2, 13, 0), null}));
        // held against what is asked, and back to where it can be read
        put("gauge", new Stroke(.46F, .30F, .75F, f(0, -4.5F, 5.5F, 6.5F, -34, 14, 0, -4, 0, 0, .28F, -4, 6.5F, 9.5F, -14, 8, 0, 2, 2, .4F, .50F, -4, 6.5F, 9.5F, -14, 8, 0, 2, 2, .4F, 1, -4.5F, 5.5F, 6.5F, -34, 14, 0, -4, 0, 0),
            f(0, .16F, .28F, .40F, .52F, .76F, 1), new Place[]{null, way(-7.8F, -9, 18, -24, 16, 0), way(-7.5F, -8.5F, 19.5F, -16, 14, 0), way(-7.5F, -8.5F, 19.5F, -16, 14, 0), way(-7.5F, -8.6F, 19, -20, 15, 0), way(-8, -9.3F, 17, -34, 18, 0), null}));
        // laid to it, flat
        put("card", new Stroke(.40F, .34F, .75F, f(0, -4.5F, 5.5F, 6.5F, -30, 12, 0, -4, 0, 0, .32F, -3.5F, 6.5F, 10.5F, 2, 4, 0, 4, 3, .6F, .48F, -3.5F, 6.5F, 10.5F, 2, 4, 0, 4, 3, .6F, 1, -4.5F, 5.5F, 6.5F, -30, 12, 0, -4, 0, 0),
            f(0, .18F, .32F, .42F, .52F, .76F, 1), new Place[]{null, way(-7.5F, -8.6F, 18.5F, -16, 14, 0), way(-7, -8, 21, -4, 10, 0), way(-7, -8, 21, -4, 10, 0), way(-7.2F, -8.2F, 20, -10, 12, 0), way(-7.8F, -9, 17.5F, -28, 16, 0), null}));
        // the other hand goes down with the bar, and the weight of the chest behind it
        put("plunger", new Stroke(.45F, .35F, .80F, f(0, -6, -.5F, 7, 0, 0, 0, 0, 0, 0, .30F, -6, -.9F, 7, 0, 0, 0, 2, 11, .4F, .60F, -6, -.9F, 7, 0, 0, 0, 2, 11, .4F, 1, -6, -.5F, 7, 0, 0, 0, 0, 0, 0),
            f(0, .14F, .30F, .42F, .58F, .78F, 1), new Place[]{null, way(-8.5F, -15.6F, 16, 16, 4, 0), way(-8.5F, -16.1F, 16, 18, 4, 0), way(-8.5F, -16.1F, 16, 18, 4, 0), way(-8.5F, -15.9F, 16, 17, 4, 0), way(-8.5F, -15.6F, 16, 16, 4, 0), null}));
        // back over the shoulder; the whip of the rod does the rest
        put("rod", new Stroke(.62F, .52F, .85F, f(0, -5, 6, 5, -24, 6, 0, -10, 0, 0, .34F, -6.5F, 13, 0, -124, -6, 0, -28, -8, -.8F, .52F, -4, 9.5F, 8, -18, 2, 0, 0, 8, 1.2F, .70F, -4.5F, 7, 8, -4, 4, 0, -2, 8, 1, 1, -5, 6, 5, -24, 6, 0, -10, 0, 0),
            f(0, .30F, .38F, .52F, .60F, .74F, 1), new Place[]{null, blade(-10.5F, -6, 15, -.05F, .96F, -.28F, 0, 0, 1), blade(-10.5F, -5.5F, 14.5F, -.05F, .90F, -.42F, 0, 0, 1), blade(-8, -8, 18, .10F, .42F, .90F, 0, -1, 0), blade(-8, -9.5F, 18, .12F, .22F, .97F, 0, -1, 0), blade(-8, -9.5F, 17, .12F, .28F, .95F, 0, -1, 0), null}));
    }
}
