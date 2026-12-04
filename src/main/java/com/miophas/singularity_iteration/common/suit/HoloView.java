// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 0.1.11.338 (quantum module look, holomap): while a wearer holds the holomap detail view, the players near see a small
 * hologram cube in front of its visor. The client tells the server when the view starts and stops (and every 2 s while
 * it is held, so a lost "stop" does not leave the cube on); the server checks the unit and passes it on.
 */
public final class HoloView {
    private HoloView() {}

    /** Blocks within which the others see the cube. */
    public static final int RANGE = 32;

    /** Client to server: the detail view is held ({@code on}) or not. */
    public record View(boolean on) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "suit_holo_view"));
        public static final StreamCodec<ByteBuf, View> CODEC = ByteBufCodecs.BOOL.map(View::new, View::on);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server: passes the view state on. An "on" needs an active holomap unit. Returns whether it was sent. */
    public static boolean view(ServerPlayer player, boolean on) {
        if (on && (!SuitModules.isActive(player, SuitModuleType.HOLOMAP) || player.isSpectator())) return false;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_HOLO_VIEW, on ? 1 : 0, 0, 0), RANGE);
        return true;
    }
}
