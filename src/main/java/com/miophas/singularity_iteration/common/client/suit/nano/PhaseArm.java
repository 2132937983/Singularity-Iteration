// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitFieldLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The field on the own arms in first person. The arm is drawn after the level, where the field cannot reach it, so vanilla render
 * types draw the pattern of the suit: waves on a quantum suit, cells on a nano suit. It shows out of phase (0.1.11.334: the arm
 * flickers out like the body the others see), and while a hit runs over the suit or the field comes up.
 */
@OnlyIn(Dist.CLIENT)
public final class PhaseArm {
    private PhaseArm() {}

    /** True when the arm is drawn solid this frame (always when not phased). */
    public static boolean solid(Player player, float partial) {
        return FcsClientConfig.quantumFx() <= 0 || QuantumActionFx.solidThisFrame(player, partial);
    }

    /** The pattern over the arm (and the hand) geometry of the worn suit. @param model of the chestplate, "quantum_chestplate" */
    public static void draw(PoseStack pose, MultiBufferSource buffers, Player player, String model, ModelPart arm, float[][] armQuads, float[][] handQuads, float partial) {
        int colour = QuantumActionFx.armLight(player, partial);
        if (colour == 0) colour = SuitFieldLayer.armLight(player, partial);
        if (colour == 0) return;
        var vc = buffers.getBuffer(NanoRender.of(model));
        BakedArmorModel.draw(pose, vc, arm, armQuads, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colour);
        if (handQuads != null) BakedArmorModel.draw(pose, vc, arm, handQuads, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colour);
    }
}
