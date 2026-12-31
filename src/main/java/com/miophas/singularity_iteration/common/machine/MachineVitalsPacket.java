// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.util.PacketLimits;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 0.1.11.448: {@link com.miophas.singularity_iteration.core.api.machine.MachineVitals} of machines near the player, server to client. */
public record MachineVitalsPacket(long[] positions, int[] vitals) implements CustomPacketPayload {
    public static final int MAX_ENTRIES = 4096;
    public static final Type<MachineVitalsPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "machine_vitals"));
    public static final StreamCodec<FriendlyByteBuf, MachineVitalsPacket> CODEC = StreamCodec.of(
        (buf, p) -> {
            int count = PacketLimits.writeCount(buf, Math.min(p.positions.length, p.vitals.length), MAX_ENTRIES);
            for (int i = 0; i < count; i++) { buf.writeLong(p.positions[i]); buf.writeVarInt(p.vitals[i]); }
        },
        buf -> {
            int n = PacketLimits.readCount(buf, MAX_ENTRIES, "machine vitals");
            long[] positions = new long[n];
            int[] vitals = new int[n];
            for (int i = 0; i < n; i++) { positions[i] = buf.readLong(); vitals[i] = buf.readVarInt(); }
            return new MachineVitalsPacket(positions, vitals);
        });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Takes the packets on the client; null on a dedicated server. */
    public static volatile Consumer<MachineVitalsPacket> receiver;

    public static void handle(MachineVitalsPacket packet, IPayloadContext context) {
        Consumer<MachineVitalsPacket> to = receiver;
        if (to != null) context.enqueueWork(() -> to.accept(packet));
    }
}
