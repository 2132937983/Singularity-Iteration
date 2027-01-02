// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.handheld.HandheldRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): a thing that hangs in a wall or goes through the air, with the same space for all: blocks, the working end to -z, its broad side to x. Our own things have
 * it by themselves. Those of the game and of other mods are drawn as in an item frame; a flat picture is turned so that its tip, which every sword and pick has in the upper
 * right corner, looks ahead.
 */
record Hung(ItemStack stack, boolean ours, boolean flat, Vector3f lo, Vector3f hi) {
    private static final Vector3f FLAT = new Vector3f(.04F, .24F, .62F), SOLID = new Vector3f(.22F, .3F, .3F);
    private static final float QUARTER = (float) Math.PI / 2;

    static Hung of(ItemStack stack) {
        Arms.Thing t = Arms.thing(stack);
        if (t != null) return new Hung(stack, true, false, new Vector3f(t.lo()[0], t.lo()[1], t.lo()[2]).div(16), new Vector3f(t.hi()[0], t.hi()[1], t.hi()[2]).div(16));
        boolean flat = !model(stack).isGui3d();
        Vector3f h = flat ? FLAT : SOLID;
        return new Hung(stack, false, flat, new Vector3f(h).negate(), new Vector3f(h));
    }

    private static BakedModel model(ItemStack stack) { return Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0); }

    /** From the space in which the game draws it in a frame to ours. */
    private Matrix4f turn() { return flat ? new Matrix4f().rotateY(-QUARTER).rotateZ(QUARTER / 2) : new Matrix4f().rotateY(-QUARTER); }

    /** at: from its own space to that of the pose. */
    void draw(PoseStack pose, Matrix4f at, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(at);
        if (!ours || !HandheldRenderer.fly(stack, pose, buffers, light)) {
            pose.mulPose(turn());
            Minecraft mc = Minecraft.getInstance();
            mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
        }
        pose.popPose();
    }

    /** Where the game itself holds it before the eye (x right, y up, -z ahead), for a thing that is not ours. */
    Matrix4f held(boolean left) {
        BakedModel m = model(stack);
        Matrix4f first = new Matrix4f().translate(left ? -.56F : .56F, -.52F, -.72F).mul(of(m, left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, left));
        return first.mul(of(m, ItemDisplayContext.FIXED, false).mulLocal(turn()).invertAffine());
    }

    @SuppressWarnings("deprecation")
    private static Matrix4f of(BakedModel m, ItemDisplayContext how, boolean left) {
        ItemTransform t = m.getTransforms().getTransform(how);
        PoseStack p = new PoseStack();
        t.apply(left, p);
        return new Matrix4f(p.last().pose());
    }
}
