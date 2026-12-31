// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.mojang.blaze3d.audio.SoundBuffer;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 0.1.11.452: the buffers of the game; what lies among them is thrown away with them. */
@Mixin(SoundBufferLibrary.class)
public interface SoundBuffersAccessor {
    @Accessor("cache") Map<ResourceLocation, CompletableFuture<SoundBuffer>> mio_icif$cache();
}
