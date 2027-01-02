// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry.Position;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.478: which way the energy goes through the cables that somebody looks at, and how much of it: the mean of the last
 * two seconds for every link between two cables. It adds up what the settlements really carried, delivery by delivery, and
 * works out nothing of its own: two deliveries that pass each other on one link take away from each other.
 *
 * <p>A cable is measured only while it is watched ({@link #watch}). With nobody looking there are no cells, and a tick costs
 * one comparison.
 */
public final class FlowField {
    /** Ticks of one part of the window, and how many parts it has. A source that fills a packet every second tick shows an even flow. */
    public static final int PART = 10, PARTS = 4;

    private static final int ASK = -2;

    /** The links of one cable to its next ones toward +X, +Y and +Z. */
    private static final class Cell {
        final Position at;
        final double[] eu = new double[3 * PARTS];
        final long since;
        long until;
        /** Its number in its run, -1: not of it; below that: nobody has asked yet. */
        int index = ASK;
        Cell(Position at, long since) { this.at = at; this.since = since; }
    }

    private final Map<Position, Cell> cells = new HashMap<>();
    /** 0.1.11.487: the watched cables of each run, by identity. */
    private final Map<Object, List<Cell>> runs = new IdentityHashMap<>();
    private long ticks, state;
    /** Cables came or went since the runs were told apart. */
    private boolean mixed = true;

    public boolean active() { return !cells.isEmpty(); }
    public int size() { return cells.size(); }

    /** Measures {@code cables} until {@code until} (any clock that rises; {@link #advance} gets the same one). */
    public void watch(Iterable<Position> cables, long until) {
        for (var at : cables) {
            var cell = cells.computeIfAbsent(at, p -> { mixed = true; return new Cell(p, ticks); });
            cell.until = Math.max(cell.until, until);
        }
    }

    /** {@code eu} went from {@code from} to {@code to}, two cables beside each other. */
    public void step(Position from, Position to, double eu) {
        int axis = to.x() != from.x() ? 0 : to.y() != from.y() ? 1 : 2;
        boolean up = axis == 0 ? to.x() > from.x() : axis == 1 ? to.y() > from.y() : to.z() > from.z();
        var cell = cells.get(up ? from : to);
        if (cell != null) cell.eu[axis * PARTS + part()] += up ? eu : -eu;
    }

    /** {@code eu} went along a way that is told from the receiver back to the source, as {@link ConductorRegistry.Path#visit} does. */
    public void way(Consumer<Consumer<Position>> back, double eu) {
        back.accept(new Consumer<>() {
            private @Nullable Position last;
            @Override public void accept(Position at) {
                if (last != null) step(at, last, eu);
                last = at;
            }
        });
    }

    /**
     * 0.1.11.487: tells the watched cables apart by their run, before the runs of a tick are taken. {@code island}: the run of a cable ({@link ConductorRegistry#islandAt}); {@code state}:
     * any number that is another one once the runs may be others. Costs nothing while neither the runs nor the watched cables change.
     */
    public void sort(Function<Position, Object> island, long state) {
        if (!mixed && this.state == state) return;
        mixed = false;
        this.state = state;
        runs.clear();
        for (var cell : cells.values()) {
            cell.index = ASK;
            var run = island.apply(cell.at);
            if (run != null) runs.computeIfAbsent(run, r -> new ArrayList<>()).add(cell);
        }
    }

    /**
     * What one settlement carried through a whole run. A link counts when the cable farther from the root is watched: one
     * between two watched cables always does. Costs as much as there are watched cables of this run ({@link #sort}): neither what the run has nor what is watched of others counts. */
    public void take(ConductorRegistry.Run run, IslandFlow flow) {
        var mine = runs.get(run.key());
        if (mine == null || !run.isCurrent()) return;   // an edit ended it since
        var tree = run.tree();
        for (var cell : mine) {
            if (cell.index == ASK) cell.index = run.index(cell.at);
            // everything flows along the tree of the run, and each link of it belongs to the cable farther from the root
            int next = cell.index < 0 ? -1 : tree.parent[cell.index];
            double eu = next < 0 ? 0 : flow.net(cell.index);
            if (eu != 0) step(cell.at, run.position(next), eu);
        }
    }

    private int part() { return (int) (ticks / PART % PARTS); }

    /** A tick is over; {@code now}: the clock of {@link #watch}. */
    public void advance(long now) {
        if (++ticks % PART != 0) return;
        mixed |= cells.values().removeIf(cell -> cell.until < now);
        for (var cell : cells.values()) for (int axis = 0; axis < 3; axis++) cell.eu[axis * PARTS + part()] = 0;
    }

    /** EU a tick from the cable at {@code at} to the next one along {@code axis} (0: X, 1: Y, 2: Z); below zero: toward it. */
    public double flow(Position at, int axis) {
        var cell = cells.get(at);
        if (cell == null) return 0;
        long measured = Math.min(ticks - cell.since, ticks % PART + (PARTS - 1) * PART);
        if (measured <= 0) return 0;
        double sum = 0;
        for (int i = 0; i < PARTS; i++) sum += cell.eu[axis * PARTS + i];
        return sum / measured;
    }

    /** Whether {@code at} is measured, for this long already at least. */
    public boolean measured(Position at, int least) {
        var cell = cells.get(at);
        return cell != null && ticks - cell.since >= least;
    }

    public void clear() { cells.clear(); runs.clear(); mixed = true; }
}
