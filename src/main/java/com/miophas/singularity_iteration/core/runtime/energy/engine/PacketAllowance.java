package com.miophas.singularity_iteration.core.runtime.energy.engine;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import java.util.Objects;

/** A source's initial offer for one settlement, shared by every receiver window. */
public final class PacketAllowance {
    private final EnergyPacketPolicy policy;
    private EnergyAmount remaining;
    /** 0.1.11.471: above this offer a round plans in coarser steps ({@link FairShareDistributor#gridBits}). */
    private static final long COARSE_OFFER = 1L << 37;
    private final boolean coarse;

    public PacketAllowance(EnergyPacketPolicy policy, EnergyAmount initialOffer) {
        this.policy = Objects.requireNonNull(policy);
        remaining = policy.partialPackets() ? initialOffer.min(EnergyAmount.of(policy.maximumTransfer()))
            : EnergyAmount.of(policy.quote(initialOffer.whole()));
        coarse = remaining.whole() >= COARSE_OFFER;
    }

    public EnergyAmount quote(EnergyPacketPolicy current, EnergyAmount liveOffer, int windowPackets) {
        if (!policy.equals(current)) return EnergyAmount.ZERO;
        int packets = Math.min(windowPackets, policy.packetCount());
        long size = policy.packetSize(), ceiling = packets <= 0 ? 0 : size > Long.MAX_VALUE / packets ? Long.MAX_VALUE : size * packets;
        var offer = remaining.min(liveOffer);
        return offer.whole() < ceiling ? offer : EnergyAmount.of(ceiling);
    }

    /** Only a successful storage commit can spend this budget. */
    public void debit(EnergyAmount amount) { remaining = remaining.subtract(amount); }
    public EnergyAmount remaining() { return remaining; }

    /** 0.1.11.471: whether less is left than a round moves: {@code smallest}, or the part of an EU that a very large offer leaves. */
    public boolean spent(EnergyAmount smallest) { return coarse && remaining.whole() == 0 || remaining.compareTo(smallest) < 0; }
}
