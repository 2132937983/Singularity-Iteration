// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.463: the wearer at one moment, in blocks round the feet: where the joints are, which way the body stands, how it moves. The
 * game fills it from the pose that it draws, the lab from its own figure.
 */
public final class Body {
    /** Model space (pixels / 16, y down) to blocks round the feet, for {@link Assembly#JOINTS}. */
    public final Matrix4f[] joint = new Matrix4f[6];
    /** 0.1.11.469: the same for every {@link Bone}, when {@link #bends}: a part that lies on a forearm goes with the forearm. Pixels / 16 from the pivot of the joint, as in {@link #joint}. */
    public final Matrix4f[] bone = new Matrix4f[Bone.ALL.length];
    public boolean bends;
    /** The trunk: x to the left, y up along the spine, z where the chest looks. */
    public final Quaternionf stage = new Quaternionf();
    /** The middle of the trunk. */
    public final Vector3f core = new Vector3f(0, 1.05F, 0);
    /** The way the wearer moves (smooth), in blocks a tick. */
    public final Vector3f flow = new Vector3f();
    /** Where what keeps station with the wearer lags behind after a sudden turn. */
    public final Vector3f trail = new Vector3f();
    /** The piece as a whole: its place, its attitude. */
    public final Vector3f bundle = new Vector3f();
    public final Quaternionf bundleTurn = new Quaternionf();

    /** The size of a body of the game in the world. */
    public static final float SCALE = 0.9375F;

    public Body() {
        for (int i = 0; i < 6; i++) joint[i] = new Matrix4f();
        for (int i = 0; i < bone.length; i++) bone[i] = new Matrix4f();
    }

    /** What carries {@code p}. */
    public Matrix4f of(Assembly.Part p) { return bends && p.bone >= 0 ? bone[p.bone] : joint[p.joint]; }

    /** Takes the bones from a body that bends; {@code model}: from the space of the game's model to blocks round the feet. */
    public static void bones(Frame f, Matrix4f model, Matrix4f[] out) {
        Matrix4f at = new Matrix4f();
        for (Bone b : Bone.ALL) {
            Vector3f rest = Frame.joint(b).rest;
            model.mul(f.game(b, at), out[b.ordinal()]).translate(rest.x / 16, (24 - rest.y) / 16, -rest.z / 16);
        }
    }

    /** The ground under the feet (0 for who stands on it), or far below. */
    public float floor = Float.NEGATIVE_INFINITY;

    private final Vector3f v = new Vector3f();

    /** Takes the trunk from the joint of the body. */
    public void settle() {
        turn(joint[1], stage);
        joint[1].transformPosition(0, 6F / 16, 0, core);
    }

    /** The turn of a joint against a body that stands and looks to +z. */
    public static Quaternionf turn(Matrix4f joint, Quaternionf out) {
        // model space is turned half round x: its y points down and its face looks to -z
        return joint.getUnnormalizedRotation(out).mul(HALF);
    }

    private static final Quaternionf HALF = new Quaternionf(-1, 0, 0, 0);

    /** A standing body of the game: for the server, for tests and for whoever cannot be seen. {@code yaw}: as the game has it, in radians (0 looks to +z). */
    public Body standing(float yaw) {
        float[][] pivot = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}};
        for (int i = 0; i < 6; i++) {
            joint[i].identity().rotateY((float) Math.PI - yaw).scale(-SCALE, -SCALE, SCALE).translate(0, -1.501F, 0).translate(pivot[i][0] / 16, pivot[i][1] / 16, pivot[i][2] / 16);
        }
        settle();
        return this;
    }

    Vector3f scratch() { return v; }
}
