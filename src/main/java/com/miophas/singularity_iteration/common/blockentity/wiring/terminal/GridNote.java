// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.wiring.terminal;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * 0.1.11.474: one thing that the energy terminal says about its network beside the verdict: a limit that is reached, a packet
 * that would burn something, or what would help. Every number in it was measured; {@link GridAnalysis} makes them.
 *
 * @param at the block it is about, or {@link BlockPos#ZERO}
 * @param block the id of a block: what is at the limit, or what to build; empty for none
 * @param count how many of them
 * @param value see {@link Kind}
 * @param limit see {@link Kind}
 */
public record GridNote(Kind kind, BlockPos at, String block, int count, double value, double limit) {
    public enum Kind {
        /** A packet of {@code value} EU would melt a cable that bears {@code limit}; at: the source. */
        LOUD_CABLE(Group.RISK),
        /** A packet of {@code value} EU would destroy the machine {@code at} that bears {@code limit}. */
        LOUD_MACHINE(Group.RISK),
        /** The power is on the output side of this transformer, and its input side lacks it. */
        TURNED(Group.LIMIT),
        /** A transformer passes {@code value} EU/t of at most {@code limit}. */
        TRANSFORMER_FULL(Group.LIMIT),
        /** A storage block sends {@code value} EU/t of at most {@code limit}. */
        STORAGE_RATE(Group.LIMIT),
        /** A breaker carries {@code value} EU/t and opens above {@code limit}. */
        BREAKER_NEAR(Group.LIMIT),

        /** {@code value} EU/t are missing: {@code count} more of {@code block}, which gives {@code limit} EU/t each here. */
        ADD_GENERATORS(Group.ADVICE),
        /** {@code count} more transformers beside the full one. */
        ADD_TRANSFORMERS(Group.ADVICE),
        /** {@code count} more storage blocks: together they send more. */
        ADD_STORES(Group.ADVICE),
        /** The storage pays for {@code value} EU/t that no generator makes; it lasts {@code limit} seconds. */
        LIVES_ON_STORAGE(Group.ADVICE),
        /** In the last hours the storage had to give {@code value} EU in one go; it holds {@code limit}. */
        STORE_MORE(Group.ADVICE),
        /** The cables take {@code value} EU/t, the share {@code limit} of what is sent. */
        LESS_LOSS(Group.ADVICE),
        /** {@code value} EU/t are to spare: enough for {@code count} more of {@code block} at {@code limit} EU/t each. */
        ROOM(Group.ADVICE);

        public final Group group;
        Kind(Group group) { this.group = group; }
    }

    public enum Group { RISK, LIMIT, ADVICE }

    void write(FriendlyByteBuf buf) {
        buf.writeByte(kind.ordinal()); buf.writeBlockPos(at); buf.writeUtf(block, 160); buf.writeVarInt(count); buf.writeDouble(value); buf.writeDouble(limit);
    }

    static GridNote read(FriendlyByteBuf buf) {
        var kinds = Kind.values();
        return new GridNote(kinds[Math.min(kinds.length - 1, buf.readUnsignedByte())], buf.readBlockPos(), buf.readUtf(160), buf.readVarInt(), buf.readDouble(), buf.readDouble());
    }
}
