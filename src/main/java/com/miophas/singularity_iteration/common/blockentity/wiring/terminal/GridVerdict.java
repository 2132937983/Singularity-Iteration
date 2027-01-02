// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.wiring.terminal;

import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis.Reason;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis.Severity;
import java.util.EnumMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.455 (PROJECT DYNAMO): what a network is short of, in one sentence, worked out from a snapshot alone: how much its
 * machines miss, whether the generators could send more, and how long the storage lasts. It needs no world and no window.
 *
 * @param amount  EU a tick: what is missing, what the storage gives or takes, or what the generators have to spare
 * @param seconds until the storage is empty or full; negative when that is not the question
 * @param devices the machines that lack power
 * @param reason  the reason most of them give, or null
 * @param at      where the reason points (an open breaker, a thin cable), or null
 */
public record GridVerdict(Kind kind, double amount, double seconds, int devices, @Nullable Reason reason, @Nullable BlockPos at) {
    public enum Kind {
        /** No device on it. */
        NOTHING,
        /** Something on the way is broken or open. */
        FAULT,
        /** The machines lack power while the generators could send more: what is between them is the limit. */
        HELD,
        /** The machines lack power and every generator gives what it can. */
        SHORT,
        /** All supplied, but the storage pays for a part of it. */
        DRAINING,
        /** All supplied, and the storage fills up. */
        CHARGING,
        /** All supplied, the storage rests. */
        STEADY
    }

    /** Below this share of what the machines want, a gap is only the measuring. */
    private static final double SLACK = 0.02;

    /** The verdict that came with the snapshot, or a new one (0.1.11.474: a client has not every device of a large network). */
    public static GridVerdict of(EnergyNetworkSnapshot s) { return s.verdict != null ? s.verdict : work(s); }

    void write(FriendlyByteBuf buf) {
        buf.writeByte(kind.ordinal()); buf.writeDouble(amount); buf.writeDouble(seconds); buf.writeVarInt(devices);
        buf.writeVarInt(reason == null ? 0 : reason.ordinal() + 1);
        buf.writeBoolean(at != null);
        if (at != null) buf.writeBlockPos(at);
    }

    static GridVerdict read(FriendlyByteBuf buf) {
        Kind kind = Kind.values()[Math.min(Kind.values().length - 1, buf.readUnsignedByte())];
        double amount = buf.readDouble(), seconds = buf.readDouble();
        int devices = buf.readVarInt(), reason = buf.readVarInt();
        return new GridVerdict(kind, amount, seconds, devices, reason <= 0 || reason > Reason.values().length ? null : Reason.values()[reason - 1],
            buf.readBoolean() ? buf.readBlockPos() : null);
    }

    private static GridVerdict work(EnergyNetworkSnapshot s) {
        if (s.devices.isEmpty()) return new GridVerdict(Kind.NOTHING, 0, -1, 0, null, null);
        double wanted = 0, missing = 0;
        int short_ = 0;
        var votes = new EnumMap<Reason, Double>(Reason.class);
        for (var r : s.power.values()) {
            wanted += Math.max(0, r.wanted());
            if (!r.missing()) continue;
            double gap = Math.max(0, r.wanted() - r.got());
            missing += gap;
            short_++;
            votes.merge(r.reason(), gap + 1e-3, Double::sum);
        }
        double spare = Math.max(0, s.available - s.generation);
        if (short_ > 0 && missing > wanted * SLACK) {
            Reason most = null;
            for (var e : votes.entrySet()) if (most == null || e.getValue() > votes.get(most)) most = e.getKey();
            BlockPos at = null;
            for (PowerDiagnosis.Result r : s.power.values()) if (r.reason() == most && r.at() != null && !r.at().equals(BlockPos.ZERO)) { at = r.at(); break; }
            // 0.1.11.474: a full transformer or storage block is between the power and the machines, whatever the generators do
            boolean between = most == Reason.TRANSFORMER_FULL || most == Reason.STORAGE_RATE;
            Kind kind = most.severity == Severity.FAULT ? Kind.FAULT : between || spare > Math.max(1, missing / 2) ? Kind.HELD : Kind.SHORT;
            return new GridVerdict(kind, missing, kind == Kind.SHORT ? empty(s) : -1, short_, most, at);
        }
        for (var b : s.breakers) if (b.state() != 0) return new GridVerdict(Kind.FAULT, 0, -1, 0, null, b.pos());
        double flow = s.storageIn - s.storageOut, still = Math.max(0.5, 0.01 * s.consumption);
        if (flow < -still) return new GridVerdict(Kind.DRAINING, -flow, empty(s), 0, null, null);
        // full stores that still take a little (their own losses) rest: what the generators have to spare is the news
        if (flow > still && s.capacity > s.stored) return new GridVerdict(Kind.CHARGING, flow, (s.capacity - s.stored) / (flow * 20), 0, null, null);
        return new GridVerdict(Kind.STEADY, Math.max(0, s.margin()), -1, 0, null, null);   // 0.1.11.474: the number that the overview shows as margin
    }

    /** Seconds until the storage is empty at the present flow, or -1 when it does not get less. */
    public static double empty(EnergyNetworkSnapshot s) {
        double flow = s.storageOut - s.storageIn;
        return flow > 0.01 ? s.stored / (flow * 20) : -1;
    }

    /** Whether it needs somebody: the machines get less than they want, or something is open. */
    public boolean bad() { return kind == Kind.FAULT || kind == Kind.HELD || kind == Kind.SHORT; }
}
