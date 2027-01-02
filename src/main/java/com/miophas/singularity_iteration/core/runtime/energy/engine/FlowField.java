// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry.Position;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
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

    /** The links of one cable to its next ones toward +X, +Y and +Z. */
    private static final class Cell {
        final Position at;
        final double[] eu = new double[3 * PARTS];
        final long since;
        long until;
        /** The run that {@link #index} is a number of. */
        @Nullable Object run;
        int index;
        Cell(Position at, long since) { this.at = at; this.since = since; }
    }

    private final Map<Position, Cell> cells = new HashMap<>();
    private long ticks;

    public boolean active() { return !cells.isEmpty(); }
    public int size() { return cells.size(); }

    /** Measures {@code cables} until {@code until} (any clock that rises; {@link #advance} gets the same one). */
    public void watch(Iterable<Position> cables, long until) {
        for (var at : cables) {
            var cell = cells.computeIfAbsent(at, p -> new Cell(p, ticks));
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
     * What one settlement carried through a whole run. A link counts when the cable farther from the root is watched: one
     * between two watched cables always does. Costs as much as there are watched cables, not as the run has. */
    public void take(ConductorRegistry.Run run, IslandFlow flow) {
        if (!run.isCurrent()) return;   // an edit ended it since
        var tree = run.tree();
        for (var cell : cells.values()) {
            if (cell.run != run.key()) { cell.run = run.key(); cell.index = run.index(cell.at); }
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
        cells.values().removeIf(cell -> cell.until < now);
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

    public void clear() { cells.clear(); }
}
