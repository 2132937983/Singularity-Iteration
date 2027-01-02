// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.multiblock.mega;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/**
 * 0.1.11.473: the bookkeeping of a {@link MegaSite}: what is known of every cell, zone by zone. It looks at a cell when the cell
 * changed, when its chunk came back, or in the slow round that finds edits nobody told about; never at all cells in one tick.
 * It knows no blocks: a {@link Probe} answers for a cell.
 */
final class ZoneSurvey {
    static final byte UNKNOWN = 0, GOOD = 1, WRONG = 2;

    interface Probe {
        /**
         * {@link #GOOD} or {@link #WRONG}, or {@link #UNKNOWN} when the chunk cannot be read after all: between the moment a chunk
         * leaves the level and the event that says so, it must not be loaded again just for a look.
         */
        byte look(int cell, long position);
    }

    /** The cells of one zone in one chunk: the cells {@code from} to {@code to}. */
    private static final class Slab {
        final int zone, from, to;
        int cursor;
        boolean away = true, queued;
        Slab(int zone, int from, int to) { this.zone = zone; this.from = from; this.to = to; }
    }

    final class Zone {
        final int first, end;
        int good, wrong, away;
        /** It was whole once: what is missing now is damage, not work still to do. */
        boolean finished;
        ZoneState shown = ZoneState.AWAY;
        Zone(int first, int end) { this.first = first; this.end = end; }
        int size() { return end - first; }
        ZoneState state() {
            return away > 0 ? ZoneState.AWAY : good == size() ? ZoneState.WHOLE : wrong > 0 && finished ? ZoneState.DAMAGED
                : good + wrong < size() ? ZoneState.CHECKING : ZoneState.BUILDING;
        }
    }

    private final long[] positions;
    private final byte[] known;
    final Zone[] zones;
    private final int[] zoneOf;
    private final Long2IntOpenHashMap index;
    private final Long2ObjectOpenHashMap<List<Slab>> chunks = new Long2ObjectOpenHashMap<>();
    private final ArrayDeque<Slab> queue = new ArrayDeque<>();
    private final LongLinkedOpenHashSet changed = new LongLinkedOpenHashSet();
    private int sweep;

    /** {@code zones[z]}: the cell positions of zone z, sorted by chunk; the cells are numbered in this order. */
    ZoneSurvey(long[][] cells) {
        int count = 0;
        for (long[] zone : cells) count += zone.length;
        positions = new long[count]; known = new byte[count]; zoneOf = new int[count];
        zones = new Zone[cells.length];
        index = new Long2IntOpenHashMap(count);
        index.defaultReturnValue(-1);
        int at = 0;
        for (int z = 0; z < cells.length; z++) {
            int first = at, from = at;
            for (int i = 0; i < cells[z].length; i++, at++) {
                long cell = cells[z][i];
                positions[at] = cell; zoneOf[at] = z;
                if (index.put(cell, at) >= 0) throw new IllegalArgumentException("Two zones share " + BlockPos.of(cell));
                if (i + 1 == cells[z].length || chunk(cells[z][i + 1]) != chunk(cell)) {
                    chunks.computeIfAbsent(chunk(cell), ignored -> new ArrayList<>(1)).add(new Slab(z, from, at + 1));
                    from = at + 1;
                }
            }
            zones[z] = new Zone(first, at);
        }
        for (var slabs : chunks.values()) for (var slab : slabs) zones[slab.zone].away++;
    }

    static long chunk(long position) { return ChunkPos.asLong(BlockPos.getX(position) >> 4, BlockPos.getZ(position) >> 4); }

    LongSet chunks() { return chunks.keySet(); }
    int cells() { return positions.length; }
    int cellAt(long position) { return index.get(position); }
    long position(int cell) { return positions[cell]; }
    byte known(int cell) { return known[cell]; }
    /** Cells that wait for a look. */
    boolean busy() { return !queue.isEmpty() || !changed.isEmpty(); }

    /** The chunk is loaded now: its cells may have changed while nobody looked, so they are looked at again. */
    void chunkHere(long chunk) {
        var slabs = chunks.get(chunk);
        if (slabs == null) return;
        for (var slab : slabs) {
            if (!slab.away) continue;
            slab.away = false;
            zones[slab.zone].away--;
            forget(slab);
            slab.cursor = slab.from;
            if (!slab.queued) { slab.queued = true; queue.add(slab); }
        }
    }

    /** The chunk is gone: what was known stays, as the last known state, and the zone is frozen. */
    void chunkAway(long chunk) {
        var slabs = chunks.get(chunk);
        if (slabs == null) return;
        for (var slab : slabs) if (!slab.away) { slab.away = true; zones[slab.zone].away++; }
    }

    private void forget(Slab slab) {
        var zone = zones[slab.zone];
        for (int cell = slab.from; cell < slab.to; cell++) {
            if (known[cell] == GOOD) zone.good--; else if (known[cell] == WRONG) zone.wrong--;
            known[cell] = UNKNOWN;
        }
    }

    /** A block changed: true when it is a cell of this building. */
    boolean blockChanged(long position) {
        if (index.get(position) < 0) return false;
        changed.add(position);
        return true;
    }

    private void look(int cell, Probe probe) {
        byte now = probe.look(cell, positions[cell]), before = known[cell];
        if (now == UNKNOWN) { chunkAway(chunk(positions[cell])); return; }
        if (now == before) return;
        var zone = zones[zoneOf[cell]];
        if (before == GOOD) zone.good--; else if (before == WRONG) zone.wrong--;
        if (now == GOOD) zone.good++; else zone.wrong++;
        known[cell] = now;
    }

    private boolean here(int cell) {
        for (var slab : chunks.get(chunk(positions[cell]))) if (cell >= slab.from && cell < slab.to) return !slab.away;
        return false;
    }

    /**
     * Looks at no more than {@code budget} cells, the changed ones first, and at {@code round} more of the slow round. Returns the
     * zones whose state changed.
     */
    BitSet tick(Probe probe, int budget, int round) {
        while (budget > 0 && !changed.isEmpty()) {
            int cell = index.get(changed.removeFirstLong());
            if (here(cell)) look(cell, probe);
            budget--;
        }
        while (budget > 0 && !queue.isEmpty()) {
            var slab = queue.peek();
            while (budget > 0 && !slab.away && slab.cursor < slab.to) { look(slab.cursor++, probe); budget--; }
            if (slab.away || slab.cursor >= slab.to) { queue.poll(); slab.queued = false; }
        }
        if (queue.isEmpty()) for (int i = 0; i < round && positions.length > 0; i++) {
            sweep = sweep + 1 < positions.length ? sweep + 1 : 0;
            if (here(sweep)) look(sweep, probe);
        }
        var news = new BitSet();
        for (int z = 0; z < zones.length; z++) {
            var zone = zones[z]; var state = zone.state();
            if (state == ZoneState.WHOLE) zone.finished = true;
            if (state != zone.shown) { zone.shown = state; news.set(z); }
        }
        return news;
    }

    /** Cells of {@code zone} that are known to be wrong, {@code most} at most. */
    long[] wrong(int zone, int most) {
        var out = new long[Math.min(most, zones[zone].wrong)];
        int n = 0;
        for (int cell = zones[zone].first; cell < zones[zone].end && n < out.length; cell++) if (known[cell] == WRONG) out[n++] = positions[cell];
        return Arrays.copyOf(out, n);
    }
}
