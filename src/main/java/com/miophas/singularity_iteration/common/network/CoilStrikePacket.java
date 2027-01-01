// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.network;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 0.1.11.461: a Tesla coil struck, for the players that track its chunk: so far nobody saw the discharge. Also sent without targets when a
 * coil starts, so that its client knows when the first strike is due.
 *
 * @param timer   ticks of the charge that have passed
 * @param firsts  bit i: target i was struck for the first time, which is the heavy strike
 * @param kills   bit i: target i died of it
 * @param targets the ids of what was struck, at most {@link #MOST}
 */
public record CoilStrikePacket(BlockPos pos, int timer, int firsts, int kills, int[] targets) implements CustomPacketPayload {
    /** So many bolts are told at most; a coil in a crowd strikes more. */
    public static final int MOST = 24;
    public static final Type<CoilStrikePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "coil_strike"));

    public static final StreamCodec<FriendlyByteBuf, CoilStrikePacket> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.pos);
        buf.writeByte(p.timer);
        buf.writeByte(p.targets.length);
        for (int id : p.targets) buf.writeVarInt(id);
        if (p.targets.length == 0) return;
        buf.writeVarInt(p.firsts);
        buf.writeVarInt(p.kills);
    }, buf -> {
        BlockPos pos = buf.readBlockPos();
        int timer = buf.readUnsignedByte(), n = buf.readUnsignedByte();
        if (n > MOST) throw new IllegalArgumentException("Bad coil target count " + n);
        int[] ids = new int[n];
        for (int i = 0; i < n; i++) ids[i] = buf.readVarInt();
        return new CoilStrikePacket(pos, timer, n == 0 ? 0 : buf.readVarInt(), n == 0 ? 0 : buf.readVarInt(), ids);
    });

    /** Set by the client when it starts. */
    public static java.util.function.Consumer<CoilStrikePacket> receiver = packet -> {};

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CoilStrikePacket packet, IPayloadContext context) { context.enqueueWork(() -> receiver.accept(packet)); }
}
