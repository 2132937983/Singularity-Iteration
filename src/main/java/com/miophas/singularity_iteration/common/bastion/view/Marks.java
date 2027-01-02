// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.470 (BASTION): the marks that are made in more than one place. */
public final class Marks {
    private Marks() { }

    /** Where a module will stand: its edges, and the eight corners closing on it. closed: 0..1 and beyond; negative: no corners. */
    public static Ink stand(Stand s, boolean fits, float closed) {
        Kit.Kind k = s.kind();
        Kit.Layout l = s.layout();
        Ink ink = new Ink(s.x(), s.y(), s.z());
        Matrix4f at = new Matrix4f().translate(l.cx(), 0, l.cz()).rotateY((float) Math.toRadians(k.yaw(s.turn()))).scale(l.stretch(), 1, 1);
        Vector3f lo = new Vector3f(9), hi = new Vector3f(-9), a = new Vector3f(), b = new Vector3f();
        int colour = fits ? Ink.WHITE : Ink.STOP;
        for (float[] x : k.boxes()) {
            a.set(x[0], x[1], x[2]).div(16);
            b.set(x[3], x[4], x[5]).div(16);
            lo.min(a);
            hi.max(b);
            ink.box(at, a, b, .75F, 1.3F, colour, 0);
        }
        if (closed >= 0) ink.corners(at, lo, hi, 1, closed, .35F, 2.4F, colour);
        return ink;
    }
}
