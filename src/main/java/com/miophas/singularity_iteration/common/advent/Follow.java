// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import org.joml.Vector3f;

/**
 * 0.1.11.463: what keeps station with a moving wearer. One step per tick (so the frame rate changes nothing): a mass on a critically
 * damped spring that also feels the speed of the wearer. At a steady speed, however high, it is exactly in place; after a sudden turn
 * it swings wide and comes back. A teleport takes it along.
 */
public final class Follow {
    private static final float STIFF = 0.34F, FAR = 1.5F, JUMP = 8F;

    private double x, y, z;
    private final Vector3f speed = new Vector3f(), lag = new Vector3f(), lagSpeed = new Vector3f(), lagBefore = new Vector3f();
    private final Vector3f flow = new Vector3f(), flowBefore = new Vector3f();
    private boolean started;
    /** The way the wearer jumped in the last step (a teleport), else zero. */
    public final Vector3f jump = new Vector3f();

    public void step(double nx, double ny, double nz) {
        jump.zero();
        lagBefore.set(lag);
        flowBefore.set(flow);
        if (started) {
            float dx = (float) (nx - x), dy = (float) (ny - y), dz = (float) (nz - z);
            if (dx * dx + dy * dy + dz * dz > JUMP * JUMP && speed.distance(dx, dy, dz) > JUMP * 0.7F) {
                jump.set(dx, dy, dz);      // not a way that it went: everything near it came along
            } else {
                // the lag in the frame of the wearer: a = -k2 lag - 2k lag' - (change of speed)
                float ax = dx - speed.x, ay = dy - speed.y, az = dz - speed.z;
                lagSpeed.sub(ax, ay, az);
                lagSpeed.fma(-STIFF * STIFF, lag).mul(1 / (1 + 2 * STIFF));
                lag.add(lagSpeed);
                float far = lag.length();
                if (far > FAR) {
                    lag.mul(FAR / far);
                    lagSpeed.mul(0.5F);
                }
                speed.set(dx, dy, dz);
                flow.lerp(speed, 0.28F);
            }
        } else {
            started = true;
        }
        x = nx;
        y = ny;
        z = nz;
    }

    public Vector3f trail(float partial, Vector3f out) { return lagBefore.lerp(lag, partial, out); }

    public Vector3f flow(float partial, Vector3f out) { return flowBefore.lerp(flow, partial, out); }

    public void reset() {
        started = false;
        speed.zero();
        lag.zero();
        lagSpeed.zero();
        lagBefore.zero();
        flow.zero();
        flowBefore.zero();
        jump.zero();
    }
}
