// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.mojang.blaze3d.audio.SoundBuffer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 0.1.11.452: whoever plays a loop that is worked out hears it, be it {@code /playsound} or another mod. */
@Mixin(SoundEngine.class)
abstract class ModelledSoundMixin {
    @WrapOperation(method = "play", require = 0, at = @At(value = "INVOKE", remap = false,
        target = "Lnet/minecraft/client/sounds/SoundBufferLibrary;getCompleteBuffer(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<SoundBuffer> mio_icif$modelled(SoundBufferLibrary buffers, ResourceLocation file, Operation<CompletableFuture<SoundBuffer>> original, @Local(argsOnly = true) SoundInstance instance) {
        CompletableFuture<SoundBuffer> made = Acoustics.buffer(((SoundBuffersAccessor) buffers).mio_icif$cache(), instance.getLocation(), file);
        return made != null ? made : original.call(buffers, file);
    }
}
