// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.network;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.menu.producer.ReplicatorElcMenu;
import com.miophas.singularity_iteration.common.processing.ReplicationQueue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 0.1.11.262: the open Replicator: its queue and its patterns to the client, and what the player does with them to the
 * server. The client names rows by their id and patterns by their place in a numbered list, never an item or a price.
 */
public final class ReplicatorPackets {
    private ReplicatorPackets() {}

    /** The most patterns that are sent: one crystal and six storages of 64. */
    public static final int MAX_PATTERNS = 385;

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path); }

    /** @param price of one, in buckets; 0 for none */
    public record Row(int id, ItemStack item, int total, int made, boolean builder, int issue, double price) {
        static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.of((buf, r) -> {
            buf.writeVarInt(r.id);
            ItemStack.STREAM_CODEC.encode(buf, r.item);
            buf.writeVarInt(r.total);
            buf.writeVarInt(r.made);
            buf.writeBoolean(r.builder);
            buf.writeByte(r.issue);
            buf.writeDouble(r.price);
        }, buf -> new Row(buf.readVarInt(), ItemStack.STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
            buf.readByte(), buf.readDouble()));

        public boolean endless() { return total == ReplicationQueue.ENDLESS; }
        public int left() { return endless() ? 0 : total - made; }

        boolean sameRow(Row o) {
            return id == o.id && total == o.total && builder == o.builder && issue == o.issue && price == o.price && ItemStack.matches(item, o.item);
        }
    }

    /** @param current the item of the current copy, empty for none; {@code row}: its row */
    public record Queue(int menu, ItemStack current, int row, List<Row> rows) implements CustomPacketPayload {
        public static final Type<Queue> TYPE = new Type<>(ReplicatorPackets.id("replicator_queue"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Queue> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Queue::menu, ItemStack.OPTIONAL_STREAM_CODEC, Queue::current, ByteBufCodecs.VAR_INT, Queue::row,
            Row.CODEC.apply(ByteBufCodecs.list(ReplicationQueue.SIZE)), Queue::rows, Queue::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        /** Whether only the numbers of made items may differ. */
        public boolean sameRows(Queue o) {
            if (o == null || row != o.row || rows.size() != o.rows.size() || !ItemStack.matches(current, o.current)) return false;
            for (int i = 0; i < rows.size(); i++) if (!rows.get(i).sameRow(o.rows.get(i))) return false;
            return true;
        }

        public boolean sameNumbers(Queue o) {
            for (int i = 0; i < rows.size(); i++) if (rows.get(i).made != o.rows.get(i).made) return false;
            return true;
        }

        public static void handle(Queue packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player().containerMenu instanceof ReplicatorElcMenu menu && menu.containerId == packet.menu) menu.showQueue(packet);
            });
        }
    }

    /** @param price in buckets, 0 for none; {@code eu}: of a copy */
    public record Pattern(ItemStack item, double price, long eu) {
        static final StreamCodec<RegistryFriendlyByteBuf, Pattern> CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Pattern::item, ByteBufCodecs.DOUBLE, Pattern::price, ByteBufCodecs.VAR_LONG, Pattern::eu, Pattern::new);
    }

    /** @param serial of this list; {@link Action#ADD} names it, so that a late click adds nothing else */
    public record Patterns(int menu, int serial, List<Pattern> patterns) implements CustomPacketPayload {
        public static final Type<Patterns> TYPE = new Type<>(ReplicatorPackets.id("replicator_patterns"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Patterns> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Patterns::menu, ByteBufCodecs.VAR_INT, Patterns::serial,
            Pattern.CODEC.apply(ByteBufCodecs.list(MAX_PATTERNS)), Patterns::patterns, Patterns::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public boolean samePatterns(List<Pattern> other) {
            if (patterns.size() != other.size()) return false;
            for (int i = 0; i < patterns.size(); i++) {
                Pattern a = patterns.get(i), b = other.get(i);
                if (a.price != b.price || a.eu != b.eu || !ItemStack.matches(a.item, b.item)) return false;
            }
            return true;
        }

        public static void handle(Patterns packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player().containerMenu instanceof ReplicatorElcMenu menu && menu.containerId == packet.menu) menu.showPatterns(packet);
            });
        }
    }

    /** What the player does, client to server. */
    public record Action(int menu, int action, int serial, int target, int value) implements CustomPacketPayload {
        /**
         * PAUSE: value 1 pauses, 0 goes on. ADD: the pattern {@code target} of the list {@code serial}, {@code value} times
         * (0: endless). REMOVE: the row {@code target}. MOVE: that row by {@code value} (-1 up, 1 down). WATCH: value 1 asks
         * for the patterns and for their changes, 0 ends it.
         */
        public static final int PAUSE = 0, ADD = 1, REMOVE = 2, MOVE = 3, WATCH = 4;
        public static final Type<Action> TYPE = new Type<>(ReplicatorPackets.id("replicator_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Action::menu, ByteBufCodecs.VAR_INT, Action::action, ByteBufCodecs.VAR_INT, Action::serial,
            ByteBufCodecs.VAR_INT, Action::target, ByteBufCodecs.VAR_INT, Action::value, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public static void handle(Action packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof ReplicatorElcMenu menu
                    && menu.containerId == packet.menu) menu.act(player, packet);
            });
        }
    }

    /** The rows of a queue for the client; {@code price}: of an item, in buckets. */
    public static List<Row> rows(ReplicationQueue queue, java.util.function.ToDoubleFunction<ItemStack> price) {
        List<Row> rows = new ArrayList<>();
        for (var row : queue.rows()) {
            ItemStack item = row.item();
            rows.add(new Row(row.id(), item, row.total(), row.made(), row.builder(), row.issue(), price.applyAsDouble(item)));
        }
        return List.copyOf(rows);
    }
}
