// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 0.1.12 prototype (KINESIS): what the player is doing, as the game knows it. The body answers to this and to nothing else; it never holds the player back. */
public final class Intent {
    /** Pixels a second in the direction the body faces: to the left, up, ahead. */
    public float left, up, ahead;
    /** Degrees: how fast it turns to the left, where it looks (down is positive), and how far beside the body. */
    public float turning, lookDown, lookLeft;
    public boolean ground = true, sneak, flying;
    /** Pixels to the ground below. */
    public float height;
    public Hold hold = Hold.of("empty");
    /** 0..1: carried or readied; at work or not; how far drawn, or how hard what it holds from afar pulls; behind the shield. */
    public float ready, work, draw;
    /** The other hand has something of its own: what wants two hands is held in one, unless it cannot be. */
    public boolean taken;
    /** Where the thing wants the hands, in its own space, and its size; where it touches what it works on. */
    public final Vector3f gripR = new Vector3f(), gripL = new Vector3f();
    public float scale = 1;
    /** How it was built, turned into how it is held: ahead is where it points. */
    public final Quaternionf mount = new Quaternionf();
    /** Putting a suit on: how much each part of the body goes to meet its plate, 0..1. */
    public float meetHead, meetChest, meetArmL, meetArmR, meetLegL, meetLegR;
}
