// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.suit.ManeuverChaseCam;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies collision-safe Anthem-style off-center banking &amp; heroic vertical framing in third-person back flight.
 */
@Mixin(Camera.class)
public abstract class CameraChaseMixin {
    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    public abstract Vec3 getPosition();

    @Inject(method = "setup", at = @At("TAIL"))
    private void mio_icif$maneuverChaseFraming(BlockGetter level, Entity entity, boolean detached,
                                               boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (!detached || thirdPersonReverse || entity != Minecraft.getInstance().player) return;
        Vec3 shift = ManeuverChaseCam.computeSafeFramingShift((Camera) (Object) this, level);
        if (shift.lengthSqr() > 1.0E-6) {
            this.setPosition(this.getPosition().add(shift));
        }
    }
}
