// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.suit.FirstPersonArm;
import com.miophas.singularity_iteration.common.client.suit.ManeuverModeClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.miophas.singularity_iteration.common.client.suit.SuitKeyframes;
import net.minecraft.util.Mth;

/**
 * Special Maneuver Mode: limb pose of a flyer (arms swept back, lead arm forward at speed).
 *
 * <p>0.1.8.3: not for the first-person arm. Vanilla sets up the hand with
 * {@code setupAnim(player, 0, 0, 0, 0, 0)} on the same model; the flight pose used to turn that
 * arm sideways while flying. The set-up is marked through {@link FirstPersonArm} for its whole
 * duration, so the gun poses skip it too.
 */
@Mixin(HumanoidModel.class)
public abstract class PlayerManeuverPoseMixin<T extends LivingEntity> {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void mio_icif$markHand(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (FirstPersonArm.isHandSetup(limbSwing, limbSwingAmount, age, headYaw, headPitch)) {
            FirstPersonArm.enter();
        } else if (!FirstPersonArm.active() && entity instanceof Player player) {
            ManeuverModeClient.prepareModelForSetup((HumanoidModel<?>) (Object) this, player);
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void mio_icif$maneuverPose(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        boolean hand = FirstPersonArm.isHandSetup(limbSwing, limbSwingAmount, age, headYaw, headPitch);
        if (!hand && !FirstPersonArm.active() && entity instanceof Player player) {
            HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
            ManeuverModeClient.applyLimbPose(model, player);
            // 0.1.11.229 (AN1 part 3): the suit's keyframe moments (third person; GeckoLib only), smoothly blended
            if (SuitKeyframes.pose(player, model,
                    Mth.clamp(age - player.tickCount, 0, 1))) {
                ManeuverModeClient.markRigTouched(player);
            }
            ManeuverModeClient.finishPoseAndCaptureAfterimage(model, player);
        }
        if (hand) FirstPersonArm.exit();
    }
}
