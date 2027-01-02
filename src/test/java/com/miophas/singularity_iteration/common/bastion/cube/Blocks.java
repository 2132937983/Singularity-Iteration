// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

import java.util.HashMap;
import java.util.Map;

/** A few blocks in empty space. */
final class Blocks implements Field {
    final Map<String, Integer> at = new HashMap<>();
    private final Field under;
    Blocks() { this((x, y, z) -> Cell.AIR); }
    Blocks(Field under) { this.under = under; }

    @Override public int at(int x, int y, int z) { Integer c = at.get(x + " " + y + " " + z); return c == null ? under.at(x, y, z) : c; }

    /** From one corner to another, both of them too. */
    Blocks fill(int cell, int x0, int y0, int z0, int x1, int y1, int z1) { for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) at.put(x + " " + y + " " + z, cell); return this; }

    Blocks shut(Opening o) { return gap(o, Cell.SHUT); }
    Blocks gap(Opening o, int gap) {
        for (int i = 0; i < o.wide(); i++) for (int j = 0; j < o.high(); j++) { int x = o.cell(i, j, 0), y = o.cell(i, j, 1), z = o.cell(i, j, 2); at.put(x + " " + y + " " + z, Cell.of(Cell.what(at(x, y, z)), Cell.side(o.normal(), true), gap, o.axis())); }
        return this;
    }
}
