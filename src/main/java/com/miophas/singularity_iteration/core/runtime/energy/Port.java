// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.PortFacts.PortSkeleton;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A read-only snapshot of one endpoint for one settlement.
 *
 * <ul>
 *   <li>{@code tile}, {@code position}, {@code state}: the endpoint identity
 *       when the snapshot was taken. {@code valid} compares them with the
 *       world before a commit.</li>
 *   <li>{@code storage}: the owned storage. It is {@code null} for a
 *       transformer.</li>
 *   <li>{@code quote}: the balance quote. A commit writes only when the quote
 *       is still current.</li>
 *   <li>{@code capacity}: storage capacity in EU.</li>
 *   <li>{@code inputs}, {@code outputs}: face masks (0..63).</li>
 *   <li>{@code policy}: packet size in EU, packets per tick, and whether the source can send a last packet smaller than
 *       the packet size.</li>
 *   <li>{@code transformer}: the transformer snapshot, or {@code null}.</li>
 *   <li>{@code outputBudget}: the shared FE/EU output budget, or {@code null}.</li>
 *   <li>{@code potential}: for a {@link DemandEnergySource} in a pass that may
 *       acquire fuel, the EU that the source can make. Otherwise {@code null}.</li>
 *   <li>{@code emitterPositions}: the blocks whose faces carry energy. It is
 *       the tile position, or the contact blocks of a multi-block source.</li>
 *   <li>{@code foreign}: 0.1.11.1: the foreign block of this port, or {@code null}
 *       for an SI endpoint. Its {@code storage} is {@code null} and its quote
 *       reads the staging cell of the endpoint.</li>
 *   <li>{@code kind}: 0.1.11.399: the fixed facts of the block (profile, storage or not); {@code null} for a transformer
 *       and a foreign block.</li>
 *   <li>{@code tally}: 0.1.11.438: what the block took and gave in this tick.</li>
 * </ul>
 */
record Port(BlockEntity tile, BlockPos position, BlockState state,
                    CustomEUEnergyStorage storage, CustomEUEnergyStorage.NetworkQuote quote,
                    long capacity, int inputs, int outputs, EnergyPacketPolicy policy,
                    IndependentTransformerBlockEntity.Snapshot transformer, FeLedger.OutputQuote outputBudget,
                    EnergyAmount potential, List<BlockPos> emitterPositions, ForeignEndpoint foreign, PortSkeleton kind, PortTally tally) {
    /**
     * Returns the EU that this port can offer in this tick: the potential
     * energy (if set) or the stored balance, limited by the output budget.
     */
    EnergyAmount offered() {
        if (potential != null) return outputBudget == null ? potential : outputBudget.limitOffer(potential);
        return outputBudget == null ? quote.exactAmount() : outputBudget.limitOffer(quote.exactAmount());
    }
    long packet() { return policy.packetSize(); }
    int packets() { return policy.packetCount(); }
    /** Returns the balance that the distributor uses: the potential energy if set, else the stored EU. */
    EnergyAmount balance() { return potential != null ? potential : quote.exactAmount(); }
}
