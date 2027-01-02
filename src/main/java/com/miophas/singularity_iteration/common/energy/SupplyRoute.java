// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.energy.SupplyChain.Block;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Run;
import com.miophas.singularity_iteration.common.energy.SupplyChain.Type;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.482: the way that energy takes to a machine, from the machine outwards: to the block that {@link PowerDiagnosis} names as the
 * reason, or to the source that gives most. It walks the runs of {@link SupplyChain} in the same order and only the way that energy
 * can come, so it cannot show a way that the diagnosis did not go. It knows no world.
 */
final class SupplyRoute {
    private SupplyRoute() { }

    /**
     * One step of the way.
     *
     * @param from the block nearer to the machine, at first the machine
     * @param to the next block; {@code block} what the run knows of it, null for an open breaker or switch
     * @param run the cables between them
     */
    record Hop(long from, long to, @Nullable Block block, Run run) { }

    private record Step(Run before, Block via) { }

    /** The way from {@code machine} to {@code target}, or to the strongest source when that is {@link SupplyChain#NOWHERE}; empty when there is none. */
    static List<Hop> find(long machine, Collection<Run> start, SupplyChain.Reader reader, long target) {
        Map<Run, Step> before = new IdentityHashMap<>();
        var queue = new ArrayDeque<Run>();
        for (Run run : start) if (before.putIfAbsent(run, new Step(null, null)) == null) queue.add(run);
        var passed = new LongOpenHashSet();
        Run at = null;
        Block end = null;
        search:
        while (!queue.isEmpty()) {
            Run run = queue.poll();
            if (target != SupplyChain.NOWHERE && run.open == target) { at = run; break; }
            for (Block b : run.blocks) {
                if (target != SupplyChain.NOWHERE ? b.at() == target
                        : b.gives() && b.sent() > 0 && b.type() != Type.TRANSFORMER && (end == null || b.sent() > end.sent())) {
                    at = run;
                    end = b;
                    if (target != SupplyChain.NOWHERE) break search;
                }
                if (!b.gives() || b.type() == Type.GENERATOR || b.type() == Type.STORAGE && !b.empty() || !passed.add(b.at())) continue;
                for (Run next : reader.inputs(b)) if (before.putIfAbsent(next, new Step(run, b)) == null) queue.add(next);
            }
        }
        if (at == null) return List.of();
        var out = new ArrayList<Hop>();
        long to = end == null ? target : end.at();
        Block block = end;
        for (Run run = at; run != null; ) {
            Step step = before.get(run);
            out.add(new Hop(step.via == null ? machine : step.via.at(), to, block, run));
            if (step.via != null) { to = step.via.at(); block = step.via; }
            run = step.before;
        }
        Collections.reverse(out);
        return out;
    }

    /** More cables than this are not searched for a way; the view then draws a straight line. */
    static final int MOST = 8192;

    /**
     * The corners of the shortest way over {@code cables} from one block to another, both included; empty when they do not both touch
     * these cables. Cables of one run that lie side by side count as joined.
     */
    static List<BlockPos> way(LongSet cables, long from, long to) {
        if (from == to) return List.of();
        var before = new Long2LongOpenHashMap();
        var queue = new LongArrayFIFOQueue();
        before.put(to, to);
        queue.enqueue(to);
        boolean found = false;
        while (!queue.isEmpty() && !found && before.size() < MOST) {
            long at = queue.dequeueLong();
            for (Direction side : Direction.values()) {
                long next = BlockPos.offset(at, side);
                if (next == from && at != to) { before.put(from, at); found = true; break; }
                if (cables.contains(next) && !before.containsKey(next)) { before.put(next, at); queue.enqueue(next); }
            }
        }
        if (!found) return List.of();
        var out = new ArrayList<BlockPos>();
        long last = from, at = before.get(from);
        out.add(BlockPos.of(from));
        while (at != to) {
            long next = before.get(at);
            if (!straight(last, at, next)) out.add(BlockPos.of(at));
            last = at;
            at = next;
        }
        out.add(BlockPos.of(to));
        return out;
    }

    /** By the coordinates: a packed position has no meaning of its own, and the difference of two changes where one of them passes zero. */
    private static boolean straight(long a, long b, long c) {
        return BlockPos.getX(c) - BlockPos.getX(b) == BlockPos.getX(b) - BlockPos.getX(a) && BlockPos.getY(c) - BlockPos.getY(b) == BlockPos.getY(b) - BlockPos.getY(a)
            && BlockPos.getZ(c) - BlockPos.getZ(b) == BlockPos.getZ(b) - BlockPos.getZ(a);
    }
}
