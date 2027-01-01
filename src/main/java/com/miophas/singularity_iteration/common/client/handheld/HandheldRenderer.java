// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.miophas.singularity_iteration.common.advent.hand.Channel;
import com.miophas.singularity_iteration.common.advent.hand.Hold;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Grip;
import com.mojang.blaze3d.vertex.PoseStack;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** 0.1.11.464: draws the things in the hand, wherever the game draws an item that is not in a window, and the arms that hold them for the own eye. */
public final class HandheldRenderer extends BlockEntityWithoutLevelRenderer {
    private static HandheldRenderer instance;

    static HandheldRenderer instance() {
        if (instance == null) instance = new HandheldRenderer();
        return instance;
    }

    private HandheldRenderer() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }

    /** Whose hand the game draws an item for now ({@code ItemHolderMixin}); null: nobody's. */
    @Nullable
    private static LivingEntity holder;

    public static void holder(@Nullable LivingEntity body) { holder = body; }

    /** The own arms are being drawn, straight ({@code PlayerManeuverPoseMixin}). */
    private static boolean arms;

    public static boolean drawsArms() { return arms; }

    private static float partial() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true); }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Arms.Thing thing = Arms.thing(stack);
        if (thing == null) return;
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        boolean first = context.firstPerson(), hand = first || left || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (hand) held(thing, stack, first, left, pose, buffers, light, overlay);
        else {
            lay(thing.lo(), thing.hi(), context == ItemDisplayContext.GROUND, pose);
            Grip.alone(thing, Held.still(stack, thing), stack, pose, buffers, light, overlay, null, false);
        }
        pose.popPose();
    }

    private static void held(Arms.Thing thing, ItemStack stack, boolean first, boolean left, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int side = left ? -1 : 1;
        LivingEntity body = holder;
        InteractionHand hand = body == null || left == (body.getMainArm() == HumanoidArm.LEFT) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        Held held = body == null ? null : Held.of(body, hand, stack, thing, partial());
        Matrix4f eye = first ? Handling.take() : null;
        if (eye != null && body instanceof AbstractClientPlayer player) Grip.first(player, thing, stack, hand, eye, Handling.away(), buffers, light, partial());
        else {
            float[] ch = held == null ? Held.still(stack, thing) : held.channels();
            Hold hold = thing.rig().hold();
            // before an eye that is not the own one (a camera of another mod) it stands where its flat picture would be
            if (first) pose.mulPose(new Matrix4f().translate(side * 0.07F, 0.2F, 0.07F).scale(0.68F / 16));
            else pose.mulPose(body instanceof Player ? hold.third(ch, side) : hold.plain(side));
            Grip.alone(thing, ch, stack, pose, buffers, light, overlay, held, first);
        }
        if (held != null) HandFx.drawn(body, held, stack, first, first);
    }

    /** In flight to its owner: the working end ahead (-z), the grip at the origin. False: it is none of ours. */
    public static boolean fly(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        Arms.Thing thing = Arms.thing(stack);
        if (thing == null) return false;
        pose.pushPose();
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        float[] ch = Held.still(stack, thing).clone();
        ch[Channel.OPEN.ordinal()] = 1;                                              // it works by itself now: a fuse burns
        Grip.alone(thing, ch, stack, pose, buffers, light, OverlayTexture.NO_OVERLAY, null, false);
        pose.popPose();
        return true;
    }

    /** On the ground it lies in the middle of its box; in a frame its broadest side is turned to who looks, a long thing at a slant. */
    private static void lay(float[] lo, float[] hi, boolean ground, PoseStack pose) {
        float x = hi[0] - lo[0], y = hi[1] - lo[1], z = hi[2] - lo[2], longest = Math.max(x, Math.max(y, z));
        float s = (ground ? 0.62F : 0.98F) / longest;
        if (!ground) {
            if (y <= x && y <= z) pose.mulPose(new Matrix4f(-1, 0, 0, 0, 0, 0, -1, 0, 0, -1, 0, 0, 0, 0, 0, 1));          // its face, the working end up
            else if (z > x) {
                float r = (float) Math.sqrt(0.5);
                pose.mulPose(z > 1.6F * y ? new Matrix4f(0, 0, -1, 0, r, r, 0, 0, r, -r, 0, 0, 0, 0, 0, 1) : new Matrix4f(0, 0, -1, 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1));
            }
        }
        pose.scale(s, s, s);
        pose.translate(-(hi[0] + lo[0]) / 2, -(hi[1] + lo[1]) / 2, -(hi[2] + lo[2]) / 2);
    }

    /** One arm of {@code player}, as it hangs in the model of the game, brought to {@code at}: as the game draws a single arm, so that armour and other mods that draw on it are there. */
    public static void arm(AbstractClientPlayer player, Matrix4f at, boolean right, MultiBufferSource buffers, int light) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        PoseStack pose = new PoseStack();
        pose.mulPose(at);
        arms = true;
        try {
            if (right) renderer.renderRightHand(pose, buffers, light, player); else renderer.renderLeftHand(pose, buffers, light, player);
        } finally {
            arms = false;
        }
    }
}
