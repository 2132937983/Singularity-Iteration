// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.participates;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.loaded;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.ownedStorage;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.NetworkCell;
import com.miophas.singularity_iteration.core.runtime.energy.grid.FECompatTile;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * 0.1.11.400: the blocks of other mods on SI cables (FE). It finds them, reads what they offer and take, and moves their energy
 * through one staging cell each ({@link ForeignEndpoint}), so a settlement sees them as ports like any other.
 */
final class ForeignExchange {
    private final IndependentSiEnergy engine;

    ForeignExchange(IndependentSiEnergy engine) { this.engine = engine; }

    /**
     * 0.1.10.44 (P-5): foreign discovery. After the full pass over the anchors (128 per tick, as before) a slow sweep checks
     * {@code FOREIGN_SWEEP_ANCHORS} anchors per tick, for a capability that appears without a block change. A block change
     * next to the grid is probed at once: up to {@code FOREIGN_CANDIDATES_PER_TICK} changed positions per tick; beyond
     * {@code FOREIGN_CANDIDATE_LIMIT} queued positions a full pass runs instead.
     */
    static final int FOREIGN_PASS_ANCHORS = 128, FOREIGN_SWEEP_ANCHORS = 8;

    static final int FOREIGN_CANDIDATES_PER_TICK = 128, FOREIGN_CANDIDATE_LIMIT = 16_384;

    /** Number of foreign queries that threw. It saturates at {@link Long#MAX_VALUE}. */
    long foreignQueryFailures;

    /**
     * {@code lastForeignQueryFailure}: text of the last foreign query failure,
     * at most 256 characters.
     */
    String lastForeignQueryFailure = "";

    /**
     * One face of a foreign block. {@code at}: the foreign block.
     * {@code input}: the face of the foreign block that touches the SI side.
     */
    record ForeignContact(BlockPos at, Direction input) { }

    /**
     * Runs one query against a foreign block and contains its failures.
     *
     * <p>A query that throws returns {@code false}. The contact then stays
     * blocked until the next server tick. The method records the failure count
     * and the last failure text. After 4096 failed contacts in one tick, all
     * queries return {@code false} until the next tick. This limits the cost of
     * a broken mod.
     *
     * @return the query result, or {@code false} when the contact is blocked or the query threw
     */
    boolean foreignQuery(WorldGrid grid, ForeignContact contact, java.util.function.BooleanSupplier query) {
        if (grid.queryTick != engine.server.getTickCount()) {
            grid.queryTick = engine.server.getTickCount(); grid.failedQueries.clear();
        }
        if (grid.failedQueries.contains(contact) || grid.failedQueries.size() >= 4096) return false;
        try { return query.getAsBoolean(); }
        catch (RuntimeException error) {
            grid.failedQueries.add(contact);
            if (foreignQueryFailures < Long.MAX_VALUE) foreignQueryFailures++;
            String detail = contact.at + " " + error.getClass().getSimpleName() + ": " + error.getMessage();
            lastForeignQueryFailure = detail.substring(0, Math.min(256, detail.length()));
            return false;
        }
    }

    /**
     * Runs one foreign discovery batch. The {@code discoveringForeign} flag
     * blocks re-entry: a foreign callback can call back into the engine, and a
     * nested batch would change the cursor and the index during the outer batch.
     */
    void discoverForeign(ServerLevel level, WorldGrid grid) {
        if (grid.discoveringForeign || !engine.currentWorld(level, grid)) return;
        grid.discoveringForeign = true;
        try {
            discoverForeignBatch(level, grid);
        } finally {
            grid.discoveringForeign = false;
        }
    }

    /**
     * Finds foreign FE blocks next to SI nodes, in bounded steps.
     *
     * <ol>
     *   <li>Rebuild {@code scanAnchors} when {@code scanDirty} is set, and reset
     *       the cursor to 0. 0.1.10.44: this starts one full pass. 0.1.11.0: an
     *       anchor edit ({@code sweepDirty}) rebuilds the list only; the new
     *       anchor's neighbours are queued in {@code foreignCandidates}.</li>
     *   <li>Once per tick: check up to 128 known contacts, and drop the invalid
     *       ones.</li>
     *   <li>0.1.10.44 (P-5): probe up to 128 positions that changed next to an
     *       anchor ({@code foreignCandidates}).</li>
     *   <li>Check the six neighbours of up to 128 anchors (during the full pass;
     *       after it, 8 anchors), starting at {@code scanCursor}. A neighbour
     *       becomes a contact when it is loaded, is not an SI node, and its FE
     *       adapter is valid.</li>
     * </ol>
     * <p>Each foreign callback can change the world. The method checks
     * {@code currentWorld} after the callbacks and stops when it is false.
     */
    void discoverForeignBatch(ServerLevel level, WorldGrid grid) {
        if (grid.scanDirty) {
            var anchors = new ArrayList<BlockPos>(grid.conductorOwners.keySet()); anchors.addAll(grid.machines.keySet());
            grid.scanAnchors = List.copyOf(anchors); grid.scanDirty = false; grid.scanCursor = 0;
            grid.foreignMisses.clear();   // 0.1.10.39: the grid changed: probe every neighbour again
            // 0.1.10.44 (P-5): one full pass, then the slow sweep; the pass covers every queued change
            grid.scanPassLeft = anchors.size();
            grid.foreignCandidates.clear();
            grid.anchorChunks.clear();
            // a neighbour in the next chunk (the anchor is on the chunk border)
            for (var anchor : anchors) WorldGrid.addAnchorChunks(grid.anchorChunks, anchor);
            grid.sweepDirty = false;
        } else if (grid.sweepDirty) {
            // 0.1.11.0: an anchor edit: the sweep list again, no full pass (the new anchors' neighbours are queued)
            var anchors = new ArrayList<BlockPos>(grid.conductorOwners.keySet()); anchors.addAll(grid.machines.keySet());
            grid.scanAnchors = List.copyOf(anchors); grid.sweepDirty = false;
        }
        // Maintenance is shared by START/END settlement and reachability queries.
        // Stale entries may wait for their turn; a foreign port is checked by valid()
        // before every commit, and its block is called only after the commit.
        if (grid.foreignMaintenanceTick != engine.server.getTickCount()) {
            grid.foreignMaintenanceTick = engine.server.getTickCount();
            // 0.1.10.39: a contact that became another mod's cable is dropped (ForeignEnergyCables)
            grid.foreign.maintain(128, (contact, adapter) -> foreignQuery(grid, contact,
                () -> adapter.isValid() && !ForeignEnergyCables.is(level, contact.at)));
        }
        if (!engine.currentWorld(level, grid)) return;
        // 0.1.10.44 (P-5): first the blocks that changed next to the grid (probed at once, also after a miss)
        for (int probed = 0; probed < FOREIGN_CANDIDATES_PER_TICK && !grid.foreignCandidates.isEmpty(); probed++) {
            var at = BlockPos.of(grid.foreignCandidates.removeFirstLong());
            for (var side : Direction.values()) {
                var anchor = at.relative(side.getOpposite());
                if (!grid.machines.containsKey(anchor) && !grid.conductorOwners.containsKey(anchor)) continue;
                grid.foreignMisses.remove(new ForeignContact(at, side.getOpposite()));
                if (!probeForeign(level, grid, anchor, side)) return;
            }
        }
        // count == 0 when there is no anchor, so the floorMod below never divides by 0.
        // 0.1.10.44 (P-5): 128 anchors per tick during the full pass, then the slow sweep
        int anchorCount = grid.scanAnchors.size();
        int count = Math.min(grid.scanPassLeft > 0 ? FOREIGN_PASS_ANCHORS : FOREIGN_SWEEP_ANCHORS, anchorCount);
        grid.scanPassLeft = Math.max(0, grid.scanPassLeft - count);
        for (int i = 0; i < count; i++) {
            // Normalize before advancing so a very long-running server can
            // cross Integer.MAX_VALUE without a negative index or a skipped
            // anchor.  Advancing from the normalized index preserves the
            // original round-robin order even when the in-memory cursor was
            // corrupted by an older build.
            int anchorIndex = Math.floorMod(grid.scanCursor, anchorCount);
            var anchor = grid.scanAnchors.get(anchorIndex);
            grid.scanCursor = anchorIndex + 1 == anchorCount ? 0 : anchorIndex + 1;
            for (var side : Direction.values()) if (!probeForeign(level, grid, anchor, side)) return;
        }
        engine.accessible(level, grid); // One refresh after the complete batch of external discovery callbacks.
    }

    /**
     * Probes the neighbour of {@code anchor} beyond face {@code side} for an FE contact and indexes a valid one.
     * 0.1.10.44 (P-5): the probe adapter looks up live; only an indexed adapter keeps capability caches.
     *
     * @return {@code false} when a callback unloaded the level or closed the engine (stop at once)
     */
    boolean probeForeign(ServerLevel level, WorldGrid grid, BlockPos anchor, Direction side) {
        var at = anchor.relative(side);
        if (!loaded(level, at) || grid.machines.containsKey(at) || grid.conductorOwners.containsKey(at)) return true;
        // 0.1.11.1: the grid-tie interface moves the energy of the block in front of it itself
        if (grid.machines.get(anchor) instanceof GridExchangePort tie && tie.exchangeFace() == side) return true;
        // loaded() returned true, so getChunkNow() is not null here.
        var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        var entity = chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK);
        // An unpublished native entity must never become a foreign callback route.
        if (ownedStorage(entity) != null && ownedStorage(entity).scexNetworkControlled()
            || entity instanceof IndependentTransformerBlockEntity
            || entity instanceof DemandEnergySource || entity instanceof IndependentSpecialCableBlockEntity) return true;
        // 0.1.10.39: never another mod's cable: the two networks would pass the same FE back and forth
        if (ForeignEnergyCables.is(chunk.getBlockState(at))) return true;
        var contact = new ForeignContact(at.immutable(), side.getOpposite());
        if (grid.foreign.containsKey(contact) || grid.foreign.size() >= 4096) return true;
        Long retry = grid.foreignMisses.get(contact);
        if (retry != null && retry > engine.server.getTickCount()) { com.miophas.singularity_iteration.core.runtime.PerfCounters.add(com.miophas.singularity_iteration.core.runtime.PerfCounters.Kind.FE_PROBES_SKIPPED); return true; }
        var adapter = new FECompatTile(level, at, side);
        com.miophas.singularity_iteration.core.runtime.PerfCounters.add(com.miophas.singularity_iteration.core.runtime.PerfCounters.Kind.FE_PROBES);
        boolean valid = foreignQuery(grid, contact, adapter::isValid);
        if (!engine.currentWorld(level, grid)) return false;
        if (valid) { grid.markChunk(at); grid.foreign.putIfAbsent(contact, adapter.retain()); grid.foreignMisses.remove(contact); }
        else {
            if (grid.foreignMisses.size() >= 16_384) grid.foreignMisses.clear();
            grid.foreignMisses.put(contact, engine.server.getTickCount() + 200L);
        }
        return true;
    }

    /**
     * Reachability needs connected components, not a shortest-path search.
     *
     * @param receiver the receiving block
     * @param input the face of {@code receiver} that must take the energy
     * @return {@code true} when an open output face of the source touches the
     *         receiver face directly, or when both touch conductors of one component
     */
    static boolean hasRoute(Port source, BlockPos receiver, Direction input, ConductorRegistry.Snapshot graph) {
        for (var emitter : source.emitterPositions()) for (var output : Direction.values()) {
            if ((source.outputs() & (1 << output.ordinal())) == 0) continue;
            var start = emitter.relative(output);
            if (start.equals(receiver) && input == output.getOpposite()) return true;
            var end = receiver.relative(input);
            if (!graph.contains(point(start)) || !graph.permits(point(start), output.getOpposite().ordinal())
                || !graph.contains(point(end)) || !graph.permits(point(end), input.getOpposite().ordinal())) continue;
            if (graph.componentOf(point(start)) == graph.componentOf(point(end))) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 0.1.11.1: foreign blocks as native ports
    /** FE handed to foreign blocks and taken from them since the start; EU dropped with retired staging cells. */
    long foreignHandedFe, foreignTakenFe;

    EnergyAmount foreignDropped = EnergyAmount.ZERO;

    /**
     * 0.1.11.1: brings the foreign ports up to date for a settlement in {@code frame}: one endpoint per foreign block of
     * {@code grid.foreign} (grouped again when the contact snapshot changed), a new endpoint for a new block entity, and
     * once per frame the snapshot of each block ({@link #snapshotForeign}). Then the staged balance of each block that
     * receives is handed to it ({@link #handForeign}): what it refused in an earlier tick.
     */
    void syncForeign(ServerLevel level, WorldGrid grid, long frame) {
        var contacts = grid.foreign.snapshot();
        if (contacts.isEmpty() && grid.foreignPorts.isEmpty()) { grid.foreignSource = contacts; return; }
        if (grid.foreignSource != contacts) {
            var faces = new LinkedHashMap<BlockPos, FECompatTile[]>();
            for (var entry : contacts)
                faces.computeIfAbsent(entry.getKey().at, ignored -> new FECompatTile[6])[entry.getKey().input.ordinal()] = entry.getValue();
            var iterator = grid.foreignPorts.values().iterator();
            while (iterator.hasNext()) {
                var endpoint = iterator.next();
                if (faces.containsKey(endpoint.at)) continue;
                handBeforeRetire(level, grid, endpoint);
                retireForeign(endpoint); iterator.remove();
            }
            for (var item : faces.entrySet()) {
                var endpoint = grid.foreignPorts.get(item.getKey());
                if (endpoint == null) {
                    var chunk = engine.portReader.readyChunk(level, item.getKey());
                    var tile = chunk == null ? null : chunk.getBlockEntity(item.getKey(), LevelChunk.EntityCreationType.CHECK);
                    if (tile == null) continue;
                    endpoint = new ForeignEndpoint(item.getKey(), tile);
                    grid.markChunk(endpoint.at);
                    grid.foreignPorts.put(endpoint.at, endpoint);
                }
                System.arraycopy(item.getValue(), 0, endpoint.adapters, 0, 6);
            }
            grid.foreignSource = contacts;
        }
        var stale = new ArrayList<ForeignEndpoint>();
        for (var endpoint : List.copyOf(grid.foreignPorts.values())) {
            if (!engine.currentWorld(level, grid)) return;
            if (endpoint.retired) continue;
            var chunk = engine.portReader.readyChunk(level, endpoint.at);
            if (chunk == null) continue;
            var tile = chunk.getBlockEntity(endpoint.at, LevelChunk.EntityCreationType.CHECK);
            if (tile != endpoint.tile) { stale.add(endpoint); continue; }
            if (endpoint.frame != frame) snapshotForeign(grid, endpoint, frame, chunk.getBlockState(endpoint.at));
            if (endpoint.hands() && FeLedger.fe(endpoint.held()) > 0) handForeign(level, grid, endpoint);
        }
        // a new block entity at the position: a new endpoint at the next contact snapshot (the contacts are probed again)
        for (var endpoint : stale) {
            if (grid.foreignPorts.get(endpoint.at) != endpoint) continue;
            retireForeign(endpoint); grid.foreignPorts.remove(endpoint.at);
            grid.foreignSource = null;
        }
    }

    /**
     * 0.1.11.1: the snapshot of a foreign block for one frame: its faces that receive and extract, its role (a battery,
     * by its state of charge), the FE it would take and give now (simulated), and the packet size of the frame. The
     * transfers of the previous frame are forgotten.
     */
    /** 0.1.11.276: a battery of another mod switches role after this many frames in a row with nothing to do. */
    static final int FOREIGN_IDLE_FRAMES = 3;

    void snapshotForeign(WorldGrid grid, ForeignEndpoint endpoint, long frame, BlockState state) {
        endpoint.frame = frame; endpoint.state = state;
        // 0.1.11.276: what the battery took and gave in the last frame decides its role (see below)
        boolean took = endpoint.deliveredFe > 0, gave = endpoint.extractedFe > 0;
        endpoint.deliveredFe = 0; endpoint.extractedFe = 0;
        int receive = 0, extract = 0, first = -1;
        for (int face = 0; face < 6; face++) {
            var adapter = endpoint.adapters[face];
            if (adapter == null) continue;
            var contact = new ForeignContact(endpoint.at, Direction.values()[face]);
            if (foreignQuery(grid, contact, adapter::canReceive)) receive |= 1 << face;
            if (foreignQuery(grid, contact, adapter::canExtract)) extract |= 1 << face;
            if (first < 0) first = face;
        }
        endpoint.receiveFaces = receive; endpoint.extractFaces = extract;
        if (receive != 0 && extract != 0) {
            // 0.1.11.276: a battery charges while there is surplus and supplies loads while they are short, like an SI storage
            // block: charging that took nothing (no surplus, or full) turns to supplying; supplying that gave nothing (no
            // load short of power) turns to charging. An empty battery stays charging and a full one supplying. Before, a 90 % / 10 % band held a battery at 60 % in
            // supplying even with surplus around. As a source it still supplies loads only (no battery-to-battery transfer).
            var adapter = endpoint.adapters[first];
            var contact = new ForeignContact(endpoint.at, Direction.values()[first]);
            long stored = foreignAmount(grid, contact, adapter::getEnergyStored);
            long capacity = foreignAmount(grid, contact, adapter::getMaxEnergyStored);
            boolean idle = endpoint.role == com.miophas.singularity_iteration.core.runtime.energy.engine.StorageHysteresis.Role.CHARGE ? !took && stored > 0
                : endpoint.role == com.miophas.singularity_iteration.core.runtime.energy.engine.StorageHysteresis.Role.DISCHARGE && !gave && stored < capacity;
            endpoint.idleFrames = idle ? endpoint.idleFrames + 1 : 0;
            if (endpoint.role == null) endpoint.role = com.miophas.singularity_iteration.core.runtime.energy.engine.StorageHysteresis.initial(stored, capacity);
            else if (endpoint.idleFrames >= FOREIGN_IDLE_FRAMES) {
                endpoint.role = endpoint.role == com.miophas.singularity_iteration.core.runtime.energy.engine.StorageHysteresis.Role.CHARGE ? com.miophas.singularity_iteration.core.runtime.energy.engine.StorageHysteresis.Role.DISCHARGE : com.miophas.singularity_iteration.core.runtime.energy.engine.StorageHysteresis.Role.CHARGE;
                endpoint.idleFrames = 0;
            }
            boolean charging = endpoint.role == com.miophas.singularity_iteration.core.runtime.energy.engine.StorageHysteresis.Role.CHARGE;
            endpoint.inputs = charging ? receive : 0;
            endpoint.outputs = charging ? 0 : extract;
        } else {
            endpoint.role = null;
            endpoint.inputs = receive; endpoint.outputs = extract;
        }
        int accept = 0, give = 0;
        for (int face = 0; face < 6; face++) {
            var adapter = endpoint.adapters[face];
            if (adapter == null) continue;
            var contact = new ForeignContact(endpoint.at, Direction.values()[face]);
            if ((endpoint.inputs & (1 << face)) != 0)
                accept = Math.max(accept, foreignAmount(grid, contact, () -> adapter.receiveEnergy(Integer.MAX_VALUE, true)));
            if ((endpoint.outputs & (1 << face)) != 0)
                give = Math.max(give, foreignAmount(grid, contact, () -> adapter.extractEnergy(Integer.MAX_VALUE, true)));
        }
        endpoint.acceptFe = accept; endpoint.extractFe = give;
        // the packet of the frame: a frozen allowance compares the packet policy, so it must not change while the frame lasts
        var potential = endpoint.potential();
        endpoint.packet = Math.max(1, potential.whole() + (potential.fraction() == 0 ? 0 : 1));
    }

    /**
     * 0.1.11.1: the SI ports with the foreign ports spread evenly among them, each list in its own order; an SI-only
     * list stays as it is. A window of the native pass takes up to {@code MAX_PLAN_RECEIVERS} receivers in this order.
     * Appended after the SI ports, the foreign receivers (storage class) formed windows of their own, and such a window
     * took the whole allowance of its sources while the loads of the other windows were short.
     */
    static <T> ArrayList<T> interleave(List<T> si, List<T> foreign) {
        var out = new ArrayList<T>(si.size() + foreign.size());
        int i = 0, j = 0;
        while (i < si.size() || j < foreign.size()) {
            // the next foreign port once the SI ports so far stand for its share of the list
            if (j < foreign.size() && (i == si.size() || (long) (j + 1) * si.size() <= (long) i * foreign.size())) out.add(foreign.get(j++));
            else out.add(si.get(i++));
        }
        return out;
    }

    /** 0.1.11.1: one port of the native pass for each foreign block in the settlement scope (in contact order). */
    List<Port> foreignPorts(ServerLevel level, WorldGrid grid, boolean prepareDemand) {
        if (grid.foreignPorts.isEmpty()) return List.of();
        var result = new ArrayList<Port>(grid.foreignPorts.size());
        for (var endpoint : grid.foreignPorts.values()) {
            if (endpoint.retired || endpoint.state == null || (endpoint.inputs | endpoint.outputs) == 0
                    || !participates(grid, endpoint.at) || engine.portReader.readyChunk(level, endpoint.at) == null || endpoint.tile.isRemoved()) continue;
            result.add(foreignPort(level, endpoint, prepareDemand));
        }
        return result;
    }

    /**
     * 0.1.11.1: the port of a foreign block now: its quote reads the staging cell; its capacity is what the block still
     * takes in this frame; a source offers the cell and (with {@code prepareDemand}) what the block still gives. One packet
     * per tick of the frame's packet size, partial packets allowed.
     */
    static Port foreignPort(ServerLevel level, ForeignEndpoint endpoint, boolean prepareDemand) {
        var cell = endpoint.cell.quote();
        long capacity = endpoint.capacity();
        var quote = new CustomEUEnergyStorage.NetworkQuote(level, endpoint.at, cell.amount(), capacity, 0, 0, endpoint.packet,
            endpoint.outputs != 0, true, cell);
        var potential = prepareDemand && endpoint.outputs != 0 ? endpoint.potential() : null;
        return new Port(endpoint.tile, endpoint.at, endpoint.state, null, quote, capacity, endpoint.inputs, endpoint.outputs,
            new EnergyPacketPolicy(endpoint.packet, 1, true), null, null, potential, endpoint.emitters, endpoint, null);
    }

    /**
     * 0.1.11.1: takes up to {@code need} EU (in whole FE, rounded up, at most what the block gives in this frame) from a
     * foreign block into its staging cell, for a planned debit. The FE above the debit stays in the cell. A refusal or a
     * failing callback takes less; the window is settled again with what the cell holds.
     */
    void takeForeign(WorldGrid grid, ForeignEndpoint endpoint, EnergyAmount need) {
        if (endpoint.retired || endpoint.outputs == 0 || endpoint.extractFe <= endpoint.extractedFe) return;
        long wanted = need.whole() * FeLedger.FE_PER_EU
            + (need.fraction() + EnergyAmount.UNITS / FeLedger.FE_PER_EU - 1) / (EnergyAmount.UNITS / FeLedger.FE_PER_EU);
        int want = (int) Math.min(endpoint.extractFe - (long) endpoint.extractedFe, wanted);
        int taken = 0;
        for (int face = 0; face < 6 && taken < want; face++) {
            var adapter = endpoint.adapters[face];
            if (adapter == null || (endpoint.outputs & (1 << face)) == 0) continue;
            int ask = want - taken;
            taken += Math.min(ask, foreignAmount(grid, new ForeignContact(endpoint.at, Direction.values()[face]),
                () -> adapter.extractEnergy(ask, false)));
        }
        if (taken == 0) return;
        endpoint.extractedFe += taken;
        foreignTakenFe += taken;
        com.miophas.singularity_iteration.core.runtime.PerfCounters.add(com.miophas.singularity_iteration.core.runtime.PerfCounters.Kind.FE_IMPORTED, taken);
        var got = FeLedger.eu(taken);
        // a callback removed the port (a chunk unload): the FE has no cell to go to
        if (endpoint.retired) { foreignDropped = foreignDropped.add(got); return; }
        var cell = endpoint.cell.quote();
        var escrow = new NetworkCell(got);
        if (!NetworkCell.commit(List.of(new NetworkCell.Write(escrow.quote(), EnergyAmount.ZERO),
                new NetworkCell.Write(cell, cell.exactAmount().add(got))), EnergyAmount.ZERO, () -> true))
            throw new IllegalStateException("Foreign staging cell changed during extraction");
    }

    /**
     * 0.1.11.1: hands the whole FE of a foreign block's staging cell to the block. What it refuses stays in the cell (the
     * room of the port counts it), as does the part below one FE. The FE leaves the SI balance (counted as handed).
     */
    void handForeign(ServerLevel level, WorldGrid grid, ForeignEndpoint endpoint) {
        if (endpoint.retired || endpoint.receiveFaces == 0) return;
        int fe = FeLedger.fe(endpoint.held());
        int handed = 0;
        for (int face = 0; face < 6 && handed < fe; face++) {
            var adapter = endpoint.adapters[face];
            if (adapter == null || (endpoint.receiveFaces & (1 << face)) == 0) continue;
            int offer = fe - handed;
            handed += Math.min(offer, foreignAmount(grid, new ForeignContact(endpoint.at, Direction.values()[face]),
                () -> adapter.receiveEnergy(offer, false)));
        }
        if (handed == 0) return;
        endpoint.deliveredFe += handed;
        foreignHandedFe += handed;
        com.miophas.singularity_iteration.core.runtime.PerfCounters.add(com.miophas.singularity_iteration.core.runtime.PerfCounters.Kind.FE_EXPORTED, handed);
        var paid = FeLedger.eu(handed);
        // a callback removed the port (a chunk unload): its cell was counted as dropped; this part reached the block
        if (endpoint.retired) { foreignDropped = foreignDropped.subtract(foreignDropped.min(paid)); return; }
        var cell = endpoint.cell.quote();
        if (!NetworkCell.commit(List.of(new NetworkCell.Write(cell, cell.exactAmount().subtract(paid))), paid, () -> true))
            throw new IllegalStateException("Foreign staging cell changed while handing FE");
        grid.balanceWrites++;
        grid.lastCommitted.add(endpoint.at);
    }

    /** 0.1.11.1: before a foreign port goes while its block is still there, the block gets what its cell holds. */
    void handBeforeRetire(ServerLevel level, WorldGrid grid, ForeignEndpoint endpoint) {
        if (endpoint.retired || endpoint.receiveFaces == 0 || FeLedger.fe(endpoint.held()) == 0) return;
        var chunk = engine.portReader.readyChunk(level, endpoint.at);
        if (chunk == null || chunk.getBlockEntity(endpoint.at, LevelChunk.EntityCreationType.CHECK) != endpoint.tile) return;
        handForeign(level, grid, endpoint);
    }

    /** 0.1.11.1: ends a foreign port; what its cell still holds is dropped and counted. */
    void retireForeign(ForeignEndpoint endpoint) {
        if (endpoint.retired) return;
        var held = endpoint.held();
        if (!held.isZero()) foreignDropped = foreignDropped.add(held);
        endpoint.retired = true;
        endpoint.cell.retire();
    }

    /** 0.1.11.1: one foreign call that returns an amount; a failure or a blocked contact gives 0 (see {@link #foreignQuery}). */
    int foreignAmount(WorldGrid grid, ForeignContact contact, java.util.function.IntSupplier call) {
        int[] amount = {0};
        if (!foreignQuery(grid, contact, () -> { amount[0] = call.getAsInt(); return true; })) return 0;
        return Math.max(0, amount[0]);
    }
}
