// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.miophas.singularity_iteration.common.advent.hand.Hold;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Grip;
import com.miophas.singularity_iteration.common.client.item.LaserGunPose;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.464: how the things in the hand are handled: before the own eye, and by the arms of the bodies that others see. Who wins an arm:
 * the keyframes of the suit, then a thing that is aimed or at work, then the pose of flight, then a thing that is only carried. 0.1.11.469: what
 * {@link #pose} does with the arms is seen where no body of its own bones takes over after it ({@code client.armament.Puppet}).
 */
public final class Handling implements IClientItemExtensions {
    private static final IClientItemExtensions PLAIN = new IClientItemExtensions() {};
    /** How it was held before; it still is when the setting is off. */
    private final IClientItemExtensions older;
    private final boolean gun, trembles;

    private Handling(IClientItemExtensions older, boolean trembles) {
        this.older = older;
        this.trembles = trembles;
        gun = older == LaserGunPose.INSTANCE;
    }

    /** Every thing in the hand; {@code older}: those that had a way of their own. {@code trembles}: whose older way only shakes the hand, and adds to this one. */
    public static void register(RegisterClientExtensionsEvent event, Map<Item, IClientItemExtensions> older, Item trembles) {
        Map<IClientItemExtensions, Handling> made = new IdentityHashMap<>();
        for (Item item : Handhelds.all()) {
            IClientItemExtensions was = older.getOrDefault(item, PLAIN);
            event.registerItem(made.computeIfAbsent(was, w -> new Handling(w, item == trembles)), item);
        }
    }

    static boolean gun(Item item) { return IClientItemExtensions.of(item) instanceof Handling h && h.gun; }

    @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { return HandheldRenderer.instance(); }

    @Nullable
    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity body, InteractionHand hand, ItemStack stack) {
        Arms.Thing thing = Arms.thing(stack);
        if (thing == null) return older.getArmPose(body, hand, stack);
        Hold hold = thing.rig().hold();
        return hold.hands > 1 && hold.steady && body.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND).isEmpty()
            ? LaserGunPose.ARM_POSE.getValue() : null;
    }

    // ---------------------------------------------------------------------------------------------- the own eye
    private static Matrix4f base;
    private static float away;

    /** The space of the eye before the thing was brought to its place; once for each time it was. */
    @Nullable
    static Matrix4f take() {
        Matrix4f b = base;
        base = null;
        return b;
    }

    /** How far what was taken last is put away, 0..1. */
    static float away() { return away; }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
        Arms.Thing thing = Arms.thing(stack);
        if (thing == null) return older.applyForgeHandTransform(pose, player, arm, stack, partial, equip, swing);
        if (trembles) older.applyForgeHandTransform(pose, player, arm, stack, partial, equip, swing);
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        Held.of(player, hand, stack, thing, partial);
        // the game lowers the hand for the pause after a blow too; only what is really put away goes down
        away = player.getItemInHand(hand).is(stack.getItem()) ? 0 : equip;
        base = new Matrix4f(pose.last().pose());
        pose.translate(arm == HumanoidArm.RIGHT ? 0.56F : -0.56F, -0.52F - 0.6F * away, -0.72F);        // where the game has it; the body before the eye sets out from the eye itself
        return true;
    }

    // ---------------------------------------------------------------------------------------------- the others
    private static final float[] SHOULDERS = new float[6], TURNS = new float[6];

    /** The thing in the hand that swings does not want the swing of the game: it strikes in its own way, or the motor does the work. */
    public static boolean ownBlow(Player p) {
        InteractionHand hand = p.swingingArm == null ? InteractionHand.MAIN_HAND : p.swingingArm;
        Arms.Thing thing = Arms.thing(p.getItemInHand(hand));
        return thing != null && (thing.rig().hold().steady || thing.strikes());
    }

    /** After the pose of the game and that of flight ({@code flies}: how much of it is on the body, 0 to 1), before the keyframes of the suit. */
    public static void pose(HumanoidModel<?> model, Player p, float partial, float flies) {
        if (p.isSleeping() || p.isSpectator()) return;
        float moved = Math.max(Math.max(flies, model.swimAmount), p.isFallFlying() ? 1 : 0);
        for (int i = 0; i < 2; i++) {
            InteractionHand hand = i == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            ItemStack stack = p.getItemInHand(hand);
            Arms.Thing thing = Arms.thing(stack);
            if (thing == null) continue;
            Hold hold = thing.rig().hold();
            float[] ch = Held.of(p, hand, stack, thing, partial).channels();
            float w = hold.carries(ch) * (1 - moved * (1 - hold.busy(ch)));
            if (w <= 0) continue;
            boolean right = (i == 0) == (p.getMainArm() == HumanoidArm.RIGHT);
            ModelPart arm = right ? model.rightArm : model.leftArm, other = right ? model.leftArm : model.rightArm;
            boolean free = p.getItemInHand(i == 0 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND).isEmpty();
            float twist = w * hold.body(ch, right ? 1 : -1, free);
            if (twist != 0) {
                float back = 5 * Mth.sin(twist), in = 5 * (1 - Mth.cos(twist));
                model.body.yRot += twist;
                model.rightArm.x += in; model.rightArm.z += back;
                model.leftArm.x -= in; model.leftArm.z -= back;
                other.yRot += twist;
            }
            SHOULDERS[0] = arm.x; SHOULDERS[1] = arm.y; SHOULDERS[2] = arm.z;
            SHOULDERS[3] = other.x; SHOULDERS[4] = other.y; SHOULDERS[5] = other.z;
            Vector3f fore = free && hold.grips(ch) > 0 ? Grip.fore(thing, ch, right ? 1 : -1) : null;
            hold.arms(ch, fore, model.head.xRot, model.head.yRot, right, SHOULDERS, TURNS);
            turn(arm, TURNS, 0, w);
            if (fore != null) turn(other, TURNS, 3, w * hold.grips(ch));
        }
    }

    private static void turn(ModelPart part, float[] to, int at, float w) {
        part.xRot = Mth.lerp(w, part.xRot, to[at]);
        part.yRot = Mth.lerp(w, part.yRot, to[at + 1]);
        part.zRot = Mth.lerp(w, part.zRot, to[at + 2]);
    }
}
