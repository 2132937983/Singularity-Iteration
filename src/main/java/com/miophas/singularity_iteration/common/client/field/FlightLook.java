// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

/** One flyer in one frame, as {@link FlightField} sees it. Filled again each frame; no Minecraft class here. */
public final class FlightLook {
    /** The player at this screen, and whether the view is through its eyes. */
    public boolean own, ownEyes;
    /** The middle of the body and the soles. */
    public double x, y, z, solesX, solesY, solesZ;
    /** The way of one tick, smoothed, and its length. */
    public float vx, vy, vz, speed;
    /** The line between the hands: level in straight flight, tilted in a turn. */
    public float rightX = 1, rightY, rightZ;
    /** Speed over the phase velocity: 1 is the barrier. */
    public float index;
    /** All 0..1: in the flight pose, standing in the air, past the barrier, in the slipstream, gathering before the barrier, braking. */
    public float present, hover, breach, slip, gather, brake;
    /** Seconds since the barrier was crossed, and since the slipstream began. */
    public float sinceBreach = 99, sinceSlip = 99;
    /** 0..1; and falling apart 0..1. */
    public float coherence = 1, decoherent;
    /** The graviton core, and its plunge 0..1. */
    public boolean graviton;
    public float slam;
    /** Height of what is below, NaN when nothing is near. */
    public double ground = Double.NaN;
    /** How much the picture may move, 0..1 (settings). */
    public float optics = 1;
    /** How long the shutter of the eye is open, 0..1 (a setting): the blur of motion. */
    public float shutter = 1;
    public Wake wake;

    public float height() { return Double.isNaN(ground) ? 999 : (float) Math.max(0, solesY - ground); }
}
