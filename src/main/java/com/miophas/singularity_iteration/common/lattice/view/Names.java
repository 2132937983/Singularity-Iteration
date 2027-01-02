// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;


import java.util.Arrays;

/**
 * 0.1.11.482: which blocks round the eye have a name, as a picture for the shader: one point for each block of a cube of 64, and the shader looks up the block of each point of the screen. So
 * it costs the same whether there are three machines or three thousand. The cube moves in steps of 8 blocks and keeps the eye in its middle.
 */
public final class Names {
    /** Blocks along each side of the cube, and points along each side of the picture: 64³ = 512². */
    public static final int SIDE = 64, PICTURE = 512;
    private static final int STEP = 8;
    /** What a point says: how much of its own colour the block keeps (0: it has no name), and whether it stands still. */
    public static final int STANDS = 1 << 8;

    private final short[] now = new short[SIDE * SIDE * SIDE], next = new short[SIDE * SIDE * SIDE];
    private int x0 = Integer.MIN_VALUE, y0, z0, nx, ny, nz;

    /** The lowest corner of the cube that is shown. */
    public int x0() { return x0; }
    public int y0() { return y0; }
    public int z0() { return z0; }

    /** Begins a new cube round the eye. */
    public void begin(double ex, double ey, double ez) {
        nx = corner(ex); ny = corner(ey); nz = corner(ez);
        Arrays.fill(next, (short) 0);
    }

    private static int corner(double eye) { return (int) Math.floor(eye / STEP) * STEP - SIDE / 2 + STEP / 2; }

    /** colour 0..255: how much of its colour the block keeps. */
    public void add(int x, int y, int z, int colour, boolean stands) {
        int i = x - nx, j = y - ny, k = z - nz;
        if (i < 0 || j < 0 || k < 0 || i >= SIDE || j >= SIDE || k >= SIDE) return;
        int at = index(i, j, k);
        next[at] = (short) (Math.max(next[at] & 255, Math.min(255, colour)) | (stands || (next[at] & STANDS) != 0 ? STANDS : 0));
    }

    /** All blocks that a box touches. */
    public void add(double ax, double ay, double az, double bx, double by, double bz, int colour, boolean stands) {
        for (int x = (int) Math.floor(ax + .01); x <= (int) Math.floor(bx - .01); x++) for (int y = (int) Math.floor(ay + .01); y <= (int) Math.floor(by - .01); y++)
            for (int z = (int) Math.floor(az + .01); z <= (int) Math.floor(bz - .01); z++) add(x, y, z, colour, stands);
    }

    /** True when something is different now: the picture has to be made again. */
    public boolean end() {
        if (x0 == nx && y0 == ny && z0 == nz && Arrays.equals(now, next)) return false;
        x0 = nx; y0 = ny; z0 = nz;
        System.arraycopy(next, 0, now, 0, now.length);
        return true;
    }

    public void forget() { x0 = Integer.MIN_VALUE; }

    private static int index(int i, int j, int k) { return (j * SIDE + k) * SIDE + i; }

    /** Of the point (px, py) of the picture, as a colour of the game (ABGR): red the colour kept, green whether it stands. The shader finds a block at px = i + 64 (j % 8), py = k + 64 (j / 8). */
    public int point(int px, int py) {
        int i = px & 63, k = py & 63, j = px >> 6 | py >> 6 << 3, v = now[index(i, j, k)];
        return 0xFF000000 | ((v & STANDS) != 0 ? 0xFF00 : 0) | v & 255;
    }
}
