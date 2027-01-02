// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;

import com.miophas.singularity_iteration.core.api.energy.grid.GridReading;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry.Position;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.478: what one watcher sees of the grid round a place: the cables with the energy that goes through them, the runs
 * they belong to, and the blocks on them with what they take and give. Every number was measured by the settlement (the mean
 * of the last two seconds); nothing is guessed, and a number that nobody measured is not there.
 *
 * <p>One object for each watcher. It costs nothing while nobody calls {@link #look}: the cables are measured
 * ({@code FlowField}) for two seconds after the last call.
 */
public final class GridView {
    /** The nearest cables and blocks that one view holds. */
    public static final int CABLES = 2048, BLOCKS = 192;
    /** Ticks between two looks at which blocks there are, and how long the cables are measured after the last look. */
    private static final int SCAN = 40, HOLD = 40;
    /** Ticks after which the state of a run is read again; and looks between which the numbers of a block are taken. */
    private static final int READ = 20, LOOKS = 4;
    /** From this share of its limit on a block is at its limit (see {@code GridAnalysis}). */
    private static final double FULL = 0.97;

    public enum Kind { SOURCE, LOAD, STORE, TRANSFORMER, SUBSTATION }

    /** One run of cables; {@code hazard}: a packet on it that would burn something, or null. */
    public record Line(GridReading state, @Nullable GridSurvey.Hazard hazard) { }

    /**
     * One block on the cables.
     *
     * @param in EU a tick that it takes; out: EU a tick that leave it
     * @param most the most that it can send in a tick; 0: it sends nothing
     * @param fill how full a storage block is, in percent; -1 for any other
     * @param inputs its open input faces, outputs: its open output faces (bit i = {@code Direction} ordinal i)
     * @param full it gives all that it can, and a run behind it wants more: here it is too narrow
     */
    public record Block(BlockPos at, Kind kind, float in, float out, double most, int fill, int inputs, int outputs, boolean full) { }

    /** The contact of a cable with a block. flow: EU a tick from the block into the cable; below zero: out of the cable. */
    public record Joint(BlockPos cable, Direction side, int line, float flow) { }

    /** cut: there are more cables here than one view holds; it shows the nearest. */
    public record Frame(List<Stroke> strokes, List<Joint> joints, List<Line> lines, List<Block> blocks, boolean cut) {
        public static final Frame EMPTY = new Frame(List.of(), List.of(), List.of(), List.of(), false);
    }

    private record Link(Position from, Position to, int axis, int line) { }
    private record Contact(Position cable, Direction side, int line, BlockPos block) { }
    private record Sum(long tick, PortTotals totals) { }
    private record Known(long tick, Line line) { }

    private @Nullable ServerLevel level;
    private BlockPos from = BlockPos.ZERO;
    private long scanned = Long.MIN_VALUE / 2, revision = Long.MIN_VALUE;
    private List<BlockPos> blocks = List.of();
    private Set<Position> cables = Set.of();
    private List<Link> links = List.of();
    private List<Contact> contacts = List.of();
    /** The runs in view: a cable of each, nearest first. */
    private List<Position> runs = List.of();
    private boolean cut;
    private final Map<BlockPos, ArrayDeque<Sum>> sums = new HashMap<>();
    private final Map<Object, Known> known = new HashMap<>();
    private Frame told = Frame.EMPTY;

    /** The view from {@code at}, or null when it is what the last call gave. {@code fresh}: the watcher has nothing yet. */
    public @Nullable Frame look(ServerLevel level, BlockPos at, int reach, boolean fresh) {
        var engine = IndependentSiEnergy.current(level.getServer());
        var grid = engine == null ? null : engine.worlds.get(level);
        var frame = grid == null || reach <= 0 ? Frame.EMPTY : frame(engine, level, grid, at, reach);
        if (!fresh && frame.equals(told)) return null;
        return told = frame;
    }

    private Frame frame(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, BlockPos at, int reach) {
        long now = engine.server.getTickCount();
        if (this.level != level) { sums.clear(); known.clear(); }
        boolean moved = this.level != level || from.distSqr(at) > 36;
        if (moved || now - scanned >= SCAN || now < scanned || revision != grid.conductors.revision()) {
            this.level = level; from = at.immutable(); scanned = now; revision = grid.conductors.revision();
            scan(level, grid, reach);
        }
        grid.flows.watch(cables, now + HOLD);

        var lines = new ArrayList<Line>();
        for (var run : runs) lines.add(line(engine, level, grid, run, now));
        var seen = new ArrayList<Block>();
        for (var place : blocks) {
            var block = block(engine, level, grid, place, now);
            if (block != null) seen.add(block);
        }
        var strokes = new ArrayList<Stroke>(links.size());
        var into = new HashMap<Position, Double>();   // what a cable gives its neighbours more than it gets from them
        for (var link : links) {
            double eu = grid.flows.flow(link.from, link.axis);
            if (eu != 0) { into.merge(link.from, eu, Double::sum); into.merge(link.to, -eu, Double::sum); }
            strokes.add(new Stroke(link.from.x(), link.from.y(), link.from.z(), link.axis, 1, link.line, Strokes.figures(eu)));
        }
        return new Frame(List.copyOf(Strokes.join(strokes, 31)), joints(seen, into), List.copyOf(lines), List.copyOf(seen), cut);
    }

    /** A cable that touches one block only gets from it or gives it what goes on through the cables; with several, each block shows its own numbers. */
    private List<Joint> joints(List<Block> seen, Map<Position, Double> into) {
        var byPlace = new HashMap<BlockPos, Block>();
        for (var block : seen) byPlace.put(block.at, block);
        var at = new HashMap<Position, Integer>();
        var faces = new HashMap<BlockPos, Integer>();
        for (var c : contacts) { at.merge(c.cable, 1, Integer::sum); faces.merge(c.block, 1, Integer::sum); }
        var out = new ArrayList<Joint>(contacts.size());
        for (var c : contacts) {
            var block = byPlace.get(c.block);
            if (block == null) continue;
            double flow;
            if (at.get(c.cable) == 1) flow = into.getOrDefault(c.cable, 0.0);
            else {
                int face = 1 << c.side.getOpposite().ordinal();
                double gives = (block.outputs & face) == 0 ? 0 : block.out, takes = (block.inputs & face) == 0 ? 0 : block.in;
                flow = (gives >= takes ? gives : -takes) / faces.get(c.block);
            }
            out.add(new Joint(new BlockPos(c.cable.x(), c.cable.y(), c.cable.z()), c.side, c.line, Strokes.figures(flow)));
        }
        return List.copyOf(out);
    }

    // ------------------------------------------------------------------ which blocks there are
    private void scan(ServerLevel level, WorldGrid grid, int reach) {
        var wires = new ArrayList<BlockPos>();
        var ends = new ArrayList<BlockPos>();
        double far = (double) reach * reach;
        for (int cx = from.getX() - reach >> 4; cx <= from.getX() + reach >> 4; cx++) for (int cz = from.getZ() - reach >> 4; cz <= from.getZ() + reach >> 4; cz++) {
            var chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                var at = be.getBlockPos();
                if (at.distSqr(from) > far) continue;
                if (grid.conductorOwners.containsKey(at)) wires.add(at);
                else if (grid.portTable.at(at) != null) ends.add(at);
            }
        }
        var nearest = Comparator.comparingDouble((BlockPos p) -> p.distSqr(from)).thenComparing(Comparator.naturalOrder());
        wires.sort(nearest);
        ends.sort(nearest);
        cut = wires.size() > CABLES || ends.size() > BLOCKS;
        cables = new LinkedHashSet<>();
        for (var wire : wires.subList(0, Math.min(CABLES, wires.size()))) cables.add(point(wire));
        blocks = List.copyOf(ends.subList(0, Math.min(BLOCKS, ends.size())));
        sums.keySet().retainAll(new HashSet<>(blocks));
        connect(grid);
    }

    private void connect(WorldGrid grid) {
        // a source of several blocks sends through the faces of each
        var owners = new HashMap<BlockPos, BlockPos>();
        for (var at : blocks) {
            var port = grid.portTable.at(at);
            if (port != null) for (var part : port.emitterPositions()) owners.putIfAbsent(part, at);
            owners.put(at, at);
        }
        var numbers = new HashMap<Object, Integer>();
        var first = new ArrayList<Position>();
        links = new ArrayList<>();
        contacts = new ArrayList<>();
        var graph = grid.conductors.snapshot();
        for (var at : cables) {
            var island = graph.island(at);
            if (island == null) continue;   // it conducts nothing now
            int line = numbers.computeIfAbsent(island, ignored -> { first.add(at); return first.size() - 1; });
            for (var side : PortFacts.SIDES) {
                if (!graph.permits(at, side.ordinal())) continue;
                var next = new Position(at.x() + side.getStepX(), at.y() + side.getStepY(), at.z() + side.getStepZ());
                if (graph.contains(next)) {
                    if (side.getAxisDirection() == Direction.AxisDirection.POSITIVE && cables.contains(next) && graph.permits(next, side.getOpposite().ordinal()))
                        links.add(new Link(at, next, side.getAxis().ordinal(), line));
                    continue;
                }
                var owner = owners.get(new BlockPos(next.x(), next.y(), next.z()));
                var port = owner == null ? null : grid.portTable.at(owner);
                if (port != null && ((port.inputs() | port.outputs()) & 1 << side.getOpposite().ordinal()) != 0) contacts.add(new Contact(at, side, line, owner));
            }
        }
        runs = first;
        known.keySet().removeIf(run -> !numbers.containsKey(run));
    }

    // ------------------------------------------------------------------ what is so
    private Line line(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, Position cable, long now) {
        var run = grid.conductors.islandAt(cable);
        var last = run == null ? null : known.get(run);
        if (last != null && now - last.tick < READ && now >= last.tick) return last.line;
        var at = new BlockPos(cable.x(), cable.y(), cable.z());
        var state = GridSurvey.read(engine, level, grid, at);
        var line = new Line(state == null ? NOTHING : rounded(state), GridSurvey.hazard(engine, level, grid, at));
        if (run != null) known.put(run, new Known(now, line));
        return line;
    }

    private static final GridReading NOTHING = new GridReading(0, 0, 0, Double.POSITIVE_INFINITY, 0, 0, 0, 0, 0, 0, 0);

    private static GridReading rounded(GridReading r) {
        return new GridReading(Strokes.figures(r.arrived()), Strokes.figures(r.lost()), r.packet(), r.packetLimit(), r.cables(), r.sources(), r.loads(), r.stores(),
            Strokes.figures(r.stored()), r.capacity(), Strokes.figures(r.unmet()));
    }

    private @Nullable Block block(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, BlockPos at, long now) {
        var port = grid.portTable.at(at);
        var limits = GridSurvey.limits(grid, at);
        if (port == null || limits == null) return null;
        var totals = engine.totals(level, at);
        var past = sums.computeIfAbsent(at, ignored -> new ArrayDeque<>());
        while (past.size() > LOOKS) past.removeFirst();
        var first = past.peekFirst();
        var rate = first == null || now <= first.tick ? PortTotals.NONE : totals.since(first.totals).per(now - first.tick);
        if (past.isEmpty() || past.peekLast().tick < now) past.addLast(new Sum(now, totals));
        boolean store = PortFacts.isStorage(port);
        var kind = port.tile() instanceof GridHub ? Kind.SUBSTATION : port.transformer() != null ? Kind.TRANSFORMER : store ? Kind.STORE
            : limits.send() > 0 && limits.outputs() != 0 ? Kind.SOURCE : Kind.LOAD;
        boolean passes = kind != Kind.SOURCE && kind != Kind.LOAD;
        boolean full = passes && limits.send() > 0 && rate.spent() >= FULL * limits.send() && wanted(engine, level, grid, at, limits.outputs(), now);
        return new Block(at, kind, Strokes.figures(rate.in()), Strokes.figures(rate.spent()), limits.send(), store ? FairInputs.fill(port) : -1, limits.inputs(), limits.outputs(), full);
    }

    /** Whether a run behind one of {@code faces} has loads that wanted more. */
    private boolean wanted(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, BlockPos at, int faces, long now) {
        for (var side : PortFacts.SIDES) {
            if ((faces & 1 << side.ordinal()) == 0) continue;
            var next = point(at.relative(side));
            if (grid.conductors.islandAt(next) != null && !line(engine, level, grid, next, now).state.supplied()) return true;
        }
        return false;
    }
}
