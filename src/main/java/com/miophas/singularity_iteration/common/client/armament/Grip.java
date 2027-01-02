// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.advent.hand.Motion;
import com.miophas.singularity_iteration.common.armament.Actor;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.client.handheld.HandFx;
import com.miophas.singularity_iteration.common.client.handheld.HandheldRenderer;
import com.miophas.singularity_iteration.common.client.handheld.Held;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.item.build.PainterItem;
import com.mojang.blaze3d.vertex.PoseStack;
import javax.annotation.Nullable;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.469 (FORGE/KINESIS): the things in a hand: led by the bones of a body that moves in this way, before the own eye, and in any other place as they are. */
public final class Grip {
    private Grip() {}

    private static final Matrix4f MIRROR = new Matrix4f().scaling(-1, 1, 1);

    // ---------------------------------------------------------------- in the hands of a body that moves with it
    /** In the place of the hand layer of the game; {@code pose}: the model of the body. False: the game puts it into the hand. */
    public static boolean led(LivingEntity body, ItemStack stack, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light) {
        Stage now = Stage.bent();
        if (now == null || !now.leads || now.who != body) return false;
        Puppet p = now.puppet;
        Arms.Thing thing = p.wield.thing();
        InteractionHand hand = arm == body.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (thing == null || hand != p.hand || thing != Arms.thing(stack)) return false;
        // on the way from one pose to the other it stays in the hand that is drawn
        Bone palm = Stage.hand(arm == HumanoidArm.RIGHT);
        Matrix4f into = new Matrix4f(Frame.TO_GAME).mul(now.frame.matrix(palm, new Matrix4f())).mul(p.own().matrix(palm, new Matrix4f()).invertAffine()).translate(0, p.lift, 0);
        if (p.mirrored) into.mul(MIRROR);
        paint(p.actor, thing, stack, pose.last(), into, buffers, light, p.mirrored);
        Held held = Held.last(body, hand);
        if (held != null) {
            marks(held, pose.last(), into, p.actor, p.actor.body.item, false);
            HandFx.drawn(body, held, stack, false, true);
        }
        return true;
    }

    /** The colour a thing was made in; -1: it has its own. */
    private static int tint(ItemStack stack) { return stack.getItem() instanceof PainterItem painter ? 0xFF000000 | painter.getColor().rgb : -1; }

    static void paint(Actor actor, Arms.Thing thing, ItemStack stack, PoseStack.Pose pose, Matrix4f into, MultiBufferSource buffers, int light, boolean mirrored) {
        Brush to = new Brush(pose, into, buffers, light, OverlayTexture.NO_OVERLAY, thing.name(), false, stack.hasFoil());
        to.tint = tint(stack);
        ArmsModel suit = actor.suit, player = actor.player;
        actor.suit = actor.player = null;                                        // the layers of the game draw those
        actor.draw(to);
        actor.suit = suit;
        actor.player = player;
        to.end();
    }

    /** The places of it that effects start from: a muzzle, a bit, the tip of a blade. */
    private static void marks(Held held, PoseStack.Pose pose, Matrix4f into, Actor actor, Matrix4f item, boolean first) {
        ArmsModel m = actor.item;
        if (m == null) return;
        Matrix4f[] at = new Matrix4f[m.parts.size()];
        m.pose(actor.itemGear, at);
        PoseStack s = new PoseStack();
        s.mulPose(new Matrix4f(pose.pose()).mul(into).mul(item));
        mark(held, s.last(), m, at, first);
    }

    private static void mark(Held held, PoseStack.Pose pose, ArmsModel m, Matrix4f[] at, boolean first) {
        Matrix4f tip = m.socket("tip", at, new Matrix4f()), root = m.socket("root", at, new Matrix4f());
        if (tip != null) held.end.mark(pose, tip.getTranslation(new Vector3f()), first);
        if (root != null) held.root.mark(pose, root.getTranslation(new Vector3f()), first);
    }

    // ---------------------------------------------------------------- by itself
    /** As it is with {@code ch}, the channels of {@link Held}; {@code pose}: of the thing as it is held ({@link Arms.Thing#held}). */
    public static void alone(Arms.Thing thing, float[] ch, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay, @Nullable Held held, boolean first) {
        alone(thing, ch, stack.hasFoil(), tint(stack), pose, buffers, light, overlay, held, first);
    }

    static void alone(Arms.Thing thing, float[] ch, boolean foil, int tint, PoseStack pose, MultiBufferSource buffers, int light, int overlay, @Nullable Held held, boolean first) {
        float[] gear = gear(thing, ch);
        Brush to = new Brush(pose.last(), thing.held(), buffers, light, overlay, thing.name(), false, foil);
        to.tint = tint;
        ArmsModel m = thing.model();
        Matrix4f[] at = new Matrix4f[m.parts.size()];
        m.pose(gear, at);
        for (ArmsModel.Part p : m.parts) to.part(m, p, at[p.index], gear[Gear.ENERGY.ordinal()], 1, 0);
        to.end();
        if (held == null) return;
        PoseStack s = new PoseStack();
        s.mulPose(new Matrix4f(pose.last().pose()).mul(thing.held()));
        mark(held, s.last(), m, at, first);
    }

    private static float[] gear(Arms.Thing thing, float[] ch) { return Gear.of(thing.name(), thing.hold(), ch); }

    /** Where the other hand of a body that has only the arms of the game goes, as the thing is held: always on its own side of it. Null: it has no place there. */
    @Nullable
    public static Vector3f fore(Arms.Thing thing, float[] ch, int side) {
        ArmsModel m = thing.model();
        if (!m.sockets.containsKey("grip_l")) return null;
        Matrix4f[] at = new Matrix4f[m.parts.size()];
        m.pose(gear(thing, ch), at);
        Vector3f v = thing.held().transformPosition(m.socket("grip_l", at, new Matrix4f()).getTranslation(new Vector3f()));
        if (side < 0) v.x = -v.x;
        return v;
    }

    /** Where its components are while it is in use, for those who ask where its edge, its barrel or its string ends; null for one that is gone. */
    public static Matrix4f[] used(Arms.Thing thing) {
        float[] gear = gear(thing, Motion.rest());
        if (thing.strikes() || thing.hold().equals("bow")) gear[Gear.OPEN.ordinal()] = 1;
        Matrix4f[] at = new Matrix4f[thing.model().parts.size()];
        thing.model().pose(gear, at);
        for (int i = 0; i < at.length; i++) if (Math.abs(at[i].determinant3x3()) < 1e-4F) at[i] = null;
        return at;
    }

    // ---------------------------------------------------------------- before the own eye
    /** From the body to the eye, which looks down by as much as the body knows; then to the sixteenths and the directions of the game. */
    static Matrix4f view(Actor a, Matrix4f base, float away, boolean left) {
        Matrix4f view = new Matrix4f(base).translate(0, -.6F * away, 0).scale(1 / 16F).scale(-1, 1, -1);
        if (left) view.mul(MIRROR);
        return view.mul(new Matrix4f().translation(a.eye()).rotateX(a.in.lookDown * Mth.DEG_TO_RAD).invertAffine());
    }

    /** Where the game draws the arm whose bone in this body is {@code fore}. */
    static Matrix4f arm(Actor a, Matrix4f view, Bone fore, boolean left) {
        Matrix4f arm = new Matrix4f(view).mul(a.sight.bones[fore.ordinal()]);
        if (left) arm.mul(MIRROR);
        return arm.mul(Frame.FROM_GAME);
    }

    /** {@code base}: the eye (x right, y up, -z ahead, blocks); {@code away}: how far it is put away, 0..1. */
    public static void first(AbstractClientPlayer player, Arms.Thing thing, ItemStack stack, InteractionHand hand, Matrix4f base, float away, MultiBufferSource buffers, int light, float partial) {
        Puppet p = Puppet.of(player, Puppet.FIRST + hand.ordinal());
        boolean left = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.LEFT);
        p.sees(player, thing, stack, hand, left, partial);
        Actor a = p.actor;
        Matrix4f view = view(a, base, away, left);
        PoseStack at = new PoseStack();
        at.mulPose(new Matrix4f());
        if (thing.hold().equals("wrench")) p.reach(player, player.getEyePosition(partial), a.eye(), player.getViewYRot(partial), 16);
        paint(a, thing, stack, at.last(), view, buffers, light, left);
        Held held = Held.last(player, hand);
        if (held != null) marks(held, at.last(), view, a, a.sight.item, true);
        if (player.isInvisible()) return;
        for (int s = 0; s < 2; s++) {
            boolean right = s == 1;
            Bone fore = right ? Bone.FOREARM_R : Bone.FOREARM_L;
            if (!a.sight.sees(fore)) continue;
            HandheldRenderer.arm(player, arm(a, view, fore, left), right != left, buffers, light);
        }
    }

    /**
     * 0.1.11.470: where {@code thing}, which is on its way to the empty right hand, will be before the own eye: from its own space (blocks, the grip at the origin, the working end to
     * -z) to that of the hand (x right, y up, -z ahead). The body that is seen from within moves as if it had it already, so that nothing jumps when it does.
     */
    public static Matrix4f awaits(AbstractClientPlayer player, Arms.Thing thing, ItemStack stack, float partial) {
        Puppet p = Puppet.of(player, Puppet.FIRST);
        p.sees(player, thing, stack, InteractionHand.MAIN_HAND, false, partial);
        return view(p.actor, new Matrix4f(), 0, false).mul(p.actor.sight.item).mul(new Matrix4f(thing.held()).invertAffine()).scale(16);
    }

    /** Where the edge of a blade is led by this body, and when it is in what it strikes: seconds from now; below 0: this body has no blow. */
    public static float strikes(Player by, boolean own) {
        Puppet p = Puppet.last(by, own ? Puppet.FIRST : Puppet.WORLD);
        if (p == null || !p.fresh(by, 0) || p.wield.thing() == null || !p.wield.thing().strikes() || p.hand != InteractionHand.MAIN_HAND) return -1;
        p.wield.struck();
        return p.wield.contact(p.actor);
    }

    /** That blow comes back from the other side. */
    public static boolean backhand(Player by, boolean own) {
        Puppet p = Puppet.last(by, own ? Puppet.FIRST : Puppet.WORLD);
        return p != null && Wield.kind(p.actor) == 1;
    }
}
