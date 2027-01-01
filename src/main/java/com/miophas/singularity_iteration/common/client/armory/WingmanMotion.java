// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Grip;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanHold;
import com.miophas.singularity_iteration.common.armory.WingmanMoves;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.ClientHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.428: plays the strikes of {@link WingmanMoves} on the Wingman's model, and since 0.1.11.434 all it does between them
 * ({@code WingmanBearing}). A change of motion (into a strike, from one strike to the next, back to what it did) starts from the picture of the
 * frame before and lets the difference run out, so nothing jumps and no strike waits for a blend.
 */
@OnlyIn(Dist.CLIENT)
final class WingmanMotion {
    private WingmanMotion() {}

    private static final int PARTS = 6;
    /** Ticks over which a strike goes over into the motion after it; a pose older than {@link #STALE} ticks is not blended from. */
    private static final float RETURN = 4, STALE = 3;

    /** The parts as drawn last, and what of an older motion is still in them. */
    private static final class State {
        int key = -1;
        float age = Float.NaN, since, length, wrist, wristOff;
        final Vector3f[] at = new Vector3f[PARTS], atOff = new Vector3f[PARTS];
        final Quaternionf[] turn = new Quaternionf[PARTS], turnOff = new Quaternionf[PARTS];

        State() {
            Arrays.setAll(at, i -> new Vector3f());
            Arrays.setAll(atOff, i -> new Vector3f());
            Arrays.setAll(turn, i -> new Quaternionf());
            Arrays.setAll(turnOff, i -> new Quaternionf());
        }
    }

    private static final EntityState<State> STATES = EntityState.perLife();
    private static final int[] BONES = {WingmanRig.HEAD, WingmanRig.BODY, WingmanRig.RIGHT_ARM, WingmanRig.LEFT_ARM, WingmanRig.RIGHT_LEG, WingmanRig.LEFT_LEG};

    static void apply(WingmanEntity w, WingmanRenderer.Model model, float partial, float age, float headYaw, float headPitch) {
        ModelPart[] parts = {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
        for (ModelPart p : parts) p.xScale = p.yScale = p.zScale = 1;
        model.wrist = 0;
        model.blade = 1;
        WingmanMoves.Move move = w.anim.move(partial);
        if (move != null) {
            float x = w.anim.sinceAction(partial);
            boolean left = w.getMainArm() == HumanoidArm.LEFT;
            float[] pose = move.pose(x);
            WingmanRig.Part[] bones = WingmanMoves.flatten(pose, left);
            place(parts, bones);
            model.head.yRot += headYaw * Mth.DEG_TO_RAD;
            model.head.xRot += headPitch * Mth.DEG_TO_RAD;
            ModelPart arm = left ? model.leftArm : model.rightArm;
            arm.yScale = move.arm(x);
            arm.xScale = arm.zScale = Mth.invSqrt(arm.yScale);
            model.wrist = pose[WingmanMoves.WRIST] * Mth.DEG_TO_RAD;
            model.blade = move.blade(x);
        } else {
            // 0.1.11.434: how it carries itself; an idle one looks round (0.1.11.52)
            float[] look = w.anim.dead() ? new float[2] : w.anim.glance(partial);
            place(parts, w.anim.parts(partial, headYaw + look[0] * Mth.RAD_TO_DEG, headPitch + look[1] * Mth.RAD_TO_DEG));
            model.wrist = w.anim.bearing(partial)[WingmanMoves.WRIST] * Mth.DEG_TO_RAD;
            // 0.1.11.48 (M3): with a SlashBlade the arms and the body, on the ground the legs too, follow SlashBlade's own motion of the combo
            Object combo = SlashBladeResharpedBridge.isBlade(w.getMainHandItem()) ? SlashBladeMotion.update(w) : null;
            if (combo != null) SlashBladeMotion.apply(combo, partial, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg, model.body, w.onGround());
        }
        State s = STATES.getOrCreate(w, State::new);
        int key = move == null ? -1 : w.anim.actionAt();
        boolean changed = key != s.key, fresh = Math.abs(age - s.age) < STALE;
        if (changed) {
            s.key = key;
            s.since = age;
            s.length = !fresh ? 0 : move == null ? RETURN : move.blend();
        }
        float old = WingmanMoves.left(age - s.since, s.length);
        if (changed) s.wristOff = s.wrist - model.wrist;
        for (int i = 0; i < PARTS; i++) {
            ModelPart p = parts[i];
            Vector3f at = new Vector3f(p.x, p.y, p.z);
            Quaternionf turn = new Quaternionf().rotationZYX(p.zRot, p.yRot, p.xRot);
            if (changed) {
                s.atOff[i].set(s.at[i]).sub(at);
                s.turnOff[i].set(s.turn[i]).mul(turn.conjugate(new Quaternionf()));
            }
            if (old > 0) {
                at.fma(old, s.atOff[i]);
                turn.premul(new Quaternionf().slerp(s.turnOff[i], old));
                Vector3f e = WingmanRig.eulerZYX(new Matrix3f().rotation(turn));
                p.x = at.x;
                p.y = at.y;
                p.z = at.z;
                p.xRot = e.x;
                p.yRot = e.y;
                p.zRot = e.z;
            }
            s.at[i].set(at);
            s.turn[i].set(turn);
        }
        model.wrist += s.wristOff * old;
        s.wrist = model.wrist;
        s.age = age;
        model.hat.copyFrom(model.head);
    }

    private static void place(ModelPart[] parts, WingmanRig.Part[] bones) {
        for (int i = 0; i < PARTS; i++) {
            WingmanRig.Part b = bones[BONES[i]];
            parts[i].x = b.x();
            parts[i].y = b.y();
            parts[i].z = b.z();
            parts[i].xRot = b.xRot();
            parts[i].yRot = b.yRot();
            parts[i].zRot = b.zRot();
        }
    }

    /** 0..1: how much a strike has the body, for the lean of the flight under it. */
    static float weight(WingmanEntity w, float partial) {
        WingmanMoves.Move move = w.anim.move(partial);
        if (move == null) return 0;
        float x = w.anim.sinceAction(partial);
        return Mth.clamp(Math.min(move == WingmanMoves.SLAM_IMPACT || move == WingmanMoves.SLAM_FALL ? 1 : x / 2, (move.end - x) / 4), 0, 1);
    }

    /** The place of a held item with the strike's arm and wrist: what {@code translateToHand} does, but the item is not stretched. */
    static void toHand(ModelPart arm, boolean left, float wrist, float blade, PoseStack pose) {
        pose.translate(arm.x / 16, arm.y / 16, arm.z / 16);
        pose.mulPose(new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot));
        float x = (left ? WingmanMoves.HAND_X : -WingmanMoves.HAND_X) / 16, y = WingmanMoves.HAND_Y / 16;
        pose.translate(x, y * arm.yScale, 0);
        pose.mulPose(Axis.XP.rotation(wrist));
        pose.scale(1, 1, blade);
        pose.translate(-x, -y, 0);
    }

    /**
     * What is known of a weapon by its model, in model pixels from the hand that holds it (the right one): the corner farthest from the
     * hand; 0.1.11.436: which way it points, the middle of its end there and how thick it is, and the ends of a bow's string (a flat
     * picture has it from corner to corner), or null.
     */
    private record Shape(Vector3f tip, Vector3f way, Vector3f end, float thick, @Nullable Vector3f[] string) { }

    private static final Map<BakedModel, Shape> SHAPES = ClientState.perReload(new IdentityHashMap<>());
    private static final Map<Arms.Thing, Shape> THINGS = ClientState.perReload(new IdentityHashMap<>());
    private static final Vector3f USUAL_TIP = new Vector3f(0, 2.5F, -14.2F);

    private static Shape shape(WingmanEntity w, ItemStack stack) {
        Arms.Thing thing = Arms.thing(stack);          // 0.1.11.464: what is drawn for it in a hand
        if (thing != null) return THINGS.computeIfAbsent(thing, WingmanMotion::measure);
        return SHAPES.computeIfAbsent(Minecraft.getInstance().getItemRenderer().getModel(stack, w.level(), w, w.getId()), WingmanMotion::measure);
    }

    /** The end of the weapon in hand: the corner of its model farthest from the hand. */
    static Vector3f tip(WingmanEntity w) {
        ItemStack stack = w.getMainHandItem();
        if (stack.isEmpty()) return new Vector3f(0, 1, -1);
        Vector3f tip = new Vector3f(shape(w, stack).tip);
        if (w.getMainArm() == HumanoidArm.LEFT) tip.x = -tip.x;
        return tip;
    }

    /** 0.1.11.436: the barrel as it is drawn, in the world: the middle of its end, which way it points, half its thickness in blocks. */
    record Barrel(Vec3 end, Vec3 way, float thick) { }

    /** The barrel of the gun in hand; null for a weapon without one, or when something else draws the Wingman. */
    @Nullable
    static Barrel barrel(WingmanEntity w, float partial) {
        WingmanHold hold = WingmanHold.of(w.getMainHandItem());
        if (hold != WingmanHold.RANGED && hold != WingmanHold.CROSSBOW) return null;
        Vec3 at = w.getPosition(partial);
        Matrix4f hand = hand(w, partial, at);
        if (hand == null) return null;
        Shape s = shape(w, w.getMainHandItem());
        Vector3f end = hand.transformPosition(new Vector3f(s.end)), way = hand.transformDirection(new Vector3f(s.way)).normalize();
        return new Barrel(at.add(end.x, end.y, end.z), new Vec3(way), s.thick / 16 * w.getScale());
    }

    /** 0.1.11.436: the two ends of the string of the bow in hand, as drawn, and which way it moves; null for a bow that is no flat picture. */
    @Nullable
    static Vec3[] string(WingmanEntity w, float partial) {
        Vec3 at = w.getPosition(partial);
        Vector3f[] ends = shape(w, w.getMainHandItem()).string;
        Matrix4f hand = ends == null ? null : hand(w, partial, at);
        if (hand == null) return null;
        Vector3f a = hand.transformPosition(new Vector3f(ends[0])), b = hand.transformPosition(new Vector3f(ends[1])), way = hand.transformDirection(new Vector3f(ends[2]));
        return new Vec3[]{at.add(a.x, a.y, a.z), at.add(b.x, b.y, b.z), new Vec3(way).normalize()};
    }

    /** The parts of the body as they are now, in a strike or between two. */
    static WingmanRig.Part[] parts(WingmanEntity w, float partial) {
        WingmanMoves.Move move = w.anim.move(partial);
        if (move != null) return WingmanMoves.flatten(move.pose(w.anim.sinceAction(partial)), w.getMainArm() == HumanoidArm.LEFT);
        return w.anim.parts(partial, Mth.wrapDegrees(Mth.rotLerp(partial, w.yHeadRotO, w.yHeadRot) - Mth.rotLerp(partial, w.yBodyRotO, w.yBodyRot)), w.getViewXRot(partial));
    }

    /** 0.1.11.450: the point {@code x, y, z} (model pixels) of one bone as it is drawn, in the world; null when something else draws it. */
    @Nullable
    static Vec3 on(WingmanEntity w, float partial, int bone, float x, float y, float z) {
        Vec3 at = w.getPosition(partial);
        Matrix4f m = WingmanRenderer.frame(w, partial, at);
        if (m == null) return null;
        WingmanRig.Part b = parts(w, partial)[bone];
        Vector3f p = m.scale(1 / 16F).translate(b.x(), b.y(), b.z()).rotateZYX(b.zRot(), b.yRot(), b.xRot()).transformPosition(new Vector3f(x, y, z));
        return at.add(p.x, p.y, p.z);
    }

    /** From the hand that holds the weapon (pixels, as {@link Shape}; mirrored for a left hand) to the world as seen from {@code from}, or null. */
    @Nullable
    private static Matrix4f hand(WingmanEntity w, float partial, Vec3 from) {
        Matrix4f m = WingmanRenderer.frame(w, partial, from);
        if (m == null) return null;
        boolean left = w.getMainArm() == HumanoidArm.LEFT;
        WingmanRig.Part arm = parts(w, partial)[left ? WingmanRig.LEFT_ARM : WingmanRig.RIGHT_ARM];
        return m.scale(1 / 16F).translate(arm.x(), arm.y(), arm.z()).rotateZYX(arm.zRot(), arm.yRot(), arm.xRot())
            .translate(left ? WingmanMoves.HAND_X : -WingmanMoves.HAND_X, WingmanMoves.HAND_Y, 0).scale(left ? -1 : 1, 1, 1);
    }

    private static Shape measure(BakedModel model) {
        if (model.isCustomRenderer()) return new Shape(USUAL_TIP, new Vector3f(0, 0, -1), USUAL_TIP, 0.5F, null);
        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(1 / 16F, 0.125F, -0.625F);
        BakedModel held = ClientHooks.handleCameraTransforms(pose, model, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false);
        pose.translate(-0.5F, -0.5F, -0.5F);
        List<Vector3f> all = new ArrayList<>();
        Vector3f tip = new Vector3f(), hand = new Vector3f(-WingmanMoves.HAND_X, WingmanMoves.HAND_Y, 0);
        for (int side = 0; side <= 6; side++)
            for (var quad : held.getQuads(null, side == 6 ? null : Direction.values()[side], RandomSource.create(42))) {
                int[] data = quad.getVertices();
                for (int i = 0, stride = data.length / 4; i < 4; i++) {
                    Vector3f v = pose.last().pose().transformPosition(new Vector3f(Float.intBitsToFloat(data[i * stride]),
                        Float.intBitsToFloat(data[i * stride + 1]), Float.intBitsToFloat(data[i * stride + 2]))).mul(16).sub(hand);
                    all.add(v);
                    if (v.lengthSquared() > tip.lengthSquared()) tip = v;
                }
            }
        Vector3f[] string = null;
        if (!model.isGui3d()) {
            Matrix4f m = pose.last().pose();
            string = new Vector3f[]{m.transformPosition(new Vector3f(13.5F, 12.5F, 8).div(16)).mul(16).sub(hand), m.transformPosition(new Vector3f(3.5F, 2.5F, 8).div(16)).mul(16).sub(hand),
                m.transformDirection(new Vector3f(-1, 1, 0))};
        }
        return shape(all, tip, string);
    }

    /** The same of a thing in the hand, which says itself where its barrel and its string end. */
    private static Shape measure(Arms.Thing thing) {
        Vector3f hand = new Vector3f(-WingmanMoves.HAND_X, WingmanMoves.HAND_Y, 0), tip = new Vector3f();
        Matrix4f m = new Matrix4f().rotateX((float) -Math.PI / 2).rotateY((float) Math.PI).translate(1 / 16F, 0.125F, -0.625F).mul(thing.rig().hold().plain(1)).mul(thing.held());
        Matrix4f[] at = Grip.used(thing);
        List<Vector3f> all = new ArrayList<>();
        for (ArmsModel.Part p : thing.model().parts) {
            if (at[p.index] == null) continue;
            Matrix4f part = new Matrix4f(m).mul(at[p.index]);
            for (float[] q : p.faces) for (int i = 0; i < 20; i += 5) {
                Vector3f v = part.transformPosition(new Vector3f(q[i], q[i + 1], q[i + 2])).mul(16).sub(hand);
                all.add(v);
                if (v.lengthSquared() > tip.lengthSquared()) tip = v;
            }
        }
        Vector3f up = socket(thing, "string_up", at), down = socket(thing, "string_low", at), muzzle = thing.rig().hold().steady ? socket(thing, "tip", at) : null;
        Shape s = shape(all, tip, up == null || down == null ? null : new Vector3f[]{m.transformPosition(up).mul(16).sub(hand), m.transformPosition(down).mul(16).sub(hand),
            m.transformDirection(new Vector3f(0, 0, -1))});
        return muzzle == null ? s : new Shape(s.tip, m.transformDirection(new Vector3f(0, 0, 1)).normalize(), m.transformPosition(muzzle).mul(16).sub(hand), s.thick, s.string);
    }

    @Nullable
    private static Vector3f socket(Arms.Thing thing, String name, Matrix4f[] at) {
        ArmsModel.Socket s = thing.model().sockets.get(name);
        return s == null || at[s.part()] == null ? null : at[s.part()].transformPosition(new Vector3f(s.at()));
    }

    private static Shape shape(List<Vector3f> all, Vector3f tip, @Nullable Vector3f[] string) {
        if (tip.lengthSquared() < 1) tip = USUAL_TIP;
        // it points along the axis its tip is farthest out on; its end is what lies at most half a pixel behind the farthest corner
        int axis = tip.maxComponent();
        float far = tip.get(axis), sign = Math.signum(far);
        Vector3f way = new Vector3f().setComponent(axis, sign), low = new Vector3f(tip), high = new Vector3f(tip);
        for (Vector3f v : all) if (v.get(axis) * sign > far * sign - 0.5F) { low.min(v); high.max(v); }
        Vector3f end = new Vector3f(low).add(high).mul(0.5F).setComponent(axis, far), size = high.sub(low);
        float thick = Math.min(size.get((axis + 1) % 3), size.get((axis + 2) % 3)) / 2;
        return new Shape(tip, way, end, Mth.clamp(thick, 0.25F, 2), string);
    }
}
