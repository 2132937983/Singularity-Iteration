// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 0.1.11.478: the cables of a line as few straight strokes, for who draws them: a cable that runs on with the same flow is one stroke. */
public final class Strokes {
    private Strokes() { }

    /**
     * {@code length} links from the cable at x, y, z along {@code axis} (0: X, 1: Y, 2: Z).
     *
     * @param line which run of cables it belongs to
     * @param flow EU a tick toward the far end; below zero: toward its start
     */
    public record Stroke(int x, int y, int z, int axis, int length, int line, float flow) {
        private int along() { return axis == 0 ? x : axis == 1 ? y : z; }
        private int across() { return axis == 0 ? y : x; }
        private int beside() { return axis == 2 ? y : z; }
        private boolean goesOn(Stroke next) {
            return next.line == line && next.axis == axis && next.across() == across() && next.beside() == beside() && next.along() == along() + length && next.flow == flow;
        }
    }

    private static final Comparator<Stroke> ORDER = Comparator.comparingInt(Stroke::line).thenComparingInt(Stroke::axis)
        .thenComparingInt(Stroke::across).thenComparingInt(Stroke::beside).thenComparingInt(Stroke::along);

    /** Joins what goes on straight with the same flow, at most {@code most} links to a stroke. Always in the same order for the same cables. */
    public static List<Stroke> join(List<Stroke> links, int most) {
        var sorted = new ArrayList<>(links);
        sorted.sort(ORDER);
        var out = new ArrayList<Stroke>();
        Stroke open = null;
        for (var next : sorted) {
            if (open != null && open.goesOn(next) && open.length + next.length <= most) {
                open = new Stroke(open.x, open.y, open.z, open.axis, open.length + next.length, open.line, open.flow);
                continue;
            }
            if (open != null) out.add(open);
            open = next;
        }
        if (open != null) out.add(open);
        return out;
    }

    /** {@code value} to three figures: what a reader sees of it, and steady when it trembles. */
    public static float figures(double value) {
        if (value == 0 || !Double.isFinite(value)) return 0;
        double size = Math.pow(10, 2 - Math.floor(Math.log10(Math.abs(value))));
        return (float) (Math.rint(value * size) / size);
    }
}
