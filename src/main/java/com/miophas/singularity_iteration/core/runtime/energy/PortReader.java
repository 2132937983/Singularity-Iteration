// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.ForeignExchange.foreignPort;
import static com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.participates;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.SIDES;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.connectFaces;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.emissionPositions;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.faceMask;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.isRoutedSource;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.machinePort;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.ownedCapacity;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.ownedStorage;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.packetPolicy;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.skeleton;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.transformerPort;

import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.PortFacts.PortSkeleton;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import com.miophas.singularity_iteration.core.api.energy.IEnergyEmissionSource;
import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;

/**
 * 0.1.11.400: reads the ports of a grid for a settlement, reads them again after a transfer, and tells whether a port is still
 * what it was before energy is moved.
 */
final class PortReader {
    private final IndependentSiEnergy engine;

    PortReader(IndependentSiEnergy engine) { this.engine = engine; }

    /**
     * After a commit: re-quotes the sources that it touched; the receivers wait until a window has them again
     * ({@link PortTable#leaveStale}, 0.1.11.438). Returns false as {@link #refreshInPlace}.
     */
    boolean afterCommit(ServerLevel level, WorldGrid grid, boolean prepareDemand, LongSet touched, PortTable table) {
        var now = new ArrayList<Port>();
        for (long key : touched) {
            var port = table.at(key);
            if (port == null) return false;
            if (!table.leaveStale(port.position())) now.add(port);
        }
        return refreshInPlace(level, grid, prepareDemand, now, table);
    }

    /**
     * Re-quotes the ports {@code old} and patches them into every cached
     * list. Returns false (caller falls back to a full refresh) if a port dropped
     * out, or its list membership or routing identity changed.
     *
     * <p>The method is all or nothing. It checks every port first, and
     * changes the lists only when all checks pass. A {@code false} result leaves
     * the lists unchanged. The indexes of the lists do not change, so the
     * routing view and the plan stay valid.
     */
    boolean refreshInPlace(ServerLevel level, WorldGrid grid, boolean prepareDemand, List<Port> old, PortTable table) {
        if (old.isEmpty()) return true;
        var fresh = refreshQuotes(level, grid, old, prepareDemand);
        if (fresh.size() != old.size()) return false;
        for (int i = 0; i < old.size(); i++)
            if (isRoutedSource(old.get(i)) != isRoutedSource(fresh.get(i)) || !PortTable.sameRoute(old.get(i), fresh.get(i))) return false;
        for (var next : fresh) table.replace(next);
        return true;
    }

    /**
     * Builds one {@code Port} for each published endpoint in the settlement
     * scope.
     *
     * <p>An endpoint is skipped when its chunk is not loaded, does not tick
     * blocks or is not ready, when its tile was removed or replaced, or (for a
     * transformer) when its mode is not valid or its live routing signature is
     * not the published one. A new transformer mode therefore takes effect only
     * after the same delayed publication as other electrical edits.
     *
     * <p>Failure isolation: an exception for one endpoint isolates its chunk.
     * The final {@code removeIf} drops all ports of chunks that were isolated
     * during the loop.
     *
     * <p>The loop iterates a copy of {@code machines}, because a tile callback
     * can change the map.
     *
     * @param prepareDemand {@code true} quotes the potential energy of demand sources
     * @return a new list in {@code machines} order
     */
    List<Port> ports(ServerLevel level, WorldGrid grid, boolean prepareDemand) {
        long readiness = engine.topology.readinessRevision();
        // 0.1.10.10 (E12): the copy of the endpoint list is kept while the map is unchanged (it was
        // copied every tick); the skeletons belong to one endpoint edit count
        if (grid.machineList == null || grid.machineListRevision != grid.machinesRevision) {
            grid.machineList = List.copyOf(grid.machines.entrySet());
            grid.machineListRevision = grid.machinesRevision;
            grid.skeletons = null;
        }
        if (grid.skeletons == null || grid.skeletonEdits != grid.endpointEdits) {
            grid.skeletons = new PortSkeleton[grid.machineList.size()];
            grid.skeletonEdits = grid.endpointEdits;
            grid.pruneTallies();
        }
        boolean settling = level == chunkStatusLevel, doubt = grid.doubt || !settling, wrong = false;
        var ports = new ArrayList<Port>(grid.machineList.size());
        for (int i = 0; i < grid.skeletons.length; i++) {
            var entry = grid.machineList.get(i);
            try {
            BlockPos at = entry.getKey(); var tile = entry.getValue();
            if (!participates(grid, at)) continue;
            var chunk = readyChunk(level, at);   // 0.1.10.7: loaded, ticking and ready; cached per chunk
            if (chunk == null || tile.isRemoved()) continue;
            if (doubt && chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK) != tile) { wrong = true; continue; }
            var skeleton = grid.skeletons[i] = skeleton(grid, at, tile, grid.skeletons[i]);
            if (tile instanceof IndependentTransformerBlockEntity transformer) {
                if (!transformer.validMode()) continue;
                // Visible mode changes revoke old quotes immediately. The new sides
                // join only after the same delayed publication as electrical edits.
                if (!Integer.valueOf(transformer.routingSignature()).equals(grid.transformerRouting.get(at))) continue;
                var offered = transformer.snapshot(transformer.stepUpNow());
                if (offered.isEmpty()) continue;
                var saved = offered.orElseThrow();
                var property = saved.state().getBlock().getStateDefinition().getProperty("facing");
                if (property == null || !(saved.state().getValue(property) instanceof Direction facing))
                    throw new IllegalStateException("Transformer facing missing");
                // high: the facing side only. low: the other five sides (63 = all six faces).
                int high = 1 << facing.ordinal(), low = 63 ^ high;
                int input = saved.stepUp() ? low : high, output = saved.stepUp() ? high : low;
                ports.add(transformerPort(level, tile, at, saved, input, output, skeleton.emitters, skeleton.tally));
                continue;
            }
            // Default role: a sink on all six faces. The tests below override it.
            int inputs = 63, outputs = 0;
            boolean generator = tile instanceof AbstractEnergyBlockEntity block && block.isPowerSource()
                || tile instanceof DemandEnergySource;
            if (generator) { inputs = 0; outputs = 63; }
            if (tile instanceof DemandEnergySource demand) outputs &= demand.outputFaces();
            if (tile instanceof AbstractEnergyStorageBlockEntity storageBox) {
                inputs = 0;
                for (var side : SIDES) {
                    if (storageBox.canProvidePowerFromSide(side)) outputs |= 1 << side.ordinal();
                    if (storageBox.canConsumePowerFromSide(side)) inputs |= 1 << side.ordinal();
                }
            }
            if (tile instanceof EnergyComponentHost host) {
                var policy = host.energyComponent().ports();
                inputs = policy.inputs();
                outputs = policy.outputs();
            }
            // 0.1.11.1: the grid-tie interface reports its SI faces (never the face toward the other network)
            if (tile instanceof GridExchangePort tie) { inputs = tie.exchangeInputs(); outputs = tie.exchangeOutputs(); }
            if (tile instanceof GridHub hub) inputs = outputs = hub.hubFaces();   // 0.1.11.477: both ways through one face
            // 0.1.10.4: a machine closes single faces through IEnergyBlock#canConnect(side)
            // (the reactor coolant injectors close the faces that touch the reactor). The base
            // class opens all six faces, so other machines keep their faces.
            if (tile instanceof AbstractEnergyBlockEntity faced) {
                int open = connectFaces(faced);
                inputs &= open; outputs &= open;
            }
            var storage = ownedStorage(tile); var quote = storage.scexNetworkQuote();
            int electricalFaces = skeleton.conductorFaces;
            inputs &= electricalFaces; outputs &= electricalFaces;
            if (!quote.outputEnabled()) outputs = 0;
            if (tile instanceof IRemoteSwitchable remote
                    && remote.isRemotelyDisabled()) { inputs = 0; outputs = 0; }   // remotely switched off
            ports.add(machinePort(skeleton, tile, at, storage, quote, inputs, outputs, prepareDemand));
            } catch (RuntimeException error) { engine.topology.isolateChunk(level, entry.getKey(), error); forgetChunks(chunkStatusLevel); }
        }
        if (settling) grid.doubt = wrong;
        // 0.1.11.399: the second look at every port only when a tile callback of the loop isolated a chunk or changed the
        // endpoints (it was every tick)
        if (engine.topology.readinessRevision() != readiness || grid.machinesRevision != grid.machineListRevision) {
            var ready = new it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap();   // 0.1.11.23: once per chunk
            ports.removeIf(port -> !chunkReady(level, ready, port.position()) || grid.machines.get(port.position()) != port.tile());
        }
        return ports;
    }

    /** Rebuilds only the live quote, packet policy and FE output allowance of each cached port.
     * The expensive per-machine skeleton — chunk checks, face masks, packet
     * tiers, emitter positions — is commit-invariant within one tick and is
     * reused as-is, so a many-endpoint world no longer rewalks every machine,
     * chunk and registry key for each settlement batch. Ports whose entity was
     * removed or lost its storage boundary drop out, mirroring ports().
     *
     * <p>The face masks stay as cached. A face edit publishes a topology change,
     * which increments {@code endpointEdits} and forces a full {@code ports} call.
     * An exception for one port isolates its chunk, as in {@code ports}. */
    List<Port> refreshQuotes(ServerLevel level, WorldGrid grid, List<Port> cached, boolean prepareDemand) {
        var refreshed = new ArrayList<Port>(cached.size());
        var ready = new it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap();   // 0.1.11.29: the locked readiness once per chunk
        for (var port : cached) {
            try {
            var tile = port.tile();
            if (tile.isRemoved() || !chunkReady(level, ready, port.position())) continue;
            if (port.foreign() != null) {
                // 0.1.11.1: the staging cell again; the snapshot of the frame stays
                if (!port.foreign().retired && grid.foreignPorts.get(port.position()) == port.foreign())
                    refreshed.add(foreignPort(level, port.foreign(), prepareDemand));
                continue;
            }
            if (tile instanceof IndependentTransformerBlockEntity transformer) {
                var offered = transformer.snapshot(transformer.stepUpNow());
                if (offered.isEmpty()) continue;
                refreshed.add(transformerPort(level, tile, port.position(), offered.orElseThrow(), port.inputs(), port.outputs(), port.emitterPositions(), port.tally()));
                continue;
            }
            var storage = ownedStorage(tile);
            if (storage == null) continue;
            refreshed.add(machinePort(skeleton(grid, port.position(), tile, port.kind()), tile, port.position(), storage, storage.scexNetworkQuote(), port.inputs(), port.outputs(), prepareDemand));
            } catch (RuntimeException error) { engine.topology.isolateChunk(level, port.position(), error); }
        }
        refreshed.removeIf(port -> !chunkReady(level, ready, port.position())
            || (port.foreign() == null ? grid.machines.get(port.position()) != port.tile() : grid.foreignPorts.get(port.position()) != port.foreign()));
        return refreshed;
    }

    /** 0.1.11.29: the topology's (synchronized) chunk readiness, remembered per chunk in {@code memo} for one pass. */
    boolean chunkReady(ServerLevel level, it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap memo, BlockPos at) {
        long chunk = ChunkPos.asLong(at);
        if (memo.containsKey(chunk)) return memo.get(chunk);
        boolean r = engine.topology.chunkReady(level, chunk);
        memo.put(chunk, r);
        return r;
    }

    /**
     * Tells whether a set of ports still matches the world. A commit runs only
     * when this method returns {@code true}.
     *
     * <p>For each port it checks:
     * <ul>
     *   <li>a loaded, ticking and ready chunk</li>
     *   <li>the same tile and the same block state</li>
     *   <li>the same emitters</li>
     *   <li>for a demand source, the same output faces</li>
     *   <li>for a component host, the same face policy</li>
     *   <li>for a transformer, a current snapshot</li>
     *   <li>for other ports, the same capacity, quote and packet policy</li>
     * </ul>
     *
     * <p>An exception for one port isolates its chunk and returns {@code false}.
     */
    boolean valid(ServerLevel level, WorldGrid grid, ConductorRegistry.Snapshot snapshot, List<Port> ports) {
        boolean valid = unchanged(level, grid, snapshot, ports);
        if (!valid) grid.doubt = true;
        return valid;
    }

    private boolean unchanged(ServerLevel level, WorldGrid grid, ConductorRegistry.Snapshot snapshot, List<Port> ports) {
        // The independent published registry intentionally preserves one final
        // packet after a wire edit, as measured. Its lease is still current.
        // Source/sink identity, all fresh quotes and chunk access remain mandatory.
        if (!engine.accessible(level, grid) || !grid.conductors.isCurrent(snapshot)) return false;
        for (var port : ports) {
            try {
            // 0.1.11.283: the chunk status of the settlement (one topology lookup per chunk, not per port and window)
            var chunk = readyChunk(level, port.position());
            if (chunk == null || port.tile().isRemoved()
                || chunk.getBlockEntity(port.position(), LevelChunk.EntityCreationType.CHECK) != port.tile()
                // 0.1.11.1: not the state of a foreign block (many show their charge in the block state)
                || port.foreign() == null && chunk.getBlockState(port.position()) != port.state()) return false;
            if (port.foreign() != null) {
                // 0.1.11.1: still the port of the block, and the staging cell unchanged since the quote
                var endpoint = port.foreign();
                if (endpoint.retired || grid.foreignPorts.get(port.position()) != endpoint || endpoint.cell.quote() != port.quote().cell()) return false;
                continue;
            }
            if (port.tile() instanceof IEnergyEmissionSource
                    && !port.emitterPositions().equals(emissionPositions(port.tile()))) return false;
            if (port.tile() instanceof DemandEnergySource demand && (port.outputs() & ~demand.outputFaces()) != 0) return false;
            if (port.tile() instanceof GridExchangePort tie
                    && ((port.inputs() & ~tie.exchangeInputs()) != 0 || (port.outputs() & ~tie.exchangeOutputs()) != 0)) return false;
            if (port.tile() instanceof EnergyComponentHost host) {
                var policy = host.energyComponent().ports();
                int outputs = port.quote().outputEnabled() ? policy.outputs() : 0;
                int faces = faceMask(port.tile());
                if (port.inputs() != (policy.inputs() & faces) || port.outputs() != (outputs & faces)) return false;
            }
            if (port.transformer() != null) {
                var transformer = (IndependentTransformerBlockEntity) port.tile();
                if (!transformer.validMode() || !transformer.isCurrent(port.transformer(), transformer.stepUpNow())) return false;
            } else if (ownedCapacity(port.tile()) != port.capacity()
                    || !port.storage().scexNetworkQuote().equals(port.quote())
                    || !port.policy().equals(packetPolicy(port.tile(), port.kind().profile, port.quote(), port.policy()))) return false;
            } catch (RuntimeException error) {
                engine.topology.isolateChunk(level, port.position(), error);
                return false;
            }
        }
        return true;
    }

    /** 0.1.10.7: per settlement, chunk status of the port scan: the chunk when loaded, ticking and ready, else NOT_READY. */
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<Object> chunkStatus = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    /** The last answer: the ports of one chunk mostly come one after the other. */
    private long lastChunk;
    private Object lastStatus;

    /** The level of the settlement in progress; {@code null} outside a settlement (then nothing is cached). */
    private ServerLevel chunkStatusLevel;

    /** Forgets every chunk. {@code level}: the level of the settlement that starts or goes on, or {@code null} at its end. */
    void forgetChunks(ServerLevel level) {
        chunkStatus.clear();
        lastStatus = null;
        chunkStatusLevel = level;
    }

    static final Object NOT_READY = new Object();

    /** The chunk of {@code at} when it is loaded, ticks blocks and is ready in the topology, else {@code null}. */
    LevelChunk readyChunk(ServerLevel level, BlockPos at) {
        long key = ChunkPos.asLong(at);
        if (level != chunkStatusLevel) {
            // a query outside a settlement (connections, hasReachableSink): no cache
            var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            return chunk != null && level.shouldTickBlocksAt(key) && engine.topology.chunkReady(level, key) ? chunk : null;
        }
        Object status = lastStatus != null && lastChunk == key ? lastStatus : chunkStatus.get(key);
        if (status == null) {
            var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            status = chunk != null && level.shouldTickBlocksAt(key) && engine.topology.chunkReady(level, key) ? chunk : NOT_READY;
            chunkStatus.put(key, status);
        }
        lastChunk = key;
        lastStatus = status;
        return status == NOT_READY ? null : (LevelChunk) status;
    }
}
