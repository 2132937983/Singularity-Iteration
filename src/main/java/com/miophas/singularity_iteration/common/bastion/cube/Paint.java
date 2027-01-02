// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

/**
 * 0.1.11.488 (BASTION IV): the one picture of the base, 256 texels wide, two of them to a pixel of a block: three sheets that run on over many blocks, and plain colours. Everything else
 * is form. Written by {@code tools/bastion/paint.py}; the places are the same there.
 */
public enum Paint {
    /** Sheets: 4 x 4, 4 x 4 and 2 x 2 blocks. */
    WHITE(0, 0, 64), DECK(128, 0, 64), DARK(0, 128, 32),
    /** One block of units, seen from the front. */
    UNITS(64, 128, 16),
    /** One block of plain steel. */
    STEELS(96, 128, 16),
    // plain colours, each a square of 16 texels
    LIP(0), EDGE(1), FALL(2), FOOT(3), SEAM(4), PIT(5), BOLT(6), BACK(7),
    D_LIP(8), D_EDGE(9), D_FALL(10), D_FOOT(11), D_PIT(12), D_WEB(13), D_BOLT(14), RAIL(15),
    F_LIP(16), F_EDGE(17), F_FALL(18), F_FOOT(19), F_SEAM(20), COPPER(21), COPPER_LIT(22), COPPER_DARK(23),
    GLASS(24), LIGHT(25), LIGHT_OFF(26), STATUS(27), STEEL(28), STEEL_DARK(29), STEEL_LIT(30), NANO(31),
    QUANTUM(32), ECLIPSE(33), UNIT_TOP(34), UNIT_SIDE(35), UNIT_HEART(36), STOP(37);

    public static final int SIZE = 256;
    final int x, y;
    /** Pixels after which a sheet begins again; 0: a plain colour. */
    final int period;

    Paint(int x, int y, int period) { this.x = x; this.y = y; this.period = period; }
    Paint(int swatch) { this(128 + swatch % 8 * 16, 128 + swatch / 8 * 16, 0); }

    public boolean runs() { return period > 0; }

    /** Where a place of a sheet lies in the picture, 0..1. base: whole blocks from where the sheet begins, pixels; at: pixels within the block. */
    public float u(float base, float at) { return (period == 0 ? x + 8 : x + (Math.floorMod((int) base, period) + at) * 2) / SIZE; }
    public float v(float base, float at) { return (period == 0 ? y + 8 : y + (Math.floorMod((int) base, period) + at) * 2) / SIZE; }
}
