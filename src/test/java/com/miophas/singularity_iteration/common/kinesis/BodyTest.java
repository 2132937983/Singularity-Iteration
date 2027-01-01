// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.12 prototype (KINESIS): a body that is asked for anything at any time stays whole, keeps its feet on the ground and its hands on the grips. */
class BodyTest {
    private static final String[] HOLDS = {"empty", "drill", "saw", "wrench", "scanner", "saber", "rifle", "bow", "shield", "axe", "shovel", "push", "turn", "shears", "till", "rod",
        "sword", "cannon", "shoulder", "spray", "throw", "bear", "roll", "pistol", "frame", "case", "gauge", "card", "plunger"};

    private static Vector3f at(Body b, Bone bone, float x, float y, float z) { return b.bones[bone.ordinal()].transformPosition(new Vector3f(x, y, z)); }

    private static Matrix4f[] stand(Pose pose) {
        Matrix4f[] m = new Matrix4f[Bone.ALL.length];
        pose.matrices(m);
        return m;
    }

    private static float angle(Quaternionf a, Quaternionf b) { return (float) Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(a.dot(b))))); }

    private static Intent holding(String hold) {
        Intent in = new Intent();
        in.hold = Hold.of(hold);
        in.gripR.set(0, 0, -6);
        in.gripL.set(0, 2, 2);
        in.scale = 1;
        return in;
    }

    @Test
    void anArmReachesWhatItCanReachAndBendsOnlyAsAnElbowDoes() {
        Random r = new Random(3);
        for (int i = 0; i < 4000; i++) {
            Pose pose = new Pose();
            Matrix4f[] m = stand(pose);
            Vector3f way = new Vector3f((float) r.nextGaussian(), (float) r.nextGaussian(), (float) r.nextGaussian()).normalize();
            float full = 9.25F, far = 2.9F + r.nextFloat() * 9;
            Vector3f to = new Vector3f(Bone.UPPERARM_L.pivot).add(way.mul(far));
            float miss = Limb.solve(pose, m, Bone.UPPERARM_L, Bone.FOREARM_L, Bone.HAND_L.pivot, 1, to, new Vector3f(.4F, -1, -.6F), 0);
            Quaternionf q = pose.at(Bone.FOREARM_L);
            assertTrue(q.x * Math.signum(q.w == 0 ? 1 : q.w) <= 1e-4F, "the elbow bends backwards");
            assertEquals(0, q.y, 1e-4F);
            assertEquals(0, q.z, 1e-4F);
            Vector3f hand = m[Bone.FOREARM_L.ordinal()].transformPosition(new Vector3f(Bone.HAND_L.pivot));
            assertTrue(hand.isFinite());
            if (far > 4.2F && far < full * .90F) assertTrue(hand.distance(to) < .05F, far + " px off by " + hand.distance(to));
            assertEquals(hand.distance(to), miss, .05F);
        }
    }

    @Test
    void whoStandsStandsStraight() {
        for (Hold h : Hold.all()) {
            Body b = new Body();
            Intent in = new Intent();
            in.hold = h;
            for (int i = 0; i < 240; i++) b.update(1 / 60F, in);
            for (Bone o : new Bone[]{Bone.SHIN_L, Bone.SHIN_R}) {
                double bend = Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(b.pose.at(o).w))));
                assertTrue(bend < 8, h.name() + ": a knee bends by " + bend + " degrees while nothing happens");
            }
            float top = at(b, Bone.HEAD, 0, 32, 0).y;
            assertTrue(top > 31.8F, h.name() + ": the head is at " + top + " px of 32");
        }
    }

    @Test
    void theFootThatCarriesDoesNotSlide() {
        for (float speed : new float[]{40, 69, 90}) for (int way = -1; way <= 1; way += 2) {
            Body b = new Body();
            Intent in = new Intent();
            in.ahead = speed * way * (way < 0 ? .7F : 1);
            Vector3f[] was = {null, null};
            boolean[] ball = new boolean[2];
            float z = 0, worst = 0;
            for (int i = 0; i < 300; i++) {
                b.update(1 / 60F, in);
                z += in.ahead / 60;
                for (int s = 0; s < 2; s++) {
                    Bone f = s == 0 ? Bone.FOOT_L : Bone.FOOT_R;
                    Vector3f toe = at(b, f, s == 0 ? 2 : -2, 0, 2.5F), heel = at(b, f, s == 0 ? 2 : -2, 0, -1.3F), p = toe.y < heel.y ? toe : heel;
                    boolean low = p == toe;
                    p.z += z;
                    assertTrue(p.y > -.9F, "a foot goes " + p.y + " px into the ground");
                    float u = (b.phase + s * .5F) % 1;                      // from the sole down to the heel off: in this time the foot carries
                    if (i > 60 && u > .1F && u < .3F) assertTrue(p.y < .45F, "the foot that carries hangs " + p.y + " px over the ground");
                    if (i > 60 && u > .12F && u < .3F && ball[s] == low) worst = Math.max(worst, Math.abs(p.z - was[s].z) * 60);
                    ball[s] = low;
                    was[s] = p;
                }
            }
            assertTrue(worst < 9, "at " + in.ahead + " px/s a foot on the ground slides " + worst + " px/s");
        }
    }

    @Test
    void theHandsAreAtTheGripsWhereverThePlayerLooks() {
        for (String h : HOLDS) if (!h.equals("empty")) for (float look = -35; look <= 35; look += 35) for (int work = 0; work < 2; work++) for (float walk : new float[]{0, 69}) {
            Body b = new Body();
            Intent in = holding(h);
            in.ready = 1;
            in.work = work;
            in.lookDown = look;
            in.ahead = walk;
            for (int i = 0; i < 240; i++) {
                b.update(1 / 60F, in);
                if (i < 90) continue;
                assertTrue(b.miss[1] < .35F, h + " looking " + look + ": right hand off by " + b.miss[1]);
                if (in.hold.both()) assertTrue(b.miss[0] < .6F, h + " looking " + look + ": left hand off by " + b.miss[0]);
            }
        }
    }

    @Test
    void nothingTheGameCanAskMakesTheBodyJumpOrFallApart() {
        for (int seed = 0; seed < 24; seed++) {
            Random r = new Random(seed);
            Body b = new Body();
            Intent in = holding("empty");
            Quaternionf[] was = new Quaternionf[Bone.ALL.length];
            for (int i = 0; i < 1500; i++) {
                if (r.nextInt(25) == 0) {
                    in.ground = r.nextInt(3) > 0;
                    in.flying = !in.ground && r.nextBoolean();
                    in.ahead = (r.nextFloat() * 2 - .6F) * (in.flying ? 500 : 90);
                    in.left = (r.nextFloat() * 2 - 1) * 60;
                    in.up = in.ground ? 0 : (r.nextFloat() * 2 - 1.3F) * 400;
                    in.sneak = r.nextInt(4) == 0;
                    in.lookDown = r.nextFloat() * 180 - 90;
                    in.lookLeft = r.nextFloat() * 120 - 60;
                    in.ready = r.nextInt(2);
                    in.work = r.nextInt(2);
                    in.draw = r.nextFloat();
                    in.height = r.nextFloat() * 100;
                    in.meetArmL = r.nextInt(2);
                    in.meetLegR = r.nextInt(2);
                    in.way = r.nextInt(3) > 0 ? Way.NONE : Way.ALL[r.nextInt(Way.ALL.length)];
                    in.astride = r.nextInt(2);
                    in.wall = r.nextFloat() * 120 - 60;
                    in.oar[0] = in.oar[1] = in.way == Way.RIDE && r.nextBoolean() ? r.nextFloat() * 6 : -1;
                }
                if (r.nextInt(60) == 0) in.hold = Hold.of(HOLDS[r.nextInt(HOLDS.length)]);
                if (r.nextInt(40) == 0) b.strike(r.nextInt(3));
                if (r.nextInt(40) == 0) b.kick(60);
                if (r.nextInt(40) == 0) b.knock(Bone.ALL[r.nextInt(Bone.ALL.length)], 1, r.nextBoolean() ? 1 : -1);
                b.update(1 / 60F, in);
                for (Bone o : Bone.ALL) {
                    Matrix4f m = b.bones[o.ordinal()];
                    assertTrue(m.isFinite(), o + " is nowhere");
                    Vector3f p = m.transformPosition(new Vector3f(o.pivot));
                    assertTrue(p.length() < 60, o + " is " + p.length() + " px away");
                    assertEquals(1, m.determinant3x3(), .01F, o + " is stretched");
                    Quaternionf q = new Quaternionf(b.pose.at(o));
                    if (was[o.ordinal()] != null && !o.name().startsWith("HAND")) {
                        float turn = angle(q, was[o.ordinal()]);
                        assertTrue(turn < 75, "seed " + seed + ", frame " + i + ": " + o + " turns " + turn + " degrees in one frame");
                    }
                    was[o.ordinal()] = q;
                }
            }
        }
    }

    private static Body on(Way way, String hold, float ahead, float up, float use) {
        Body b = new Body();
        Intent in = holding(hold);
        in.way = way;
        in.ground = false;
        in.ahead = ahead;
        in.up = up;
        in.ready = in.work = use;
        for (int i = 0; i < 180; i++) b.update(1 / 60F, in);
        return b;
    }

    /** What the game cannot lay down for us has to be in the body: knees that bend on a seat, hands on the rungs, a swimmer who is as long as he can be. */
    @Test
    void everyWayIsRecognised() {
        Body seat = on(Way.RIDE, "empty", 0, 0, 0);
        for (Bone knee : new Bone[]{Bone.SHIN_L, Bone.SHIN_R}) {
            float thigh = seat.pose.at(Bone.side(Bone.THIGH_L, knee == Bone.SHIN_L ? 1 : -1)).transform(new Vector3f(0, -1, 0)).z;
            assertTrue(thigh > .5F, "the thigh of a rider points ahead: " + thigh);
            assertTrue(angle(new Quaternionf(seat.pose.at(knee)), new Quaternionf(seat.pose.at(Bone.side(Bone.THIGH_L, knee == Bone.SHIN_L ? 1 : -1)))) > 40, "a rider has knees");
        }
        Body wall = on(Way.CLIMB, "empty", 0, 30, 0);
        assertTrue(Math.max(at(wall, Bone.HAND_L, 6, 12, 0).y, at(wall, Bone.HAND_R, -6, 12, 0).y) > 24, "nobody holds the ladder");
        Body swims = on(Way.SWIM, "empty", 90, 0, 0), stands = on(Way.NONE, "empty", 0, 0, 0);
        assertTrue(Math.max(at(swims, Bone.HAND_L, 6, 12, 0).y, at(swims, Bone.HAND_R, -6, 12, 0).y) > Math.max(at(stands, Bone.HAND_L, 6, 12, 0).y, at(stands, Bone.HAND_R, -6, 12, 0).y) + 8, "no arm of a swimmer is ahead");
    }

    /** One hand may leave for the water or the wall; the one that holds the thing never does, and both are back when it is over. */
    @Test
    void whatIsHeldStaysInTheHandOnEveryWay() {
        for (Way way : Way.ALL) for (String h : HOLDS) if (!h.equals("empty")) for (float use = 0; use <= 1; use++) {
            Body b = on(way, h, 60, 0, use);
            assertTrue(b.miss[1] < .6F, way + " with " + h + ", use " + use + ": right hand off by " + b.miss[1]);
            Intent in = holding(h);
            in.ready = 1;
            for (int i = 0; i < 150; i++) b.update(1 / 60F, in);
            assertTrue(b.miss[1] < .35F && (!in.hold.both() || b.miss[0] < .6F), "back on the ground from " + way + " with " + h + ": " + b.miss[0] + ", " + b.miss[1]);
        }
    }

    @Test
    void aSlowComputerShowsTheSameMovement() {
        for (String h : new String[]{"empty", "drill", "saber"}) {
            Body slow = new Body(), quick = new Body();
            for (int i = 0; i < 150; i++) {
                float t = i / 30F;
                Intent in = holding(h);
                in.ahead = t > 1 && t < 3.5F ? 69 : 0;
                in.ready = t > .5F ? 1 : 0;
                in.work = t > 3.8F ? 1 : 0;
                slow.update(1 / 30F, in);
                for (int k = 0; k < 4; k++) quick.update(1 / 120F, in);
                for (Bone o : Bone.ALL) {
                    float d = at(slow, o, o.pivot.x, o.pivot.y, o.pivot.z).distance(at(quick, o, o.pivot.x, o.pivot.y, o.pivot.z));
                    assertTrue(d < 2.5F, h + " at " + t + " s: " + o + " differs by " + d + " px");
                }
            }
        }
    }

    @Test
    void aSpringIsTheSameAtEveryStep() {
        Spring a = new Spring(), b = new Spring();
        for (int i = 0; i < 20; i++) {
            a.to(5, 3, .5F, .05F);
            for (int k = 0; k < 10; k++) b.to(5, 3, .5F, .005F);
            assertEquals(a.x, b.x, 1e-3F);
        }
        assertEquals(5, a.to(5, 3, .5F, 9), 1e-4F);
    }
}
