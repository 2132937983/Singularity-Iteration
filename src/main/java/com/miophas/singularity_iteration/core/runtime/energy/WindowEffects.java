// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.affectedEndpoints;
import static com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.PASS_REFRESH_TICKS;
import static com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.clearPathProfiles;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.fuseLimit;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.receiverLimit;

import com.miophas.singularity_iteration.core.api.energy.IOverloadFreeEnergySource;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyConductor;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.GridSamples.PendingWire;
import com.miophas.singularity_iteration.core.runtime.energy.OverloadEffects.ShockRoute;
import com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.PathProfile;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * 0.1.11.400: what the deliveries of one settlement window do on their way, collected before the commit and carried out after
 * it: the cables they power and pass, protective cables that open, cables that melt or lose their insulation, shocks, and
 * machines that explode. {@link #trace} changes nothing in the world.
 */
final class WindowEffects {
    private final IndependentSiEnergy engine;
    private final ServerLevel level;
    private final WorldGrid grid;
    private final ConductorRegistry.Snapshot snapshot;
    private final List<Port> sources, sinks;
    /** The switches, read once per window. */
    private final boolean meltdown = IndependentEnergyMode.enetCableMeltdown(), shocking = IndependentEnergyMode.enetShockDamage(),
        explosions = IndependentEnergyMode.enetExplosions();

    private final LinkedHashMap<BlockPos, ResourceLocation> melting = new LinkedHashMap<>(), stripping = new LinkedHashMap<>();
    private final LinkedHashMap<Port, Double> overloads = new LinkedHashMap<>();
    private final LinkedHashMap<ShockRoute, Map<BlockPos, Double>> shocks = new LinkedHashMap<>();
    private final LinkedHashSet<IEnergyConductor> powered = new LinkedHashSet<>();
    private final Set<PathProfile> poweredRuns = Collections.newSetFromMap(new IdentityHashMap<>());
    private final HashSet<IndependentSpecialCableBlockEntity> detectors = new HashSet<>();
    /** 0.1.10.22 (G5): the cables that open for an overvoltage, and whether a delivery passes one that is open already (0.1.11.34). */
    private final LinkedHashSet<IndependentSpecialCableBlockEntity> trips = new LinkedHashSet<>();
    private boolean throughOpenGuard;
    /** Per delivery: its wire for the meter samples (a {@code BlockPos[]} or a path, 0.1.11.283) and its protective cables, in path order. */
    private final Object[] wires;
    private final IndependentSpecialCableBlockEntity[][] guards;
    /** The packet limit of each sink, read once (it depends only on the sink). */
    private final Long[] limits;
    private final boolean[] limitKnown;
    private long wireVisits;

    // The delivery that trace() looks at: its voltage, the weakest limit on its path, and whether a protective cable opened
    // before its packet reached the cables and the machine behind it (they then get no overvoltage effect).
    private double voltage, weakest;
    private boolean guarded;
    /** The island of the last path and its facts: the deliveries of a window mostly run over one island. */
    private Object component;
    private PathProfiles.IslandFacts island;

    WindowEffects(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, ConductorRegistry.Snapshot snapshot, List<Port> sources, List<Port> sinks, int deliveries) {
        this.engine = engine; this.level = level; this.grid = grid; this.snapshot = snapshot; this.sources = sources; this.sinks = sinks;
        wires = new Object[deliveries];
        guards = new IndependentSpecialCableBlockEntity[deliveries][];
        limits = new Long[sinks.size()];
        limitKnown = new boolean[sinks.size()];
    }

    long wireVisits() { return wireVisits; }

    /**
     * Whether a protective cable holds this window back. 0.1.11.34 (cable audit W5): a protective cable that a packet exceeds
     * opens before the commit, and nothing of the window passes in this tick: the overvoltage was committed into the machine
     * before, only its effects were held back. The same for a delivery through a cable that is open already (it opened earlier
     * in this tick; the topology drops it at the next tick start, and the window then plans again without it).
     */
    boolean held() { return !trips.isEmpty() || throughOpenGuard; }
    void trip() { for (var trip : trips) engine.afterCommit(level, trip, trip::tripForVoltage); }

    /** Reads what delivery {@code index} does on {@code path} ({@code null}: source and sink touch). */
    void trace(int index, FairShareDistributor.Delivery delivery, ConductorRegistry.Path path) {
        var source = sources.get(delivery.source());
        // Effects use the packet that the source pushes on this path (see FairShareDistributor.Delivery).
        // A source's tier only caps its offer. A partial delivery is not a full packet.
        // 0.1.10.11: a debug source (IOverloadFreeEnergySource, the creative generator) never causes overload effects; its
        // deliveries are metered with their real voltage. 0.1.11.1: FE from a foreign block has no packet voltage.
        voltage = source.foreign() != null || source.tile() instanceof IOverloadFreeEnergySource free && free.ignoresOverload()
            ? 0 : delivery.voltage();
        weakest = Double.POSITIVE_INFINITY;
        guarded = false;
        if (path != null) tracePath(index, delivery, path);
        else if (!delivery.pathLoss().isZero()) throw new IllegalStateException("Direct delivery has conductor loss");
        int receiver = delivery.receiver();
        var sink = sinks.get(receiver);
        if (!limitKnown[receiver]) { limits[receiver] = receiverLimit(sink); limitKnown[receiver] = true; }
        // A delivery above the weakest cable limit or insulation on the path does not explode the sink (the cable burns
        // instead). This test does not depend on enetCableMeltdown().
        if (explosions && limits[receiver] != null && !guarded && voltage <= weakest && voltage > limits[receiver])
            overloads.merge(sink, voltage, Math::max);
    }

    /**
     * The cables of a path, with as little work as its voltage allows. 0.1.11.283: at or below the lowest limits of the whole
     * island, on an island of plain insulated cables, nothing happens on any path and no cable shows that it is powered: no
     * profile, no visit. 0.1.10.7: below every limit of its path, the profile of the path tells the same as a visit.
     * Otherwise each cable is visited.
     */
    private void tracePath(int index, FairShareDistributor.Delivery delivery, ConductorRegistry.Path path) {
        if (path.component() != component) {
            component = path.component();
            island = engine.profiles.islandFacts(level, grid, snapshot, path);
        }
        if (island.plain() && voltage <= island.weakest() && (!shocking || voltage <= island.minAbsorption())) {
            grid.quietIslandDeliveries++;
            wireVisits += path.vertexCount();
            weakest = island.weakest();
            wires[index] = path;
            return;
        }
        var profile = engine.profiles.pathProfile(level, grid, snapshot, path);
        if (profile != null && profile.quiet(voltage, meltdown, false) && profile.live()) {
            engine.settlement.pathProfileHits++;
            traceProfile(index, delivery, profile);
            return;
        }
        engine.settlement.pathSlowVisits++;
        if (profile != null && !profile.live() && grid.pathProfiles.remove(path.key()) != null)
            grid.profiledPositions -= profile.positions.length;
        traceCables(index, delivery, path);
    }

    private void traceProfile(int index, FairShareDistributor.Delivery delivery, PathProfile profile) {
        wireVisits += profile.positions.length;
        for (var special : profile.specials) if (special.detector()) detectors.add(special);
        int open = profile.positions.length;   // the wire index of the guard that opens (no shock from there on)
        if (profile.guards.length > 0) {
            guards[index] = profile.guards;
            for (int g = 0; g < profile.guards.length && !guarded; g++) if (opens(profile.guards[g])) open = profile.guardIndex[g];
        }
        // 0.1.10.44 (P-1): bare cable: the exposures come from the profile, only when a living entity is near the path
        if (shocking && voltage > profile.minAbsorption && profile.shockBox != null && engine.effects.livingNear(level, grid, profile.shockBox))
            profile.exposures(voltage, open, route(delivery), shocks);
        poweredRuns.add(profile);
        weakest = profile.weakest;
        wires[index] = profile.positions;
    }

    private void traceCables(int index, FairShareDistributor.Delivery delivery, ConductorRegistry.Path path) {
        var wire = new ArrayList<BlockPos>();
        var guarding = new ArrayList<IndependentSpecialCableBlockEntity>();
        path.visit(position -> {
            var at = new BlockPos(position.x(), position.y(), position.z());
            wire.add(at);
            var type = grid.conductorTypes.get(at);
            if (type == null) throw new IllegalStateException("Published conductor has no material identity");
            var special = grid.specialCables.get(at);
            if (special != null && special.detector()) detectors.add(special);
            if (special != null && special.protective()) {
                guarding.add(special);
                if (!guarded) opens(special);
            }
            Long limit = fuseLimit(type);
            if (limit != null) {
                weakest = Math.min(weakest, limit);
                if (meltdown && !guarded && voltage > limit) melting.put(at, type);
            }
            var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk == null || !(chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK) instanceof IEnergyConductor conductor)) return;
            powered.add(conductor);
            double breakdown = conductor.getInsulationBreakdownEnergy(), absorption = conductor.getInsulationEnergyAbsorption();
            weakest = Math.min(weakest, breakdown);
            if (meltdown && !guarded && !melting.containsKey(at) && voltage > breakdown) stripping.put(at, type);
            if (shocking && !guarded && voltage > absorption)
                shocks.computeIfAbsent(route(delivery), ignored -> new LinkedHashMap<>()).merge(at, voltage - absorption, Math::max);
        });
        wireVisits += wire.size();
        wires[index] = wire.toArray(BlockPos[]::new);
        if (!guarding.isEmpty()) guards[index] = guarding.toArray(IndependentSpecialCableBlockEntity[]::new);
    }

    /** Whether {@code guard} is open, or opens for this packet. The first one on a path guards all that is behind it. */
    private boolean opens(IndependentSpecialCableBlockEntity guard) {
        if (!guard.relay().conducts()) throughOpenGuard = true;   // opened earlier in this tick; the topology follows at the next
        else if (guard.voltageExceeded(voltage)) trips.add(guard);
        else return false;
        return guarded = true;
    }

    private ShockRoute route(FairShareDistributor.Delivery delivery) {
        return new ShockRoute(sources.get(delivery.source()).position(), sinks.get(delivery.receiver()).position());
    }

    /** After the commit: the meter samples and the energy through the protective cables of delivery {@code index}. */
    void sampleWires(int index, double received, double shown) {
        // 0.1.10.7: the wire samples wait until a meter reads (same order, same sums)
        if (wires[index] instanceof BlockPos[] positions) grid.pendingWires.add(new PendingWire(positions, null, received, shown));
        else if (wires[index] instanceof ConductorRegistry.Path route) grid.pendingWires.add(new PendingWire(null, route, received, shown));
        if (guards[index] != null) for (var guard : guards[index]) guard.carry(received, shown);
    }

    /** After the commit: the cables that show that they carry energy. */
    void powerCables() {
        // 0.1.11.32 (cable audit E-2): the callbacks run one by one; one that throws isolates the chunk of its block
        for (var conductor : powered) pass(conductor);
        // 0.1.11.281: a cable stays powered for 20 ticks after a pass, so a path refreshes its cables at most every
        // PASS_REFRESH_TICKS ticks (it did every tick, once per path: about sources x sinks x length calls with line loss)
        long now = level.getGameTime();
        for (var run : poweredRuns) {
            if (now - run.passedAt < PASS_REFRESH_TICKS && now >= run.passedAt) continue;
            run.passedAt = now;
            for (var conductor : run.conductors) pass(conductor);
        }
        for (var detector : detectors) engine.afterCommit(level, detector, detector::delivered);
    }

    /** {@link IEnergyConductor#onEnergyPass}, isolated like {@link IndependentSiEnergy#afterCommit}, without a lambda (it runs for every powered cable). */
    private void pass(IEnergyConductor conductor) {
        try { conductor.onEnergyPass(); }
        catch (RuntimeException error) { engine.callbackFailed(level, conductor instanceof BlockEntity be ? be.getBlockPos() : null, error); }
    }

    /** After the commit: shocks, melted cables, burnt insulation and exploded machines. */
    void strike() {
        if (shocks.isEmpty() && melting.isEmpty() && stripping.isEmpty() && overloads.isEmpty()) return;
        var positions = new HashSet<BlockPos>(melting.keySet());
        positions.addAll(stripping.keySet());
        for (var port : overloads.keySet()) positions.add(port.position());
        if (!positions.isEmpty()) grid.effectEndpoints.addAll(affectedEndpoints(grid, positions));
        shocks.forEach((route, exposures) -> engine.effects.collectShockDamage(level, grid, route, exposures));
        // 0.1.10.22 (G7): alarms for the monitoring panel
        if (!melting.isEmpty()) GridAlarms.record(level, GridAlarms.Type.CABLE_MELTED, melting.keySet().iterator().next(), melting.size(), 0);
        var removed = new HashSet<BlockPos>(engine.effects.fuseConductors(level, grid, melting));
        stripping.keySet().removeAll(melting.keySet());
        if (!stripping.isEmpty()) GridAlarms.record(level, GridAlarms.Type.INSULATION_BURNED, stripping.keySet().iterator().next(), stripping.size(), 0);
        removed.addAll(engine.effects.stripInsulation(level, grid, stripping));
        // 0.1.10.7: a fused or stripped conductor changes the limits of every path through it
        if (!melting.isEmpty() || !stripping.isEmpty()) { clearPathProfiles(grid); grid.conductorFacts.clear(); grid.islandFacts.clear(); }
        overloads.forEach((sink, packet) -> {
            try { engine.effects.overload(level, grid, sink, packet, removed); }
            catch (RuntimeException error) { engine.callbackFailed(level, sink.position(), error); }   // 0.1.11.32 (E-2): an overload handler
        });
        if (removed.isEmpty()) return;
        // Our own completed removals are already known this frame. Retire them together, so a later observer echo cannot delay
        // the measured next-END pause by an additional frame.
        grid.apply(grid.forget(removed::contains));
        // A blast during a START catch-up still schedules the next frame's END pause. Consuming a boolean in this same
        // frame's END had made later independent inputs one tick too early.
        grid.effectPauseFrame = engine.ticks + 2;
    }
}
