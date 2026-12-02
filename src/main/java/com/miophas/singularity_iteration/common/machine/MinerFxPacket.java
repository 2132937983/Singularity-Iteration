// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_advanced_miner_elc;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 0.1.11.256, server to client, for the effects of an advanced miner only: the layer it is at, and some of the blocks it
 * found and mined in this tick. At most one packet a tick, with at most {@link #MAX_MINED} + {@link #MAX_FOUND} blocks.
 *
 * @param layer how many layers below the machine
 */
public record MinerFxPacket(BlockPos machine, int layer, boolean scanning, boolean fresh, List<Entry> entries) implements CustomPacketPayload {
    public static final int MAX_MINED = 8, MAX_FOUND = 64;
    /** Of an entry: mined (else found); an ore; stays in the ground by the settings; cannot be mined. */
    public static final int MINED = 1, ORE = 2, LEFT = 4, BLOCKED = 8;
    /** Blocks from the machine within which players get it. */
    public static final int DISTANCE = 160;

    /** A block, from the machine, with its state by number. */
    public record Entry(int x, int y, int z, int state, int flags) {}

    public static final Type<MinerFxPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "miner_fx"));

    public static final StreamCodec<FriendlyByteBuf, MinerFxPacket> CODEC = StreamCodec.of(
        (buf, p) -> {
            buf.writeBlockPos(p.machine);
            buf.writeVarInt(Math.max(0, p.layer));
            buf.writeByte((p.scanning ? 1 : 0) | (p.fresh ? 2 : 0));
            int n = Math.min(MAX_MINED + MAX_FOUND, p.entries.size());
            buf.writeByte(n);
            for (int i = 0; i < n; i++) {
                Entry e = p.entries.get(i);
                buf.writeByte(e.x);
                buf.writeVarInt(Math.max(0, -e.y));
                buf.writeByte(e.z);
                buf.writeByte(e.flags);
                buf.writeVarInt(e.state);
            }
        },
        buf -> {
            BlockPos machine = buf.readBlockPos();
            int layer = buf.readVarInt(), what = buf.readByte(), n = Math.min(MAX_MINED + MAX_FOUND, buf.readUnsignedByte());
            List<Entry> entries = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                int x = buf.readByte(), y = -buf.readVarInt(), z = buf.readByte(), flags = buf.readByte();
                entries.add(new Entry(x, y, z, buf.readVarInt(), flags));
            }
            return new MinerFxPacket(machine, layer, (what & 1) != 0, (what & 2) != 0, entries);
        });

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MinerFxPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Level level = context.player().level();
            if (level.isClientSide && level.isLoaded(packet.machine) && level.getBlockEntity(packet.machine) instanceof mio_icif_advanced_miner_elc miner)
                miner.core().see(level.getGameTime() / 20.0, packet.layer, packet.scanning, packet.fresh, packet.entries);
        });
    }

    /** Server: gathers what happens in a tick. With nobody near it costs nothing. */
    public static final class Log {
        private final BlockPos machine;
        private final List<Entry> mined = new ArrayList<>(), found = new ArrayList<>();
        private boolean watched, fresh;
        private int seen, scannedLayer = -1;
        private long watchedAt = -100;

        public Log(BlockPos machine) { this.machine = machine; }

        /** At the beginning of a tick; looks for players twice a second. */
        public void begin(ServerLevel level) {
            long now = level.getGameTime();
            if (now >= watchedAt && now - watchedAt < 10) return;
            watchedAt = now;
            watched = false;
            for (var player : level.players()) if (sees(player)) { watched = true; break; }
            if (!watched) clear();
        }

        /** Near enough, and its connection takes the packet (that of a fake player may not: sending it anyway is a crash). */
        private boolean sees(ServerPlayer player) {
            // 0.1.11.296: and the player has the machine's chunk loaded (else its client dropped every packet)
            return player.distanceToSqr(machine.getX() + 0.5, machine.getY() + 0.5, machine.getZ() + 0.5) < DISTANCE * DISTANCE
                && player.getChunkTrackingView().contains(machine.getX() >> 4, machine.getZ() >> 4)
                && player.connection != null && player.connection.hasChannel(TYPE);
        }

        public boolean watched() { return watched; }

        private Entry entry(int x, int y, int z, BlockState state, int flags) {
            return new Entry(x - machine.getX(), y - machine.getY(), z - machine.getZ(), Block.getId(state), flags);
        }

        public void mined(BlockPos pos, BlockState state, boolean ore) {
            if (watched && mined.size() < 64) mined.add(entry(pos.getX(), pos.getY(), pos.getZ(), state, MINED | (ore ? ORE : 0)));
        }

        /** An ore; with more than {@link #MAX_FOUND} in a tick some of them, from the whole layer. */
        public void found(int x, int y, int z, BlockState state, int flags) {
            if (!watched) return;
            int place = seen++;
            if (place >= MAX_FOUND) {
                place = (int) (MinerCore.hash(seen, x * 31L + z) * seen);
                if (place >= MAX_FOUND) return;
                found.set(place, entry(x, y, z, state, flags | ORE));
            } else found.add(entry(x, y, z, state, flags | ORE));
        }

        /** This layer, from the machine, was scanned. */
        public void scanned(int layer, boolean first) { scannedLayer = layer; fresh |= first; }

        /** At the end of a tick: what is to be sent, or null. {@code blocked} tells whether an ore that is to be mined cannot be. */
        public @org.jetbrains.annotations.Nullable MinerFxPacket take(int layer, java.util.function.Predicate<BlockPos> blocked) {
            if (!watched || mined.isEmpty() && found.isEmpty() && scannedLayer < 0) { clear(); return null; }
            List<Entry> all = new ArrayList<>();
            int n = Math.min(MAX_MINED, mined.size());
            for (int i = 0; i < n; i++) all.add(mined.get(i * mined.size() / n));
            for (Entry e : found) {
                boolean no = (e.flags & (LEFT | BLOCKED)) == 0 && blocked.test(machine.offset(e.x, e.y, e.z));
                all.add(no ? new Entry(e.x, e.y, e.z, e.state, e.flags | BLOCKED) : e);
            }
            var packet = new MinerFxPacket(machine, Math.max(1, scannedLayer >= 0 ? scannedLayer : layer), scannedLayer >= 0, fresh, all);
            clear();
            return packet;
        }

        public void send(ServerLevel level, int layer, java.util.function.Predicate<BlockPos> blocked) {
            MinerFxPacket packet = take(layer, blocked);
            if (packet != null) for (ServerPlayer player : level.players()) if (sees(player)) PacketDistributor.sendToPlayer(player, packet);
        }

        private void clear() {
            mined.clear();
            found.clear();
            seen = 0;
            scannedLayer = -1;
            fresh = false;
        }
    }
}
