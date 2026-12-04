// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.334 (quantum module look, phase shift): the own arms in first person while phased. They flicker out like the body
 * the others see: on the frames the body is not solid only the magenta/cyan hologram grid of the gauntlet is drawn, and
 * the grid shows over the solid frames too.
 */
@OnlyIn(Dist.CLIENT)
public final class PhaseArm {
    private PhaseArm() {}

    /** True when the arm is drawn solid this frame (always when not phased). */
    public static boolean solid(Player player, float partial) {
        return FcsClientConfig.quantumFx() <= 0 || QuantumActionFx.solidThisFrame(player, partial);
    }

    /** The hologram grid over the arm (and the hand) geometry of the worn suit. */
    public static void draw(PoseStack pose, MultiBufferSource buffers, Player player, ModelPart arm, float[][] armQuads, float[][] handQuads, float partial) {
        if (FcsClientConfig.quantumFx() <= 0) return;
        int colour = QuantumActionFx.armGrid(player, partial);
        if (colour == 0) return;
        var vc = buffers.getBuffer(NanoRender.HEXMESH);
        BakedArmorModel.draw(pose, vc, arm, armQuads, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colour);
        if (handQuads != null) BakedArmorModel.draw(pose, vc, arm, handQuads, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colour);
    }
}
