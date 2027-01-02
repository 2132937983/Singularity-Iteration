// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry.Position;
import java.util.HashMap;
import java.util.Map;

/** How {@link FlowField} took a run from 0.1.11.478 to 486: every watched cable was asked for every run. Kept to measure against ({@code Stress}). */
public final class FlowFieldBefore {
    private static final class Cell {
        final Position at;
        final double[] eu = new double[3];
        Object run;
        int index;
        Cell(Position at) { this.at = at; }
    }

    private final Map<Position, Cell> cells = new HashMap<>();

    public void watch(Iterable<Position> cables) { for (var at : cables) cells.computeIfAbsent(at, Cell::new); }

    public void take(ConductorRegistry.Run run, IslandFlow flow) {
        if (!run.isCurrent()) return;
        var tree = run.tree();
        for (var cell : cells.values()) {
            if (cell.run != run.key()) { cell.run = run.key(); cell.index = run.index(cell.at); }
            int next = cell.index < 0 ? -1 : tree.parent[cell.index];
            double eu = next < 0 ? 0 : flow.net(cell.index);
            if (eu == 0) continue;
            var to = run.position(next);
            cell.eu[to.x() != cell.at.x() ? 0 : to.y() != cell.at.y() ? 1 : 2] += eu;
        }
    }
}
