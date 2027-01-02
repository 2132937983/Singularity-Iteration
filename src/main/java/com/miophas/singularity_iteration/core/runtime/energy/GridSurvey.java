// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.receiverLimit;
import static com.miophas.singularity_iteration.core.runtime.energy.SupplyProbes.isLoad;

import com.miophas.singularity_iteration.core.api.energy.grid.GridReading;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RoutingView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.LineMeter;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.474: what the engine knows about one run of cables, for screens and addons: who sends and takes on it, what passed in
 * the last second, what is still wanted, and which packet would burn something. It reads the lists of the last settlement and
 * walks no cables. It costs nothing while nobody asks.
 */
public final class GridSurvey {
    private GridSurvey() {}

    /** The sources and receivers of each run, by their places in the lists of one routing view. */
    static final class Lines {
        final RoutingView view;
        private final Int2ObjectOpenHashMap<IntArrayList> sources = new Int2ObjectOpenHashMap<>();

        private Lines(WorldGrid grid, RoutingView view) {
            this.view = view;
            for (int s = 0; s < view.sources().size(); s++)
                for (var origin : NativeRoutePlan.origins(view.sources().get(s), s, view.graph(), grid)) if (origin.component() >= 0) {
                    var list = sources.computeIfAbsent(origin.component(), ignored -> new IntArrayList(4));
                    if (list.isEmpty() || list.getInt(list.size() - 1) != s) list.add(s);
                }
        }
        IntArrayList sources(int run) { return sources.getOrDefault(run, NONE); }
        IntOpenHashSet receivers(int run) {
            var out = new IntOpenHashSet();
            for (var contact : view.contacts().inComponent(run)) out.add(contact.receiver());
            return out;
        }
        private static final IntArrayList NONE = new IntArrayList();
    }

    private static @Nullable Lines lines(WorldGrid grid) {
        var view = grid.routingView;
        if (view == null) return null;
        if (grid.lines == null || grid.lines.view != view) grid.lines = new Lines(grid, view);
        return grid.lines;
    }

    /** The reading of the run at {@code at}, or null without a working conductor there. */
    static @Nullable GridReading read(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, BlockPos at) {
        var place = point(at);
        var meter = grid.conductors.meterAt(place);
        if (meter == null) return null;
        var flow = grid.sampleTick == Long.MIN_VALUE ? LineMeter.Reading.NONE : meter.read(engine.server.getTickCount());
        int cables = grid.conductors.runSize(place);
        var lines = lines(grid);
        if (lines == null || !lines.view.graph().contains(place))
            return new GridReading(flow.arrived(), flow.lost(), flow.packet(), Double.POSITIVE_INFINITY, cables, 0, 0, 0, 0, 0, 0);
        int run = lines.view.graph().componentOf(place);
        int sources = 0, loads = 0;
        double stored = 0, capacity = 0, unmet = 0;
        Set<Object> stores = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int s : lines.sources(run)) {
            var port = grid.portTable.at(lines.view.sources().get(s).position());
            if (port == null) continue;
            if (!PortFacts.isStorage(port)) { sources++; continue; }
            if (!stores.add(store(port))) continue;
            stored += stored(port); capacity += capacity(port);
        }
        for (int r : lines.receivers(run)) {
            var port = grid.portTable.at(lines.view.sinks().get(r).position());
            if (port == null || port.tile() instanceof GridHub) continue;   // a substation is among the sources already
            if (PortFacts.isStorage(port)) {
                if (!stores.add(store(port))) continue;
                stored += stored(port); capacity += capacity(port);
                continue;
            }
            loads++;
            if (isLoad(port)) unmet += wanted(grid, port);
        }
        return new GridReading(flow.arrived(), flow.lost(), flow.packet(), limit(engine, level, grid, lines, place), cables, sources, loads, stores.size(), stored, capacity, unmet);
    }

    /** What a load would still take in the tick of its last settlement. */
    private static double wanted(WorldGrid grid, Port port) {
        var room = FairInputs.room(grid, port);
        var rated = port.foreign() == null ? FairInputs.ratedInput(grid, port) : null;
        return (rated == null ? room : room.min(rated)).toDouble();
    }

    private static Object store(Port port) {
        var pool = port.storage() == null ? null : port.storage().scexPool();
        return pool != null ? pool : port.tile() != null ? port.tile() : port;
    }
    private static double stored(Port port) {
        var pool = port.storage() == null ? null : port.storage().scexPool();
        return pool != null ? pool.stored() : port.quote().exactAmount().toDouble();
    }
    private static double capacity(Port port) {
        var pool = port.storage() == null ? null : port.storage().scexPool();
        return pool != null ? pool.capacity() : port.capacity();
    }

    private static double limit(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, Lines lines, ConductorRegistry.Position place) {
        var run = lines.view.graph().run(place);
        return run == null ? Double.POSITIVE_INFINITY : engine.profiles.islandFacts(level, grid, lines.view.graph(), run).weakest();
    }

    /**
     * A packet that would burn something: the source at {@code source} can push {@code packet} EU at once, more than the cable
     * (or the block at {@code victim}) bears.
     *
     * @param victim the machine that would explode, or null when a cable would melt
     */
    public record Hazard(BlockPos source, double packet, double limit, @Nullable BlockPos victim) { }

    /**
     * The worst hazard on the run at {@code at}, or null. A source with a small output still pushes a whole packet when its own
     * store filled up, so the packet that counts is the smaller of its voltage and its capacity. Without the risk in the
     * configuration there is no hazard. A cable that melts only for packets that go another way is not reported.
     */
    static @Nullable Hazard hazard(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, BlockPos at) {
        boolean melt = IndependentEnergyMode.enetCableMeltdown(), explode = IndependentEnergyMode.enetExplosions();
        var place = point(at);
        var lines = melt || explode ? lines(grid) : null;
        if (lines == null || !lines.view.graph().contains(place)) return null;
        int run = lines.view.graph().componentOf(place);
        Port loudest = null;
        double packet = 0;
        for (int s : lines.sources(run)) {
            var port = grid.portTable.at(lines.view.sources().get(s).position());
            if (port == null || port.foreign() != null || PortFacts.harmless(port)) continue;
            double most = Math.min(port.packet(), port.transformer() != null ? port.packet() : port.capacity());
            if (most > packet) { packet = most; loudest = port; }
        }
        if (loudest == null) return null;
        Hazard found = null;
        boolean thin = melt && packet > limit(engine, level, grid, lines, place);
        int looked = 0;
        for (int r : lines.receivers(run)) {
            var endpoint = lines.view.sinks().get(r);
            var port = grid.portTable.at(endpoint.position());
            if (port == null || port == loudest || port.position().equals(loudest.position())) continue;
            Long bears = explode ? receiverLimit(port) : null;
            if (bears != null && packet > bears && (found == null || found.victim() == null || bears < found.limit()))
                found = new Hazard(loudest.position(), packet, bears, port.position());
            // the thinnest cable of the run may be on a branch that leads nowhere: only a way that energy takes counts
            if (found == null && thin && looked++ < 32) {
                double weakest = weakestWay(engine, level, grid, lines, loudest, r);
                if (packet > weakest) found = new Hazard(loudest.position(), packet, weakest, null);
            }
        }
        return found;
    }

    private static double weakestWay(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, Lines lines, Port source, int receiver) {
        var graph = lines.view.graph();
        int s = -1;
        for (int i = 0; i < lines.view.sources().size() && s < 0; i++) if (lines.view.sources().get(i).position().equals(source.position())) s = i;
        if (s < 0) return Double.POSITIVE_INFINITY;
        for (var origin : NativeRoutePlan.origins(lines.view.sources().get(s), s, graph, grid)) {
            if (origin.component() < 0) continue;
            for (var contact : lines.view.contacts().inComponent(origin.component())) {
                if (contact.receiver() != receiver) continue;
                var index = graph.routesFrom(origin.position());
                if (!index.reaches(contact.vertex())) continue;
                var profile = engine.profiles.pathProfile(level, grid, graph, index.path(contact.vertex()));
                if (profile != null) return profile.weakest;
            }
        }
        return Double.POSITIVE_INFINITY;
    }

    /** 0.1.11.477: the run of cables at the first of {@code faces} of a block that has one, or -1. */
    static int run(WorldGrid grid, BlockPos at, int faces) {
        var view = grid.routingView;
        if (view == null) return -1;
        for (var side : PortFacts.SIDES) {
            if ((faces & 1 << side.ordinal()) == 0) continue;
            var next = point(at.relative(side));
            if (view.graph().contains(next) && view.graph().permits(next, side.getOpposite().ordinal())) return view.graph().componentOf(next);
        }
        return -1;
    }

    /**
     * 0.1.11.477: what a substation cabinet at {@code at} sees through {@code side}: the largest standard packet that every cable
     * and every block of its line bears, and how full the storage there is. It looks through everything on the run: not for every
     * tick. {@code station}: the number of its own station, whose other cabinets do not count.
     */
    static HubRule.Line hubLine(IndependentSiEnergy engine, ServerLevel level, WorldGrid grid, BlockPos at, Direction side, int station, long most) {
        var lines = lines(grid);
        if (lines == null) return HubRule.Line.NONE;
        int run = run(grid, at, 1 << side.ordinal());
        if (run < 0) {
            var port = grid.portTable.at(at.relative(side));
            if (port == null || port.tile() instanceof GridHub) return HubRule.Line.NONE;
            Long bears = receiverLimit(port);
            return line(HubRule.Line.TOUCHING, bears == null ? most : bears, most, List.of(port), station);
        }
        var ports = new ArrayList<Port>();
        double limit = limit(engine, level, grid, lines, point(at.relative(side)));
        for (int r : lines.receivers(run)) {
            var port = grid.portTable.at(lines.view.sinks().get(r).position());
            if (port == null) continue;
            Long bears = receiverLimit(port);
            if (bears != null) limit = Math.min(limit, bears);
            if (PortFacts.isStorage(port) || port.tile() instanceof GridHub) ports.add(port);
        }
        return line(run, limit, most, ports, station);
    }

    private static HubRule.Line line(int id, double limit, long most, List<Port> ports, int station) {
        int lowest = 100, highest = 0;
        for (var port : ports) {
            if (port.tile() instanceof GridHub hub) {
                // another station counts with what is behind it, a little less for each one on the way
                if (hub.hubStation() == station) continue;
                lowest = Math.min(lowest, hub.hubState().lowest() + 1);
                highest = Math.max(highest, hub.hubState().highest() - 1);
            } else if (PortFacts.isStorage(port)) {
                int fill = FairInputs.fill(port);
                boolean peak = FairInputs.peak(port);
                lowest = Math.min(lowest, peak ? DispatchRule.peakTakes(fill) : fill);
                if (!peak) highest = Math.max(highest, fill);
            }
        }
        return new HubRule.Line(id, HubRule.packet(limit, most), lowest, highest);
    }

    /**
     * What a block can do in one tick, as the settlement sees it.
     *
     * @param send the most EU that it sends; 0 for one that sends nothing
     * @param inputs its open input faces (bit i = {@code Direction} ordinal i)
     * @param outputs its open output faces
     * @param held it is a storage block whose output is switched off: it has no output face now
     */
    public record Limits(double send, int inputs, int outputs, boolean held) { }

    static @Nullable Limits limits(WorldGrid grid, BlockPos at) {
        var port = grid.portTable.at(at);
        // 0.1.11.477: a substation puts more modules to work when it needs them; its limit is all of them
        int packets = port == null ? 0 : port.tile() instanceof GridHub ? HubRule.MODULES : port.packets();
        return port == null ? null : new Limits(port.outputs() == 0 ? 0 : (double) port.packet() * packets, port.inputs(), port.outputs(),
            port.quote() != null && !port.quote().outputEnabled() && PortFacts.isStorage(port));
    }
}
