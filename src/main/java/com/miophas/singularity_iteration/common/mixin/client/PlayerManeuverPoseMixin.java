// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.handheld.HandheldRenderer;
import com.miophas.singularity_iteration.common.client.handheld.Handling;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightPose;
import com.miophas.singularity_iteration.common.client.suit.FirstPersonArm;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.miophas.singularity_iteration.common.client.suit.SuitKeyframes;
import com.miophas.singularity_iteration.common.client.armament.Stage;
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
        Stage.rests((HumanoidModel<?>) (Object) this);
        if (FirstPersonArm.isHandSetup(limbSwing, limbSwingAmount, age, headYaw, headPitch)) {
            FirstPersonArm.enter();
            if (HandheldRenderer.drawsArms()) {        // 0.1.11.464: the last pose may have moved a shoulder
                ((HumanoidModel<?>) (Object) this).rightArm.resetPose();
                ((HumanoidModel<?>) (Object) this).leftArm.resetPose();
            }
        } else if (!FirstPersonArm.active() && entity instanceof Player player) {
            FlightPose.prepareModelForSetup((HumanoidModel<?>) (Object) this, player);
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void mio_icif$maneuverPose(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        boolean hand = FirstPersonArm.isHandSetup(limbSwing, limbSwingAmount, age, headYaw, headPitch);
        if (!hand && !FirstPersonArm.active() && entity instanceof Player player) {
            HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
            float flies = FlightPose.applyLimbPose(model, player);
            // 0.1.11.464: both hands on what is held
            Handling.pose(model, player, Mth.clamp(age - player.tickCount, 0, 1), flies);
            // 0.1.11.229 (AN1 part 3): the suit's keyframe moments (third person; GeckoLib only), smoothly blended
            boolean keyed = SuitKeyframes.pose(player, model,
                    Mth.clamp(age - player.tickCount, 0, 1));
            if (keyed) FlightPose.markRigTouched(player);
            // 0.1.11.469: bodies in the new suits, and with the new things in their hands, move in their own way
            Stage.pose(model, player, Mth.clamp(age - player.tickCount, 0, 1), headYaw, headPitch, keyed || flies > 0);
            FlightPose.finishPose(model, player);
        }
        if (hand) {
            if (HandheldRenderer.drawsArms()) {        // the arm that holds a thing is drawn straight; where it goes is in the pose stack
                ((HumanoidModel<?>) (Object) this).rightArm.setRotation(0, 0, 0);
                ((HumanoidModel<?>) (Object) this).leftArm.setRotation(0, 0, 0);
            }
            FirstPersonArm.exit();
        }
    }
}
