// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 0.1.11.474: where the power of a machine can come from, run of cables by run of cables. A run knows the blocks that touch it
 * and whether their output side looks at it. From there the search goes on only the way that energy can come: through a
 * transformer to the runs at its input side, and through an empty storage block to what charges it. Until 0.1.11.473 it went
 * through every transformer in both directions, so a machine on the input side of a wrong transformer saw "not enough power".
 * It knows no world: {@link PowerDiagnosis} reads the runs, and tests make them up.
 */
final class SupplyChain {
    private SupplyChain() {}

    enum Type { GENERATOR, STORAGE, TRANSFORMER }

    /**
     * A block that touches a run.
     *
     * @param at its place, and {@code owner} the store that it belongs to: ports of one structure share it
     * @param gives its output side looks at the run
     * @param idle a generator that sent nothing in the last tick
     * @param off it is switched off: a generator by a terminal, a signal or its own window; a storage block whose output is held back
     * @param empty a storage block without energy
     * @param kept 0.1.11.475: a storage block whose last energy is for critical loads only
     * @param sent what it sent in the last tick
     * @param limit the most that it sends in a tick, 0 when it has none
     * @param spare what a generator could send beyond that; what a storage block takes less what it gives
     */
    record Block(long at, Object owner, Type type, String name, boolean gives, boolean idle, boolean off, boolean empty, double sent, double limit, double spare, boolean kept) {
        Block(long at, Object owner, Type type, String name, boolean gives, boolean idle, boolean off, boolean empty, double sent, double limit, double spare) {
            this(at, owner, type, name, gives, idle, off, empty, sent, limit, spare, false);
        }
    }

    /** One run of cables (or the blocks that touch a machine without a cable). */
    static class Run {
        boolean unloaded;
        long open = NOWHERE;
        int openDetail;
        final List<Block> blocks = new ArrayList<>();
        final LongOpenHashSet conductors = new LongOpenHashSet();
    }

    static final long NOWHERE = Long.MIN_VALUE;

    /** The runs at the input side of a transformer or storage block. */
    interface Reader { Collection<Run> inputs(Block block); }

    /** What the search found. */
    static final class Found {
        boolean unloaded;
        long open = NOWHERE;
        int openDetail;
        int generators, storages, idleGenerators, emptyStorages, off;
        /** What the generators could send beyond what they send, and the same less what the storage gives now. */
        double room, spare;
        /** A block whose output side looks away from the machine, and the first transformer on the way that passes no more. */
        long turned = NOWHERE, full = NOWHERE;
        /** The storage blocks with energy: how many, how many of them send all they can, how many keep the rest for critical loads. */
        int giving, atLimit, kept;
        long limited = NOWHERE;
        final Map<String, Integer> idle = new LinkedHashMap<>();

        boolean supplying() { return generators > idleGenerators || giving > 0; }
    }

    /** From this share of its limit on, a block passes no more. */
    static final double FULL = 0.97;

    static Found search(Collection<Run> start, Reader reader) {
        var found = new Found();
        Set<Run> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        var queue = new ArrayDeque<Run>();
        for (Run run : start) if (seen.add(run)) queue.add(run);
        // a block is counted once; one that looks away from one run can still give to another
        var counted = new HashSet<Object>();
        var passed = new LongOpenHashSet();
        while (!queue.isEmpty()) {
            Run run = queue.poll();
            found.unloaded |= run.unloaded;
            if (found.open == NOWHERE && run.open != NOWHERE) { found.open = run.open; found.openDetail = run.openDetail; }
            for (Block b : run.blocks) {
                if (!b.gives()) {
                    if (found.turned == NOWHERE && b.type() != Type.GENERATOR) found.turned = b.at();
                    continue;
                }
                switch (b.type()) {
                    case GENERATOR -> {
                        if (!counted.add(b.owner())) continue;
                        found.generators++;
                        found.room += Math.max(0, b.spare());
                        found.spare += Math.max(0, b.spare());
                        if (b.off()) found.off++;
                        if (b.idle()) { found.idleGenerators++; found.idle.merge(b.name(), 1, Integer::sum); }
                    }
                    case STORAGE -> {
                        if (passed.add(b.at())) {
                            found.spare += b.spare();
                            if (!b.empty() && !b.off()) {
                                found.giving++;
                                if (b.kept()) found.kept++;
                                if (b.limit() > 0 && b.sent() >= FULL * b.limit()) { found.atLimit++; if (found.limited == NOWHERE) found.limited = b.at(); }
                            }
                            // an empty store: what charges it is what the machine waits for
                            if (b.empty()) go(reader, b, seen, queue);
                        }
                        if (!counted.add(b.owner())) continue;
                        found.storages++;
                        if (b.off() && !b.empty()) found.off++;
                        if (b.empty()) { found.emptyStorages++; found.idle.merge(b.name(), 1, Integer::sum); }
                    }
                    case TRANSFORMER -> {
                        if (!passed.add(b.at())) continue;
                        if (found.full == NOWHERE && b.limit() > 0 && b.sent() >= FULL * b.limit()) found.full = b.at();
                        go(reader, b, seen, queue);
                    }
                }
            }
        }
        return found;
    }

    private static void go(Reader reader, Block block, Set<Run> seen, ArrayDeque<Run> queue) {
        for (Run next : reader.inputs(block)) if (seen.add(next)) queue.add(next);
    }
}
