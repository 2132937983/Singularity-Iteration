// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import net.minecraft.world.entity.player.Player;
import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.QuantumWornMounts;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.12: where the lights of the units are. They were made for six stiff parts and for the older suits: {@link #into} takes them along with a limb that bends, {@link Plates}
 * lays them on the plates that are worn now, and {@link #jet} lets the flames come out of the engines that are there.
 */
public final class Mounts {
    private Mounts() {}

    /** In place of {@code part.translateAndRotate(pose)}, for what sits {@code y} blocks below the pivot of a part. */
    public static void into(PoseStack pose, HumanoidModel<?> m, ModelPart part, float y) {
        Stage now = Stage.bent();
        Frame.Joint j = now == null || now.model != m ? null : Bend.joint(m, part);
        if (j == null) { part.translateAndRotate(pose); return; }
        pose.mulPose(now.frame.game(bone(j, y * 16), new Matrix4f()).translate(j.rest.x / 16, (24 - j.rest.y) / 16, -j.rest.z / 16));
    }

    /** The bone that carries a place {@code down} pixels below the pivot of a part. */
    static Bone bone(Frame.Joint j, float down) {
        Bone[] b = Frame.of(j);
        if (b.length < 3) return b[b.length - 1];
        float y = j.rest.y - down;
        return y > b[1].pivot.y ? b[0] : y > b[2].pivot.y ? b[1] : b[2];
    }

    // ---------------------------------------------------------------- the surface
    /** How far over the older place a plate may be and still be the plate under a light, pixels; what is farther out is a wing. */
    private static final float FAR = 2.75F;
    /** A light is this far off the plate, pixels. */
    private static final float OFF = .15F;
    /** Two blocks in steps of a quarter of a pixel. */
    private static final int LONG = 128;

    private record Key(Arms.Suit suit, EquipmentSlot slot, Frame.Joint joint) { }

    /** How far out the plates of one piece are on one part, by axis and way; steps of a quarter of a pixel, filled when they are asked for. */
    private static final Map<Key, float[][]> DEPTH = ClientState.perReload(new HashMap<>());
    private static final EquipmentSlot[][] OVER = {{EquipmentSlot.HEAD}, {EquipmentSlot.CHEST, EquipmentSlot.LEGS}, {EquipmentSlot.CHEST}, {EquipmentSlot.CHEST}, {EquipmentSlot.LEGS, EquipmentSlot.FEET}, {EquipmentSlot.LEGS, EquipmentSlot.FEET}};
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

    /** The plates of the three suits over one part of a body. */
    public static final class Plates {
        private final float[][][] faces = new float[2][][], depth = new float[2][][];
        private final HumanoidModel<?> model;
        private final ModelPart part;
        @Nullable private final Frame.Joint joint;
        private final Matrix4f[] at = new Matrix4f[3];

        private Plates(LivingEntity who, HumanoidModel<?> model, ModelPart part) {
            this.model = model;
            this.part = part;
            Frame.Joint j = joint = Bend.joint(model, part);
            if (j == null) return;
            for (int i = 0; i < OVER[j.ordinal()].length; i++) {
                EquipmentSlot slot = OVER[j.ordinal()][i];
                Arms.Suit suit = Worn.suit(who, slot);
                faces[i] = suit == null ? null : Shells.rest(suit, slot).get(PARTS[j.ordinal()]);
                if (faces[i] != null) depth[i] = DEPTH.computeIfAbsent(new Key(suit, slot, j), k -> new float[6][]);
            }
        }

        /** The matrix for what sits {@code y} blocks below the pivot; {@code pose}: the same for every call. */
        public Matrix4f at(PoseStack pose, float y) {
            int i = joint == null || joint.ordinal() < 2 ? 0 : Arrays.asList(Frame.of(joint)).indexOf(bone(joint, y * 16));
            if (at[i] == null) {
                pose.pushPose();
                into(pose, model, part, y);
                at[i] = new Matrix4f(pose.last().pose());
                pose.popPose();
            }
            return at[i];
        }

        /**
         * The place x, y, z of the part (blocks from its pivot), moved along {@code axis} (0..2, {@code way} 1 or -1) onto the plate there; gives the coordinate on that axis.
         * Without a plate it is what it was.
         */
        public float out(int axis, int way, float x, float y, float z) {
            float d = on(axis, way, x, y, z);
            return Float.isNaN(d) ? axis == 0 ? x : axis == 1 ? y : z : d;
        }

        /** The same for a pattern on a plate: NaN where a suit is worn and has no plate. */
        public float on(int axis, int way, float x, float y, float z) {
            float was = axis == 0 ? x : axis == 1 ? y : z, best = Float.NaN;
            if (faces[0] == null && faces[1] == null) return was;
            int u = Math.round(((axis == 0 ? y : axis == 1 ? z : x) + 1) * 64), v = Math.round(((axis == 0 ? z : axis == 1 ? x : y) + 1) * 64);
            if (u < 0 || v < 0 || u >= LONG || v >= LONG) return best;
            for (int i = 0; i < 2; i++) {
                if (faces[i] == null) continue;
                int k = axis * 2 + (way > 0 ? 1 : 0), at = u * LONG + v;
                float[] grid = depth[i][k];
                if (grid == null) Arrays.fill(grid = depth[i][k] = new float[LONG * LONG], Float.POSITIVE_INFINITY);
                if (Float.isInfinite(grid[at])) grid[at] = reach(faces[i], axis, way, u / 4F - 16 + .01F, v / 4F - 16 + .01F, was * 16 + way * FAR);
                if (!Float.isNaN(grid[at]) && (Float.isNaN(best) || grid[at] * way > best * way)) best = grid[at];
            }
            return (best + way * OFF) / 16;
        }
    }

    public static Plates plates(LivingEntity who, HumanoidModel<?> m, ModelPart part) { return new Plates(who, m, part); }

    /** The outermost face on the line through (a, b), the two other coordinates in turn, that is not beyond {@code end}. */
    static float reach(@Nullable float[][] faces, int axis, int way, float a, float b, float end) {
        float best = Float.NaN;
        if (faces == null) return best;
        int ia = (axis + 1) % 3, ib = (axis + 2) % 3;
        for (float[] q : faces) {
            float n = q[20 + axis];
            if (Math.abs(n) < .05F) continue;
            boolean left = false, right = false;
            for (int i = 0; i < 4; i++) {
                int p = i * 5, r = (i + 1) % 4 * 5;
                float s = (q[r + ia] - q[p + ia]) * (b - q[p + ib]) - (q[r + ib] - q[p + ib]) * (a - q[p + ia]);
                if (s > 1e-4F) left = true;
                if (s < -1e-4F) right = true;
            }
            if (left && right) continue;
            float d = q[axis] + (q[20 + ia] * (q[ia] - a) + q[20 + ib] * (q[ib] - b)) / n;
            if (d * way <= end * way && (Float.isNaN(best) || d * way > best * way)) best = d;
        }
        return best;
    }

    // ---------------------------------------------------------------- the engines
    /** Where the fans of a pack blow, in blocks from the feet of who stands (x to the left, y up, z ahead). Empty: there is none on. */
    public static java.util.List<Vector3f> fans(Player who) {
        Wear pack = Worn.wear(who, EquipmentSlot.CHEST);
        ArmsModel m = pack == null || !pack.flies() ? null : Arms.model(pack.file);
        if (m == null) return java.util.List.of();
        Puppet p = Puppet.last(who, Puppet.WORLD);
        Matrix4f[] local = new Matrix4f[m.parts.size()];
        m.pose(p != null ? p.gear() : Shells.still(), local);
        java.util.List<Vector3f> out = new java.util.ArrayList<>();
        for (var e : m.sockets.entrySet()) if (e.getKey().startsWith("jet")) out.add(local[e.getValue().part()].transformPosition(new Vector3f(e.getValue().at())).mul(.9375F / 16));
        return out;
    }

    /** Where a flame of the older suits comes out of the ones worn now, into {@code out} (the space {@code pose} begins in, blocks); false: these do not have it. */
    public static boolean jet(LivingEntity who, String nozzle, Vector3f out) {
        Stage now = Stage.of(who);
        boolean sole = nozzle.startsWith("sole_");
        String name = sole ? "sole" : nozzle.startsWith("thruster_nozzle_") ? "jet" : nozzle.equals("gyro") ? "gyro" : null;
        EquipmentSlot slot = sole ? EquipmentSlot.FEET : EquipmentSlot.CHEST;
        Arms.Suit suit = now == null || name == null ? null : Worn.suit(who, slot);
        if (suit == null) return false;
        if (!name.equals("gyro")) name += nozzle.endsWith("left") ? "_l" : "_r";
        ArmsModel m = Arms.model(suit.file);
        if (m != null && !m.sockets.containsKey(name)) {
            FrameCore core = QuantumWornMounts.visibleCore(who.getItemBySlot(slot));
            m = core == null || core.slot() != slot ? null : Arms.model(Sockets.file(suit, core.id()));
        }
        ArmsModel.Socket s = m == null ? null : m.sockets.get(name);
        if (s == null) return false;
        Matrix4f[] local = new Matrix4f[m.parts.size()];
        m.pose(now.gear, local);
        now.frame.matrix(Bone.of(m.parts.get(s.part()).bone), new Matrix4f()).mul(local[s.part()]).transformPosition(out.set(s.at()));
        Frame.TO_GAME.transformPosition(out);
        return true;
    }
}
