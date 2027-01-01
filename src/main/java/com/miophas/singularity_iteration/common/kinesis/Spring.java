// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

/** 0.1.12 prototype (KINESIS): a weight on a spring, solved exactly, so that it is the same at 20 and at 240 frames a second. hz: how stiff; damp: 1 does not swing over. */
public final class Spring {
    public float x, v;

    public Spring() { }

    public Spring(float x) { this.x = x; }

    public float to(float goal, float hz, float damp, float dt) {
        if (dt <= 0) return x;
        double w = 6.283185307 * hz, d = x - goal, e, c, s;
        if (damp >= 0.999F) {
            e = Math.exp(-w * dt);
            double j = (v + w * d) * dt;
            x = (float) (goal + (d + j) * e);
            v = (float) ((v - w * j) * e);
            return x;
        }
        double wd = w * Math.sqrt(1 - damp * damp), z = damp * w, k = (v + z * d) / wd;
        e = Math.exp(-z * dt);
        c = Math.cos(wd * dt);
        s = Math.sin(wd * dt);
        x = (float) (goal + e * (d * c + k * s));
        v = (float) (e * ((k * wd - z * d) * c - (d * wd + z * k) * s));
        return x;
    }

    public void hit(float dv) { v += dv; }

    public void set(float to) { x = to; v = 0; }
}
