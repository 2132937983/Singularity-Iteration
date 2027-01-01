// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.miophas.singularity_iteration.common.kinesis.Stroke.Place;
import static com.miophas.singularity_iteration.common.kinesis.Stroke.blade;
import static com.miophas.singularity_iteration.common.kinesis.Stroke.way;

/**
 * 0.1.12 prototype (KINESIS): what the player sees of the own arms and of the thing in them. It is not the body seen from inside: a body is posed for who looks at it
 * from outside. Here the thing is put where the eye can read it, the arms come in from outside of the picture, and a blow is a path across the picture.
 * It answers to the same springs as the body, so it has the same weight. Frame of the seats: from the eyes, x to the left, y up, z ahead; pixels.
 */
public final class Sight {
    /** near: how much larger thing and arms are. right, left: where the arms come from; no left: that hand is not in the picture. */
    record Seat(Place idle, Place ready, Place work, float near, Vector3f right, Vector3f left) { }

    private static final Map<String, Seat> SEATS = new HashMap<>();
    private static final Vector3f RIGHT = new Vector3f(-13, -14, 0), LEFT = new Vector3f(13, -14, 0);

    static {
        SEATS.put("empty", new Seat(way(-8.5F, -7.5F, 13, 0, 0, 0), way(-8.5F, -7.5F, 13, 0, 0, 0), way(-5, -4, 15, 0, 0, 0), 1, RIGHT, null));
        SEATS.put("drill", new Seat(way(-18.5F, -12, 13, 0, 32, 0), way(-18, -11.5F, 13.4F, -6, 31, 0), way(-16.6F, -12, 16, -8, 30, 0), 1.3F, new Vector3f(-26, -22, 0), null));
        SEATS.put("saw", new Seat(way(-19.4F, -16, 16, 8, 50, 0), way(-19.2F, -14.5F, 16.7F, 0, 48, 0), way(-16.3F, -11, 19.2F, -6, 50, 0), 1.4F, new Vector3f(-28, -22, 2), null));
        SEATS.put("wrench", new Seat(way(-9.5F, -12.5F, 18.5F, -4, 26, 0), way(-9, -14, 19, -12, 18, 0), way(-7, -12.3F, 22, 0, 20, 0), 1.2F, RIGHT, null));
        SEATS.put("scanner", new Seat(way(-9, -11, 15, 18, 22, 0), way(-8.5F, -9.8F, 15.6F, 8, 20, 0), way(-7.5F, -9.3F, 16, 4, 8, 0), 1.1F, RIGHT, new Vector3f(9, -24, 8)));
        SEATS.put("saber", new Seat(blade(-10, -9, 15.5F, .10F, .62F, .78F, .85F, -.3F, .1F), blade(-9, -7.5F, 15.5F, .16F, .66F, .73F, .85F, -.3F, .1F), blade(-6, -6, 16, .1F, .3F, .95F, .85F, -.4F, .1F), 1, new Vector3f(-13, -18, 1), null));
        SEATS.put("sword", SEATS.get("saber"));
        SEATS.put("cannon", new Seat(way(-15.5F, -14, 16, 6, 24, 0), way(-15, -13, 17, -1, 17, 0), way(-15, -13, 17, -1, 17, 0), 1.15F, RIGHT, new Vector3f(7, -26, 8)));
        SEATS.put("shoulder", new Seat(way(-12.5F, -11.5F, 13, -4, 12, 0), way(-11.5F, -10.5F, 14, -2, 9, 0), way(-11.5F, -10.5F, 14, -2, 9, 0), 1, RIGHT, new Vector3f(7, -26, 8)));
        SEATS.put("spray", new Seat(way(-14, -13.5F, 16, 6, 24, 0), way(-13.5F, -12.5F, 17, 0, 20, 0), way(-13, -12, 18.5F, -1, 18, 0), 1.1F, RIGHT, null));
        SEATS.put("throw", new Seat(way(-8.5F, -9.5F, 15.5F, -8, 22, 0), way(-8.5F, -8, 15.5F, -16, 20, 0), way(-8.5F, -8, 15.5F, -16, 20, 0), 1, RIGHT, null));
        SEATS.put("bear", new Seat(way(-9, -10.5F, 15.5F, -16, 26, 0), way(-8.5F, -9.5F, 16, -12, 24, 0), way(-8.5F, -9.5F, 16, -12, 24, 0), 1, RIGHT, null));
        SEATS.put("roll", new Seat(way(-9, -12, 16, -14, 24, 0), way(-8.5F, -10.5F, 17, -14, 22, 0), way(-8.5F, -10.5F, 17, -14, 22, 0), 1, RIGHT, null));
        SEATS.put("pistol", new Seat(way(-8.5F, -11, 16.5F, 2, 18, 0), way(-7.5F, -9, 18, -2, 13, 0), way(-7.5F, -9, 18, -2, 13, 0), 1, RIGHT, null));
        SEATS.put("gauge", new Seat(way(-9, -11.5F, 16, -14, 22, 0), way(-8, -9.6F, 16.5F, -38, 18, 0), way(-8, -9.6F, 16.5F, -38, 18, 0), 1, RIGHT, null));
        SEATS.put("card", new Seat(way(-9, -11, 16, -20, 22, 0), way(-8, -9.2F, 17, -34, 18, 0), way(-8, -9.2F, 17, -34, 18, 0), 1, RIGHT, null));
        SEATS.put("plunger", new Seat(way(-9.5F, -19, 15, 10, 6, 0), way(-8.5F, -15.5F, 16, 16, 4, 0), way(-8.5F, -15.5F, 16, 16, 4, 0), 1, RIGHT, new Vector3f(8, -23, 6)));
        SEATS.put("frame", new Seat(way(-9, -13, 15, 12, 14, 0), way(-5.5F, -8, 17.5F, -6, 0, 0), way(-5.5F, -7.5F, 17.5F, -6, 0, 0), 1, RIGHT, LEFT));
        SEATS.put("case", new Seat(way(-9.5F, -7, 17, 12, 30, 0), way(-8, -6, 18, 22, 24, 0), way(-8, -6, 18, 22, 24, 0), 1, RIGHT, null));
        SEATS.put("rifle", new Seat(way(-14.5F, -14, 17, 4, 22, 0), way(-14.5F, -13, 18, -3, 11, 0), way(-14.3F, -12.8F, 19, -3, 10, 0), 1.15F, RIGHT, new Vector3f(7, -26, 8)));
        SEATS.put("axe", new Seat(blade(-11, -12, 17.5F, .14F, .76F, .63F, .12F, -.6F, .8F), blade(-10, -11, 17.5F, .14F, .80F, .58F, .12F, -.5F, .85F), blade(-10, -11, 17.5F, .14F, .80F, .58F, .12F, -.5F, .85F), 1, new Vector3f(-13, -18, 1), null));
        SEATS.put("shovel", new Seat(way(-9.5F, -11.5F, 15.5F, -20, 22, 0), way(-9, -10, 16, -8, 20, 0), way(-9, -10, 16, -8, 20, 0), 1, RIGHT, null));
        SEATS.put("push", new Seat(way(-9, -11.5F, 16, -4, 24, 0), way(-8.5F, -10, 16, -3, 23, 0), way(-7.8F, -8.8F, 19.5F, -5, 23, 0), 1, RIGHT, null));
        SEATS.put("turn", new Seat(way(-9, -12, 17, -8, 24, 0), way(-8.5F, -10, 17, -2, 20, 0), way(-8.5F, -10, 17, -2, 20, 0), 1, RIGHT, null));
        SEATS.put("shears", new Seat(way(-10, -11.5F, 16, -18, 26, 62), way(-9, -9.5F, 16.5F, -12, 24, 62), way(-9, -9.5F, 16.5F, -12, 24, 62), 1, RIGHT, null));
        SEATS.put("till", new Seat(way(-13.5F, -13, 15, 0, 28, 0), way(-13, -12, 16, 5, 26, 0), way(-12.5F, -13, 19, 13, 26, 0), 1.1F, new Vector3f(-20, -22, 0), null));
        SEATS.put("rod", new Seat(blade(-10, -12, 16, .10F, .62F, .78F, 0, -1, 0), blade(-9, -10, 16.5F, .12F, .44F, .89F, 0, -1, 0), blade(-9, -10, 16.5F, .12F, .44F, .89F, 0, -1, 0), 1, RIGHT, null));
        SEATS.put("bow", new Seat(way(-8, -9.5F, 21.5F, 4, 14, 40), way(-6, -7.5F, 21.8F, 0, 7, 35), way(-5.5F, -7.2F, 22, 0, 6, 35), 1, new Vector3f(-13, -24, 6), null));
        SEATS.put("shield", new Seat(way(-9, -21, 21, 6, -6, 0), way(-7.5F, -18.5F, 21, 6, -4, 0), way(-4.5F, -16.5F, 22.5F, 4, 0, 0), 1, RIGHT, null));
    }

    /** The thing, in the space of the body; the bones of the two arms; where the right palm is. */
    public final Matrix4f item = new Matrix4f();
    public final Matrix4f[] bones = new Matrix4f[Bone.ALL.length];
    public final Vector3f palm = new Vector3f();
    public final Quaternionf lie = new Quaternionf();
    private final Spring raised = new Spring(1), side = new Spring(), nod = new Spring(), meetL = new Spring(), meetR = new Spring();
    private Hold hold = Hold.of("empty");
    private float since = 9, lastLook;
    /** Which stroke since ever; 0: none now. */
    private int blow;
    private boolean first = true;
    private final Vector3f rest = new Vector3f(), last = new Vector3f();
    private final Quaternionf restLie = new Quaternionf(), lastLie = new Quaternionf();

    public Sight() { for (int i = 0; i < bones.length; i++) bones[i] = new Matrix4f(); }

    /** How much of the sway of a step is its own: none where the picture sways with every step already. */
    public float sway = 1;
    private boolean alone;

    private static Seat seat(Hold h) { return SEATS.getOrDefault(h.name(), SEATS.get("empty")); }

    /** How much larger a thing is for who holds it. */
    public static float near(String hold) { return seat(Hold.of(hold)).near; }

    /** Which bones of the body are in the picture. */
    public boolean sees(Bone b) {
        boolean l = b == Bone.UPPERARM_L || b == Bone.FOREARM_L || b == Bone.HAND_L, r = b == Bone.UPPERARM_R || b == Bone.FOREARM_R || b == Bone.HAND_R;
        return r || l && !alone && (seat(hold).left != null || hold == Hold.of("empty") && meetL.x > .02F);
    }

    /** Something else is in the hand now: it comes up from below. */
    public void raise() { raised.set(0); since = 9; }

    /** From one way to another: where it points goes the short way round, and it rolls about itself meanwhile. One turn for both would throw the point about. */
    private static Place mix(Place a, Place b, float t) {
        Quaternionf to = new Quaternionf().rotationTo(a.lie().transform(new Vector3f(0, 0, 1)), b.lie().transform(new Vector3f(0, 0, 1)));
        Quaternionf roll = new Quaternionf(to).mul(a.lie()).conjugate().mul(b.lie());
        double turn = 2 * Math.atan2(roll.z, roll.w);
        if (turn > Math.PI) turn -= 2 * Math.PI; else if (turn < -Math.PI) turn += 2 * Math.PI;
        return new Place(new Vector3f(a.at()).lerp(b.at(), t), new Quaternionf().slerp(to, t).mul(a.lie()).rotateZ((float) (turn * t)));
    }

    /** After the body, with the same time. eye: in the space of the body. */
    public void update(float dt, Body b, Intent in, Vector3f eye) {
        if (in.hold != hold) { hold = in.hold; blow = 0; }
        alone = in.taken;
        Seat s = seat(hold);
        float heavy = hold.mass(), wk = b.work.x;
        Place plan = mix(mix(s.idle, s.ready, Math.min(1.1F, b.ready.x)), s.work, wk);
        float t = b.striking();
        int now = t < 0 ? 0 : b.struck();
        if (now > 0) plan = across(Stroke.of(hold)[b.blow()], t, plan);
        if (now != blow && !first) { since = 0; rest.set(last).sub(plan.at()); restLie.set(lastLie).mul(new Quaternionf(plan.lie()).conjugate()); }       // one blow runs into the next
        blow = now;
        since += dt;
        float left = since > .5F ? 0 : (1 + 16 * since) * (float) Math.exp(-16 * since);
        Vector3f at = new Vector3f(plan.at()).fma(left, rest);
        Quaternionf lies = left < .002F ? new Quaternionf(plan.lie()) : new Quaternionf().slerp(restLie, left).mul(plan.lie());
        last.set(at);
        lastLie.set(lies);

        // ---------------------------------------------------------------- the same weight as on the body: steps, turns, landings, what the work does to it
        b.act(hold, at, lies, wk, in, .6F);
        float w = b.walk.x * sway, step = (float) Math.sin(b.phase * 2 * Math.PI), turn = first || dt <= 0 ? 0 : (in.lookDown - lastLook) / dt;
        lastLook = in.lookDown;
        side.to(Math.max(-2.2F, Math.min(2.2F, -in.turning * .010F)), 3, .8F, dt);
        nod.to(Math.max(-1.6F, Math.min(1.6F, turn * .006F)), 3, .8F, dt);
        raised.to(1, 1.9F, .9F, dt);
        float down = 1 - raised.x;
        at.add(step * .55F * w + side.x + b.lagX.x * .25F, (Math.abs(step) - .6F) * .5F * w + nod.x + b.lagY.x * .45F - 15 * down, b.lagZ.x * .35F);
        lies.rotateLocalX(Pose.rad(-nod.x * 2 - b.lagY.x * 1.6F + 34 * down)).rotateLocalY(Pose.rad(-side.x * (1 + heavy))).rotateLocalZ(Pose.rad(step * 1.2F * w));
        first = false;

        // ---------------------------------------------------------------- from the eyes to the body
        Matrix4f m = new Matrix4f().translation(eye).rotateX(Pose.rad(in.lookDown));
        m.transformPosition(at, palm);
        lie.set(m.getUnnormalizedRotation(new Quaternionf())).mul(lies);
        float size = in.scale * s.near;
        if (hold == Hold.of("empty")) {
            item.zero();
            float l = meetL.to(in.meetArmL, 2.4F, .9F, dt), r = meetR.to(in.meetArmR, 2.4F, .9F, dt);
            m.transformPosition(new Vector3f(at).lerp(new Vector3f(-4.5F, -4, 15), r), palm);
            arm(-1, m, palm, s.right, s.near);
            arm(1, m, m.transformPosition(new Vector3f(8.5F, -16, 11).lerp(new Vector3f(4.5F, -4, 15), l)), LEFT, s.near);
            return;
        }
        item.translation(palm).rotate(lie).rotate(in.mount).scale(size).translate(-in.gripR.x, -in.gripR.y, -in.gripR.z);
        arm(-1, m, palm, s.right, s.near);
        if (s.left != null && !alone) arm(1, m, item.transformPosition(new Vector3f(in.gripL)), s.left, s.near);
    }

    /** Half the height of the picture at a distance of one. */
    private static final float EDGE = .7F;

    /** An arm is straight in the picture: from a shoulder that is outside of it to the palm, its upper side up. Where it would end inside of the picture it comes more from below. */
    private void arm(int side, Matrix4f m, Vector3f to, Vector3f from, float near) {
        Vector3f palm = new Matrix4f(m).invertAffine().transformPosition(new Vector3f(to)), below = new Vector3f(from.x, -60, 14), way = new Vector3f();
        float low = 0;
        if (end(palm, from, near) > 0) {
            float high = 1;
            for (int i = 0; i < 12; i++) { float c = (low + high) / 2; if (end(palm, way.set(from).lerp(below, c), near) > 0) low = c; else high = c; }
            low = high;
        }
        Vector3f f = new Vector3f(to).sub(m.transformPosition(way.set(from).lerp(below, low))).normalize(), up = m.transformDirection(new Vector3f(0, 1, 0));
        up.fma(-up.dot(f), f).normalize();
        Vector3f y = new Vector3f(f).negate(), x = new Vector3f(y).cross(up), hand = Bone.side(Bone.HAND_L, side).pivot;
        Matrix4f o = new Matrix4f().translation(to).rotate(new Quaternionf().setFromNormalized(new Matrix3f(x, y, up))).scale(near).translate(-hand.x, -hand.y, -hand.z);
        for (Bone b : new Bone[]{Bone.UPPERARM_L, Bone.FOREARM_L, Bone.HAND_L}) bones[Bone.side(b, side).ordinal()].set(o);
    }

    /** How far the end of an arm is above the lower edge of the picture. */
    private static float end(Vector3f palm, Vector3f from, float near) {
        Vector3f e = new Vector3f(from).sub(palm).normalize(LENGTH * near).add(palm);
        return e.y + THICK * near + EDGE * Math.max(0, e.z);
    }

    /** From the palm to where the plates of the upper arm end, and half of how thick they are. */
    private static final float LENGTH = 8.25F, THICK = 5;

    /** It is drawn back, it waits for a moment, it goes through what is ahead at full speed, and it swings out. */
    private static Place across(Stroke of, float t, Place rest) {
        float[] w = of.when();
        int i = 0;
        while (i < w.length - 2 && t > w[i + 1]) i++;
        float u = (t - w[i]) / (w[i + 1] - w[i]);
        u = switch (i) { case 1, 3 -> u; case 2 -> u * u; case 4 -> 1 - (1 - u) * (1 - u); default -> u * u * (3 - 2 * u); };
        Place a = of.ways()[i], b = of.ways()[i + 1];
        return mix(a == null ? rest : a, b == null ? rest : b, u);
    }
}
