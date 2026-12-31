// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.field;

/**
 * The part of the world around the listener as kinds of cells. {@link #loss} follows a straight line through it.
 */
public final class Space {
    public static final int WIDE = 73, HIGH = 41, SIZE = WIDE * WIDE * HIGH;
    /** Neighbours in the array. */
    static final int DX = 1, DZ = WIDE, DY = WIDE * WIDE;

    public final char[] cells = new char[SIZE];
    final Palette palette;
    Palette.Kind[] kinds;
    /** World position of the first cell. */
    public int x0, y0, z0;

    public Space(Palette palette) {
        this.palette = palette;
        kinds = palette.kinds();
    }

    /** Moves the window so that (x, y, z) is in its middle. The caller fills {@link #cells} afterwards. */
    public Space centre(int x, int y, int z) {
        x0 = x - WIDE / 2;
        y0 = y - HIGH / 2;
        z0 = z - WIDE / 2;
        return this;
    }

    public static int index(int x, int y, int z) { return (y * WIDE + z) * WIDE + x; }

    int at(double x, double y, double z) {
        int i = (int) Math.floor(x) - x0, j = (int) Math.floor(y) - y0, k = (int) Math.floor(z) - z0;
        return i < 0 || j < 0 || k < 0 || i >= WIDE || k >= WIDE || j >= HIGH ? -1 : index(i, j, k);
    }

    boolean water(int at) { Palette.Kind kind = kinds[cells[at]]; return kind.full && kind.substance == Substance.WATER; }

    /** Takes over the kinds that were added since the last look. */
    void refresh() { kinds = palette.kinds(); }

    /**
     * Adds to {@code out} the loss of the straight way in decibels per band. The first cell is free, and the last one unless
     * {@code last}: an ear may be in a doorway, a machine does not stand in its own way. {@code wall}: the way starts inside a
     * solid wall that was paid for. Outside the window nothing is known and nothing is lost. Returns whether it ends in a wall.
     */
    boolean loss(double ax, double ay, double az, double bx, double by, double bz, float[] out, boolean wall, boolean last) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        int x = (int) Math.floor(ax), y = (int) Math.floor(ay), z = (int) Math.floor(az);
        int ex = (int) Math.floor(bx), ey = (int) Math.floor(by), ez = (int) Math.floor(bz);
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double stepX = dx == 0 ? 1e30 : Math.abs(1 / dx), stepY = dy == 0 ? 1e30 : Math.abs(1 / dy), stepZ = dz == 0 ? 1e30 : Math.abs(1 / dz);
        double nextX = dx == 0 ? 1e30 : (dx > 0 ? x + 1 - ax : ax - x) * stepX;
        double nextY = dy == 0 ? 1e30 : (dy > 0 ? y + 1 - ay : ay - y) * stepY;
        double nextZ = dz == 0 ? 1e30 : (dz > 0 ? z + 1 - az : az - z) * stepZ;
        for (int guard = 0; guard < 400; guard++) {
            int axis;
            if (nextX <= nextY && nextX <= nextZ) { if (nextX > 1) return false; x += sx; nextX += stepX; axis = 0; }
            else if (nextY <= nextZ) { if (nextY > 1) return false; y += sy; nextY += stepY; axis = 1; }
            else { if (nextZ > 1) return false; z += sz; nextZ += stepZ; axis = 2; }
            boolean end = x == ex && y == ey && z == ez;
            if (end && !last) return false;
            int i = x - x0, j = y - y0, k = z - z0;
            if (i < 0 || j < 0 || k < 0 || i >= WIDE || k >= WIDE || j >= HIGH) {
                if (end) return false;
                wall = false;
                continue;
            }
            char id = cells[index(i, j, k)];
            if (id == 0) {
                if (end) return false;
                wall = false;
                continue;
            }
            Palette.Kind kind = kinds[id];
            if (kind.full && wall) for (int b = 0; b < 3; b++) out[b] += kind.deeper[b];
            else for (int b = 0; b < 3; b++) out[b] += kind.loss[axis * 3 + b];
            wall = kind.full;
            if (end) return wall;
        }
        return false;
    }
}
