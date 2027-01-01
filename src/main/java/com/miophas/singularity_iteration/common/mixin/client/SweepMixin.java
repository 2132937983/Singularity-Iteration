// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.handheld.HandFx;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 0.1.11.465: a blade that leaves its own path in the air does not also show the sweep picture of the game ({@link HandFx#sweeps}). What the sweep does is the same. */
@Mixin(ParticleEngine.class)
public abstract class SweepMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void mio_icif$ownSweep(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> ci) {
        if (options.getType() == ParticleTypes.SWEEP_ATTACK && HandFx.sweeps(x, y, z)) ci.setReturnValue(null);
    }
}
