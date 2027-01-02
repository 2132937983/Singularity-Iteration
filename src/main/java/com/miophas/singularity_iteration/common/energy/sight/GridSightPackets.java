// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy.sight;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import com.miophas.singularity_iteration.core.api.energy.grid.GridReading;
import com.miophas.singularity_iteration.core.runtime.energy.GridSurvey;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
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
 * 0.1.11.478: the grid view. Client to server: {@link Look}, twice a second while it is open. Server to client: {@link View}.
 * Trust: a {@code Look} carries nothing but whether the client starts anew; whether he may look, from where and how far is the
 * server's own ({@link GridSight}). It takes tokens of {@link PacketRateLimit#GRID_VIEW}.
 */
public final class GridSightPackets {
    private GridSightPackets() { }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Look.TYPE, Look.CODEC, GridSightPackets::look);
        registrar.playToClient(View.TYPE, View.CODEC, GridSightPackets::view);
    }

    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, name); }

    public record Look(boolean fresh) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(id("grid_look"));
        public static final StreamCodec<FriendlyByteBuf, Look> CODEC = StreamCodec.of((b, p) -> b.writeBoolean(p.fresh), b -> new Look(b.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Null: as before. */
    public record View(@Nullable GridView.Frame frame) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(id("grid_view"));
        public static final StreamCodec<FriendlyByteBuf, View> CODEC = StreamCodec.of((b, p) -> write(b, p.frame), b -> new View(read(b)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // ------------------------------------------------------------------ the picture, its places counted from the first one
    static void write(FriendlyByteBuf b, @Nullable GridView.Frame f) {
        b.writeBoolean(f != null);
        if (f == null) return;
        BlockPos from = !f.strokes().isEmpty() ? new BlockPos(f.strokes().getFirst().x(), f.strokes().getFirst().y(), f.strokes().getFirst().z())
            : !f.blocks().isEmpty() ? f.blocks().getFirst().at() : BlockPos.ZERO;
        b.writeBlockPos(from);
        b.writeBoolean(f.cut());
        b.writeVarInt(f.strokes().size());
        for (Stroke s : f.strokes()) {
            place(b, from, s.x(), s.y(), s.z());
            b.writeByte(s.axis() << 5 | s.length());
            b.writeVarInt(s.line());
            b.writeFloat(s.flow());
        }
        b.writeVarInt(f.joints().size());
        for (GridView.Joint j : f.joints()) {
            place(b, from, j.cable().getX(), j.cable().getY(), j.cable().getZ());
            b.writeByte(j.side().ordinal());
            b.writeVarInt(j.line());
            b.writeFloat(j.flow());
        }
        b.writeVarInt(f.lines().size());
        for (GridView.Line l : f.lines()) {
            GridReading r = l.state();
            b.writeFloat((float) r.arrived()).writeFloat((float) r.lost()).writeDouble(r.packet()).writeDouble(r.packetLimit());
            b.writeVarInt(r.cables()).writeVarInt(r.sources()).writeVarInt(r.loads()).writeVarInt(r.stores());
            b.writeFloat((float) r.stored()).writeDouble(r.capacity()).writeFloat((float) r.unmet());
            b.writeBoolean(l.hazard() != null);
            if (l.hazard() == null) continue;
            b.writeBlockPos(l.hazard().source()).writeDouble(l.hazard().packet()).writeDouble(l.hazard().limit()).writeBoolean(l.hazard().victim() != null);
            if (l.hazard().victim() != null) b.writeBlockPos(l.hazard().victim());
        }
        b.writeVarInt(f.blocks().size());
        for (GridView.Block m : f.blocks()) {
            place(b, from, m.at().getX(), m.at().getY(), m.at().getZ());
            b.writeByte(m.kind().ordinal() << 1 | (m.full() ? 1 : 0));
            b.writeFloat(m.in()).writeFloat(m.out()).writeDouble(m.most());
            b.writeByte(m.fill()).writeByte(m.inputs()).writeByte(m.outputs());
        }
    }

    static @Nullable GridView.Frame read(FriendlyByteBuf b) {
        if (!b.readBoolean()) return null;
        BlockPos from = b.readBlockPos();
        boolean cut = b.readBoolean();
        int n = count(b, 3 * GridView.CABLES);
        List<Stroke> strokes = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            BlockPos at = place(b, from);
            int way = b.readUnsignedByte();
            strokes.add(new Stroke(at.getX(), at.getY(), at.getZ(), Math.min(2, way >> 5), way & 31, b.readVarInt(), b.readFloat()));
        }
        n = count(b, 6 * GridView.CABLES);
        List<GridView.Joint> joints = new ArrayList<>(n);
        for (int i = 0; i < n; i++) joints.add(new GridView.Joint(place(b, from), Direction.from3DDataValue(b.readUnsignedByte()), b.readVarInt(), b.readFloat()));
        n = count(b, GridView.CABLES);
        List<GridView.Line> lines = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double arrived = b.readFloat(), lost = b.readFloat(), packet = b.readDouble(), limit = b.readDouble();
            int cables = b.readVarInt(), sources = b.readVarInt(), loads = b.readVarInt(), stores = b.readVarInt();
            var state = new GridReading(arrived, lost, packet, limit, cables, sources, loads, stores, b.readFloat(), b.readDouble(), b.readFloat());
            GridSurvey.Hazard hazard = b.readBoolean() ? new GridSurvey.Hazard(b.readBlockPos(), b.readDouble(), b.readDouble(), b.readBoolean() ? b.readBlockPos() : null) : null;
            lines.add(new GridView.Line(state, hazard));
        }
        n = count(b, GridView.BLOCKS);
        List<GridView.Block> blocks = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            BlockPos at = place(b, from);
            int kind = b.readUnsignedByte();
            blocks.add(new GridView.Block(at, GridView.Kind.values()[Math.min(GridView.Kind.values().length - 1, kind >> 1)], b.readFloat(), b.readFloat(), b.readDouble(),
                b.readByte(), b.readUnsignedByte(), b.readUnsignedByte(), (kind & 1) != 0));
        }
        return new GridView.Frame(strokes, joints, lines, blocks, cut);
    }

    private static void place(FriendlyByteBuf b, BlockPos from, int x, int y, int z) { b.writeByte(x - from.getX()).writeByte(y - from.getY()).writeByte(z - from.getZ()); }
    private static BlockPos place(FriendlyByteBuf b, BlockPos from) { return from.offset(b.readByte(), b.readByte(), b.readByte()); }
    private static int count(FriendlyByteBuf b, int most) {
        int n = b.readVarInt();
        if (n < 0 || n > most) throw new IllegalArgumentException("a grid view with " + n + " parts");
        return n;
    }

    private static void look(Look packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !PacketRateLimit.allow(player, PacketRateLimit.GRID_VIEW)) return;
            GridView.Frame frame = GridSight.look(player, packet.fresh);
            try {
                if (player.connection != null && player.connection.hasChannel(View.TYPE)) PacketDistributor.sendToPlayer(player, new View(frame));
            } catch (RuntimeException ignored) { }      // a player without a client
        });
    }

    // ------------------------------------------------------------------ client
    @Nullable private static GridView.Frame latest;
    private static long told;

    private static void view(View packet, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        context.enqueueWork(() -> {
            told = System.currentTimeMillis();
            if (packet.frame != null) latest = packet.frame;
        });
    }

    /** Client: the newest answer; null: none yet, or the server has been silent for so long that it says nothing about now. */
    public static @Nullable GridView.Frame latest() { return System.currentTimeMillis() - told > 3000 ? null : latest; }

    /** Client: the view is closed, or the world is gone. */
    public static void forget() { latest = null; told = 0; }
}
