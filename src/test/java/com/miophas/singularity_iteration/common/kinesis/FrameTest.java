// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.469 (KINESIS): between the bones of a body and the six parts of the game nothing is lost that both of them know. */
class FrameTest {
    private static Frame moving(String hold, float ahead, int steps) {
        Body b = new Body();
        Intent in = new Intent();
        in.hold = Hold.of(hold);
        in.gripR.set(0, 0, -6);
        in.gripL.set(0, 2, 2);
        in.ahead = ahead;
        in.ready = 1;
        for (int i = 0; i < steps; i++) b.update(.02F, in);
        return new Frame().set(b.bones, 0);
    }

    private static Vector3f game(Matrix4f m, Vector3f rest) { return m.transformPosition(new Vector3f(rest)); }

    @Test
    void atRestBothStandAtTheSamePlace() {
        Frame f = new Frame();
        float[] v = new float[6];
        for (Frame.Joint j : Frame.Joint.ALL) {
            f.write(j, v);
            assertEquals(j.rest.x, v[0], 1e-4F, j.name());
            assertEquals(24 - j.rest.y, v[1], 1e-4F, j.name());
            assertEquals(-j.rest.z, v[2], 1e-4F, j.name());
            for (int i = 3; i < 6; i++) assertEquals(0, v[i], 1e-4F, j.name());
        }
    }

    @Test
    void aPoseOfTheGameComesBackAsItWas() {
        Random r = new Random(7);
        float[] v = new float[6];
        for (int n = 0; n < 500; n++) for (Frame.Joint j : Frame.Joint.ALL) {
            float[] in = {r.nextFloat() * 8 - 4, r.nextFloat() * 20, r.nextFloat() * 8 - 4, r.nextFloat() * 6 - 3, r.nextFloat() * 2.8F - 1.4F, r.nextFloat() * 6 - 3};
            Frame f = new Frame();
            f.read(j, in[0], in[1], in[2], in[3], in[4], in[5]);
            f.write(j, v);
            Matrix4f was = new Matrix4f().translation(in[0], in[1], in[2]).rotate(new Quaternionf().rotationZYX(in[5], in[4], in[3]));
            Matrix4f is = new Matrix4f().translation(v[0], v[1], v[2]).rotate(new Quaternionf().rotationZYX(v[5], v[4], v[3]));
            Vector3f p = new Vector3f(3, 9, -2);
            assertEquals(0, game(was, p).distance(game(is, p)), .01F, j + " " + n);
            // and every bone of that part is where the part is: the hand at the end of a stiff arm
            Bone end = Frame.of(j)[Frame.of(j).length - 1];
            Vector3f rest = new Vector3f(end.pivot), there = Frame.TO_GAME.transformPosition(f.place(end, rest, new Vector3f())).mul(16);
            assertEquals(0, there.distance(game(was, new Vector3f(rest.x - j.rest.x, j.rest.y - rest.y, j.rest.z - rest.z))), .01F, j + " " + n);
        }
    }

    @Test
    void aBentArmIsWrittenFromItsShoulderToItsHand() {
        for (String hold : new String[]{"drill", "saw", "rifle", "bow", "saber", "wrench"}) {
            Frame f = moving(hold, 90, 60);
            for (Frame.Joint j : Frame.Joint.ALL) {
                Bone[] b = Frame.of(j);
                if (b.length < 3) continue;
                Matrix4f part = f.part(j, new Matrix4f());
                Vector3f root = part.transformPosition(new Vector3f()).mul(16), at = Frame.TO_GAME.transformPosition(f.place(b[0], j.rest, new Vector3f())).mul(16);
                assertEquals(0, root.distance(at), .02F, hold + " " + j);
                Vector3f rest = b[2].pivot, way = part.transformPosition(new Vector3f(rest.x - j.rest.x, j.rest.y - rest.y, j.rest.z - rest.z).div(16)).mul(16).sub(root);
                Vector3f real = Frame.TO_GAME.transformPosition(f.place(b[2], rest, new Vector3f())).mul(16).sub(at);
                assertTrue(way.angle(real) < .02F, hold + " " + j + " points beside its end by " + Math.toDegrees(way.angle(real)));
            }
        }
    }

    @Test
    void onTheWayFromOnePoseToTheOtherNoLimbComesApart() {
        Frame a = moving("empty", 0, 30), b = moving("drill", 120, 60);
        for (float w = 0; w <= 1; w += .1F) {
            Frame f = new Frame().set(a).mix(b, w);
            for (Bone[] pair : new Bone[][]{{Bone.UPPERARM_R, Bone.FOREARM_R}, {Bone.FOREARM_R, Bone.HAND_R}, {Bone.UPPERARM_L, Bone.FOREARM_L}, {Bone.THIGH_R, Bone.SHIN_R}, {Bone.SHIN_L, Bone.FOOT_L}})
                assertEquals(0, f.place(pair[0], pair[1].pivot, new Vector3f()).distance(f.at[pair[1].ordinal()]), 1e-3F, pair[1] + " at " + w);
        }
    }

    /** Maneuver flight and the clips know only stiff arms and legs: their joints bend the right way, and hands and feet stay within two pixels of where they were put. */
    @Test
    void aStiffPoseGetsItsJoints() {
        java.util.Random r = new java.util.Random(5);
        for (int n = 0; n < 400; n++) {
            Frame f = new Frame();
            for (Frame.Joint j : Frame.Joint.ALL) {
                float k = j == Frame.Joint.BODY ? .08F : 1;                       // the trunk of a clip carries its limbs along
                f.read(j, j.rest.x, 24 - j.rest.y, -j.rest.z, (r.nextFloat() - .5F) * 2.4F * k, (r.nextFloat() - .5F) * .5F * k, (r.nextFloat() - .5F) * 1.2F * k);
            }
            f.joined();
            Frame b = new Frame().set(f).limber(n % 2 * 26);
            for (Bone[] limb : new Bone[][]{{Bone.UPPERARM_R, Bone.FOREARM_R, Bone.HAND_R}, {Bone.UPPERARM_L, Bone.FOREARM_L, Bone.HAND_L}, {Bone.THIGH_R, Bone.SHIN_R, Bone.FOOT_R}, {Bone.THIGH_L, Bone.SHIN_L, Bone.FOOT_L}}) {
                int a = limb[0].ordinal(), c = limb[1].ordinal(), e = limb[2].ordinal();
                assertTrue(b.at[e].distance(f.at[e]) < 2, limb[2] + " moved by " + b.at[e].distance(f.at[e]));
                for (int k = 0; k < 2; k++) assertEquals(0, b.place(limb[k], limb[k + 1].pivot, new Vector3f()).distance(b.at[limb[k + 1].ordinal()]), 1e-3F, limb[k + 1].name());
                float bend = new Quaternionf(b.turn[a]).conjugate().mul(b.turn[c]).getEulerAnglesXYZ(new Vector3f()).x;
                assertTrue(limb[0].name().startsWith("UPPER") ? bend < .01F : bend > -.01F, limb[1] + " bends the wrong way: " + Math.toDegrees(bend));
            }
        }
    }

    @Test
    void theMirrorImageIsTheSameBodyTheOtherWayRound() {
        Frame a = moving("saber", 60, 45), b = new Frame().set(a).mirror();
        for (Bone bone : new Bone[]{Bone.HEAD, Bone.CHEST, Bone.HAND_L, Bone.HAND_R, Bone.FOOT_L, Bone.FOOT_R, Bone.UPPERARM_R}) {
            Bone other = bone.name().endsWith("_L") ? Bone.valueOf(bone.name().replace("_L", "_R")) : bone.name().endsWith("_R") ? Bone.valueOf(bone.name().replace("_R", "_L")) : bone;
            Vector3f p = new Vector3f(bone.pivot).add(1, 2, 3), q = a.place(bone, p, new Vector3f());
            assertEquals(0, b.place(other, new Vector3f(-p.x, p.y, p.z), new Vector3f()).distance(-q.x, q.y, q.z), 1e-3F, bone.name());
        }
        Frame twice = new Frame().set(b).mirror();
        for (int i = 0; i < a.at.length; i++) assertEquals(0, a.at[i].distance(twice.at[i]), 1e-5F);
    }
}
