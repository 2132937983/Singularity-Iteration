// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine.rig;

/**
 * 0.1.11.456 (PROJECT GENESIS): the quads of one moving part, ready to be written: three numbers a corner for the place (in blocks),
 * two for the texture, three a quad for its normal. Shared by all machines of a kind.
 */
public record RigMesh(float[] place, float[] texture, float[] normal) {
    public int quads() { return normal.length / 3; }

    /** Takes the corners of a quad, placed and lit. */
    public interface Corner {
        void add(float x, float y, float z, float u, float v, int color, float nx, float ny, float nz);
    }

    /** The game darkens the sides of a block to 0.8 and 0.6. On a machine it is half of that: on white silver the whole reads as grey. */
    private static final float SOFT = 0.5f;

    /** The light from above and the sides, for any direction: 1 above, 0.9 north and south, 0.8 west and east, 0.75 below. */
    public static float shade(float x, float y, float z) {
        return 1 - SOFT * (1 - Math.min(1, x * x * 0.6f + y * y * ((3 + y) / 4) + z * z * 0.8f));
    }

    /** {@code m = a * m} for matrices of 3 x 4 rows. */
    public static void compose(float[] a, float[] m) {
        for (int c = 0; c < 4; c++) {
            float x = m[c], y = m[4 + c], z = m[8 + c];
            for (int r = 0; r < 3; r++) m[r * 4 + c] = a[r * 4] * x + a[r * 4 + 1] * y + a[r * 4 + 2] * z + (c == 3 ? a[r * 4 + 3] : 0);
        }
    }

    /**
     * Writes the part.
     *
     * @param m     where it stands in the block, turned as the block is, 3 x 4 rows
     * @param light its colour and its own light, see {@link RigBody#light}
     */
    public void write(float[] m, float[] light, Corner out) {
        float self = light[3];
        for (int q = 0, n = quads(); q < n; q++) {
            float a = normal[q * 3], b = normal[q * 3 + 1], c = normal[q * 3 + 2];
            float nx = m[0] * a + m[1] * b + m[2] * c, ny = m[4] * a + m[5] * b + m[6] * c, nz = m[8] * a + m[9] * b + m[10] * c;
            float len = nx * nx + ny * ny + nz * nz;
            if (len < 1e-12f) continue;
            if (Math.abs(len - 1) > 1e-3f) {
                len = (float) Math.sqrt(len);
                nx /= len;
                ny /= len;
                nz /= len;
            }
            float shade = shade(nx, ny, nz);
            shade += (1 - shade) * self;
            int color = 0xFF000000 | channel(light[0] * shade) << 16 | channel(light[1] * shade) << 8 | channel(light[2] * shade);
            for (int k = 0; k < 4; k++) {
                int i = (q * 4 + k) * 3, j = (q * 4 + k) * 2;
                float x = place[i], y = place[i + 1], z = place[i + 2];
                out.add(m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11],
                    texture[j], texture[j + 1], color, nx, ny, nz);
            }
        }
    }

    private static int channel(float v) { return Math.clamp(Math.round(v * 255), 0, 255); }
}
