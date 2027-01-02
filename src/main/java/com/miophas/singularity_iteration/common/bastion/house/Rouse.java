// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.house;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.view.Muster;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 0.1.11.489 (BASTION IV): server to client, once for an order: a base gets ready ({@link Muster} has the rules). table: its Armory; from: where the order came from; racks: those of it that open. */
public record Rouse(BlockPos table, Vec3 from, int ticks, boolean fast, List<BlockPos> racks) implements CustomPacketPayload {
    public static final Type<Rouse> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "base_rouse"));
    public static final StreamCodec<FriendlyByteBuf, Rouse> CODEC = StreamCodec.of((b, p) -> {
        b.writeBlockPos(p.table);
        b.writeDouble(p.from.x);
        b.writeDouble(p.from.y);
        b.writeDouble(p.from.z);
        b.writeVarInt(p.ticks);
        b.writeBoolean(p.fast);
        b.writeVarInt(p.racks.size());
        for (BlockPos r : p.racks) b.writeBlockPos(r);
    }, b -> {
        BlockPos table = b.readBlockPos();
        Vec3 from = new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
        int ticks = b.readVarInt();
        boolean fast = b.readBoolean();
        int n = Math.min(Muster.MOST, b.readVarInt());
        List<BlockPos> racks = new ArrayList<>();
        for (int i = 0; i < n; i++) racks.add(b.readBlockPos());
        return new Rouse(table, from, ticks, fast, racks);
    });

    /** Who is further away than this sees nothing of it. */
    private static final double SEEN = 80;
    /** Client: the calls that go on. */
    public static final Muster HEARD = new Muster();

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    void send(ServerLevel level) {
        for (ServerPlayer p : level.players())
            if (p.connection != null && p.connection.hasChannel(TYPE) && p.distanceToSqr(Vec3.atCenterOf(table)) < SEEN * SEEN) PacketDistributor.sendToPlayer(p, this);
    }

    public static void take(Rouse r, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.enqueueWork(() -> {
            HashSet<Long> racks = new HashSet<>();
            for (BlockPos p : r.racks) racks.add(p.asLong());
            HEARD.hear(new Muster.Call(r.table.asLong(), r.from.x, r.from.y, r.from.z, context.player().level().getGameTime(), Math.min(1200, r.ticks), r.fast, racks));
        });
    }
}
