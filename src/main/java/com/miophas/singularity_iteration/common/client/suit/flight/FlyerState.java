// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import java.util.ArrayDeque;
import net.minecraft.world.phys.Vec3;

/** What one flyer (the local player or another) looks like: smoothed values and the ticks of its events. See {@link Flyers}. */
final class FlyerState {
    static final int NONE = Integer.MIN_VALUE, LONG_AGO = Integer.MIN_VALUE / 2;

    // ---- by frame (FlightPose); angles in degrees
    /** Wall-clock time of the last frame in milliseconds, 0 before the first. */
    long frameAt;
    float pitch, roll, lastYaw, turnSpeed, turnLag, lean, brakeFlare, peakBrakeFlare, settleAngle, settleVel, giantWing;
    /** 0 the normal pose, 1 the flight pose; seconds of flight for the breath waves. */
    float transition, heave;
    boolean wasSlamming;
    float slamDiveSec, slamLandTimer;

    // ---- by tick
    boolean wasFlying, grounded, wasShock, braking;
    /** Speed and move of a tick: smoothed (the speed against the jitter of relayed positions), and of the last tick. */
    double speed, lastVy, lastMach;
    Vec3 flow = Vec3.ZERO, lastMove = Vec3.ZERO;
    float rawSpeed, tickThrottle;
    /** The ticks of the last hard landing or wall hit, boost and barrier crossing; the begin of a gather. */
    int hardTick = LONG_AGO, boostTick = LONG_AGO, crossTick = LONG_AGO, gatherTick = NONE;
    /** Wall-clock time of the last crossing (the vapour cone), 0 for none. */
    long coneAt;
    /** The wake of the classic style: right and left hand, right and left foot; oldest first. */
    final ArrayDeque<Vec3[]> trail = new ArrayDeque<>();

    // ---- the inputs of the reaction control (0.1.11.67)
    int rcsTick = NONE;
    float rcsSpeed, rcsThrottle, rcsLookPitch, pitchRate, brake;
    /** {left, down, back} in the frame of the view. */
    float[] viewVelocity = new float[3];
}
