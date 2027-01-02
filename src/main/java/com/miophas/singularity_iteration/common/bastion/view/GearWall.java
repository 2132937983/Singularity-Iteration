// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): the wall that holds weapons and tools: where its places are, how a thing lies in them, how its shutters draw up and where its units rest. Space of the wall:
 * blocks, x along it, y up, z out of its front, 0 0 0 the middle of its foot; the numbers are those of {@code tools/lattice/parts.py} gear_wall.
 *
 * <p>A thing has the space of what is held: its working end to -z, its grip at 0 0 0, blocks. In the wall it lies across, the working end to the left of who looks.
 */
public final class GearWall {
    private GearWall() { }

    /** Groups of units: one for each corner of a thing. */
    public static final int PLACES = 3, BLADES = 3, GROUPS = 8;
    private static final float KICK = 7 / 16F, PITCH = 19 / 16F, OPENING = 14 / 16F, REST = 2.7F / 16, LONG = 50 / 16F, HIGH = 10.6F / 16, BACK = -5 / 16F, DEEP = 7.5F / 16;
    /** How far a carrier comes out. */
    public static final float OUT = .62F;

    /** The place that a height over the foot of the wall belongs to. */
    public static int place(double y) { return (int) Math.max(0, Math.min(PLACES - 1, Math.floor((y - KICK) / PITCH))); }

    /** The middle of a place, blocks over the foot. */
    public static float middle(int place) { return KICK + place * PITCH + OPENING / 2; }

    /** How large a thing is in the wall: as it is, unless it is too long or too high for its place. */
    public static float size(Vector3f lo, Vector3f hi) { return Math.min(1, Math.min(LONG / Math.max(.01F, hi.z - lo.z), HIGH / Math.max(.01F, hi.y - lo.y))); }

    /** It reaches out of the wall: the shutter of its place stays up. */
    public static boolean deep(Vector3f lo, Vector3f hi) { return (hi.x - lo.x) * size(lo, hi) > DEEP; }

    /** From the space of a thing to that of the wall, without its size. out 0..1: how far the carrier has come. */
    public static Matrix4f lies(int place, Vector3f lo, Vector3f hi, float out) {
        float s = size(lo, hi), depth = (hi.x - lo.x) * s, back = depth > DEEP ? BACK : BACK + (DEEP - depth) / 2;
        return new Matrix4f().translate(-(lo.z + hi.z) / 2 * s, KICK + place * PITCH + REST - lo.y * s, back + hi.x * s + out * OUT).rotateY((float) Math.PI / 2);
    }

    /** How far a blade (0: the highest) is drawn up; open 0..1 of its place. The lowest goes first and takes the others with it. */
    public static float drawn(float open, int blade) { return Math.max(0, Curve.glide(open) * OPENING * .955F - (BLADES - 1 - blade) * OPENING / BLADES); }

    /** Where the units of a group (0 to 7) rest: one run of seven in the kick plate, four runs beside each other, two rows. */
    public static float[] homes(Matrix4f wall, int group) {
        float[] out = new float[Grip.CORNER * 3];
        Vector3f p = new Vector3f();
        for (int i = 0; i < Grip.CORNER; i++) {
            wall.transformPosition(p.set(-1.35F + (group % 4 * Grip.CORNER + i) * Grip.CELL, 2.6F / 16 + group / 4 * Grip.CELL, 5 / 16F));
            out[i * 3] = p.x; out[i * 3 + 1] = p.y; out[i * 3 + 2] = p.z;
        }
        return out;
    }
}
