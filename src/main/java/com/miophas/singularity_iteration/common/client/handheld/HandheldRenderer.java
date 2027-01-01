// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.miophas.singularity_iteration.common.client.armament.Grip;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.hand.Channel;
import com.miophas.singularity_iteration.common.advent.hand.Hold;
import com.miophas.singularity_iteration.common.advent.hand.Rig;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.item.build.PainterItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.464: draws the things in the hand, wherever the game draws an item that is not in a window, and the arms that hold them for the own eye. */
public final class HandheldRenderer extends BlockEntityWithoutLevelRenderer {
    private static HandheldRenderer instance;

    static HandheldRenderer instance() {
        if (instance == null) instance = new HandheldRenderer();
        return instance;
    }

    private HandheldRenderer() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }

    private static final Map<Rig, RenderType> SKINS = ClientState.perReload(new HashMap<>());
    private static final Matrix4f LINK = new Matrix4f(), FULL = new Matrix4f();
    private static final Matrix3f TURN = new Matrix3f();

    /** Whose hand the game draws an item for now ({@code ItemHolderMixin}); null: nobody's. */
    @Nullable
    private static LivingEntity holder;

    public static void holder(@Nullable LivingEntity body) { holder = body; }

    /** The ends of things whose place in the world is kept ({@link Points}). */
    private static final String[] ENDS = {"muzzle", "line", "blade1", "bit"}, ROOTS = {"exhaust", "blade0"};

    /** The own arms are being drawn, straight ({@code PlayerManeuverPoseMixin}). */
    private static boolean arms;

    public static boolean drawsArms() { return arms; }

    private static float partial() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true); }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Rig rig = Handhelds.rig(stack);
        if (rig == null) return;
        Arms.Thing forged = Arms.thing(stack);                                       // 0.1.12: the same thing as a new model
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        boolean first = context.firstPerson(), hand = first || left || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (!hand) {
            Held.Still still = Held.still(stack, rig);
            lay(forged != null ? forged.lo() : rig.lo, forged != null ? forged.hi() : rig.hi, context == ItemDisplayContext.GROUND, pose);
            if (forged != null) Grip.alone(forged, still.ch(), stack, pose, buffers, light, overlay, null, false);
            else draw(rig, still.ch(), still.at(), stack, pose, buffers, light, overlay);
            pose.popPose();
            return;
        }
        int side = left ? -1 : 1;
        LivingEntity body = holder;
        InteractionHand which = body == null || left == (body.getMainArm() == HumanoidArm.LEFT) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        Held held = body == null ? null : Held.of(body, which, stack, rig, partial());
        Held.Still still = held == null ? Held.still(stack, rig) : null;
        float[] ch = held == null ? still.ch() : held.channels();
        Matrix4f[] at = held == null ? still.at() : held.at();
        Matrix4f base = first ? Handling.take() : null;
        if (forged != null && base != null && held != null && body instanceof AbstractClientPlayer player) {
            Grip.first(player, forged, stack, which, base, Handling.away(), buffers, light, partial());
            HandFx.drawn(body, held, rig, stack, true);
            pose.popPose();
            return;
        }
        if (!first) pose.mulPose(body instanceof Player ? rig.hold.third(ch, side) : rig.hold.plain(side));
        else if (base == null && held != null) pose.mulPose(rig.hold.first(held.motion(), 0, side));     // someone else holds it up to the eye
        if (forged != null) {
            if (!first) Grip.resize(pose, rig.hold, side);
            Grip.alone(forged, ch, stack, pose, buffers, light, overlay, held, first);
            if (held != null && body != null) HandFx.drawn(body, held, rig, stack, first);
            pose.popPose();
            return;
        }
        draw(rig, ch, at, stack, pose, buffers, light, overlay);
        if (held != null) {
            boolean seen = false;
            for (String name : ENDS) if (rig.socket(name, at) instanceof Vector3f p) { seen = held.end.mark(pose.last(), p, first); break; }
            for (String name : ROOTS) if (rig.socket(name, at) instanceof Vector3f p) { held.root.mark(pose.last(), p, first); break; }
            if (seen && body != null) HandFx.drawn(body, held, rig, stack, first);
            if (base != null && body instanceof AbstractClientPlayer player) arms(player, held, rig, base, at, side, buffers, light);
        }
        pose.popPose();
    }

    /** In flight to its owner: the working end ahead (-z), the grip at the origin. False: it is none of ours. */
    public static boolean fly(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        Rig rig = Handhelds.rig(stack);
        if (rig == null) return false;
        Held.Still still = Held.still(stack, rig);
        pose.pushPose();
        Arms.Thing forged = Arms.thing(stack);
        float s = (forged != null ? 1 : rig.hold.scaleThird) / 16;
        pose.scale(s, s, s);
        if (forged != null) {
            float[] ch = still.ch().clone();
            ch[Channel.OPEN.ordinal()] = 1;                                          // it works by itself now: a fuse burns
            Grip.alone(forged, ch, stack, pose, buffers, light, OverlayTexture.NO_OVERLAY, null, false);
        } else draw(rig, still.ch(), still.at(), stack, pose, buffers, light, OverlayTexture.NO_OVERLAY);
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

    private static RenderType skin(Rig rig) {
        return SKINS.computeIfAbsent(rig, r -> RenderType.entityCutout(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/item/handheld/" + r.name + ".png")));
    }

    private static void draw(Rig rig, float[] ch, Matrix4f[] at, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        VertexConsumer vc = ItemRenderer.getFoilBufferDirect(buffers, skin(rig), false, stack.hasFoil());
        PoseStack.Pose p = pose.last();
        float heat = ch[Channel.HEAT.ordinal()];
        int dye = stack.getItem() instanceof PainterItem painter ? 0xFF000000 | painter.getColor().rgb : -1, glow = heat < 0.02F ? -1 : hot(heat);
        int warm = LightTexture.pack(Math.max(LightTexture.block(light), Math.round(13 * heat)), LightTexture.sky(light));
        for (int i = 0; i < rig.groups.length; i++) {
            Rig.Group g = rig.groups[i];
            if (!g.shown(ch)) continue;
            for (int k = 0, n = g.belt == null ? 1 : g.belt.count; k < n; k++) {
                p.pose().mul(g.belt == null ? at[i] : rig.link(at[i], g, ch, k, LINK), FULL);
                FULL.normal(TURN);
                int color = g.dyed ? dye : g.hot ? glow : -1;
                for (float[] q : g.quads) face(vc, q, color, g.hot ? warm : light, overlay, true);
                for (Rig.Lamp l : g.lamps) {
                    int c = l.color(l.level(ch));
                    for (float[] q : l.quads) face(vc, q, c, LightTexture.FULL_BRIGHT, overlay, false);
                }
            }
        }
    }

    /** Steel that has worked: it goes from its own colour towards straw and red. */
    private static int hot(float heat) {
        return 0xFF000000 | 255 << 16 | Math.round(255 - 105 * heat) << 8 | Math.round(255 - 190 * heat);
    }

    /** One face under {@link #FULL}. What gives light itself has no side in the shade. */
    private static void face(VertexConsumer vc, float[] q, int color, int light, int overlay, boolean shaded) {
        float nx = 0, ny = 1, nz = 0;
        if (shaded) {
            nx = TURN.m00 * q[20] + TURN.m10 * q[21] + TURN.m20 * q[22];
            ny = TURN.m01 * q[20] + TURN.m11 * q[21] + TURN.m21 * q[22];
            nz = TURN.m02 * q[20] + TURN.m12 * q[21] + TURN.m22 * q[22];
            float l = (float) (1 / Math.sqrt(nx * nx + ny * ny + nz * nz));
            nx *= l; ny *= l; nz *= l;
        }
        Matrix4f m = FULL;
        for (int i = 0; i < 20; i += 5) {
            float x = q[i], y = q[i + 1], z = q[i + 2];
            vc.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(),
                color, q[i + 3], q[i + 4], overlay, light, nx, ny, nz);
        }
    }

    // ---------------------------------------------------------------------------------------------- the own arms
    /** As the game draws a single arm, so that armour and other mods that draw on it are there: only its place is another. */
    private static void arms(AbstractClientPlayer player, Held held, Rig rig, Matrix4f base, Matrix4f[] at, int side, MultiBufferSource buffers, int light) {
        if (player.isInvisible() || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        Hold hold = rig.hold;
        boolean right = side > 0, slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        Matrix4f first = Handling.first(held, rig, side);
        arm(renderer, player, new Matrix4f(base).mul(hold.reach(first.transformPosition(hold.palm(side)), right, true, slim)), right, buffers, light);
        float grips = hold.grips(held.channels());
        InteractionHand other = right == (player.getMainArm() == HumanoidArm.RIGHT) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        Vector3f fore = grips <= 0 || !player.getItemInHand(other).isEmpty() ? null : hold.fore(rig, at, side);
        if (fore != null)
            arm(renderer, player, new Matrix4f(base).translate(0, grips - 1, 0).mul(hold.reach(first.transformPosition(fore), !right, false, slim)), !right, buffers, light);
    }

    /** One arm of {@code player}, as it hangs in the model of the game, brought to {@code at}. */
    public static void arm(AbstractClientPlayer player, Matrix4f at, boolean right, MultiBufferSource buffers, int light) {
        if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) arm(renderer, player, at, right, buffers, light);
    }

    private static void arm(PlayerRenderer renderer, AbstractClientPlayer player, Matrix4f at, boolean right, MultiBufferSource buffers, int light) {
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
