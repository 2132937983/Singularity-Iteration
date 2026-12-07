// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.render.SuitRenderState;
import com.miophas.singularity_iteration.common.client.suit.FirstPersonArm;
import com.miophas.singularity_iteration.common.client.suit.ManeuverModeClient;
import com.miophas.singularity_iteration.common.client.suit.SuitKeyframes;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the Special Maneuver flight pose and suit keyframes after the humanoid pose. */
@Mixin(HumanoidModel.class)
public abstract class PlayerManeuverPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void siteration$maneuverPose(HumanoidRenderState state, CallbackInfo ci) {
        if (FirstPersonArm.active() || !(SuitRenderState.wearer(state) instanceof Player player)) return;
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        ManeuverModeClient.applyLimbPose(model, player);
        SuitKeyframes.pose(player, model, state.partialTick);
    }
}
