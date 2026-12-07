// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin;

import com.miophas.singularity_iteration.common.block.wire.WireCasingMigration;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 0.1.11.33 (cable audit W4): the cable states of a loaded chunk get the casing property before the palettes decode. */
@Mixin(SerializableChunkData.class)
public abstract class ChunkSerializerWireCasingMixin {
    @Inject(method = "parse", at = @At("HEAD"))
    private static void siteration$migrateWireCasing(LevelHeightAccessor height, PalettedContainerFactory factory,
                                                  CompoundTag tag, CallbackInfoReturnable<SerializableChunkData> cir) {
        WireCasingMigration.migrateChunk(tag);
    }
}
