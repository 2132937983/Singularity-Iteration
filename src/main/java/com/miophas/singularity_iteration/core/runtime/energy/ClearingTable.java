// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyConductor;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.PathProfiles.IslandFacts;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.NativeOrigin;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteEndpoint;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RoutingView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FlowTree;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IslandClearing;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * 0.1.11.472: which cable runs of a grid are settled as a whole ({@link GridClearing}), and who hangs on them. It depends on
 * the routing view only, so it is made once per change of a cable or an endpoint, and a run whose cables and endpoints did
 * not change keeps its part (with what it learned about its losses).
 */
final class ClearingTable {
    /** A run with more than one window holds ({@link Routing#MAX_PLAN_SOURCES}, {@link Routing#MAX_PLAN_RECEIVERS}) is settled as a whole. */
    static final int SOURCES = Routing.MAX_PLAN_SOURCES, RECEIVERS = Routing.MAX_PLAN_RECEIVERS;
    /** A grid with more sources than this settles every run as a whole: its windows would not all fit in one tick. */
    static final int GRID_SOURCES = 1024;
    /** The most work (pools of one source x receivers) a run may need; above it stays with the windows. */
    private static final long ALONE_WORK = 2_000_000;

    final RoutingView view;
    final List<Member> members = new ArrayList<>();
    private final IdentityHashMap<Object, Member> byRun = new IdentityHashMap<>();
    /** The sources (by their place in the view) whose runs were all settled as a whole in the last pass: no window takes them. */
    BitSet taken = new BitSet();
    /** The blocks that more than one run, or a run and a window, can reach: read again after each transfer. */
    private final LongOpenHashSet shared = new LongOpenHashSet();

    private ClearingTable(RoutingView view) { this.view = view; }

    /** Whether more than one run, or a run and a window, reach the block at {@code at}. */
    boolean reached(BlockPos at) { return shared.contains(at.asLong()); }

    /** One run of cables and its endpoints, by their places in the lists of the view. */
    static final class Member {
        final ConductorRegistry.Run cables;
        final int[] sources, receivers;
        final IslandClearing.Plan plan;
        private final List<RouteEndpoint> endpoints;
        /** What the cables of the run need besides a limit check, for these {@code facts}. */
        IslandFacts facts;
        Cables special;
        /** Why the run went to the windows the last time, and until when it stays there. */
        GridClearing.Hold hold;
        long heldUntil = Long.MIN_VALUE;
        /** The game time when its cables last showed that they carry energy. */
        long passedAt = Long.MIN_VALUE / 2;

        Member(ConductorRegistry.Run cables, int[] sources, int[] receivers, IslandClearing.Plan plan, List<RouteEndpoint> endpoints) {
            this.cables = cables; this.sources = sources; this.receivers = receivers; this.plan = plan; this.endpoints = endpoints;
        }
    }

    /** The cables of a run that do something when energy passes, by their number in the run. */
    record Cables(int[] guardAt, IndependentSpecialCableBlockEntity[] guards, int[] detectorAt, IndependentSpecialCableBlockEntity[] detectors,
            int[] showingAt, IEnergyConductor[] showing, int[] bareAt, double[] absorbs, AABB bareBox) { }

    /** The table for {@code view}; {@code last} gives its unchanged runs. */
    static ClearingTable of(WorldGrid grid, RoutingView view, ClearingTable last) {
        var table = new ClearingTable(view);
        // the plans of the windows stay while the endpoint lists do, and they leave these sources out
        if (last != null && last.view.sources() == view.sources()) table.taken = last.taken;
        int count = view.sources().size();
        if (count <= SOURCES && view.sinks().size() <= RECEIVERS) return table;
        var graph = view.graph();
        // the runs that each source feeds
        var origins = new ArrayList<List<NativeOrigin>>(count);
        var feeding = new Int2ObjectLinkedOpenHashMap<IntArrayList>();
        for (int s = 0; s < count; s++) {
            var starts = NativeRoutePlan.origins(view.sources().get(s), s, graph, grid);
            origins.add(starts);
            for (var origin : starts) if (origin.component() >= 0) {
                var list = feeding.computeIfAbsent(origin.component(), ignored -> new IntArrayList());
                if (list.isEmpty() || list.getInt(list.size() - 1) != s) list.add(s);
            }
        }
        // the large ones, and every run that shares a source with one of them
        var chosen = new IntLinkedOpenHashSet();
        for (var run : feeding.int2ObjectEntrySet())
            if (count > GRID_SOURCES || run.getValue().size() > SOURCES || receivers(view, run.getIntKey()) > RECEIVERS) chosen.add(run.getIntKey());
        if (chosen.isEmpty()) return table;
        var open = new IntArrayList(chosen);
        while (!open.isEmpty()) for (int s : feeding.get(open.removeInt(open.size() - 1)))
            for (var origin : origins.get(s)) if (origin.component() >= 0 && chosen.add(origin.component())) open.add(origin.component());

        var home = new Long2IntOpenHashMap();   // block -> the only run that reaches it
        home.defaultReturnValue(-1);
        for (int run : chosen) {
            var member = member(table, last, origins, feeding.get(run), run);
            if (member == null) continue;
            table.members.add(member);
            table.byRun.put(member.cables.key(), member);
            for (int s : member.sources) table.reach(home, view.sources().get(s), run);
            for (int r : member.receivers) table.reach(home, view.sinks().get(r), run);
        }
        // what the windows can still reach: everything at the sources that are in no member
        var inside = new BitSet(count);
        for (var member : table.members) for (int s : member.sources) inside.set(s);
        var outsideRuns = new IntLinkedOpenHashSet();
        for (int s = inside.nextClearBit(0); s < count; s = inside.nextClearBit(s + 1)) {
            table.reach(home, view.sources().get(s), -2);
            for (var origin : origins.get(s)) {
                for (int r : view.contacts().at(origin.position())) table.reach(home, view.sinks().get(r), -2);
                if (origin.component() >= 0 && outsideRuns.add(origin.component()))
                    for (var contact : view.contacts().inComponent(origin.component())) table.reach(home, view.sinks().get(contact.receiver()), -2);
            }
        }
        return table;
    }

    private void reach(Long2IntOpenHashMap home, RouteEndpoint endpoint, int run) {
        long at = endpoint.position().asLong();
        int known = home.putIfAbsent(at, run);
        if (known != -1 && known != run) shared.add(at);
    }

    private static int receivers(RoutingView view, int run) {
        int count = 0, last = -1;
        for (var contact : view.contacts().inComponent(run)) if (contact.receiver() != last) { last = contact.receiver(); count++; }
        return count;
    }

    private static Member member(ClearingTable table, ClearingTable last, List<List<NativeOrigin>> origins, IntArrayList feeding, int run) {
        var view = table.view;
        int[] sources = feeding.toIntArray();
        ConductorRegistry.Run cables = null;
        for (var origin : origins.get(sources[0])) if (origin.component() == run) { cables = view.graph().run(origin.position()); break; }
        if (cables == null) return null;
        // each endpoint at its contact nearest to the root of the cable tree
        var tree = cables.tree();
        int[] sourceAt = new int[sources.length];
        Arrays.fill(sourceAt, -1);
        for (int i = 0; i < sources.length; i++) for (var origin : origins.get(sources[i])) if (origin.component() == run) {
            int at = cables.index(origin.position());
            if (sourceAt[i] < 0 || tree.prefix(at) < tree.prefix(sourceAt[i])) sourceAt[i] = at;
        }
        var receivers = new IntArrayList();
        var receiverAt = new IntArrayList();
        var place = new Int2IntOpenHashMap();
        place.defaultReturnValue(-1);
        for (var contact : view.contacts().inComponent(run)) {
            int at = cables.index(contact.position()), known = place.get(contact.receiver());
            if (known < 0) { place.put(contact.receiver(), receivers.size()); receivers.add(contact.receiver()); receiverAt.add(at); }
            else if (tree.prefix(at) < tree.prefix(receiverAt.getInt(known))) receiverAt.set(known, at);
        }
        // blocks that a source touches without a cable
        int[] own = new int[sources.length];
        int[][] touching = new int[sources.length][];
        var byPosition = new Long2IntOpenHashMap();
        byPosition.defaultReturnValue(-1);
        for (int i = 0; i < receivers.size(); i++) byPosition.put(view.sinks().get(receivers.getInt(i)).position().asLong(), i);
        long alone = 0;
        for (int i = 0; i < sources.length; i++) {
            var source = view.sources().get(sources[i]);
            own[i] = byPosition.get(source.position().asLong());
            IntArrayList touched = null;
            boolean only = false;
            for (var origin : origins.get(sources[i])) for (int r : view.contacts().at(origin.position())) {
                var sink = view.sinks().get(r);
                if (sink.position().equals(source.position()) || (sink.inputs() & 1 << (origin.output() ^ 1)) == 0) continue;
                int at = place.get(r);
                if (at < 0) { place.put(r, at = receivers.size()); receivers.add(r); receiverAt.add(-1); }
                only |= receiverAt.getInt(at) < 0;
                if (touched == null) touched = new IntArrayList();
                if (!touched.contains(at)) touched.add(at);
            }
            if (only) alone++;
            if (touched != null) touching[i] = touched.toIntArray();
        }
        if (receivers.isEmpty() || alone * receivers.size() > ALONE_WORK) return null;
        var endpoints = new ArrayList<RouteEndpoint>(sources.length + receivers.size());
        for (int s : sources) endpoints.add(view.sources().get(s));
        for (int r : receivers) endpoints.add(view.sinks().get(r));
        int[] to = receivers.toIntArray(), toAt = receiverAt.toIntArray();
        var old = last == null ? null : last.byRun.get(cables.key());
        if (old != null && same(old.endpoints, endpoints)) {
            var kept = new Member(old.cables, sources, to, old.plan, old.endpoints);
            kept.facts = old.facts; kept.special = old.special; kept.hold = old.hold; kept.heldUntil = old.heldUntil; kept.passedAt = old.passedAt;
            return kept;
        }
        int[] contacts = Arrays.copyOf(sourceAt, sources.length + to.length);
        System.arraycopy(toAt, 0, contacts, sources.length, to.length);
        var flow = FlowTree.of(tree, contacts);
        for (int i = 0; i < sourceAt.length; i++) sourceAt[i] = flow.nodeAt(sourceAt[i]);
        for (int i = 0; i < toAt.length; i++) if (toAt[i] >= 0) toAt[i] = flow.nodeAt(toAt[i]);
        return new Member(cables, sources, to, new IslandClearing.Plan(flow, sourceAt, toAt, own, touching), endpoints);
    }

    /** The same blocks with the same faces in the same order (the packets do not matter for the ways). */
    private static boolean same(List<RouteEndpoint> old, List<RouteEndpoint> next) {
        if (old.size() != next.size()) return false;
        for (int i = 0; i < old.size(); i++) {
            var a = old.get(i); var b = next.get(i);
            if (a != b && (a.tile() != b.tile() || !a.position().equals(b.position()) || a.inputs() != b.inputs() || a.outputs() != b.outputs()
                    || !a.emitters().equals(b.emitters()))) return false;
        }
        return true;
    }
}
