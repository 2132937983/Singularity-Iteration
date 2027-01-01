// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.tool;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.tools.ReachingTool;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/**
 * 0.1.11.464: a line round all that the next blow of an area drill, a felling saw or a hoe takes ({@link ReachingTool}), as thin and as dark
 * as the line of the game round one block. Between two blocks that lie flat against each other there is none.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ReachOutline {
    private ReachOutline() {}

    /** Ticks after which the same place is asked again. */
    private static final int AGAIN = 5;

    private static BlockPos at = BlockPos.ZERO;
    private static Direction face, heading;
    private static boolean steep;
    private static ItemStack tool = ItemStack.EMPTY;
    private static long asked = Long.MIN_VALUE;
    private static float[] lines = {};
    static { ClientState.onLevelEnd(() -> { lines = new float[0]; asked = Long.MIN_VALUE; tool = ItemStack.EMPTY; }); }

    @SubscribeEvent
    static void highlight(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !FcsClientConfig.toolReach()) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (!(stack.getItem() instanceof ReachingTool reaching)) return;
        BlockHitResult hit = event.getTarget();
        long now = mc.level.getGameTime();
        boolean up = Math.abs(mc.player.getXRot()) > 45;
        if (!hit.getBlockPos().equals(at) || hit.getDirection() != face || stack != tool || mc.player.getDirection() != heading || up != steep || now < asked || now - asked >= AGAIN) {
            at = hit.getBlockPos().immutable();
            face = hit.getDirection();
            heading = mc.player.getDirection();
            steep = up;
            tool = stack;
            asked = now;
            lines = BlockEdges.of(reaching.reach(mc.level, mc.player, stack, hit), at);
        }
        if (lines.length == 0) return;
        Vec3 eye = event.getCamera().getPosition();
        PoseStack.Pose pose = event.getPoseStack().last();
        float x = (float) (at.getX() - eye.x), y = (float) (at.getY() - eye.y), z = (float) (at.getZ() - eye.z);
        VertexConsumer vc = event.getMultiBufferSource().getBuffer(RenderType.lines());
        for (int i = 0; i < lines.length; i += 6) {
            float dx = lines[i + 3] - lines[i], dy = lines[i + 4] - lines[i + 1], dz = lines[i + 5] - lines[i + 2];
            for (int k = 0; k < 6; k += 3)
                vc.addVertex(pose, x + lines[i + k], y + lines[i + k + 1], z + lines[i + k + 2]).setColor(0, 0, 0, 0.4F).setNormal(pose, dx, dy, dz);
        }
    }
}
