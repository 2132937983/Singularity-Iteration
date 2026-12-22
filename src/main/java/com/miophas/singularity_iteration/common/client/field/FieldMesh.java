// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import java.util.Arrays;

/** The triangles of one {@link FieldMaterial} for one frame: plain floats, kept from frame to frame. */
public final class FieldMesh {
    /** Position 3, colour 4, and three free vectors of 4. */
    public static final int STRIDE = 19;

    private float[] data = new float[STRIDE * 96];
    private int size;

    public void clear() { size = 0; }
    public boolean isEmpty() { return size == 0; }
    public int vertices() { return size / STRIDE; }
    /** The first {@code vertices() * STRIDE} are valid; only to read. */
    public float[] data() { return data; }

    /** Room for one more vertex; returns the index of its first float. */
    private int next() {
        if (size + STRIDE > data.length) data = Arrays.copyOf(data, data.length * 2);
        int at = size;
        size += STRIDE;
        return at;
    }

    public void vertex(float x, float y, float z, float[] color, float[] p0, float[] p1, float[] p2) {
        int i = next();
        float[] d = data;
        d[i] = x;
        d[i + 1] = y;
        d[i + 2] = z;
        System.arraycopy(color, 0, d, i + 3, 4);
        System.arraycopy(p0, 0, d, i + 7, 4);
        System.arraycopy(p1, 0, d, i + 11, 4);
        System.arraycopy(p2, 0, d, i + 15, 4);
    }

    /** The box round all corners, in {@code out}: least x y z, greatest x y z. */
    void bounds(float[] out) {
        out[0] = out[1] = out[2] = Float.POSITIVE_INFINITY;
        out[3] = out[4] = out[5] = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < size; i += STRIDE) for (int a = 0; a < 3; a++) {
            out[a] = Math.min(out[a], data[i + a]);
            out[a + 3] = Math.max(out[a + 3], data[i + a]);
        }
    }

    /** One vertex as it stands in a block of floats (a strand is built that way). */
    void copy(float[] from, int at) {
        int i = next();
        System.arraycopy(from, at, data, i, STRIDE);
    }
}
