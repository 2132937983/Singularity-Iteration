// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.sight;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.470 (BASTION): one thing of a player that the lattice view shows. The server writes it, words included, and only for what is his: a client cannot show what it was not told.
 *
 * @param at    the block where the thing is
 * @param index which of several at this place: the suit of an armory, the place in a wall; for a Wingman the number of the entity
 * @param home  the block it belongs to (a line goes there), or null
 * @param state one or two words: how it is
 * @param stop  something keeps it from working
 * @param charge 0..1, or -1: it has none
 * @param busy  energy or work goes to it now
 * @param acts  a click does something
 * @param does  what a click does, or why it does nothing; empty: a click is not for it
 * @param second what a click does with the sneak key; empty: the same
 */
public record Mark(Kind kind, BlockPos at, int index, @Nullable BlockPos home, Component name, Component state, boolean stop, List<Component> rows, float charge, boolean busy, boolean acts, Component does, Component second) {
    public enum Kind { ARMORY, SUIT, OUTFIT, GEAR, GATE, WINGMAN }

    /** More rows than this nobody reads in passing. */
    private static final int ROWS = 5;
    private static final StreamCodec<RegistryFriendlyByteBuf, Component> TEXT = ComponentSerialization.TRUSTED_STREAM_CODEC;
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> TEXTS = TEXT.apply(ByteBufCodecs.list(ROWS));
    private static final StreamCodec<ByteBuf, Optional<BlockPos>> PLACE = ByteBufCodecs.optional(BlockPos.STREAM_CODEC);

    public static final StreamCodec<RegistryFriendlyByteBuf, Mark> CODEC = StreamCodec.of((b, m) -> {
        b.writeByte(m.kind.ordinal() | (m.stop ? 16 : 0) | (m.busy ? 32 : 0) | (m.acts ? 64 : 0));
        b.writeBlockPos(m.at);
        b.writeVarInt(m.index);
        PLACE.encode(b, Optional.ofNullable(m.home));
        TEXT.encode(b, m.name);
        TEXT.encode(b, m.state);
        TEXTS.encode(b, m.rows);
        b.writeByte(m.charge < 0 ? -1 : Math.round(m.charge * 100));
        TEXT.encode(b, m.does);
        TEXT.encode(b, m.second);
    }, b -> {
        int f = b.readUnsignedByte();
        BlockPos at = b.readBlockPos();
        int index = b.readVarInt();
        BlockPos home = PLACE.decode(b).orElse(null);
        Component name = TEXT.decode(b), state = TEXT.decode(b);
        List<Component> rows = TEXTS.decode(b);
        byte charge = b.readByte();
        return new Mark(kind(f & 15), at, index, home, name, state, (f & 16) != 0, rows, charge < 0 ? -1 : charge / 100F, (f & 32) != 0, (f & 64) != 0, TEXT.decode(b), TEXT.decode(b));
    });

    public Mark {
        rows = rows.size() > ROWS ? List.copyOf(rows.subList(0, ROWS)) : List.copyOf(rows);
        charge = charge < 0 ? -1 : Math.round(Math.min(1, charge) * 100) / 100F;      // what is sent is what is compared: a hundredth more or less is no news
    }

    public boolean hasSecond() { return !second.getString().isEmpty(); }

    static Kind kind(int i) { return Kind.values()[Math.floorMod(i, Kind.values().length)]; }

    /** The same thing, whatever has become of it. */
    public boolean is(@Nullable Mark m) { return m != null && m.kind == kind && m.index == index && m.at.equals(at); }

    /** Words beside each other; null: left out. */
    public static Component line(Object... parts) {
        var out = Component.empty();
        for (Object p : parts) {
            if (p == null) continue;
            if (!out.getSiblings().isEmpty()) out.append(" · ");
            out.append(p instanceof Component c ? c : Component.literal(p.toString()));
        }
        return out;
    }
}
