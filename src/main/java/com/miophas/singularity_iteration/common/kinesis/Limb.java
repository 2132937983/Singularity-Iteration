// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.12 prototype (KINESIS): an arm or a leg that finds its way to a point. The elbow and the knee are hinges: they bend one way, and never further than
 * they can; a limb that is asked too far reaches softly and stays a little bent, because a limb that locks straight pops. Only who stands still stands on straight legs.
 */
public final class Limb {
    private Limb() { }

    /** straight: 1 lets the limb stretch out, 0 keeps it bent. Returns how far the end of the limb was from where it should be: pixels. */
    public static float solve(Pose pose, Matrix4f[] m, Bone upper, Bone lower, Vector3f end, int bend, Vector3f target, Vector3f pole, float straight) {
        Matrix4f carry = m[upper.parent.ordinal()];
        Matrix4f back = new Matrix4f(carry).invert();
        Vector3f to = back.transformPosition(new Vector3f(target)).sub(upper.pivot), side = back.transformDirection(new Vector3f(pole));
        Vector3f a = new Vector3f(lower.pivot).sub(upper.pivot), b = new Vector3f(end).sub(lower.pivot);
        float want = to.length(), lb = b.length(), full = new Vector3f(a).add(b).length();
        // soft reach: near the full length more asking brings less
        float soft = full * (0.92F + 0.065F * straight), most = full * (0.995F + 0.0047F * straight);
        float d = want <= soft ? want : soft + (most - soft) * (1 - (float) Math.exp(-(want - soft) / (most - soft) * (1 + 3 * straight)));
        // |a + R b|^2 = d^2 with R a turn about x by the bend f
        float ab = -a.y * lb, c = (d * d - a.lengthSquared() - lb * lb) / (2 * ab);
        float f = (float) Math.acos(Math.max(-0.87F, Math.min(1, c)));
        Quaternionf hinge = pose.at(lower).rotationX(-bend * f);
        Vector3f v = hinge.transform(new Vector3f(b)).add(a);
        Vector3f e1 = new Vector3f(v).normalize(), e3 = new Vector3f(bend, 0, 0), e2;
        e3.sub(new Vector3f(e1).mul(e3.dot(e1))).normalize();
        e2 = new Vector3f(e3).cross(e1);
        Vector3f t1 = want < 1e-4F ? new Vector3f(0, -1, 0) : new Vector3f(to).div(want), t2 = new Vector3f(side).sub(new Vector3f(t1).mul(side.dot(t1)));
        if (t2.lengthSquared() < 1e-5F) t2.set(0, 0, -bend).sub(new Vector3f(t1).mul(-bend * t1.z));
        t2.normalize();
        Vector3f t3 = new Vector3f(t1).cross(t2);
        Matrix3f from = new Matrix3f(e1, e2, e3).transpose(), at = new Matrix3f(t1, t2, t3);
        pose.at(upper).setFromNormalized(at.mul(from));
        pose.solve(upper, m);
        pose.solve(lower, m);
        for (Bone o : Bone.ALL) if (o.parent == lower) pose.solve(o, m);
        return Math.max(0, want - new Vector3f(v).length());
    }
}
