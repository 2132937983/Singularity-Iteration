// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.469 (KINESIS): the body on every {@link Way}. Each is worked out from how fast it goes and what it holds, like the walk; none is a recorded clip. What two of them share
 * in one moment is mixed, so that who dives from a ladder goes from rung to stroke without a jump.
 */
final class Ways {
    private final Spring[] on = new Spring[Way.ALL.length];
    private final Spring slide = new Spring(), still = new Spring(1), pace = new Spring(), rows = new Spring(), lean = new Spring(), side = new Spring(), bob = new Spring();
    private float stroke, rung, wall, lastUp;
    private final float[] oar = new float[2];
    private boolean first = true;

    /** How much of the picture is a way, and how much of that leaves the left hand no time for what is held. */
    float much;
    /** How much of it lies, and then holds its head as that wants it. */
    float laid;
    private final Pose one = new Pose(), sum = new Pose();
    private final Matrix4f[] bones = new Matrix4f[Bone.ALL.length];
    private final Vector3f palm = new Vector3f(), onePalm = new Vector3f();
    private final Quaternionf lie = new Quaternionf(), oneLie = new Quaternionf();
    /** How much of what is held goes as the way wants it. */
    float leads;

    Ways() { for (int i = 0; i < on.length; i++) on[i] = new Spring(); }

    private static float soft(float a, float b, float x) { float t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static float sin(double x) { return (float) Math.sin(x); }

    private static float fract(float x) { return x - (float) Math.floor(x); }

    /** use: how much the thing in the hand is used, 0..1; then it points where its owner looks, also here. */
    void update(float dt, Intent in, Hold hold, float use, float time) {
        float all = 0;
        for (Way w : Way.ALL) {
            Spring s = on[w.ordinal()];
            if (w == Way.NONE) continue;
            if (first) s.set(in.way == w ? 1 : 0); else s.to(in.way == w ? 1 : 0, 2.2F, 1, dt);
            if (s.x < .002F && in.way != w) s.set(0);
            all += Math.max(0, s.x);
        }
        much = Math.min(1, all);
        laid = leads = holds = 0;
        float speed = (float) Math.sqrt(in.ahead * in.ahead + in.left * in.left + in.up * in.up);
        float v = pace.to(speed, 1.6F, 1, dt), lift = dt > 0 && !first ? (in.up - lastUp) / dt : 0;
        lastUp = in.up;
        lean.to(Math.max(-1, Math.min(1, in.ahead / 110)), 2, .8F, dt);
        side.to(Math.max(-1, Math.min(1, in.turning / 120)), 1.6F, .8F, dt);
        bob.to(Math.max(-2.2F, Math.min(2.2F, -lift * .0011F)), 3, .5F, dt);
        slide.to(in.way == Way.CLIMB && in.up < -18 ? 1 : 0, 2.6F, 1, dt);
        rows.to(in.oar[0] >= 0 || in.oar[1] >= 0 ? 1 : 0, 1.8F, 1, dt);
        for (int s = 0; s < 2; s++) if (in.oar[s] >= 0) oar[s] = in.oar[s];
        still.to(Math.abs(in.up) < 3 ? 1 : 0, 3, 1, dt);
        float off = in.wall - wall;
        while (off > 180) off -= 360;
        while (off < -180) off += 360;
        wall += first ? off : off * (1 - (float) Math.exp(-dt * 9));
        stroke = fract(stroke + dt * switch (in.way) { case SWIM -> mix(.42F, 1.15F, soft(10, 110, v)); case CRAWL -> in.ahead / 19; case TREAD -> mix(.7F, 1.15F, soft(0, 50, v)); default -> 0; });
        rung = fract(rung + dt * in.up / CYCLE);
        first = false;
        if (much <= 0) return;

        float so = 0;
        for (Way w : Way.ALL) {
            float k = on[w.ordinal()].x;
            if (w == Way.NONE || k <= 0) continue;
            one.reset();
            onePalm.set(-7.5F, 2, 2);
            oneLie.identity();
            float carried = switch (w) {
                case SWIM -> swim(in, hold, use, v, time);
                case CRAWL -> crawl(in, hold, use);
                case TREAD -> tread(in, time);
                case CLIMB -> climb(hold, use);
                case RIDE -> ride(in, hold, time);
                case GLIDE -> glide(in, hold, use, time);
                case SPIN -> spin();
                case SLEEP -> sleep(hold, time);
                default -> limp();
            } * (1 - use);
            so += k;
            sum.blend(one, k / so);
            if (so == k) { sum.set(one); palm.set(onePalm); lie.set(oneLie); } else { palm.lerp(onePalm, k / so); lie.slerp(oneLie, k / so); }
            leads += k * carried;
            if (w == Way.TREAD || w == Way.RIDE) holds += k;
            if (w.flat() || w == Way.SLEEP || w == Way.LIMP) laid += k;
        }
        leads = Math.min(1, leads / Math.max(1, all));
        laid = Math.min(1, laid / Math.max(1, all));
        holds = hold == Hold.of("empty") ? 0 : Math.min(1, holds / Math.max(1, all));
    }

    /** The body as it would go on its feet, over into what the way makes of it. Who sits or treads water with something in the hands turns the chest to it as on his feet. */
    void over(Pose pose) {
        chest.set(pose.at(Bone.CHEST));
        pose.blend(sum, much);
        pose.at(Bone.CHEST).slerp(chest, holds);
    }

    private final Quaternionf chest = new Quaternionf();
    private float holds;

    Quaternionf head() { return sum.at(Bone.HEAD); }

    /** From between the hips, in the turn of the body: where the palm is and how the thing lies. */
    void carry(Vector3f at, Quaternionf lies) {
        if (leads <= 0) return;
        at.lerp(palm, leads);
        lies.slerp(lie, leads);
    }

    // ---------------------------------------------------------------- the ways
    /** One arm after the other: in over the head, down under the chest, out at the hip, and back over the water. t x y z, for the left; feet at 0. */
    private static final float[] STROKE = {0, 3.9F, 31, .8F, .17F, 3.7F, 30.8F, 2, .32F, 4.8F, 26.4F, 6.6F, .45F, 3.6F, 19.4F, 7.2F, .59F, 6.4F, 13.2F, 2.6F, .72F, 9.6F, 17.6F, -.6F, .87F, 8.4F, 25.8F, -.9F},
        /** Where the elbow is then: high over the water, and out to the side under it. */
        ELBOW = {0, .5F, 0, -.85F, .17F, .7F, 0, -.7F, .32F, .95F, .15F, -.2F, .45F, .95F, .2F, -.15F, .59F, .6F, .2F, -.8F, .72F, .15F, .25F, -1, .87F, .15F, -.2F, -1};

    private float swim(Intent in, Hold hold, float use, float v, float time) {
        boolean full = hold != Hold.of("empty");
        float round = stroke * 2 * (float) Math.PI, go = soft(6, 60, v), roll = -24 * (float) Math.cos(round) * (full ? .55F : 1);
        one.set(Bone.PELVIS, -2 + 3 * sin(round * 2 + .6), roll * .45F, 0).set(Bone.CHEST, -7, roll * .65F + side.x * 14, side.x * 9);
        ahead(in, roll);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            double kick = round * 3 + s * Math.PI;
            float wide = mix(5, 2.5F, go);
            leg(side, mix(5, 1, go) + mix(9, 14, go) * sin(kick), wide, mix(16, 12, go) + 13 * sin(kick - 1.25), 58 + 12 * sin(kick - 1.9));
        }
        one.matrices(bones);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            Vector3f e = loop(ELBOW, fract(stroke + s * .5F), side);
            hand(side, loop(STROKE, fract(stroke + s * .5F), side), e.x, e.y, e.z);
        }
        prone(hold);
        return 1;
    }

    private static final float[] PULL = {0, 4.4F, 29.4F, 3.6F, .55F, 6.2F, 22.4F, 3.9F, .78F, 7.2F, 24.6F, 1.6F};

    /** Flat on the ground: an elbow goes ahead, the knee on the other side comes up, and it pulls itself over them. */
    private float crawl(Intent in, Hold hold, float use) {
        float round = stroke * 2 * (float) Math.PI;
        one.root.z = -.7F;
        one.set(Bone.PELVIS, 3, 9 * sin(round), 7 * sin(round + 1.2)).set(Bone.CHEST, -17, -12 * sin(round), -11 * sin(round + 1.2));
        ahead(in, 0);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            float up = .5F + .5F * sin(round + 2.3 + s * Math.PI);
            leg(side, -9 - 16 * up, 11 + 40 * up, 24 + 62 * up, 38 - 22 * up);
        }
        one.matrices(bones);
        for (int s = 0; s < 2; s++) { int side = s == 0 ? 1 : -1; hand(side, loop(PULL, fract(stroke + s * .5F), side), side, -.35F, -.35F); }
        prone(hold);
        if (hold != Hold.of("empty")) onePalm.set(-7.8F, 9, 1.8F);
        return 1;
    }

    /** What is held points where the body goes. */
    private void prone(Hold hold) {
        if (hold.act() == Hold.Act.GUARD) { onePalm.set(-5, 8, 5.5F); return; }
        onePalm.set(hold.mass() > .6F ? -7 : -7.6F, hold.mass() > .6F ? 4 : 7, 4.2F);
        oneLie.rotationX(Pose.rad(-87));
    }

    /** The legs go round under it, the hands press the water down; it leans where it goes. */
    private float tread(Intent in, float time) {
        float round = stroke * 2 * (float) Math.PI, rise = soft(5, 60, in.up);
        one.root.y = .7F * sin(round * 2);
        one.set(Bone.PELVIS, 5 + 16 * lean.x, 0, -in.left * .05F).set(Bone.CHEST, 3 + 3 * sin(round * 2 + 1), in.lookLeft * .25F, 0);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            double a = round + s * Math.PI;
            leg(side, mix(-34, -14, rise) + mix(17, 24, rise) * sin(a), 15 - 9 * rise + 9 * (float) Math.cos(a), mix(56, 30, rise) + 26 * sin(a - 1.3), 26 + 22 * sin(a - 1.9));
        }
        one.matrices(bones);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            double a = round * 2 + s * .5;
            hand(side, new Vector3f(side * (8.4F + 2 * (float) Math.cos(a)), mix(17.2F, 14.5F, rise) + .9F * sin(a * 2), 5.2F + 1.4F * sin(a)), side * .6F, -.5F, -.7F);
        }
        return 0;
    }

    /** So far up is one round of all four; a hand or a foot holds for a part of it. */
    private static final float CYCLE = 21, HOLDS = .6F;

    /** Hand over hand, the foot of the other side with each; down it goes with hands and feet along the rails. */
    private float climb(Hold hold, float use) {
        float turned = wall * (1 - .8F * use), down = slide.x;
        Quaternionf to = new Quaternionf().rotationY(Pose.rad(turned));
        float sway = sin(rung * 2 * Math.PI + .7) * (1 - down);
        one.root.set(to.transform(new Vector3f(.5F * sway, 0, -.5F - .7F * down)));
        one.set(Bone.PELVIS, 2, turned + 4 * sway, 3 * sway).set(Bone.CHEST, 4 - 7 * down, -7 * sway, -4 * sway);
        one.matrices(bones);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            hand(side, to.transform(rungAt(fract(rung + s * .5F), side * 4, 24.8F, CYCLE * HOLDS * .74F, 4.3F).lerp(new Vector3f(side * 5.6F, 23.5F, 4.2F), down)), to, side * .7F, -.7F, -.2F);
            foot(side, to.transform(rungAt(fract(rung + .5F + s * .5F), side * 2.5F, 5.6F, CYCLE * HOLDS * .6F, 2.5F).lerp(new Vector3f(side * 4.4F, 3.4F + s * 1.2F, 2.2F), down)), to, side * (.35F + .5F * down), mix(-6, 12, down));
        }
        boolean heavy = hold.mass() > .6F;
        onePalm.set(to.transform(new Vector3f(heavy ? -8.2F : -6.8F, heavy ? 2 : 1.5F, -1.5F)));
        oneLie.set(to).mul(new Quaternionf().rotationYXZ(Pose.rad(12), Pose.rad(heavy ? 74 : 66), 0));
        return 1;
    }

    /** Where a hand or foot is, {@code high}: in the middle of its hold; it goes down by {@code far} while it holds, and comes back up off the wall. */
    private Vector3f rungAt(float u, float x, float high, float far, float z) {
        if (u < HOLDS) return new Vector3f(x, high + far * (.5F - u / HOLDS), z);
        float p = (u - HOLDS) / (1 - HOLDS), e = p * p * (3 - 2 * p);
        return new Vector3f(x, high + far * (e - .5F), z - 2.3F * sin(p * Math.PI) * (1 - .85F * still.x));
    }

    private float ride(Intent in, Hold hold, float time) {
        float a = in.astride, gallop = soft(60, 190, Math.abs(in.ahead)) * a;
        one.root.set(0, bob.x * (.25F + .5F * a), 0);
        one.set(Bone.PELVIS, mix(-9, 5, a) + 7 * gallop + bob.x * 2, 0, side.x * 4).set(Bone.CHEST, mix(7, -2, a) + 5 * gallop + bob.x * 3.5F + sin(time * 1.55) * .8F, in.lookLeft * .25F, -side.x * 3);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            leg(side, mix(-94 - s * 3, -58 - 8 * gallop, a) - bob.x * 2, mix(9, 33, a), mix(20 + s * 8, 66 + 12 * gallop, a) + bob.x * 4, mix(-4, -12, a));
        }
        one.matrices(bones);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            Vector3f to = new Vector3f(side * 3.3F, 13.6F, 6).lerp(new Vector3f(side * 1.7F, 15.2F + bob.x * .5F + gallop, 6.4F + gallop), a);      // on the knees, or at the reins
            to.lerp(new Vector3f(side * 4.6F, 16.6F - 1.5F * sin(oar[s]), 6.2F + 2.6F * (float) Math.cos(oar[s])), rows.x);
            hand(side, to, side * .7F, -.6F, -.4F);
        }
        return 0;
    }

    /** Stretched out, chest up, the arms a little spread: they steer. */
    private float glide(Intent in, Hold hold, float use, float time) {
        float shake = (sin(time * 11.3) + sin(time * 17.9 + 1)) * .7F, turn = side.x;
        one.set(Bone.PELVIS, 2, turn * 6, turn * 4).set(Bone.CHEST, -11, turn * 10, turn * 10);
        ahead(in, 0);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            leg(side, 5 + shake * .5F + s * 2 - Math.max(0, side * turn) * 14, 3.5F + Math.max(0, side * turn) * 7, 7 + s * 4 + Math.max(0, side * turn) * 26, 64);
            arm(side, 13 + shake - 22 * Math.max(0, side * turn), side * (24 + 30 * Math.max(0, side * turn) - 10 * Math.max(0, -side * turn) + shake), -14);
        }
        prone(hold);
        return 1;
    }

    private float spin() {
        one.set(Bone.PELVIS, 0, 0, 0).set(Bone.CHEST, -3, 0, 0).set(Bone.HEAD, -18, 0, 0);
        leg(1, 2, 1, 5, 70);
        leg(-1, 7, 1, 12, 70);
        one.matrices(bones);
        for (int s = 0; s < 2; s++) { int side = s == 0 ? 1 : -1; hand(side, new Vector3f(side * 1.5F, 30.6F - s * 1.6F, 2.6F), side, 0, .25F); }
        prone(Hold.of("empty"));
        return 1;
    }

    /** Hands on the belly; a blade lies on the chest under them, its point to the feet. */
    private float sleep(Hold hold, float time) {
        float breath = sin(time * 1.1);
        one.set(Bone.PELVIS, 0, 0, 0).set(Bone.CHEST, -1.5F + breath, 0, 0).set(Bone.HEAD, 7, 0, 5);
        leg(1, -1, 4, 3, 24);
        leg(-1, -2, 5, 5, 28);
        one.matrices(bones);
        for (int s = 0; s < 2; s++) { int side = s == 0 ? 1 : -1; hand(side, new Vector3f(-side * .6F, 15.3F + s * 1.3F, 4.3F + breath * .15F), side, -.25F, -.15F); }
        if (hold.act() == Hold.Act.SLASH) { onePalm.set(-.6F, 4.6F, 5); oneLie.rotationX(Pose.rad(88)); }
        else if (hold.act() == Hold.Act.GUARD) onePalm.set(-.6F, 5, 5);
        else { onePalm.set(-8, 1.5F, 1.5F); oneLie.rotationX(Pose.rad(88)); }
        return 1;
    }

    private float limp() {
        one.set(Bone.PELVIS, 2, 6, 0).set(Bone.CHEST, 9, -12, 5).set(Bone.HEAD, 20, 12, 14);
        leg(1, -16, 9, 27, 30);
        leg(-1, 7, 7, 15, 34);
        arm(1, -22, 30, -34);
        arm(-1, 12, -20, -22);
        onePalm.set(-7.5F, 2, 2);
        oneLie.rotationX(Pose.rad(50));
        return 1;
    }

    // ---------------------------------------------------------------- limbs
    /** Who lies flat looks ahead, over the head, as far as a neck goes back. */
    private void ahead(Intent in, float roll) {
        float back = Math.max(-46, Math.min(20, in.lookDown));
        one.at(Bone.HEAD).rotationYXZ(Pose.rad(-roll * 1.05F), Pose.rad(back), Pose.rad(Math.max(-38, Math.min(38, -in.lookLeft * .6F))));
    }

    private void leg(int side, float pitch, float out, float knee, float toes) {
        one.set(Bone.side(Bone.THIGH_L, side), pitch, 0, side * out).set(Bone.side(Bone.SHIN_L, side), Math.max(1, knee), 0, 0).set(Bone.side(Bone.FOOT_L, side), toes, 0, 0);
        one.at(Bone.side(Bone.HIP_L, side)).slerp(one.at(Bone.side(Bone.THIGH_L, side)), .38F);
    }

    private void arm(int side, float pitch, float out, float elbow) {
        one.set(Bone.side(Bone.UPPERARM_L, side), pitch, 0, out).set(Bone.side(Bone.FOREARM_L, side), Math.min(-3, elbow), 0, 0);
        one.set(Bone.side(Bone.SHOULDER_L, side), 0, 0, side * Math.max(0, Math.abs(out) - 30) * .22F);
    }

    /** To a point of the body at rest, carried by the hips as they are; then the way of the elbow. */
    private void hand(int side, Vector3f to, float x, float y, float z) { hand(side, to, null, x, y, z); }

    private void hand(int side, Vector3f to, Quaternionf turn, float x, float y, float z) {
        Bone sh = Bone.side(Bone.SHOULDER_L, side), ua = Bone.side(Bone.UPPERARM_L, side);
        Vector3f in = new Matrix4f(bones[Bone.CHEST.ordinal()]).invert().transformPosition(new Vector3f(to)).sub(ua.pivot), pole = new Vector3f(x, y, z);
        if (turn != null) turn.transform(pole); else bones[Bone.PELVIS.ordinal()].transformDirection(pole);
        one.set(sh, 0, -side * Math.max(-16, Math.min(22, (in.z - 3) * 3.2F)), side * Math.max(0, Math.min(26, (in.y + 1) * 3.2F)));       // the collar bone goes with the hand
        one.solve(sh, bones);
        Limb.solve(one, bones, ua, Bone.side(Bone.FOREARM_L, side), Bone.side(Bone.HAND_L, side).pivot, 1, to, pole, 0);
    }

    private void foot(int side, Vector3f to, Quaternionf turn, float out, float toes) {
        Bone thigh = Bone.side(Bone.THIGH_L, side), shin = Bone.side(Bone.SHIN_L, side), ft = Bone.side(Bone.FOOT_L, side);
        Limb.solve(one, bones, thigh, shin, ft.pivot, -1, to, turn.transform(new Vector3f(side * out, .1F, 1)), 0);
        Quaternionf q = new Quaternionf(one.at(Bone.PELVIS)).mul(one.at(thigh)).mul(one.at(shin)).conjugate();
        one.at(ft).set(q.mul(turn).mul(new Quaternionf().rotationX(Pose.rad(toes))));
        one.at(Bone.side(Bone.HIP_L, side)).slerp(one.at(thigh), .38F);
    }

    /** A closed path through keys of t x y z, smooth in every one of them; side: -1 is its mirror image. */
    static Vector3f loop(float[] k, float u, int side) {
        int n = k.length / 4, i = n - 1;
        for (int j = 0; j < n; j++) if (u >= k[j * 4]) i = j;
        float a = k[i * 4], b = i == n - 1 ? 1 : k[i * 4 + 4], h = b - a, t = (u - a) / h, t2 = t * t, t3 = t2 * t;
        int p = (i + n - 1) % n, q = (i + 1) % n, r = (i + 2) % n;
        float before = h + span(k, p), after = h + span(k, q);
        Vector3f o = new Vector3f();
        for (int c = 1; c < 4; c++) {
            float p0 = k[i * 4 + c], p1 = k[q * 4 + c], m0 = (p1 - k[p * 4 + c]) / before * h, m1 = (k[r * 4 + c] - p0) / after * h;
            o.setComponent(c - 1, (2 * t3 - 3 * t2 + 1) * p0 + (t3 - 2 * t2 + t) * m0 + (3 * t2 - 2 * t3) * p1 + (t3 - t2) * m1);
        }
        o.x *= side;
        return o;
    }

    private static float span(float[] k, int i) { int n = k.length / 4; return (i == n - 1 ? 1 : k[i * 4 + 4]) - k[i * 4]; }
}
