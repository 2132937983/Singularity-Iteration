// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import com.miophas.singularity_iteration.common.bastion.view.Lift;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.489 (BASTION IV): what a block will do where it is about to be put down. It is worked out as the drives themselves do it, with the one block that is not there yet, so it cannot say
 * anything that does not come true.
 *
 * @param opening what will open, or for {@link Says#STOPS} what will not any more
 * @param lacks   what is still missing then, as {@link Finder#lacks} says it
 * @param row     blocks before and after it in a row of racks
 */
public record Sketch(Says says, @Nullable Opening opening, Finder.Why why, List<int[]> lacks, int[] row) {
    public enum Says { /** Nothing that one would not know. */ NONE, OPENS, /** It is a stop of a lift. */ LIFT, LACKS, STOPS, ROW }

    private static final Sketch NONE = new Sketch(Says.NONE, null, Finder.Why.NONE, List.of(), new int[2]);

    /** drives: where there are some near, x y z each. cell: what is to be put down at x y z. */
    public static Sketch of(Field f, List<int[]> drives, int x, int y, int z, int cell) {
        Field then = (a, b, c) -> a == x && b == y && c == z ? cell : f.at(a, b, c);
        if (Cell.what(cell) == Cell.DRIVE) {
            Finder is = Finder.of(then, x, y, z);
            return is.opening() != null ? opens(then, drives, is.opening(), x, y, z) : new Sketch(Says.LACKS, null, is.why(), Finder.lacks(then, x, y, z), new int[2]);
        }
        Sketch best = NONE;
        for (int[] d : drives) {
            if (Cell.what(f.at(d[0], d[1], d[2])) != Cell.DRIVE || d[0] == x && d[1] == y && d[2] == z) continue;
            Finder had = Finder.of(f, d[0], d[1], d[2]), is = Finder.of(then, d[0], d[1], d[2]);
            if (had.opening() != null && is.opening() == null) return new Sketch(Says.STOPS, had.opening(), is.why(), List.of(), new int[2]);
            if (is.opening() != null && !is.opening().equals(had.opening())) { if (best.says != Says.OPENS && best.says != Says.LIFT) best = opens(then, drives, is.opening(), d[0], d[1], d[2]); }
            else if (is.opening() == null && best == NONE) {
                List<int[]> before = Finder.lacks(f, d[0], d[1], d[2]), after = Finder.lacks(then, d[0], d[1], d[2]);
                if (!after.isEmpty() && (before.isEmpty() || after.size() < before.size())) best = new Sketch(Says.LACKS, null, is.why(), after, new int[2]);
            }
        }
        if (best == NONE && Cell.what(cell) == Cell.RACK) {
            int[] r = Rack.row(then, x, y, z);
            if (r[0] + r[1] > 0) return new Sketch(Says.ROW, null, Finder.Why.NONE, List.of(), r);
        }
        return best;
    }

    private static Sketch opens(Field f, List<int[]> drives, Opening o, int x, int y, int z) {
        boolean lift = false;
        if (o.normal() == 1) for (int[] d : drives) {
            Opening b = d[0] == x && d[1] == y && d[2] == z || Cell.what(f.at(d[0], d[1], d[2])) != Cell.DRIVE ? null : Finder.of(f, d[0], d[1], d[2]).opening();
            lift |= b != null && b.normal() == 1 && b.x() == o.x() && b.z() == o.z() && wide(b, 0) == wide(o, 0) && wide(b, 2) == wide(o, 2) && Math.abs(b.y() - o.y()) >= Lift.LEAST && Math.abs(b.y() - o.y()) <= Lift.MOST;
        }
        return new Sketch(lift ? Says.LIFT : Says.OPENS, o, Finder.Why.NONE, List.of(), new int[2]);
    }

    /** How many blocks it is long along an axis of the world. */
    public static int wide(Opening o, int axis) { return axis == o.normal() ? 1 : axis == o.axis() ? o.wide() : o.high(); }

    /** Where its plates go when it opens, x y z to x y z, blocks: one or two of them. */
    public static List<float[]> goes(Opening o) {
        List<float[]> out = new ArrayList<>();
        for (int s = 0; s < 2; s++) {
            if ((o.ends() & 1 << s) == 0) continue;
            float[] b = {o.x(), o.y(), o.z(), o.x() + wide(o, 0), o.y() + wide(o, 1), o.z() + wide(o, 2)};
            int a = o.axis();
            if (s == 0) { b[a + 3] = b[a]; b[a] -= o.width() / 16; } else { b[a] = b[a + 3]; b[a + 3] += o.width() / 16; }
            out.add(b);
        }
        return out;
    }
}
