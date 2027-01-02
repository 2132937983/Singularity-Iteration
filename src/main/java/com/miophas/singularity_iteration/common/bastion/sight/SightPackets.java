// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.sight;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.energy.sight.GridFrames;
import com.miophas.singularity_iteration.common.lattice.LatticeReading;
import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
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
 * 0.1.11.470 (BASTION): the lattice view. Client to server: {@link Look} twice a second while it is open, and at once when the player looks at another block; {@link Act} for a click on one
 * of his things, {@link Do} for something that a block offered. Server to client: {@link View}: what of his own things is near, what the block he looks at says, and the grid round him when
 * he asked for it. 0.1.11.482: one question and one answer for all three; before, the grid had its own.
 *
 * <p>Trust: a {@code Look} names a block and no more; whether he may read it, and how far the rest goes, is the server's own ({@link SightService}). An {@code Act} or a {@code Do} names a
 * thing, and the server finds it again and checks the owner, the distance and the rules of the service behind it.
 */
public final class SightPackets {
    private SightPackets() { }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Look.TYPE, Look.CODEC, SightPackets::look);
        registrar.playToServer(Act.TYPE, Act.CODEC, SightPackets::act);
        registrar.playToServer(Do.TYPE, Do.CODEC, SightPackets::run);
        registrar.playToClient(View.TYPE, View.CODEC, SightPackets::view);
    }

    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, name); }

    /**
     * fresh: the client knows nothing yet; quick: only the block, the rest comes with the next question; grid: he wants the cables too; deep: he keeps looking; at: the block he looks at,
     * or null.
     */
    public record Look(boolean fresh, boolean quick, boolean grid, boolean deep, @Nullable BlockPos at) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(id("lattice_look"));
        public static final StreamCodec<FriendlyByteBuf, Look> CODEC = StreamCodec.of((b, p) -> {
            b.writeByte((p.fresh ? 1 : 0) | (p.quick ? 2 : 0) | (p.grid ? 4 : 0) | (p.deep ? 8 : 0) | (p.at != null ? 16 : 0));
            if (p.at != null) b.writeBlockPos(p.at);
        }, b -> {
            int f = b.readUnsignedByte();
            return new Look((f & 1) != 0, (f & 2) != 0, (f & 4) != 0, (f & 8) != 0, (f & 16) != 0 ? b.readBlockPos() : null);
        });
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

    /** 0.1.11.482: what: the name of an action that the block at this place offered. */
    public record Do(BlockPos at, String what) implements CustomPacketPayload {
        public static final Type<Do> TYPE = new Type<>(id("lattice_do"));
        public static final StreamCodec<FriendlyByteBuf, Do> CODEC = StreamCodec.of((b, p) -> { b.writeBlockPos(p.at); b.writeUtf(p.what, 64); }, b -> new Do(b.readBlockPos(), b.readUtf(64)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** One part of an answer. NONE: not asked, or nothing to say; SAME: as in the answer before; NEW: it follows. */
    enum Part { NONE, SAME, NEW }

    /** marks, reading, grid: null unless their part is NEW. */
    public record View(Part mine, @Nullable List<Mark> marks, Part block, @Nullable LatticeReading reading, Part cables, GridView.@Nullable Frame grid) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(id("lattice_view"));
        private static final StreamCodec<RegistryFriendlyByteBuf, List<Mark>> MARKS = Mark.CODEC.apply(ByteBufCodecs.list(SightService.MOST));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of((b, p) -> {
            b.writeByte(p.mine.ordinal() | p.block.ordinal() << 2 | p.cables.ordinal() << 4);
            if (p.mine == Part.NEW) MARKS.encode(b, p.marks);
            if (p.block == Part.NEW) LatticeReading.CODEC.encode(b, p.reading);
            if (p.cables == Part.NEW) GridFrames.write(b, p.grid);
        }, b -> {
            int f = b.readUnsignedByte();
            Part mine = part(f), block = part(f >> 2), cables = part(f >> 4);
            return new View(mine, mine == Part.NEW ? MARKS.decode(b) : null, block, block == Part.NEW ? LatticeReading.CODEC.decode(b) : null, cables, cables == Part.NEW ? GridFrames.read(b) : null);
        });
        private static Part part(int i) { return Part.values()[Math.min(2, i & 3)]; }
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static void look(Look packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !PacketRateLimit.allow(player, PacketRateLimit.LATTICE)) return;
            View answer = SightService.look(player, packet);
            try {
                if (player.connection != null && player.connection.hasChannel(View.TYPE)) PacketDistributor.sendToPlayer(player, answer);
            } catch (RuntimeException ignored) { }      // a player without a client
        });
    }

    private static void act(Act packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && PacketRateLimit.allow(player, PacketRateLimit.LATTICE_ACT)) SightService.act(player, packet.kind, packet.at, packet.index, packet.second);
        });
    }

    private static void run(Do packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && PacketRateLimit.allow(player, PacketRateLimit.LATTICE_ACT)) SightService.run(player, packet.at, packet.what);
        });
    }

    // ------------------------------------------------------------------ client
    /** After this time without an answer what he sees says nothing about now. */
    public static final long STALE = 3000;
    @Nullable private static List<Mark> marks;
    @Nullable private static LatticeReading reading;
    private static GridView.@Nullable Frame grid;
    private static long told;

    private static void view(View packet, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.enqueueWork(() -> take(packet));
    }

    static void take(View packet) {
        told = System.currentTimeMillis();
        if (packet.mine == Part.NEW) marks = packet.marks;
        if (packet.block != Part.SAME) reading = packet.reading;
        if (packet.cables == Part.NEW) grid = packet.grid;
    }

    /** Client: the server has been silent for too long. False before its first answer. */
    public static boolean lost() { return told != 0 && System.currentTimeMillis() - told > STALE; }
    private static boolean fresh() { return told != 0 && !lost(); }

    /** Client: his own things; null: no answer yet, or none that says anything about now. */
    @Nullable
    public static List<Mark> latest() { return fresh() ? marks : null; }

    /** Client: what the block at this place said; null: nothing yet, or nothing for now. */
    @Nullable
    public static LatticeReading reading(@Nullable BlockPos at) { return at != null && fresh() && reading != null && reading.at().equals(at) ? reading : null; }

    /** Client: the grid round him; null: not asked, or nothing for now. */
    public static GridView.@Nullable Frame grid() { return fresh() ? grid : null; }

    /** Client: the view is closed, or the world is gone. */
    public static void forget() { marks = null; reading = null; grid = null; told = 0; }
}
