// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.469 (KINESIS): arms and legs that bend. The cubes of a skin, and of the armour of the game and of other mods, are cut where the elbow and the knee are, and each half
 * goes with its own bone. The upper half goes one pixel past the joint and the lower one a little the other way and a hair inside it, so that there is no hole; a skin
 * also gets a face where it was cut. Nothing in the model itself is changed: who draws it while nobody bends it gets what was always there.
 */
public final class Bend {
    private Bend() {}

    /** Where a limb is cut, in pixels below the pivot of its part: the upper half ends at the first, the lower one begins at the second. */
    private static final float[] ARM = {5, 3.6F}, LEG = {7, 5.6F};
    /** The lower half is this much slimmer. */
    private static final float SLIM = .974F;

    /** Faces of 23 floats (x y z u v four times, and the normal), pixels from the pivot. */
    private record Halves(float[][] whole, float[][] upper, float[][] lower) { }

    private static final Map<ModelPart, Halves> CUT = ClientState.perReload(new WeakHashMap<>());
    private static final Map<ModelPart, Boolean> PLAIN = ClientState.perReload(new WeakHashMap<>());

    /** Draws {@code m} on the bones of the body that is drawn now. False: that is not its body, or it does not bend; the game draws it. */
    public static boolean draw(HumanoidModel<?> m, Iterable<ModelPart> head, Iterable<ModelPart> body, PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        Stage now = Stage.bent();
        if (now == null || m.young) return false;
        for (ModelPart p : head) part(now.frame, m, p, pose, vc, light, overlay, color);
        for (ModelPart p : body) part(now.frame, m, p, pose, vc, light, overlay, color);
        return true;
    }

    private static void part(Frame f, HumanoidModel<?> m, ModelPart p, PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        Frame.Joint j = joint(m, p);
        if (j == null) { p.render(pose, vc, light, overlay, color); return; }
        if (!p.visible) return;
        Bone[] bones = Frame.of(j);
        boolean skin = m instanceof PlayerModel<?> && (p == m.rightArm || p == m.leftArm || p == m.rightLeg || p == m.leftLeg);
        Halves h = halves(p, j, skin);
        float sx = p.xScale, sy = p.yScale, sz = p.zScale;
        if (bones.length < 3 || straight(f, bones)) { faces(f, j, bones[bones.length == 2 ? 1 : 0], h.whole, pose, vc, light, overlay, color, sx, sy, sz); return; }
        faces(f, j, bones[0], h.upper, pose, vc, light, overlay, color, sx, sy, sz);
        faces(f, j, bones[1], h.lower, pose, vc, light, overlay, color, sx * SLIM, sy, sz * SLIM);
    }

    /** Which part of a body {@code p} is; null: none that bends. */
    @Nullable
    static Frame.Joint joint(HumanoidModel<?> m, ModelPart p) {
        if (p == m.head || p == m.hat) return Frame.Joint.HEAD;
        if (p == m.body) return Frame.Joint.BODY;
        if (p == m.rightArm) return Frame.Joint.RIGHT_ARM;
        if (p == m.leftArm) return Frame.Joint.LEFT_ARM;
        if (p == m.rightLeg) return Frame.Joint.RIGHT_LEG;
        if (p == m.leftLeg) return Frame.Joint.LEFT_LEG;
        if (!(m instanceof PlayerModel<?> s)) return null;
        return p == s.jacket ? Frame.Joint.BODY : p == s.rightSleeve ? Frame.Joint.RIGHT_ARM : p == s.leftSleeve ? Frame.Joint.LEFT_ARM : p == s.rightPants ? Frame.Joint.RIGHT_LEG : p == s.leftPants ? Frame.Joint.LEFT_LEG : null;
    }

    private static boolean straight(Frame f, Bone[] b) { return Math.abs(f.turn[b[0].ordinal()].dot(f.turn[b[1].ordinal()])) > .99998F; }

    /** The same for faces that a mod keeps itself (pixels from the pivot of {@code part}); false: nothing bends now. */
    public static boolean faces(PoseStack pose, VertexConsumer vc, ModelPart part, float[][] quads, int light, int overlay, int color) {
        Stage now = Stage.bent();
        if (now == null || quads.length == 0 || quads[0].length > Shells.FACE) return false;
        PartPose rest = part.getInitialPose();
        boolean left = rest.x > 0;
        Frame.Joint j = Math.abs(rest.x) > 4 ? left ? Frame.Joint.LEFT_ARM : Frame.Joint.RIGHT_ARM : Math.abs(rest.x) > 1 && rest.y > 6 ? left ? Frame.Joint.LEFT_LEG : Frame.Joint.RIGHT_LEG : null;
        if (j == null || straight(now.frame, Frame.of(j))) return false;
        Bone[] b = Frame.of(j);
        float[][][] h = halves(quads, j.ordinal() < 4);
        faces(now.frame, j, b[0], h[0], pose, vc, light, overlay, color, 1, 1, 1);
        faces(now.frame, j, b[1], h[1], pose, vc, light, overlay, color, SLIM, 1, SLIM);
        return true;
    }

    /** The faces of a limb (pixels from the pivot of its part) as they bend: the upper half, the lower half. {@code arm}: else a leg. */
    public static float[][][] halves(float[][] quads, boolean arm) {
        List<float[]> up = new ArrayList<>(quads.length), low = new ArrayList<>();
        for (float[] q : quads) {
            cut(q, (arm ? ARM : LEG)[0], true, up, null);
            cut(q, (arm ? ARM : LEG)[1], false, low, null);
        }
        return new float[][][]{up.toArray(new float[0][]), low.toArray(new float[0][])};
    }

    private static void faces(Frame f, Frame.Joint j, Bone b, float[][] quads, PoseStack pose, VertexConsumer vc, int light, int overlay, int color, float sx, float sy, float sz) {
        if (quads.length == 0) return;
        Matrix4f full = f.game(b, new Matrix4f()).translate(j.rest.x / 16, (24 - j.rest.y) / 16, -j.rest.z / 16).scale(sx / 16, sy / 16, sz / 16).mulLocal(pose.last().pose());
        Matrix3f turn = full.normal(new Matrix3f());
        Vector3f v = new Vector3f();
        for (float[] q : quads) {
            turn.transform(v.set(q[20], q[21], q[22])).normalize();
            float nx = v.x, ny = v.y, nz = v.z;
            for (int i = 0; i < 20; i += 5) {
                full.transformPosition(v.set(q[i], q[i + 1], q[i + 2]));
                vc.addVertex(v.x, v.y, v.z, color, q[i + 3], q[i + 4], overlay, light, nx, ny, nz);
            }
        }
    }

    // ---------------------------------------------------------------- the cubes of a part, and the cut
    private static Halves halves(ModelPart p, Frame.Joint j, boolean skin) {
        boolean plain = PLAIN.computeIfAbsent(p, k -> k.getClass() == ModelPart.class && k.getAllParts().count() == 1) && !p.skipDraw;
        Halves h = plain ? CUT.get(p) : null;
        if (h != null) return h;
        float[][] all = faces(p);
        if (j.ordinal() < 2) h = new Halves(all, all, all);
        else {
            float[] at = j.ordinal() < 4 ? ARM : LEG;
            List<float[]> up = new ArrayList<>(), low = new ArrayList<>(), upRim = skin ? new ArrayList<>() : null, lowRim = skin ? new ArrayList<>() : null;
            for (float[] q : all) {
                cut(q, at[0], true, up, upRim);
                cut(q, at[1], false, low, lowRim);
            }
            if (skin) { close(up, upRim, 1); close(low, lowRim, -1); }
            h = new Halves(all, up.toArray(new float[0][]), low.toArray(new float[0][]));
        }
        if (plain) CUT.put(p, h);
        return h;
    }

    /** What the game would draw of a part (and of what hangs on it) at rest, from its pivot. */
    private static float[][] faces(ModelPart p) {
        PartPose was = p.storePose();
        float sx = p.xScale, sy = p.yScale, sz = p.zScale;
        Recorder r = new Recorder();
        p.loadPose(PartPose.ZERO);
        p.xScale = p.yScale = p.zScale = 1;
        try {
            p.render(new PoseStack(), r, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        } finally {
            p.loadPose(was);
            p.xScale = sx;
            p.yScale = sy;
            p.zScale = sz;
        }
        return r.done();
    }

    /** What of a face is above {@code y} (the y of a part goes down) or below it. {@code rim}: gets the edge that was made, and the colours half a pixel inside of it. */
    static void cut(float[] q, float y, boolean above, List<float[]> out, @Nullable List<float[]> rim) {
        int in = 0;
        for (int i = 0; i < 4; i++) if (above ? q[i * 5 + 1] <= y : q[i * 5 + 1] >= y) in++;
        if (in == 4) { out.add(q); return; }
        if (in == 0) return;
        List<float[]> v = new ArrayList<>(6);
        float[] edge = new float[10];
        int made = 0;
        for (int i = 0; i < 4; i++) {
            int a = i * 5, b = (i + 1) % 4 * 5;
            boolean here = above ? q[a + 1] <= y : q[a + 1] >= y, there = above ? q[b + 1] <= y : q[b + 1] >= y;
            if (here) v.add(new float[]{q[a], q[a + 1], q[a + 2], q[a + 3], q[a + 4]});
            if (here == there) continue;
            float t = (y - q[a + 1]) / (q[b + 1] - q[a + 1]), s = (y + (above ? -.5F : .5F) - q[a + 1]) / (q[b + 1] - q[a + 1]);
            s = Math.max(0, Math.min(1, s));
            float[] n = new float[5];
            for (int k = 0; k < 5; k++) n[k] = q[a + k] + (q[b + k] - q[a + k]) * t;
            v.add(n);
            if (made < 2) {
                System.arraycopy(n, 0, edge, made * 5, 3);
                edge[made * 5 + 3] = q[a + 3] + (q[b + 3] - q[a + 3]) * s;
                edge[made * 5 + 4] = q[a + 4] + (q[b + 4] - q[a + 4]) * s;
            }
            made++;
        }
        for (int i = 1; i + 1 < v.size(); i += 2) {                              // three to six corners, in faces of four
            float[] f = new float[23];
            float[][] c = {v.get(0), v.get(i), v.get(i + 1), v.get(Math.min(i + 2, v.size() - 1))};
            for (int k = 0; k < 4; k++) System.arraycopy(c[k], 0, f, k * 5, 5);
            System.arraycopy(q, 20, f, 20, 3);
            out.add(f);
        }
        if (rim != null && made == 2) rim.add(edge);
    }

    /** A face where the limb was cut: the colours of its sides run in to the middle. */
    private static void close(List<float[]> out, List<float[]> rim, float ny) {
        if (rim.isEmpty()) return;
        float x = 0, y = 0, z = 0;
        for (float[] e : rim) { x += e[0] + e[5]; y += e[1] + e[6]; z += e[2] + e[7]; }
        int n = rim.size() * 2;
        for (float[] e : rim) {
            float[] f = new float[23];
            System.arraycopy(e, 0, f, 0, 10);
            for (int k = 2; k < 4; k++) {
                f[k * 5] = x / n; f[k * 5 + 1] = y / n; f[k * 5 + 2] = z / n;
                f[k * 5 + 3] = (e[3] + e[8]) / 2;
                f[k * 5 + 4] = (e[4] + e[9]) / 2;
            }
            f[21] = ny;
            out.add(f);
        }
    }

    /** Takes down what is drawn into it. */
    private static final class Recorder implements VertexConsumer {
        private final List<float[]> faces = new ArrayList<>();
        private float[] now = new float[23];
        private int n = -1;

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            if (++n == 4) { faces.add(now); now = new float[23]; n = 0; }
            now[n * 5] = x * 16; now[n * 5 + 1] = y * 16; now[n * 5 + 2] = z * 16;
            return this;
        }

        @Override public VertexConsumer setUv(float u, float v) { now[n * 5 + 3] = u; now[n * 5 + 4] = v; return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { now[20] = x; now[21] = y; now[22] = z; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }

        float[][] done() {
            if (n == 3) faces.add(now);
            return faces.toArray(new float[0][]);
        }
    }

    /** Into the hand of a bent arm, as {@code translateToHand} goes into that of the game; false: nothing bends. */
    public static boolean toHand(HumanoidModel<?> m, boolean right, boolean slim, PoseStack pose) {
        Stage now = Stage.bent();
        if (now == null || now.model != m) return false;
        Frame.Joint j = right ? Frame.Joint.RIGHT_ARM : Frame.Joint.LEFT_ARM;
        pose.mulPose(now.frame.game(Stage.hand(right), new Matrix4f()).translate((j.rest.x + (slim ? right ? .5F : -.5F : 0)) / 16, (24 - j.rest.y) / 16, 0));
        return true;
    }

    /** One of the three chestplates is on, with its engines where a cloak would hang, or a pack: as with the wings of the game, there is no cloak then. */
    public static boolean laden(HumanoidModel<?> m) {
        LivingEntity who = Stage.wearer(m);
        if (who == null) return false;
        Wear pack = Worn.wear(who, EquipmentSlot.CHEST);
        return pack != null ? pack.pack() : Worn.suit(who, EquipmentSlot.CHEST) != null;
    }

    /** What hangs on the back goes with the chest. {@code down}, {@code back}: how far the game has already moved it for who sneaks, pixels. Every call is followed by a {@code popPose}. */
    public static void back(PoseStack pose, boolean sneaks, float down, float back) {
        pose.pushPose();
        Stage now = Stage.bent();
        if (now == null) return;
        pose.mulPose(now.frame.game(Bone.CHEST, new Matrix4f()));
        if (sneaks) pose.translate(0, -down / 16, -back / 16);
    }
}
