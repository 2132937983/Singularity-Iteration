// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin;

import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Grants the vanilla elytra move-speed envelope (300.0 sq blocks/packet, ~17.32 blocks/tick) on the server
 * ONLY while {@link ManeuverMode#canUse(net.minecraft.world.entity.player.Player)} is verified on the server player.
 *
 * <p>Prevents false "moved too quickly!" rubber-banding during Phase Breach and Metric Slipstream (up to 8.8 b/t)
 * while preserving a strict finite upper bound against arbitrary teleport exploits.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerMoveSpeedMixin {
    @Shadow public ServerPlayer player;

    @ModifyConstant(method = "handleMovePlayer", constant = @Constant(floatValue = 100.0F), require = 0)
    private float mio_icif$allowManeuverEnvelope(float vanillaLimit) {
        return player != null && ManeuverMode.canUse(player) ? 300.0F : vanillaLimit;
    }
}
