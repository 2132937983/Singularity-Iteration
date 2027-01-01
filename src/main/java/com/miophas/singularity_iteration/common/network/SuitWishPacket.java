// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.network;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.SuitCall;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 0.1.11.463, client to server: how this player wants his suit to come (client option {@code suit_up_style}). It changes no protection and no cost. */
public record SuitWishPacket(int wish) implements CustomPacketPayload {
    public static final Type<SuitWishPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "suit_wish"));
    public static final StreamCodec<FriendlyByteBuf, SuitWishPacket> CODEC = StreamCodec.of((buf, p) -> buf.writeVarInt(p.wish), buf -> new SuitWishPacket(buf.readVarInt()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SuitWishPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> { if (context.player() instanceof ServerPlayer player) SuitCall.wish(player, packet.wish); });
    }
}
