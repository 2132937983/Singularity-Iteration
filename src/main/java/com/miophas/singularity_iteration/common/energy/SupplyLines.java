// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Category;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Block;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Found;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Run;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Type;
import com.miophas.singularity_iteration.common.machine.substation.SubstationBlockEntity;
import com.miophas.singularity_iteration.core.api.energy.ICableEnergyNode;
import com.miophas.singularity_iteration.core.api.energy.IColoredEnergyTile;
import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.PortTotals;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.474: reads the runs of cables for {@link SupplyChain}. A run is walked once for all machines on it. Its blocks are
 * read again after a second; the cables only after an edit somewhere in the level (or {@value #KEEP_TICKS} ticks). What a block
 * sends is the mean since the last read, so a transformer that works in bursts does not look full in one tick and idle in the
 * next. It lives for one question; the runs stay in a cache per level. Server thread only.
 */
final class SupplyLines implements SupplyChain.Reader {
    static final int MAX_CONDUCTORS = 32_768, READ_TICKS = 20, KEEP_TICKS = 200;
    private static final int MAX_CACHED = 262_144, EVERY_FACE = 63;
    private static final Direction[] SIDES = Direction.values();

    /** The totals of a block at a time, and its mean since the read before. */
    private record Sample(PortTotals totals, long tick, PortTotals mean) { }

    private static final class Line extends Run {
        long readAt, walkedAt, stamp;
        /** The blocks that touch the cables, with their faces that look at one. */
        final Long2IntLinkedOpenHashMap touching = new Long2IntLinkedOpenHashMap();
        Long2ObjectOpenHashMap<Sample> samples = new Long2ObjectOpenHashMap<>();
        @Nullable Found chain;
        /** 0.1.11.482: ways over these cables that somebody looks at, by their two ends. */
        final Map<Ends, List<BlockPos>> ways = new HashMap<>();
    }
    private record Ends(long from, long to) { }

    private static final Map<ServerLevel, Long2ObjectOpenHashMap<Line>> LINES = new WeakHashMap<>();

    private final ServerLevel level;
    private final @Nullable IndependentSiEnergy engine;
    private final Long2ObjectOpenHashMap<Line> lines;
    private final long now, stamp;

    SupplyLines(ServerLevel level, @Nullable IndependentSiEnergy engine) {
        this.level = level;
        this.engine = engine;
        lines = LINES.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        now = level.getGameTime();
        stamp = engine == null ? 0 : engine.layoutStamp(level);
    }

    /** Where the block at {@code pos} can get energy from, on any face. */
    Found around(BlockPos pos) { return from(runs(pos, EVERY_FACE)); }

    /** Where the block at {@code pos} can get energy from at its input side. */
    Found behind(BlockPos pos) { return from(runs(pos, inputs(pos))); }

    /** Whether a cable or an energy block touches the input side of {@code pos}. */
    boolean fed(BlockPos pos) { return !runs(pos, inputs(pos)).isEmpty(); }

    /** Whether the cables at {@code pos} also reach a storage block that has energy and is not full. */
    boolean storesBeside(BlockPos pos) {
        for (Run run : runs(pos, EVERY_FACE)) for (Block block : run.blocks) {
            if (block.type() != Type.STORAGE || block.empty()) continue;
            var store = NetworkWalker.store(level.getBlockEntity(BlockPos.of(block.at())));
            if (store != null && store.stored() < store.capacity()) return true;
        }
        return false;
    }

    /** 0.1.11.482: the way from the block at {@code pos} to {@code target}, or to its strongest source ({@link SupplyRoute#find}). */
    List<SupplyRoute.Hop> way(BlockPos pos, int faces, long target) { return SupplyRoute.find(pos.asLong(), runs(pos, faces), this, target); }

    /** 0.1.11.482: the corners of the cables between two blocks of a run. */
    List<BlockPos> corners(Run run, long from, long to) {
        if (!(run instanceof Line line)) return List.of();
        if (line.ways.size() > 64) line.ways.clear();
        return line.ways.computeIfAbsent(new Ends(from, to), e -> SupplyRoute.way(line.conductors, from, to));
    }

    /** 0.1.11.482: the machines on the runs at these faces of {@code pos} whose lamp says that they lack power. */
    List<BlockPos> starved(BlockPos pos, int faces, int most) {
        var out = new ArrayList<BlockPos>();
        for (Run run : runs(pos, faces)) {
            if (!(run instanceof Line line)) continue;
            int looked = 0;
            for (long key : line.touching.keySet()) {
                if (out.size() >= most || looked++ > 2048) break;
                BlockPos at = BlockPos.of(key);
                if (level.isLoaded(at) && level.getBlockEntity(at) instanceof AbstractEnergyBlockEntity m && !m.isPowerSource() && m.machineStatus() == MachineStatus.NO_POWER) out.add(at);
            }
        }
        return out;
    }

    /** 0.1.11.482: the first cable at these faces of {@code pos}, or null. */
    @Nullable BlockPos cable(BlockPos pos, int faces) {
        for (Direction side : SIDES) if ((faces & 1 << side.ordinal()) != 0) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && NetworkWalker.isConductor(level.getBlockEntity(next))) return next;
        }
        return null;
    }

    int inputFaces(BlockPos pos) { return inputs(pos); }
    int outputFaces(BlockPos pos) {
        var limits = engine == null ? null : engine.limits(level, pos);
        return limits == null ? 0 : limits.outputs();
    }

    private Found from(List<Run> start) {
        if (start.size() != 1 || !(start.getFirst() instanceof Line line) || line.conductors.isEmpty()) return SupplyChain.search(start, this);
        if (line.chain == null) line.chain = SupplyChain.search(start, this);
        return line.chain;
    }

    @Override public Collection<Run> inputs(Block block) {
        var at = BlockPos.of(block.at());
        // 0.1.11.477: what reaches a line through a substation comes from the lines of its other cabinets
        if (level.getBlockEntity(at) instanceof SubstationBlockEntity cabinet) {
            var out = new ArrayList<Run>();
            if (cabinet.station() != null) for (var other : cabinet.station().cabinets())
                if (other != cabinet && other.open()) for (Run run : runs(other.getBlockPos(), other.hubFaces())) if (!out.contains(run)) out.add(run);
            return out;
        }
        return runs(at, inputs(at));
    }

    private int inputs(BlockPos at) {
        var limits = engine == null ? null : engine.limits(level, at);
        return limits == null ? EVERY_FACE : limits.inputs();
    }

    /** The runs at the faces of the block at {@code pos}; what touches it without a cable is one run more. */
    private List<Run> runs(BlockPos pos, int faces) {
        var out = new ArrayList<Run>(2);
        Line direct = null;
        for (Direction side : SIDES) {
            if ((faces & 1 << side.ordinal()) == 0) continue;
            BlockPos next = pos.relative(side);
            BlockEntity be = level.isLoaded(next) ? level.getBlockEntity(next) : null;
            if (be == null) continue;
            if (NetworkWalker.isConductor(be)) {
                if (be instanceof ICableEnergyNode cable && cable.isDirectionBlocked(side.getOpposite())) continue;
                Line line = line(next);
                if (!out.contains(line)) out.add(line);
                continue;
            }
            if (direct == null) direct = new Line();
            touch(direct, be, next, side);
        }
        if (direct != null && (!direct.touching.isEmpty() || direct.open != SupplyChain.NOWHERE)) { read(direct); out.add(direct); }
        return out;
    }

    private Line line(BlockPos cable) {
        Line old = lines.get(cable.asLong());
        if (old != null && old.readAt <= now && now - old.readAt <= READ_TICKS) return old;
        if (old != null && old.stamp == stamp && stamp != 0 && old.walkedAt <= now && now - old.walkedAt <= KEEP_TICKS) { read(old); return old; }
        Line line = walk(cable);
        if (old != null) line.samples = old.samples;
        read(line);
        if (lines.size() + line.conductors.size() > MAX_CACHED) lines.clear();
        for (long at : line.conductors) lines.put(at, line);
        return line;
    }

    /** All cables that are connected to the one at {@code start}, and what touches them. */
    private Line walk(BlockPos start) {
        Line line = new Line();
        line.walkedAt = now;
        line.stamp = stamp;
        var queue = new LongArrayFIFOQueue();
        line.conductors.add(start.asLong());
        queue.enqueue(start.asLong());
        var next = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty()) {
            BlockPos at = BlockPos.of(queue.dequeueLong());
            BlockEntity from = level.getBlockEntity(at);
            if (from == null) continue;
            if (!level.shouldTickBlocksAt(ChunkPos.asLong(at))) line.unloaded = true;
            for (Direction side : SIDES) {
                if (from instanceof ICableEnergyNode cable && cable.isDirectionBlocked(side)) continue;
                next.setWithOffset(at, side);
                if (!level.isLoaded(next)) { line.unloaded = true; continue; }
                BlockEntity be = level.getBlockEntity(next);
                if (be == null) continue;
                if (!NetworkWalker.isConductor(be)) { touch(line, be, next, side); continue; }
                if (be instanceof ICableEnergyNode cable && cable.isDirectionBlocked(side.getOpposite())) continue;
                if ((from instanceof IColoredEnergyTile || be instanceof IColoredEnergyTile) && !IColoredEnergyTile.connects(from, be, side)) continue;
                if (line.conductors.size() < MAX_CONDUCTORS && line.conductors.add(next.asLong())) queue.enqueue(next.asLong());
            }
        }
        return line;
    }

    /** {@code be} at {@code at} lies {@code side} of a cable of the run. */
    private static void touch(Line line, BlockEntity be, BlockPos at, Direction side) {
        if (be instanceof IndependentSpecialCableBlockEntity special) {
            // a breaker, fuse or switch cable that does not conduct now
            if (line.open != SupplyChain.NOWHERE) return;
            line.open = at.asLong();
            var relay = special.relay();
            line.openDetail = relay == null ? 3 : switch (relay.state()) {
                case LOCKED_OUT -> 1;
                case BLOWN -> 2;
                default -> relay.autoReclose() && relay.recloseIn() > 0 ? 4 : 0;
            };
            return;
        }
        BlockEntity device = NetworkWalker.categorize(be) != null ? be : NetworkWalker.contactOwner(be, at);
        if (device == null || !NetworkWalker.touches(device, side.getOpposite())) return;
        long key = device.getBlockPos().asLong();
        line.touching.put(key, line.touching.get(key) | 1 << side.getOpposite().ordinal());
    }

    /** Reads what the blocks of a run do now. */
    private void read(Line line) {
        line.readAt = now;
        line.chain = null;
        line.blocks.clear();
        for (var entry : line.touching.long2IntEntrySet()) {
            BlockPos at = BlockPos.of(entry.getLongKey());
            BlockEntity be = level.isLoaded(at) ? level.getBlockEntity(at) : null;
            Category category = NetworkWalker.categorize(be);
            if (category == null) continue;
            Block block = switch (category) {
                case GENERATOR -> generator(line, be, at);
                case STORAGE -> store(line, be, at, entry.getIntValue());
                case TRANSFORMER -> transformer(line, at, entry.getIntValue());
                default -> null;
            };
            if (block != null) line.blocks.add(block);
        }
    }

    private Block generator(Line line, BlockEntity be, BlockPos at) {
        double sent = flow(line, at).spent();
        boolean idle = sent <= 0, remote = be instanceof IRemoteSwitchable s && s.isRemotelyDisabled();
        double spare = be instanceof AbstractGeneratorBlockEntity source && !remote ? Math.max(0, source.availableOutput() - sent) : 0;
        return new Block(at.asLong(), at.asLong(), Type.GENERATOR, name(be), true, idle, remote || idle && off(be), false, sent, 0, spare);
    }

    private @Nullable Block store(Line line, BlockEntity be, BlockPos at, int faces) {
        var store = NetworkWalker.store(be);
        if (store == null) return null;   // a part without its structure stores nothing
        var mean = flow(line, at);
        var limits = engine == null ? null : engine.limits(level, at);
        boolean held = limits != null && limits.held();   // it has no output side now: whatever touches it waits for its switch
        return new Block(at.asLong(), store.owner(), Type.STORAGE, name(store.owner() instanceof BlockEntity owner ? owner : be),
            limits == null || held || (limits.outputs() & faces) != 0, mean.spent() <= 0, held, store.stored() <= 0,
            mean.spent(), limits == null ? 0 : limits.send(), mean.in() - mean.spent(),
            engine != null && engine.dispatchRule(level, at).keeps(true, (int) (100 * store.stored() / Math.max(1, store.capacity()))));
    }

    private Block transformer(Line line, BlockPos at, int faces) {
        var mean = flow(line, at);
        var limits = engine == null ? null : engine.limits(level, at);
        return new Block(at.asLong(), at.asLong(), Type.TRANSFORMER, "", limits == null || (limits.outputs() & faces) != 0,
            mean.spent() <= 0, false, false, mean.spent(), limits == null ? 0 : limits.send(), 0);
    }

    /** What passed the block a tick since the last read; the last tick alone when this is the first one. */
    private PortTotals flow(Line line, BlockPos at) {
        if (engine == null) return PortTotals.NONE;
        long key = at.asLong();
        Sample last = line.samples.get(key);
        if (last != null && last.tick <= now && now - last.tick < READ_TICKS / 2) return last.mean;
        var totals = engine.totals(level, at);
        PortTotals mean;
        if (last != null && last.tick < now && now - last.tick <= KEEP_TICKS) mean = totals.since(last.totals).per(now - last.tick);
        else {
            var stats = engine.nodeStats(level, at);
            mean = stats == null ? PortTotals.NONE : new PortTotals(stats.energyIn(), stats.energyOut(), 0, stats.voltage());
        }
        line.samples.put(key, new Sample(totals, now, mean));
        return mean;
    }

    /** Whether an idle generator says that somebody stopped it. */
    private static boolean off(BlockEntity be) {
        if (!(be instanceof StatefulBlockEntity machine)) return false;
        try {
            for (var problem : machine.problems()) if (problem.severity() == MachineProblem.Severity.OFF) return true;
        } catch (RuntimeException ignored) {
            // the block itself reports the error in its own window; the grid only asks whether it is off
        }
        return false;
    }

    private static String name(BlockEntity be) { return BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString(); }
}
