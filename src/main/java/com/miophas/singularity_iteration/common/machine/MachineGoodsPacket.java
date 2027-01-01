// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.util.PacketLimits;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import java.util.List;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.456: what the machines near the player have in their windows ({@link MachineVitals#work}, {@link MachineVitals#fluid}), server to client. */
public record MachineGoodsPacket(List<Goods> goods) implements CustomPacketPayload {
    public static final int MAX_ENTRIES = 4096;
    public static final Type<MachineGoodsPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "machine_goods"));

    /**
     * What one machine has in its window.
     *
     * @param ticks how long it takes for one piece; the piece is {@code done} (0..1) at the game time {@code at}
     * @param last  no other piece follows it
     * @param cells what lies in its cells, air where one is empty
     */
    public record Goods(long place, @Nullable Item piece, @Nullable Item product, @Nullable Fluid fluid, float ticks, float done, boolean last, List<Item> cells, long at) {
        /** A piece that takes less time is not followed: it would only flicker. */
        public static final int SLOW = 20;
        /** So much may the count of the client be wrong before it is told again. */
        private static final float DRIFT = 0.15f;
        /** The time for a piece that does not go on. */
        private static final float STANDS = 1 << 24;

        /** Whether the window shows goods now: the machine works, or it shows what it holds. Server and client both go by this. */
        public static boolean shown(MachineVitals now) { return now.status() == MachineStatus.RUNNING || now.level() >= 0; }

        @Nullable
        public static Goods of(BlockPos place, MachineVitals now, long time) {
            return now.piece() == null && now.product() == null && now.fluid() == null && now.cells().isEmpty() ? null
                : new Goods(place.asLong(), now.piece(), now.product(), now.fluid(), now.ticks(), now.done(), now.last(), now.cells(), time);
        }

        public boolean followed() { return piece != null && ticks >= SLOW; }

        /** How much of the piece is done at this time, 0..1. The next piece follows at once; the last one stays as it came out. */
        public float done(double time) {
            double x = done + (time - at) / Math.max(1, ticks);
            return (float) (last ? Math.min(1, x) : x - Math.floor(x));
        }

        /** Whether a client that was told {@code before} shows this as it is. */
        public boolean follows(@Nullable Goods before) {
            if (before == null || before.piece != piece || before.product != product || before.fluid != fluid || before.last != last || !before.cells.equals(cells)) return false;
            if (!before.followed()) return piece == null || ticks < SLOW * 3 / 2;   // at the limit it must not go to and fro
            if (!followed()) return false;
            float off = Math.abs(before.done(at) - done);
            return (last ? off : Math.min(off, 1 - off)) <= DRIFT;
        }

        /**
         * The same, with the time for a piece as it really was since {@code before} was told. The machine says what it takes by its settings; a
         * short supply, a warm machine or heat that nobody takes changes that, and a client that counts wrong would be told again and again.
         */
        public Goods measured(@Nullable Goods before) {
            if (before == null || before.piece != piece || before.product != product || !before.followed() || !followed() || at <= before.at) return this;
            double time = at - before.at, counted = time / before.ticks, off = done - (before.done + counted), really = counted + off - Math.rint(off);
            return new Goods(place, piece, product, fluid, really < 1e-4 ? STANDS : (float) Math.clamp(time / really, 1, STANDS), done, last, cells, at);
        }
    }

    public static final StreamCodec<FriendlyByteBuf, MachineGoodsPacket> CODEC = StreamCodec.of(
        (buf, p) -> {
            int count = PacketLimits.writeCount(buf, p.goods.size(), MAX_ENTRIES);
            for (Goods g : p.goods.subList(0, count)) {
                buf.writeLong(g.place);
                buf.writeVarInt(g.piece == null ? 0 : BuiltInRegistries.ITEM.getId(g.piece) + 1);
                buf.writeVarInt(g.product == null ? 0 : BuiltInRegistries.ITEM.getId(g.product) + 1);
                buf.writeVarInt(g.fluid == null ? 0 : BuiltInRegistries.FLUID.getId(g.fluid) + 1);
                buf.writeFloat(g.ticks);
                buf.writeBoolean(g.last);
                buf.writeByte(Math.round(g.done * 255));
                for (Item item : g.cells.subList(0, PacketLimits.writeCount(buf, g.cells.size(), MachineVitals.MAX_CELLS))) buf.writeVarInt(BuiltInRegistries.ITEM.getId(item));
            }
        },
        buf -> {
            int n = PacketLimits.readCount(buf, MAX_ENTRIES, "machine goods");
            List<Goods> goods = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                long place = buf.readLong();
                int piece = buf.readVarInt(), product = buf.readVarInt(), fluid = buf.readVarInt();
                float ticks = buf.readFloat();
                boolean last = buf.readBoolean();
                float done = buf.readUnsignedByte() / 255f;
                Item[] cells = new Item[PacketLimits.readCount(buf, MachineVitals.MAX_CELLS, "machine cells")];
                for (int c = 0; c < cells.length; c++) cells[c] = BuiltInRegistries.ITEM.byId(buf.readVarInt());
                goods.add(new Goods(place, piece <= 0 ? null : BuiltInRegistries.ITEM.byId(piece - 1), product <= 0 ? null : BuiltInRegistries.ITEM.byId(product - 1),
                    fluid <= 0 ? null : BuiltInRegistries.FLUID.byId(fluid - 1), Float.isFinite(ticks) ? ticks : 0, done, last, List.of(cells), 0));
            }
            return new MachineGoodsPacket(goods);
        });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Takes the packets on the client; null on a dedicated server. */
    public static volatile Consumer<MachineGoodsPacket> receiver;

    public static void handle(MachineGoodsPacket packet, IPayloadContext context) {
        Consumer<MachineGoodsPacket> to = receiver;
        if (to != null) context.enqueueWork(() -> to.accept(packet));
    }
}
