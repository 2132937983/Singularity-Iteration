// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 0.1.11.452: whoever plays a loop that is worked out hears it, be it {@code /playsound} or another mod. */
@Mixin(SoundEngine.class)
abstract class ModelledSoundMixin {
    @WrapOperation(method = "play", require = 0, at = @At(value = "INVOKE", remap = false,
        target = "Lnet/minecraft/client/resources/sounds/SoundInstance;getStream(Lnet/minecraft/client/sounds/SoundBufferLibrary;Lnet/minecraft/client/resources/sounds/Sound;Z)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<AudioStream> mio_icif$modelled(SoundInstance instance, SoundBufferLibrary buffers, Sound sound, boolean looping, Operation<CompletableFuture<AudioStream>> original) {
        CompletableFuture<AudioStream> made = Acoustics.stream(instance.getLocation(), sound);
        return made != null ? made : original.call(instance, buffers, sound, looping);
    }
}
