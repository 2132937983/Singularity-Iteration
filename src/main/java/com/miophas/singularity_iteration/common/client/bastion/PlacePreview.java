// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.BastionModuleItem;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.470 (BASTION): where the module in the hand will stand, drawn as a surveyor would: its edges and nothing else. Blue: it fits; red: something is in the way. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class PlacePreview {
    private PlacePreview() { }

    private static final int[][] EDGES = {{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    @SubscribeEvent
    static void draw(RenderHighlightEvent.Block event) {
        Player player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator()) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty()) continue;
            if (!(stack.getItem() instanceof BastionModuleItem item)) { if (hand == InteractionHand.MAIN_HAND) continue; return; }
            BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, event.getTarget());
            BastionModuleItem.Place place = item.find(context);
            boolean fits = place.fits(player.level(), player, context);
            outline(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.lines()), event.getCamera().getPosition(), place.stand(), fits ? 0xE68CD1FF : 0xE6FF5A4A);
            return;
        }
    }

    private static void outline(PoseStack poses, VertexConsumer to, Vec3 eye, Stand s, int color) {
        Kit.Kind k = s.kind();
        Kit.Layout l = s.layout();
        Matrix4f at = new Matrix4f().translate((float) (s.x() + l.cx() - eye.x), (float) (s.y() - eye.y), (float) (s.z() + l.cz() - eye.z))
            .rotateY((float) Math.toRadians(k.yaw(s.turn()))).scale(l.stretch() / 16, 1 / 16F, 1 / 16F);
        PoseStack.Pose pose = poses.last();
        Vector3f[] c = new Vector3f[8];
        Vector3f n = new Vector3f();
        for (float[] b : k.boxes()) {
            for (int i = 0; i < 8; i++) c[i] = at.transformPosition(new Vector3f(b[(i & 1) * 3], b[1 + (i >> 1 & 1) * 3], b[2 + (i >> 2) * 3]));
            for (int[] e : EDGES) {
                n.set(c[e[1]]).sub(c[e[0]]).normalize();
                for (int i : e) to.addVertex(pose, c[i].x, c[i].y, c[i].z).setColor(color).setNormal(pose, n.x, n.y, n.z);
            }
        }
    }
}
