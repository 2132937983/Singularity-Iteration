// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.fuseLimit;

import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyConductor;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.OverloadEffects.ShockRoute;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * 0.1.11.400: the cables of a delivery path, condensed: loss, current limits, insulation and shock exposure. Kept per path, so
 * a delivery does not walk its cables again.
 */
final class PathProfiles {
    private final IndependentSiEnergy engine;

    PathProfiles(IndependentSiEnergy engine) { this.engine = engine; }

    /**
     * Complete a bounded source/receiver window before permitting any transfer.
     *
     * <p><b>Window.</b> The constructor selects the sources
     * {@code allSources[firstSource, nextSource)} (at most
     * {@value #MAX_PLAN_SOURCES}, and within the vertex limits), and up to
     * {@code receiverLimit} reachable sinks starting at reachable ordinal
     * {@code firstReceiver}. The sink window does not wrap. When it reaches the
     * last reachable sink, {@code nextReceiver} is 0.
     *
     * <p><b>Route table.</b> {@code grouped} maps domain key to entry key to a
     * pair of arrays, one slot per window sink: the best loss (milli-EU, -1 for
     * unreachable) and the path ({@code null} for a direct contact).
     *
     * <p><b>Resumption.</b> {@link #advance} fills the table one candidate at a
     * time. Its state is {@code originIndex}, {@code candidates},
     * {@code paths} and {@code candidateReady}. When a budget is empty, it
     * returns {@code false} with this state intact, and the next call continues
     * at the same candidate. A candidate is never recorded twice.
     *
     * <p><b>Bounds.</b>
     * <ul>
     *   <li>{@code packetLimit >= 1} and {@code receiverLimit >= 1}, else the
     *       constructor throws.</li>
     *   <li>{@code effectVertices * 2 * packetLimit * receiverLimit} is at most
     *       {@link Routing#MAX_NATIVE_PATH_VISITS_PER_TICK}. The effect work of one
     *       window therefore fits into a fresh tick.</li>
     *   <li>{@code 0 <= firstReceiver < count} when {@code count > 0}.</li>
     * </ul>
     *
     * <p>A plan holds routing identities only. It must be used only while
     * {@code graph} is the current snapshot and {@code portsGeneration} is the
     * current generation.
     */
    // ------------------------------------------------------------------ 0.1.10.7 performance
    /**
     * Cached path profiles per grid, and the wire positions they may hold together. 0.1.11.282: a full cache keeps what it
     * has and does not keep new profiles (until then it was cleared, which on a base with more paths than the limit dropped
     * every profile before its next use: a settlement rotation visits each path once, so a full clear never hit). After as
     * many profiles not kept as the limit, it is cleared once, so a base whose deliveries moved to other paths catches up.
     */
    static final int PATH_PROFILE_LIMIT = 32_768;

    static final long PATH_PROFILE_POSITIONS = 4_000_000L;

    /** Ticks before a path that could not be profiled (unloaded chunk, no block entity) is tried again. */
    static final int PATH_PROFILE_RETRY = 100;

    /**
     * 0.1.10.7: what one delivery path needs for its world effects, computed once per conductor
     * snapshot. Before, every delivery visited its path conductor by conductor, every tick, to test
     * the fuse, insulation and shock limits (and read the overload switches for each conductor);
     * a server profile put this at 14 % of the server thread. A profile keeps the lowest limits of
     * the path: a delivery at or below all of them has no effect, so it needs no visit. A delivery
     * above one of them, or a path whose conductors changed, is visited exactly as before.
     */
    /** 0.1.11.281: ticks between two refreshes of the powered state of a path's cables (a pass keeps a cable powered 20). */
    static final int PASS_REFRESH_TICKS = 10;

    static final class PathProfile {
        /** 0.1.11.281: the game time of the last refresh of this path's cables. */
        long passedAt = Long.MIN_VALUE / 2;
        /** The wire, in visit order (immutable positions). */
        final BlockPos[] positions;
        /** The conductor block entities of the wire, in visit order, and the same objects as block entities. */
        final IEnergyConductor[] conductors;
        final BlockEntity[] owners;
        /** Special cables on the wire (detector() is read at each delivery, it can change). */
        final IndependentSpecialCableBlockEntity[] specials;
        /** 0.1.10.22 (G5): the protective cables among them, in path order. */
        final IndependentSpecialCableBlockEntity[] guards;
        /** Lowest fuse limit, insulation breakdown and insulation absorption of the wire (infinity: none). */
        final double minFuse, minBreakdown, minAbsorption;
        /** The lowest of the fuse limits and breakdowns: the "weakest measured limit" of the old visit. */
        final double weakest;
        /** 0 for a profile; for a path that could not be profiled, the tick after which it is tried again. */
        long retryAfter;
        /** 0.1.11.0 (P-3): the island of the path; the profile is dropped when an edit ends it. */
        Object island;
        /** 0.1.10.44 (P-1): the wire index of each conductor and of each guard (the same order as {@code conductors} and {@code guards}). */
        final int[] conductorIndex, guardIndex;
        /** 0.1.10.44 (P-1): the shock range of the conductors (each centre +- 1.5 blocks, as {@code collectShockDamage}), or null for none. */
        final AABB shockBox;

        PathProfile(BlockPos[] positions, IEnergyConductor[] conductors, int[] conductorIndex, BlockEntity[] owners,
                    IndependentSpecialCableBlockEntity[] specials, int[] specialIndex, double minFuse, double minBreakdown, double minAbsorption) {
            this.positions = positions; this.conductors = conductors; this.owners = owners; this.specials = specials;
            this.conductorIndex = conductorIndex;
            int guardCount = 0;
            for (var special : specials) if (special.protective()) guardCount++;
            this.guards = new IndependentSpecialCableBlockEntity[guardCount]; this.guardIndex = new int[guardCount];
            for (int i = 0, g = 0; i < specials.length; i++) if (specials[i].protective()) { guards[g] = specials[i]; guardIndex[g++] = specialIndex[i]; }
            this.minFuse = minFuse; this.minBreakdown = minBreakdown; this.minAbsorption = minAbsorption;
            this.weakest = Math.min(minFuse, minBreakdown);
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (int index : conductorIndex) {
                var at = positions[index];
                minX = Math.min(minX, at.getX()); minY = Math.min(minY, at.getY()); minZ = Math.min(minZ, at.getZ());
                maxX = Math.max(maxX, at.getX()); maxY = Math.max(maxY, at.getY()); maxZ = Math.max(maxZ, at.getZ());
            }
            this.shockBox = conductorIndex.length == 0 ? null
                : new AABB(minX - 1.0, minY - 1.0, minZ - 1.0, maxX + 2.0, maxY + 2.0, maxZ + 2.0);
        }

        /** True when a delivery at {@code voltage} fuses, strips or shocks nothing on this path. */
        boolean quiet(double voltage, boolean meltdown, boolean shocking) {
            return (!meltdown || voltage <= minFuse && voltage <= minBreakdown) && (!shocking || voltage <= minAbsorption);
        }

        /**
         * 0.1.10.44 (P-1): the shock exposures of a delivery at {@code voltage}, as the path visit finds them: each conductor
         * before wire index {@code open} (the first guard that opens) whose live insulation absorbs less than the voltage.
         */
        void exposures(double voltage, int open, ShockRoute route, LinkedHashMap<ShockRoute, Map<BlockPos, Double>> shockPlan) {
            for (int i = 0; i < conductors.length && conductorIndex[i] < open; i++) {
                double absorption = conductors[i].getInsulationEnergyAbsorption();
                if (voltage > absorption)
                    shockPlan.computeIfAbsent(route, ignored -> new LinkedHashMap<>()).merge(positions[conductorIndex[i]], voltage - absorption, Math::max);
            }
        }

        /** True while every block entity of the profile is still in the world. */
        boolean live() {
            for (var owner : owners) if (owner.isRemoved()) return false;
            for (var special : specials) if (special.isRemoved()) return false;
            return true;
        }
    }

    /** 0.1.11.282: drops every path profile. */
    static void clearPathProfiles(WorldGrid grid) {
        grid.pathProfiles.clear();
        grid.profiledPositions = 0;
        grid.profilesNotKept = 0;
    }

    /** Drops the profiles and facts of the islands that an edit ended, once per snapshot. */
    void syncProfiles(WorldGrid grid, ConductorRegistry.Snapshot snapshot) {
        if (grid.profileSnapshot != snapshot) {
            // 0.1.11.0 (P-3): drop the profiles and facts of the islands that an edit ended (until 0.1.10.44: all of them)
            grid.pathProfiles.values().removeIf(profile -> {
                if (grid.conductors.isCurrentIsland(profile.island)) return false;
                grid.profiledPositions -= profile.positions.length;
                return true;
            });
            grid.conductorFacts.keySet().removeIf(island -> !grid.conductors.isCurrentIsland(island));
            grid.islandFacts.keySet().removeIf(island -> !grid.conductors.isCurrentIsland(island));
            grid.profileSnapshot = snapshot;
        }
    }

    /**
     * 0.1.11.283: what a delivery needs to know of a whole cable island to skip its path profile: whether every position is a
     * plain conductor (no special cable, no block entity missing) whose powered state shows nothing ({@link
     * IEnergyConductor#showsPower}), and the lowest limits of the island. A delivery at or below them has no world effect
     * on any path of the island, and no cable of it needs a pass call. {@code retryAfter}: an island that could not be read
     * now (a block entity missing) is read again after {@link #PATH_PROFILE_RETRY} ticks.
     */
    record IslandFacts(boolean plain, double weakest, double minAbsorption, long retryAfter) { }

    /** The facts of the island of {@code path}, read on first use. */
    IslandFacts islandFacts(ServerLevel level, WorldGrid grid, ConductorRegistry.Snapshot snapshot, ConductorRegistry.Path path) {
        return islandFacts(level, grid, snapshot, path.component(), path.componentSize(), path::visitComponent);
    }
    /** The facts of a whole run ({@link GridClearing}). */
    IslandFacts islandFacts(ServerLevel level, WorldGrid grid, ConductorRegistry.Snapshot snapshot, ConductorRegistry.Run run) {
        return islandFacts(level, grid, snapshot, run.key(), run.size(), run::visit);
    }
    private IslandFacts islandFacts(ServerLevel level, WorldGrid grid, ConductorRegistry.Snapshot snapshot, Object island, int size,
            java.util.function.Consumer<java.util.function.ObjIntConsumer<ConductorRegistry.Position>> conductors) {
        syncProfiles(grid, snapshot);
        var known = grid.islandFacts.get(island);
        long tick = engine.server.getTickCount();
        if (known != null && (known.retryAfter() == 0 || tick < known.retryAfter())) return known;
        var facts = grid.conductorFacts.computeIfAbsent(island, component -> new ConductorFact[size]);
        var at = new BlockPos.MutableBlockPos();
        double[] limits = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        boolean[] plain = {true}, complete = {true};
        conductors.accept((position, index) -> {
            if (!complete[0]) return;
            var fact = conductorFact(level, grid, facts, index, position, at);
            if (fact == null) { complete[0] = false; plain[0] = false; return; }
            if (fact.special() != null || fact.conductor() == null || fact.conductor().showsPower()) plain[0] = false;
            if (fact.fuse() != null) limits[0] = Math.min(limits[0], fact.fuse());
            if (fact.conductor() != null) {
                limits[1] = Math.min(limits[1], fact.conductor().getInsulationBreakdownEnergy());
                limits[2] = Math.min(limits[2], fact.conductor().getInsulationEnergyAbsorption());
            }
        });
        var built = new IslandFacts(plain[0], Math.min(limits[0], limits[1]), limits[2],
            complete[0] ? 0 : Math.max(1, tick + PATH_PROFILE_RETRY));
        grid.islandFacts.put(island, built);
        if (built.plain()) grid.sizing++;   // 0.1.11.285: windows over this island can be sized larger
        return built;
    }

    /** The profile of {@code path}, built on first use, or {@code null} when the path cannot be profiled now. */
    PathProfile pathProfile(ServerLevel level, WorldGrid grid, ConductorRegistry.Snapshot snapshot, ConductorRegistry.Path path) {
        syncProfiles(grid, snapshot);
        var key = path.key();
        var cached = grid.pathProfiles.get(key);
        long tick = engine.server.getTickCount();
        if (cached != null) {
            if (cached.retryAfter == 0) return cached;   // a profile
            if (tick < cached.retryAfter) return null;   // could not be profiled; not yet tried again
        }
        var built = buildPathProfile(level, grid, path);
        grid.profilesBuilt++;
        if (cached != null) {
            grid.pathProfiles.remove(key);
            grid.profiledPositions -= cached.positions.length;
        }
        int length = built == null ? 0 : built.positions.length;
        if (grid.pathProfiles.size() >= PATH_PROFILE_LIMIT || grid.profiledPositions + length > PATH_PROFILE_POSITIONS) {
            if (++grid.profilesNotKept < PATH_PROFILE_LIMIT) {
                if (built != null) built.island = path.component();
                return built;
            }
            clearPathProfiles(grid);
        }
        grid.profiledPositions += length;
        if (built == null) {
            var none = new PathProfile(new BlockPos[0], new IEnergyConductor[0], new int[0], new BlockEntity[0],
                new IndependentSpecialCableBlockEntity[0], new int[0], 0, 0, 0);
            none.retryAfter = Math.max(1, tick + PATH_PROFILE_RETRY);
            none.island = path.component();
            grid.pathProfiles.put(key, none);
            return null;
        }
        built.island = path.component();
        grid.pathProfiles.put(key, built);
        return built;
    }

    /**
     * 0.1.10.44 (P-2): what a path profile reads of one conductor position: the block entity (and its own position), the
     * conductor and special-cable views of it, and the fuse limit of the conductor type. The insulation limits are still read
     * from the conductor at each profile build.
     *
     * <p>A large grid has far more delivery paths than {@link #PATH_PROFILE_LIMIT} (a 16k-cable comb with 960 sources and
     * 3,840 sinks used 462,000 different paths in 15 s), so most deliveries there build a profile, and every conductor of the
     * path cost five hash lookups (type, special cable, fuse limit, chunk, block entity). A fact is read from an array by the
     * conductor's index in its component. Facts live as long as the profiles: until the conductor snapshot changes, a fuse or
     * strip, or a change of any conductor or special cable; a fact whose block entity was removed (also by a chunk unload) is
     * looked up again.
     */
    record ConductorFact(BlockPos pos, BlockEntity owner, IEnergyConductor conductor, IndependentSpecialCableBlockEntity special, Long fuse) { }

    /** The fact of {@code position}, looked up now when it is not kept; {@code null} when the position cannot be profiled now. */
    static ConductorFact conductorFact(ServerLevel level, WorldGrid grid, ConductorFact[] facts, int index,
                                               ConductorRegistry.Position position, BlockPos.MutableBlockPos at) {
        var fact = facts[index];
        if (fact != null && !fact.owner().isRemoved()) return fact;
        at.set(position.x(), position.y(), position.z());
        var type = grid.conductorTypes.get(at);
        if (type == null) return null;
        var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        if (chunk == null) return null;
        var be = chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK);
        // No block entity yet: the effect visit could see one later, so this path is not profiled now.
        if (be == null) return null;
        // A block entity that is no conductor (a switching or detector cable) has no insulation limits.
        fact = new ConductorFact(be.getBlockPos().equals(at) ? be.getBlockPos() : at.immutable(), be,
            be instanceof IEnergyConductor conductor ? conductor : null, grid.specialCables.get(at), fuseLimit(type));
        facts[index] = fact;
        return fact;
    }

    /** Visits the path once, as the effect visit does, and keeps its limits; {@code null} when not every conductor is loaded. */
    static PathProfile buildPathProfile(ServerLevel level, WorldGrid grid, ConductorRegistry.Path path) {
        int length = path.vertexCount();
        var positions = new ArrayList<BlockPos>(length);
        var conductors = new ArrayList<IEnergyConductor>(length);
        var conductorIndex = new it.unimi.dsi.fastutil.ints.IntArrayList(length);
        var owners = new ArrayList<BlockEntity>(length);
        var specials = new ArrayList<IndependentSpecialCableBlockEntity>();
        var specialIndex = new it.unimi.dsi.fastutil.ints.IntArrayList();
        double[] limits = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        boolean[] complete = {true};
        var at = new BlockPos.MutableBlockPos();
        var facts = grid.conductorFacts.computeIfAbsent(path.component(), component -> new ConductorFact[path.componentSize()]);
        path.visitIndexed((position, index) -> {
            if (!complete[0]) return;
            var fact = conductorFact(level, grid, facts, index, position, at);
            if (fact == null) { complete[0] = false; return; }
            positions.add(fact.pos());
            if (fact.special() != null) { specials.add(fact.special()); specialIndex.add(positions.size() - 1); }
            if (fact.fuse() != null) limits[0] = Math.min(limits[0], fact.fuse());
            owners.add(fact.owner());
            if (fact.conductor() != null) {
                conductors.add(fact.conductor()); conductorIndex.add(positions.size() - 1);
                limits[1] = Math.min(limits[1], fact.conductor().getInsulationBreakdownEnergy());
                limits[2] = Math.min(limits[2], fact.conductor().getInsulationEnergyAbsorption());
            }
        });
        if (!complete[0]) return null;
        return new PathProfile(positions.toArray(BlockPos[]::new), conductors.toArray(IEnergyConductor[]::new), conductorIndex.toIntArray(),
            owners.toArray(BlockEntity[]::new), specials.toArray(IndependentSpecialCableBlockEntity[]::new), specialIndex.toIntArray(),
            limits[0], limits[1], limits[2]);
    }
}
