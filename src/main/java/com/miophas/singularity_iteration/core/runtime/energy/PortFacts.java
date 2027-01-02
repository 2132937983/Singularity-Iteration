// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.energy.EnergyNodeProfile;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.ICableEnergyNode;
import com.miophas.singularity_iteration.core.api.energy.IEnergyPacketSource;
import com.miophas.singularity_iteration.core.api.energy.IOverloadFreeEnergySource;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergySource;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyTile;
import com.miophas.singularity_iteration.core.api.energy.grid.ILocatableTile;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import com.miophas.singularity_iteration.core.api.energy.ICableBlock;
import com.miophas.singularity_iteration.core.api.energy.IColoredEnergyTile;
import com.miophas.singularity_iteration.core.api.energy.IEnergyEmissionSource;
import com.miophas.singularity_iteration.core.api.machine.IEnergyBlock;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 0.1.11.400: what the engine reads from one block: its storage and capacity, its faces, its packet policy, its limits,
 * and the {@link Port} made of them. No method here changes a machine or the grid.
 */
final class PortFacts {
    private PortFacts() {}

    /**
     * Returns the storage that a block entity owns, or {@code null} when it owns
     * none. A {@code null} result means that the tile is not an SI endpoint.
     * The test order matters: a {@link DemandEnergySource} can also be an
     * {@link AbstractEnergyBlockEntity}, and its demand storage is the correct one.
     */
    static CustomEUEnergyStorage ownedStorage(BlockEntity tile) {
        return tile instanceof DemandEnergySource source ? source.ownedEnergy()
            : tile instanceof EnergyComponentHost host ? host.energyComponent().internalStorage()
            : tile instanceof AbstractEnergyBlockEntity machine ? machine.getEnergyStorageInternal() : null;
    }

    /**
     * Returns the capacity in EU of the storage that a tile owns. It uses the
     * same test order as {@link #ownedStorage}.
     * Precondition: {@code ownedStorage(tile) != null}. Otherwise the final cast
     * throws {@link ClassCastException}.
     */
    static long ownedCapacity(BlockEntity tile) {
        return tile instanceof DemandEnergySource source ? source.ownedEnergy().getCapacity()
            : tile instanceof EnergyComponentHost host ? host.energyComponent().capacity()
            : ((AbstractEnergyBlockEntity)tile).getEffectiveCapacity();
    }

    /**
     * Returns the shared output budget of a tile. The FE bridge and the native
     * EU pass take output from the same budget, so one tick cannot spend the same
     * energy twice through the two paths.
     *
     * @return the output quote, or {@code null} when the tile has no FE ledger
     */
    static FeLedger.OutputQuote outputBudget(BlockEntity tile) {
        if (tile instanceof EnergyComponentHost host) return host.energyComponent().internalLedger().quoteNativeOutput();
        return tile instanceof AbstractEnergyBlockEntity block ? block.scexFeBridge().quoteNativeOutput() : null;
    }

    /**
     * Returns the conductor loss of a tile in milli-EU per block (1000 = 1 EU).
     * A loss configured in the {@link EnergyNodeRegistry} has priority over
     * the loss that the tile reports.
     *
     * @return the loss ({@code >= 0}), or {@code null} when the tile is not a
     *         conductor
     * @throws IllegalStateException when the tile reports a loss that is not
     *         finite, is negative, or does not fit in a {@code long} after the
     *         scale to milli-EU
     */
    static Long conductorLoss(BlockEntity tile) {
        var configured = EnergyNodeRegistry.conductorLoss(BuiltInRegistries.BLOCK.getKey(tile.getBlockState().getBlock()));
        if (configured != null) return configured;
        if (!(tile instanceof ICableEnergyNode wire)) return null;
        double loss = wire.getConductionLoss();
        if (!Double.isFinite(loss) || loss < 0 || loss > Long.MAX_VALUE / 1000.0)
            throw new IllegalStateException("Invalid conductor loss at " + tile.getBlockPos());
        // Round up, so that a small nonzero loss never becomes 0 milli-EU.
        return (long)Math.ceil(loss * 1000.0);
    }

    /**
     * Returns the electrical face mask of a tile (bit i = {@code Direction}
     * ordinal i). A face is closed when the cable blocks that direction, or
     * when a colored tile has a color on that face and the loaded neighbour
     * does not accept the connection. An unloaded neighbour does not close
     * the face. The method never loads a chunk.
     * A {@code null} tile returns {@link ConductorRegistry#ALL_FACES}.
     */
    static int faceMask(BlockEntity tile) {
        int result = ConductorRegistry.ALL_FACES;
        if (tile instanceof ICableEnergyNode wire) {
            // get3DDataValue() and ordinal() give the same index for Direction.
            for (Direction side : Direction.values()) if (wire.isDirectionBlocked(side))
                result &= ~(1 << side.get3DDataValue());
        }
        if (tile instanceof IColoredEnergyTile colored
                && tile.getLevel() instanceof ServerLevel level) {
            for (Direction side : Direction.values()) {
                if (colored.getEnergyColor(side) == null) continue;
                var at = tile.getBlockPos().relative(side);
                var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
                if (chunk != null && !IColoredEnergyTile.connects(
                        tile, chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK), side))
                    result &= ~(1 << side.ordinal());
            }
        }
        return result;
    }

    /**
     * 0.1.10.4: faces that a machine opens through {@code canConnect(side)} (bit i = {@code Direction}
     * ordinal i). A machine that changes this mask calls {@link IndependentSiEnergy#changed(BlockEntity)}.
     */
    static int connectFaces(AbstractEnergyBlockEntity tile) {
        int result = 0;
        for (Direction side : SIDES) if (tile.canConnect(side)) result |= 1 << side.ordinal();
        return result;
    }

    /** A port is a source when it has an output face and a packet count above 0 (the packet size is always above 0). */
    static boolean isRoutedSource(Port port) { return port.outputs() != 0 && port.packets() > 0; }

    static boolean isStorage(Port port) { return port.kind() != null && port.kind().storage; }

    /** 0.1.11.399: {@code Direction.values()} without its copy per call. */
    static final Direction[] SIDES = Direction.values();

    /**
     * 0.1.11.399: the port of a transformer. It is a relay: it sends what it holds, up to {@code outputPackets * outputPacket},
     * also below one full packet.
     */
    static Port transformerPort(ServerLevel level, BlockEntity tile, BlockPos at, IndependentTransformerBlockEntity.Snapshot saved,
            int inputs, int outputs, List<BlockPos> emitters, PortTally tally) {
        var limits = saved.limits();
        var quote = new CustomEUEnergyStorage.NetworkQuote(level, at, saved.energy().amount(),
            limits.capacity(), limits.inputLimit(), limits.outputPacket(), limits.outputPacket(), true, true, saved.energy());
        return new Port(tile, at, saved.state(), null, quote, limits.capacity(), inputs, outputs,
            new EnergyPacketPolicy(limits.outputPacket(), limits.outputPackets(), true), saved, null, null, emitters, null, null, tally);
    }

    /**
     * 0.1.11.399: the port of a machine, generator or storage block now. The live parts (balance, limits, packet policy, FE
     * output allowance, capacity) are read every time; when none of them changed, the last port of the block is given
     * again, so a full or idle machine costs no new objects.
     */
    static Port machinePort(PortSkeleton skeleton, BlockEntity tile, BlockPos at, CustomEUEnergyStorage storage,
            CustomEUEnergyStorage.NetworkQuote quote, int inputs, int outputs, boolean prepareDemand) {
        var last = skeleton.last;
        var outputBudget = outputs != 0 ? outputBudget(tile) : null;
        var policy = packetPolicy(tile, skeleton.profile, quote, last == null ? null : last.policy());
        var potential = prepareDemand && tile instanceof DemandEnergySource demand ? demand.potentialEnergy() : null;
        long capacity = ownedCapacity(tile);
        var emitters = skeleton.emitters != null ? skeleton.emitters : emissionPositions(tile);
        if (last != null && last.quote() == quote && last.storage() == storage && last.capacity() == capacity && last.inputs() == inputs
                && last.outputs() == outputs && last.policy() == policy && outputBudget == null && last.outputBudget() == null
                && potential == null && last.potential() == null && last.emitterPositions() == emitters) return last;
        return skeleton.last = new Port(tile, at, skeleton.state, storage, quote, capacity, inputs, outputs, policy, null, outputBudget,
            potential, emitters, null, skeleton, skeleton.tally);
    }

    /**
     * 0.1.10.10 (E12): the parts of a port that change only with the block state or with an endpoint
     * edit (a conductor face edit, a colour, a neighbour conductor and a multiblock structure are
     * published as edits). {@code emitters} is null for a multiblock emission source (read live).
     */
    static final class PortSkeleton {
        final BlockEntity tile;
        final BlockState state;
        final PortTally tally;
        /** The registered energy profile of the block, or {@code null}. */
        final @org.jetbrains.annotations.Nullable EnergyNodeProfile profile;
        /** True for a storage block: a storage prefab, a multiblock storage part or a STORAGE profile. */
        final boolean storage;
        final int conductorFaces;
        final @org.jetbrains.annotations.Nullable List<BlockPos> emitters;
        /** 0.1.11.399: the last port of the block ({@link #machinePort}). */
        Port last;
        PortSkeleton(WorldGrid grid, BlockPos at, BlockEntity tile, BlockState state) {
            this.tile = tile;
            this.state = state;
            tally = PortTally.of(grid, at);   // the endpoint: a multiblock part can stand elsewhere than its tile
            profile = EnergyNodeRegistry.profile(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            // 0.1.11.150: an explicit consumer profile wins: a machine's multiblock input module (the Large Fabricator's, the oil
            // rig's) is a load, not storage. As storage it took only the generators' surplus after every machine (shared with the
            // batteries, none of their energy), a few hundred EU/t in a busy base.
            var role = profile == null ? null : profile.role();
            storage = role != EnergyNodeProfile.Role.CONSUMER && (role == EnergyNodeProfile.Role.STORAGE || storageBlock(tile));
            conductorFaces = faceMask(tile);
            emitters = tile instanceof IEnergyEmissionSource ? null : emissionPositions(tile);
        }
        private static boolean storageBlock(BlockEntity tile) {
            return tile instanceof AbstractEnergyStorageBlockEntity
                || tile instanceof MultiblockEnergyCore
                || tile instanceof MultiblockEnergyPart;
        }
    }

    /** {@code known}, or a new one when it belongs to another block (state). */
    static PortSkeleton skeleton(WorldGrid grid, BlockPos at, BlockEntity tile, @org.jetbrains.annotations.Nullable PortSkeleton known) {
        BlockState state = tile.getBlockState();
        return known != null && known.tile == tile && known.state == state ? known : new PortSkeleton(grid, at, tile, state);
    }

    /** A position-only tile. {@code tileAt} returns it for an SI node that is not an {@link IEnergyTile}. */
    record LocatedNode(ServerLevel getWorld, BlockPos getPos) implements ILocatableTile { }

    /** Tells whether the chunk of {@code at} is loaded and ticks blocks. It never loads a chunk. */
    static boolean loaded(ServerLevel level, BlockPos at) {
        return level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null
            && level.shouldTickBlocksAt(ChunkPos.asLong(at));
    }

    /**
     * Returns the blocks whose faces carry energy for a tile: the contact
     * positions of a multi-block source, else the tile position only.
     */
    static List<BlockPos> emissionPositions(BlockEntity tile){
        return tile instanceof IEnergyEmissionSource reactor
            ?reactor.electricalContactPositions():List.of(tile.getBlockPos());
    }

    /**
     * Returns the input limit of a sink in EU per packet from its tier, or
     * {@code null} when the tile has no tier. A packet above this limit can
     * explode the sink.
     */
    static Long tierReceiverLimit(BlockEntity tile) {
        if (tile instanceof EnergyComponentHost host) return host.energyComponent().tier().getPowerRating();
        if (tile instanceof IEnergyBlock block) return block.getEffectiveCableTier().getPowerRating();
        return null;
    }

    /**
     * Nominal per-packet offer ceiling. A static profile keeps its registered
     * packet. A dynamic generator uses its live source tier. Partial deliveries
     * keep their actual size in the trace: effects and meter voltage must never
     * substitute this ceiling for the energy that was actually transferred.
     */
    static long portPacket(BlockEntity tile, EnergyNodeProfile profile,
            CustomEUEnergyStorage.NetworkQuote quote) {
        var role = profile == null ? null : profile.role();
        long registered = profile == null ? 0 : profile.outputPacket();
        Long tierLimit = tierReceiverLimit(tile);
        long fallback = role == EnergyNodeProfile.Role.GENERATOR && registered > 0 ? registered
            : tierLimit != null ? tierLimit
            : role == EnergyNodeProfile.Role.STORAGE && registered > 0 ? registered
            : Math.max(0L, quote.output() > 0 ? quote.output() : quote.maxExtract());
        if (profile == null || !profile.dynamicTier() || !(tile instanceof IEnergySource source)) return fallback;
        int tier = source.getSourceTier();
        if (tier < 0) return fallback;
        // 0.1.11.471: 8 * 4^14 is one EU above the MAX tier that cables and machines are rated for
        long packet = (long) Math.floor(EnergyNetGlobal.getPowerFromTier(tier));
        if (packet == CableTier.MAX.getPowerRating() + 1) packet--;
        return packet > 0 ? packet : fallback;
    }

    /**
     * Returns the packet policy of a tile.
     * <ul>
     *   <li>An {@link IEnergyPacketSource} supplies its own policy. It must not be {@code null}.</li>
     *   <li>Otherwise the packet size is {@code portPacket}, at least 1 EU.</li>
     *   <li>The packet count is the source packet count, clamped to
     *       {@code [0, EnergyPacketPolicy.MAX_PACKETS_PER_ROUND]}, or 1 for a non-source.</li>
     *   <li>Every source can send a partial last packet.</li>
     * </ul>
     *
     * @param known 0.1.11.399: an earlier policy of the tile, given again when it still holds, or {@code null}
     */
    static EnergyPacketPolicy packetPolicy(BlockEntity tile, EnergyNodeProfile profile,
            CustomEUEnergyStorage.NetworkQuote quote, EnergyPacketPolicy known) {
        if (tile instanceof IEnergyPacketSource provider) {
            var own = Objects.requireNonNull(provider.getEnergyPacketPolicy(), "energy packet policy");
            return own.equals(known) ? known : own;
        }
        int count = tile instanceof IEnergySource source
            ? Math.max(0, Math.min(EnergyPacketPolicy.MAX_PACKETS_PER_ROUND, source.getPacketCount())) : 1;
        long size = Math.max(1, portPacket(tile, profile, quote));
        if (known != null && known.packetSize() == size && known.packetCount() == count && known.partialPackets()) return known;
        // Every source can send a partial packet (fair share): a storage block supplies the exact demand.
        return new EnergyPacketPolicy(size, count, true);
    }

    /**
     * Returns the breakdown limit in EU per packet of a cable block from its
     * cable tier, or {@code null} when the block is not a tiered cable. A packet
     * above this limit melts the cable.
     */
    static Long tierFuseLimit(ResourceLocation type) {
        // 0.1.10.44: kept per block id (the block registry is frozen); a path visit asked the registry for every conductor
        var known = TIER_FUSE_LIMITS.get(type);
        if (known != null) return known.orElse(null);
        var block = BuiltInRegistries.BLOCK.get(type);
        Long limit = block instanceof ICableBlock cable
            ? Long.valueOf(cable.getCableTier().getConductorBreakdownEnergy()) : null;
        TIER_FUSE_LIMITS.put(type, Optional.ofNullable(limit));
        return limit;
    }

    static final ConcurrentHashMap<ResourceLocation, Optional<Long>> TIER_FUSE_LIMITS = new ConcurrentHashMap<>();

    /** The fuse limit of a conductor type: its cable tier, else its registry profile, else {@code null}. */
    static Long fuseLimit(ResourceLocation type) {
        Long limit = tierFuseLimit(type);
        return limit != null ? limit : EnergyNodeRegistry.fuseLimit(type);
    }

    /** 0.1.11.477: a source whose packets never burn or blow up anything: a creative generator, a substation. */
    static boolean harmless(Port source) {
        return source.tile() instanceof GridHub || source.tile() instanceof IOverloadFreeEnergySource free && free.ignoresOverload();
    }

    /** Converts a block position to a conductor registry position. */
    static ConductorRegistry.Position point(BlockPos at) { return new ConductorRegistry.Position(at.getX(), at.getY(), at.getZ()); }

    /**
     * 0.1.10.8: the balance after a window: {@code balance + credit - debit}, exactly as the signed
     * BigInteger sum before: the same value, and the same exception when the result is negative or
     * outside the EnergyAmount range.
     */
    static EnergyAmount applyDelta(EnergyAmount balance, EnergyAmount credit, EnergyAmount debit) {
        EnergyAmount raised;
        try {
            raised = balance.add(credit);
        } catch (ArithmeticException beyondLong) {
            // above the long range before the debit: the wide sum, as before
            return EnergyAmount.fromUnits(balance.units().add(credit.units()).subtract(debit.units()));
        }
        if (raised.compareTo(debit) < 0) throw new IllegalArgumentException("Negative EU units");
        return raised.subtract(debit);
    }

    /** The packet limit of a sink for the explosion test, or {@code null} when it has none. */
    static Long receiverLimit(Port sink) {
        if (sink.foreign() != null) return null;   // 0.1.11.1: a foreign block takes FE; it has no packet limit
        if (sink.tile() instanceof GridHub) return null;   // 0.1.11.477: a substation takes every voltage
        var receiverType = BuiltInRegistries.BLOCK.getKey(sink.state().getBlock());
        Long receiverLimit = tierReceiverLimit(sink.tile());
        if (receiverLimit == null) receiverLimit = EnergyNodeRegistry.storagePacket(receiverType);
        if (sink.transformer() != null) receiverLimit = Long.valueOf(sink.transformer().limits().inputLimit());
        else if (receiverLimit == null && EnergyNodeRegistry.standardProcessor(receiverType)) receiverLimit = Long.valueOf(sink.quote().maxReceive());
        return receiverLimit;
    }
}
