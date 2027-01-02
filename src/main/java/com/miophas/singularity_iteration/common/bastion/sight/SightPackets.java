// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.sight;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.470 (BASTION): the lattice view. Client to server: {@link Look} twice a second while it is open, and {@link Act} for a click on a mark. Server to client: {@link View}, what of the
 * player's own things is near. Trust: a {@code Look} carries nothing but whether the client starts anew; an {@code Act} names a thing, and {@link SightService} finds it again and checks the
 * owner, the distance and the rules of the service behind it. Both take tokens of {@link PacketRateLimit#LATTICE}.
 */
public final class SightPackets {
    private SightPackets() { }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Look.TYPE, Look.CODEC, SightPackets::look);
        registrar.playToServer(Act.TYPE, Act.CODEC, SightPackets::act);
        registrar.playToClient(View.TYPE, View.CODEC, SightPackets::view);
    }

    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, name); }

    public record Look(boolean fresh) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(id("lattice_look"));
        public static final StreamCodec<FriendlyByteBuf, Look> CODEC = StreamCodec.of((b, p) -> b.writeBoolean(p.fresh), b -> new Look(b.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** at: for a suit the Armory it belongs to, else the block of the thing. */
    public record Act(Mark.Kind kind, BlockPos at, int index, boolean second) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(id("lattice_act"));
        public static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of((b, p) -> {
            b.writeByte(p.kind.ordinal());
            b.writeBlockPos(p.at);
            b.writeVarInt(p.index);
            b.writeBoolean(p.second);
        }, b -> new Act(Mark.kind(b.readUnsignedByte()), b.readBlockPos(), b.readVarInt(), b.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** same: as before; the list is empty then. */
    public record View(boolean same, List<Mark> marks) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(id("lattice_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, View::same, Mark.CODEC.apply(ByteBufCodecs.list(SightService.MOST)), View::marks, View::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static void look(Look packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !PacketRateLimit.allow(player, PacketRateLimit.LATTICE)) return;
            List<Mark> marks = SightService.look(player, packet.fresh);
            try {
                if (player.connection != null && player.connection.hasChannel(View.TYPE)) PacketDistributor.sendToPlayer(player, new View(marks == null, marks == null ? List.of() : marks));
            } catch (RuntimeException ignored) { }      // a player without a client
        });
    }

    private static void act(Act packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && PacketRateLimit.allow(player, PacketRateLimit.LATTICE)) SightService.act(player, packet.kind, packet.at, packet.index, packet.second);
        });
    }

    // ------------------------------------------------------------------ client
    @Nullable private static List<Mark> latest;
    private static long told;

    private static void view(View packet, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.enqueueWork(() -> {
            told = System.currentTimeMillis();
            if (!packet.same) latest = packet.marks;
        });
    }

    /** Client: the newest answer; null: none yet, or the server has been silent for so long that it says nothing about now. */
    @Nullable
    public static List<Mark> latest() { return System.currentTimeMillis() - told > 3000 ? null : latest; }

    /** Client: the view is closed, or the world is gone. */
    public static void forget() { latest = null; told = 0; }
}
