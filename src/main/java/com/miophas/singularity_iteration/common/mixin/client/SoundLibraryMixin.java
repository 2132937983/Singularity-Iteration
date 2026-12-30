// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.mojang.blaze3d.audio.Library;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 0.1.11.448: the machine acoustics plays through the OpenAL context of the game and has to leave before the context goes. */
@Mixin(Library.class)
abstract class SoundLibraryMixin {
    @Inject(method = "init", at = @At("RETURN"))
    private void mio_icif$started(String device, boolean directional, CallbackInfo info) { Acoustics.engine(true); }

    @Inject(method = "cleanup", at = @At("HEAD"))
    private void mio_icif$ends(CallbackInfo info) { Acoustics.engine(false); }
}
