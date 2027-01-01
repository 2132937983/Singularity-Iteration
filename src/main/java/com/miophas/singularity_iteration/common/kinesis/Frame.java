// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.469 (KINESIS): one moment of a body, bone by bone: where the pivot of each bone is and how it is turned. This is where the skeleton of this mod and the six parts
 * of the game's model meet: a frame is read from either of them, two of them are mixed, and what is left goes back into the six parts as well as they can show it.
 *
 * <p>The game's model space: 1/16 block, y down from the neck, -z ahead, x to the left. Nothing here knows a class of the game.
 */
public final class Frame {
    /** The parts of the game's model, and where each of them turns when the body is at rest. */
    public enum Joint {
        HEAD(0, 24, 0), BODY(0, 24, 0), RIGHT_ARM(-5, 22, 0), LEFT_ARM(5, 22, 0), RIGHT_LEG(-1.9F, 12, 0), LEFT_LEG(1.9F, 12, 0);

        public static final Joint[] ALL = values();
        public final Vector3f rest;

        Joint(float x, float y, float z) { rest = new Vector3f(x, y, z); }
    }

    /** From the pixels of a body to the blocks of the game's model; a turn about x, nothing is mirrored. */
    public static final Matrix4f TO_GAME = new Matrix4f().scaling(1 / 16F).mul(new Matrix4f(1, 0, 0, 0, 0, -1, 0, 0, 0, 0, -1, 0, 0, 24, 0, 1)), FROM_GAME = new Matrix4f(TO_GAME).invertAffine();

    public final Vector3f[] at = new Vector3f[Bone.ALL.length];
    public final Quaternionf[] turn = new Quaternionf[Bone.ALL.length];

    public Frame() {
        for (Bone b : Bone.ALL) {
            at[b.ordinal()] = new Vector3f(b.pivot);
            turn[b.ordinal()] = new Quaternionf();
        }
    }

    public Frame set(Frame o) {
        for (int i = 0; i < at.length; i++) {
            at[i].set(o.at[i]);
            turn[i].set(o.turn[i]);
        }
        return this;
    }

    /** From a body that has just moved. up: how much higher it stands than its own floor, pixels. */
    public Frame set(Matrix4f[] bones, float up) {
        for (Bone b : Bone.ALL) {
            Matrix4f m = bones[b.ordinal()];
            m.transformPosition(b.pivot, at[b.ordinal()]).y += up;
            m.getNormalizedRotation(turn[b.ordinal()]);
        }
        return this;
    }

    /** From here to {@code o}: a limb does not come apart on the way, what hangs on a bone goes with it. */
    public Frame mix(Frame o, float w) {
        if (w <= 0) return this;
        if (w >= 1) return set(o);
        for (int i = 0; i < at.length; i++) {
            at[i].lerp(o.at[i], w);
            turn[i].slerp(o.turn[i], w);
        }
        for (Bone b : Bone.ALL) if (hangs(b)) hang(b);
        return this;
    }

    private static boolean hangs(Bone b) {
        return switch (b) { case FOREARM_L, FOREARM_R, HAND_L, HAND_R, SHIN_L, SHIN_R, FOOT_L, FOOT_R -> true; default -> false; };
    }

    private void hang(Bone b) { place(b.parent, b.pivot, at[b.ordinal()]); }

    /** Where a point of the body at rest is now, when it belongs to {@code b}. */
    public Vector3f place(Bone b, Vector3f rest, Vector3f out) { return turn[b.ordinal()].transform(out.set(rest).sub(b.pivot)).add(at[b.ordinal()]); }

    /** Left and right change places. */
    public Frame mirror() {
        for (Bone b : Bone.ALL) {
            int i = b.ordinal();
            at[i].x = -at[i].x;
            turn[i].set(turn[i].x, -turn[i].y, -turn[i].z, turn[i].w);
        }
        for (int i = Bone.SHOULDER_L.ordinal(); i < Bone.ALL.length; i += 2) {
            Vector3f p = at[i]; at[i] = at[i + 1]; at[i + 1] = p;
            Quaternionf q = turn[i]; turn[i] = turn[i + 1]; turn[i + 1] = q;
        }
        return this;
    }

    /** From the body at rest to where {@code b} is now. */
    public Matrix4f matrix(Bone b, Matrix4f out) { return out.translation(at[b.ordinal()]).rotate(turn[b.ordinal()]).translate(-b.pivot.x, -b.pivot.y, -b.pivot.z); }

    /** The same in the model space of the game: what stands there at rest is where it is now. */
    public Matrix4f game(Bone b, Matrix4f out) { return matrix(b, out).mul(FROM_GAME).mulLocal(TO_GAME); }

    // ---------------------------------------------------------------- the six parts of the game
    /** A part of the game's model as it stands: its pivot (x y z) and its turns (x y z, radians). */
    public void read(Joint j, float x, float y, float z, float xRot, float yRot, float zRot) {
        Quaternionf q = new Quaternionf().rotationZYX(zRot, yRot, xRot);
        q.set(q.x, -q.y, -q.z, q.w);
        Vector3f n = new Vector3f(x, 24 - y, -z);
        for (Bone b : of(j)) {
            turn[b.ordinal()].set(q);
            q.transform(at[b.ordinal()].set(b.pivot).sub(j.rest)).add(n);
        }
    }

    /** After all six: the plates at shoulder and hip belong half to the trunk and half to the limb. */
    public Frame joined() {
        for (int s = 0; s < 2; s++) {
            Bone arm = Bone.ALL[Bone.UPPERARM_L.ordinal() + s], sh = Bone.ALL[Bone.SHOULDER_L.ordinal() + s], leg = Bone.ALL[Bone.THIGH_L.ordinal() + s], hip = Bone.ALL[Bone.HIP_L.ordinal() + s];
            Quaternionf q = turn[sh.ordinal()].set(turn[Bone.CHEST.ordinal()]).slerp(turn[arm.ordinal()], .5F);
            q.transform(at[sh.ordinal()].set(sh.pivot).sub(arm.pivot)).add(at[arm.ordinal()]);
            turn[hip.ordinal()].set(turn[Bone.PELVIS.ordinal()]).slerp(turn[leg.ordinal()], .5F);
            at[hip.ordinal()].set(at[leg.ordinal()]);
        }
        return this;
    }

    /**
     * The stiff limbs of a body that the game (or a clip) has posed get their joints. Hands and feet stay where they are; where such a pose has pulled a leg up into the trunk to
     * make it short, the knee bends instead. {@code toes}: how far the feet point down on the way through the air, degrees.
     */
    public Frame limber(float toes) {
        Quaternionf legs = new Quaternionf(turn[Bone.THIGH_L.ordinal()]).slerp(turn[Bone.THIGH_R.ordinal()], .5F);
        turn[Bone.PELVIS.ordinal()].slerp(legs, .3F);
        for (int s = 1; s > -2; s -= 2) {
            limber(Bone.CHEST, Bone.side(Bone.UPPERARM_L, s), Bone.side(Bone.FOREARM_L, s), Bone.side(Bone.HAND_L, s), 1, .982F, .06F);
            limber(Bone.PELVIS, Bone.side(Bone.THIGH_L, s), Bone.side(Bone.SHIN_L, s), Bone.side(Bone.FOOT_L, s), -1, .9965F, .07F);
            turn[Bone.side(Bone.FOOT_L, s).ordinal()].rotateX(Pose.rad(toes));
        }
        return joined();
    }

    private void limber(Bone trunk, Bone upper, Bone lower, Bone end, int bend, float most, float ahead) {
        Vector3f root = place(trunk, upper.pivot, new Vector3f()), to = new Vector3f(at[end.ordinal()]).sub(root), a = new Vector3f(lower.pivot).sub(upper.pivot), b = new Vector3f(end.pivot).sub(lower.pivot);
        Quaternionf was = new Quaternionf(turn[upper.ordinal()]);
        float full = new Vector3f(a).add(b).length(), far = to.length();
        if (far < 1) return;
        to.div(far);
        float front = Math.max(0, turn[trunk.ordinal()].transformInverse(new Vector3f(to)).z), d = Math.min(far, full * (most - ahead * front));
        float lb = b.length(), f = (float) Math.acos(Math.max(-.8F, Math.min(1, (d * d - a.lengthSquared() - lb * lb) / (2 * -a.y * lb))));
        Quaternionf hinge = new Quaternionf().rotationX(-bend * f);
        Vector3f line = was.transform(hinge.transform(new Vector3f(b)).add(a));
        Quaternionf up = turn[upper.ordinal()].rotationTo(line, to).mul(was), low = turn[lower.ordinal()].set(up).mul(hinge);
        at[upper.ordinal()].set(root);
        up.transform(at[lower.ordinal()].set(a)).add(root);
        low.transform(at[end.ordinal()].set(b)).add(at[lower.ordinal()]);
        turn[end.ordinal()].set(bend > 0 ? low : new Quaternionf(low).slerp(was, .5F));
    }

    private static final Bone[][] PARTS = {{Bone.HEAD}, {Bone.PELVIS, Bone.CHEST}, {Bone.UPPERARM_R, Bone.FOREARM_R, Bone.HAND_R}, {Bone.UPPERARM_L, Bone.FOREARM_L, Bone.HAND_L},
        {Bone.THIGH_R, Bone.SHIN_R, Bone.FOOT_R}, {Bone.THIGH_L, Bone.SHIN_L, Bone.FOOT_L}};

    public static Bone[] of(Joint j) { return PARTS[j.ordinal()]; }

    /** Which part of the game's model carries {@code b}. */
    public static Joint joint(Bone b) {
        return switch (b) {
            case HEAD -> Joint.HEAD;
            case PELVIS, CHEST -> Joint.BODY;
            case SHOULDER_R, UPPERARM_R, FOREARM_R, HAND_R -> Joint.RIGHT_ARM;
            case SHOULDER_L, UPPERARM_L, FOREARM_L, HAND_L -> Joint.LEFT_ARM;
            case HIP_R, THIGH_R, SHIN_R, FOOT_R -> Joint.RIGHT_LEG;
            default -> Joint.LEFT_LEG;
        };
    }

    /** The one turn that comes nearest to a limb of two: it goes from its root to its end. */
    private Quaternionf whole(Joint j, Quaternionf out) {
        Bone[] b = PARTS[j.ordinal()];
        out.set(turn[b[b.length == 2 ? 1 : 0].ordinal()]);
        if (b.length < 3) return out;
        Vector3f rest = new Vector3f(b[2].pivot).sub(b[0].pivot), now = new Vector3f(at[b[2].ordinal()]).sub(at[b[0].ordinal()]);
        return now.lengthSquared() < 1 ? out : out.premul(new Quaternionf().rotationTo(out.transform(rest), now));
    }

    /** What the game's part has to be: x y z and the turns about x y z (radians), into {@code out}. */
    public float[] write(Joint j, float[] out) {
        Bone b = PARTS[j.ordinal()][PARTS[j.ordinal()].length == 2 ? 1 : 0];
        Quaternionf q = whole(j, new Quaternionf());
        Vector3f p = q.transform(new Vector3f(j.rest).sub(b.pivot)).add(at[b.ordinal()]);
        out[0] = p.x;
        out[1] = 24 - p.y;
        out[2] = -p.z;
        q.set(q.x, -q.y, -q.z, q.w);
        Vector3f e = angles(q);
        out[3] = e.x;
        out[4] = e.y;
        out[5] = e.z;
        return out;
    }

    /** The turns about x, then y, then z that the game makes of a part. */
    static Vector3f angles(Quaternionf q) {
        float m00 = 1 - 2 * (q.y * q.y + q.z * q.z), m01 = 2 * (q.x * q.y + q.w * q.z), m02 = 2 * (q.x * q.z - q.w * q.y), m12 = 2 * (q.y * q.z + q.w * q.x), m22 = 1 - 2 * (q.x * q.x + q.y * q.y);
        float y = (float) Math.asin(Math.max(-1, Math.min(1, -m02)));
        if (Math.abs(m02) > .99999F) {                                           // straight up or down: x and z are one turn
            float m10 = 2 * (q.x * q.y - q.w * q.z), m11 = 1 - 2 * (q.x * q.x + q.z * q.z);
            return new Vector3f(0, y, (float) Math.atan2(-m10, m11));
        }
        return new Vector3f((float) Math.atan2(m12, m22), y, (float) Math.atan2(m01, m00));
    }

    /** The space of a part of the game at rest, as it stands after {@link #write}: blocks, from its pivot. What is drawn there has to be told where the bone really is. */
    public Matrix4f part(Joint j, Matrix4f out) {
        float[] w = write(j, new float[6]);
        return out.translation(w[0] / 16, w[1] / 16, w[2] / 16).rotate(new Quaternionf().rotationZYX(w[5], w[4], w[3]));
    }
}
