// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.client;

import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.common.client.bastion.HouseLamps;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 0.1.11.448: a door that closes is heard at once. */
@Mixin(ClientLevel.class)
abstract class ClientLevelBlocksMixin {
    @Inject(method = "setBlocksDirty", at = @At("HEAD"))
    private void mio_icif$changed(BlockPos pos, BlockState before, BlockState now, CallbackInfo info) {
        Acoustics.changed(pos, before, now);
        HouseLamps.changed((ClientLevel) (Object) this, pos, before, now);      // 0.1.11.488: a wall is one thing over many blocks
    }
}
