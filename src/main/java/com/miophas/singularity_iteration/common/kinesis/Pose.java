// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 0.1.12 prototype (KINESIS): how the body stands: where the pelvis is, and a turn for every bone in the space of the one that carries it. */
public final class Pose {
    public final Vector3f root = new Vector3f();
    public final Quaternionf[] turn = new Quaternionf[Bone.ALL.length];

    public Pose() { for (int i = 0; i < turn.length; i++) turn[i] = new Quaternionf(); }

    public Quaternionf at(Bone b) { return turn[b.ordinal()]; }

    /** Degrees; first roll, then pitch, then yaw. Pitch leans what stands forward and swings what hangs back. */
    public Pose set(Bone b, double pitch, double yaw, double roll) {
        at(b).rotationYXZ(rad(yaw), rad(pitch), rad(roll));
        return this;
    }

    public Pose add(Bone b, double pitch, double yaw, double roll) {
        at(b).mul(new Quaternionf().rotationYXZ(rad(yaw), rad(pitch), rad(roll)));
        return this;
    }

    public static float rad(double d) { return (float) (d * 0.017453292519943295); }

    public Pose set(Pose o) {
        root.set(o.root);
        for (int i = 0; i < turn.length; i++) turn[i].set(o.turn[i]);
        return this;
    }

    public Pose reset() {
        root.zero();
        for (Quaternionf q : turn) q.identity();
        return this;
    }

    public Pose blend(Pose o, float w) {
        if (w <= 0) return this;
        root.lerp(o.root, Math.min(1, w));
        for (int i = 0; i < turn.length; i++) turn[i].slerp(o.turn[i], Math.min(1, w));
        return this;
    }

    /** Every bone, from the body at rest to where it is now. */
    public Matrix4f[] matrices(Matrix4f[] out) {
        for (Bone b : Bone.ALL) solve(b, out);
        return out;
    }

    void solve(Bone b, Matrix4f[] out) {
        int i = b.ordinal();
        if (out[i] == null) out[i] = new Matrix4f();
        if (b.parent == null) out[i].translation(root); else out[i].set(out[b.parent.ordinal()]);
        out[i].translate(b.pivot).rotate(turn[i]).translate(-b.pivot.x, -b.pivot.y, -b.pivot.z);
    }
}
