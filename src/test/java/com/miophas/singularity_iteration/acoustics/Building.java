// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import com.miophas.singularity_iteration.common.client.acoustics.field.Field;
import com.miophas.singularity_iteration.common.client.acoustics.field.Palette;
import com.miophas.singularity_iteration.common.client.acoustics.field.Route;
import com.miophas.singularity_iteration.common.client.acoustics.field.Space;
import com.miophas.singularity_iteration.common.client.acoustics.field.Substance;

/** A small world of boxes for the acoustic tests and the offline renderer. The floor is at y = 0. */
public final class Building {
    final Palette palette = new Palette();
    final java.util.Map<Long, Character> blocks = new java.util.HashMap<>();
    final Field field = new Field();
    private Space space;

    static long key(int x, int y, int z) { return (long) (x & 0x3fffff) << 42 | (long) (y & 0xfffff) << 22 | z & 0x3fffff; }

    public Building set(int x, int y, int z, char kind) { blocks.put(key(x, y, z), kind); return this; }

    public Building box(int x0, int y0, int z0, int x1, int y1, int z1, Substance substance) {
        char kind = palette.full(substance);
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, kind);
        return this;
    }

    /** Four walls, floor and ceiling. */
    public Building room(int x0, int y0, int z0, int x1, int y1, int z1, Substance substance) {
        box(x0, y0, z0, x1, y1, z1, substance);
        return box(x0 + 1, y0 + 1, z0 + 1, x1 - 1, y1 - 1, z1 - 1, Substance.AIR);
    }

    /** A door of two blocks in a wall that runs along z; an open door leaves the way free and stands beside it. */
    public Building door(int x, int y, int z, Substance substance, boolean closed) {
        char kind = palette.kind(substance, closed ? new float[] {1, 0.19f, 0.19f} : new float[] {0.19f, 0.19f, 1}, closed ? new float[] {0.19f, 1, 1} : new float[] {1, 1, 0.19f});
        return set(x, y, z, kind).set(x, y + 1, z, kind);
    }

    public Space space(double x, double y, double z) {
        space = new Space(palette).centre((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        for (int j = 0; j < Space.HIGH; j++) for (int k = 0; k < Space.WIDE; k++) for (int i = 0; i < Space.WIDE; i++)
            space.cells[Space.index(i, j, k)] = blocks.getOrDefault(key(space.x0 + i, space.y0 + j, space.z0 + k), (char) 0);
        return space;
    }

    public Building listen(double x, double y, double z) {
        field.listen(space(x, y, z), x, y, z);
        return this;
    }

    /** The way of a machine that fills the block (x, y, z). */
    public Route route(int x, int y, int z) {
        Route route = new Route();
        field.route(x + 0.5, y + 0.5, z + 0.5, route);
        return route;
    }
}
