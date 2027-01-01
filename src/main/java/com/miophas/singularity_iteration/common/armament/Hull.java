// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.469 (FORGE): what is worn, in the older form: faces on the six parts of the game's model, in pixels from the pivot of each (y down). The field, the repair light and what flies in know armour like this. */
public final class Hull {
    private Hull() {}

    /** Numbers of a face: four corners (x y z u v) and its normal. One that already stands where its bone is has one more, so that nobody bends it again. */
    public static final int FACE = 23;
    /** The names of the six parts, in the order of {@link Frame.Joint}. */
    public static final List<String> JOINTS = List.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg");

    /** Nothing swept, nothing open. */
    public static float[] still() {
        float[] g = new float[Gear.COUNT];
        g[Gear.FOLD.ordinal()] = 1;
        return g;
    }

    /** Which of the four pieces a component belongs to: 0 helmet, 1 chestplate, 2 leggings, 3 boots. */
    public static int piece(ArmsModel.Part p) {
        if (p.bone.startsWith("shin")) return p.name.startsWith("knee") || p.name.startsWith("lining") ? 2 : 3;
        if (p.bone.startsWith("thigh") || p.bone.startsWith("hip") || p.bone.equals("pelvis")) return 2;
        return p.bone.startsWith("foot") ? 3 : p.bone.equals("head") ? 0 : 1;
    }

    /** {@code what}: which components; {@code in}: how far they are moved within the space of their bone; {@code moved}: as {@code body} stands now, else at rest; {@code lamp}: gets each face that gives light. */
    public static Map<String, float[][]> faces(ArmsModel m, Predicate<ArmsModel.Part> what, Vector3f in, Frame body, float[] gear, boolean moved, Consumer<float[]> lamp) {
        Matrix4f[] local = new Matrix4f[m.parts.size()], back = new Matrix4f[6];
        m.pose(gear, local);
        for (Frame.Joint j : Frame.Joint.ALL) {
            // from the game's model into the part: blocks; the faces are kept in pixels
            Matrix4f part = moved ? body.part(j, new Matrix4f()) : new Matrix4f().translation(j.rest.x / 16, (24 - j.rest.y) / 16, -j.rest.z / 16);
            back[j.ordinal()] = new Matrix4f().scaling(16).mul(part.invertAffine()).mul(Frame.TO_GAME);
        }
        Map<Frame.Joint, List<float[]>> all = new EnumMap<>(Frame.Joint.class);
        Matrix4f at = new Matrix4f();
        Matrix3f turn = new Matrix3f();
        Vector3f v = new Vector3f();
        for (ArmsModel.Part p : m.parts) {
            if (!what.test(p)) continue;
            Bone b = Bone.of(p.bone);
            Frame.Joint j = Frame.joint(b);
            at.set(back[j.ordinal()]).mul(body.matrix(b, new Matrix4f())).translate(in).mul(local[p.index]);
            at.normal(turn);
            for (int k = 0; k < p.faces.length; k++) {
                float[] f = p.faces[k], q = Arrays.copyOf(f, moved ? FACE + 1 : FACE);
                for (int i = 0; i < 20; i += 5) {
                    at.transformPosition(v.set(f[i], f[i + 1], f[i + 2]));
                    q[i] = v.x; q[i + 1] = v.y; q[i + 2] = v.z;
                }
                turn.transform(v.set(f[20], f[21], f[22])).normalize();
                q[20] = v.x; q[21] = v.y; q[22] = v.z;
                if ((p.flags[k] & ArmsModel.GLOW) != 0) lamp.accept(q);
                all.computeIfAbsent(j, n -> new ArrayList<>()).add(q);
            }
        }
        Map<String, float[][]> out = new HashMap<>();
        all.forEach((j, l) -> out.put(JOINTS.get(j.ordinal()), l.toArray(new float[0][])));
        return out;
    }

    /** One piece as it was built. */
    public static Map<String, float[][]> rest(ArmsModel m, int piece) { return faces(m, p -> piece(p) == piece, new Vector3f(), new Frame(), still(), false, q -> { }); }
}
