// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMoves;
import com.miophas.singularity_iteration.common.armory.WingmanPose;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Arrays;
import java.util.IdentityHashMap;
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
 * ({@code WingmanBearing}), with or without GeckoLib. A change of motion (into a strike, from one strike to the next, back to what it did) starts from the picture of the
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
            float[] look = w.anim.glance(partial);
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

    /** The end of each weapon's model, seen from the hand that holds it (the right one), in model pixels. */
    private static final Map<BakedModel, Vector3f> TIPS = ClientState.perReload(new IdentityHashMap<>());
    private static final Vector3f USUAL_TIP = new Vector3f(0, 2.5F, -14.2F);

    /** The end of the weapon in hand: the corner of its model farthest from the hand. */
    static Vector3f tip(WingmanEntity w) {
        ItemStack stack = w.getMainHandItem();
        if (stack.isEmpty()) return new Vector3f(0, 1, -1);
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, w.level(), w, w.getId());
        Vector3f tip = new Vector3f(TIPS.computeIfAbsent(model, WingmanMotion::measure));
        if (w.getMainArm() == HumanoidArm.LEFT) tip.x = -tip.x;
        return tip;
    }

    /** 0.1.11.434: the end of the barrel as it is drawn, in the world; null for a weapon without one, or when something else draws the Wingman. */
    @Nullable
    static Vec3 muzzle(WingmanEntity w, float partial) {
        WingmanPose.Hold hold = WingmanPose.holdOf(w.getMainHandItem(), false);
        if (hold != WingmanPose.Hold.RANGED && hold != WingmanPose.Hold.CROSSBOW) return null;
        Vec3 at = w.getPosition(partial);
        Matrix4f frame = WingmanRenderer.frame(w, partial, at);
        if (frame == null) return null;
        boolean left = w.getMainArm() == HumanoidArm.LEFT;
        float yaw = Mth.wrapDegrees(Mth.rotLerp(partial, w.yHeadRotO, w.yHeadRot) - Mth.rotLerp(partial, w.yBodyRotO, w.yBodyRot));
        WingmanRig.Part arm = w.anim.parts(partial, yaw, w.getViewXRot(partial))[left ? WingmanRig.LEFT_ARM : WingmanRig.RIGHT_ARM];
        Vector3f tip = tip(w).add(left ? WingmanMoves.HAND_X : -WingmanMoves.HAND_X, WingmanMoves.HAND_Y, 0);
        frame.transformPosition(new Matrix3f().rotationZYX(arm.zRot(), arm.yRot(), arm.xRot()).transform(tip).add(arm.x(), arm.y(), arm.z()).div(16));
        return at.add(tip.x, tip.y, tip.z);
    }

    private static Vector3f measure(BakedModel model) {
        if (model.isCustomRenderer()) return USUAL_TIP;
        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(1 / 16F, 0.125F, -0.625F);
        BakedModel held = ClientHooks.handleCameraTransforms(pose, model, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false);
        pose.translate(-0.5F, -0.5F, -0.5F);
        Vector3f best = new Vector3f(), hand = new Vector3f(-WingmanMoves.HAND_X, WingmanMoves.HAND_Y, 0);
        for (int side = 0; side <= 6; side++)
            for (var quad : held.getQuads(null, side == 6 ? null : Direction.values()[side], RandomSource.create(42))) {
                int[] data = quad.getVertices();
                for (int i = 0, stride = data.length / 4; i < 4; i++) {
                    Vector3f v = pose.last().pose().transformPosition(new Vector3f(Float.intBitsToFloat(data[i * stride]),
                        Float.intBitsToFloat(data[i * stride + 1]), Float.intBitsToFloat(data[i * stride + 2]))).mul(16).sub(hand);
                    if (v.lengthSquared() > best.lengthSquared()) best = v;
                }
            }
        return best.lengthSquared() < 1 ? USUAL_TIP : best;
    }
}
