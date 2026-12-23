// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import static com.miophas.singularity_iteration.common.client.field.FieldFrame.sat;

/**
 * The push of a jetpack in normal flight, from one port straight down (0.1.11.444). What pushes can be told without a colour:
 *
 * <ul>
 *   <li><b>Electric</b>: square coils, switched one after the other. The light jumps from frame to frame, never between them.
 *   <li><b>Quantum</b>: the standing wave of the hover, as narrow as the port. The harder it pushes the longer it stands.
 *   <li><b>Graviton core</b>: nothing comes out; rings are drawn up.
 * </ul>
 */
public final class ThrustField {
    private ThrustField() {}

    /** Seconds one coil of an electric port is on. */
    public static final float SWITCH = 0.06F;

    /** Frames an electric port has lit in turn at that push. */
    public static int coils(float power) { return power <= 0 ? 0 : 2 + Math.round(3 * sat(power)); }

    /** Light of a coil: full when it is its turn, then less for each that came after it. */
    public static float coil(int i, int coils, float time) {
        int turn = Math.floorMod((int) Math.floor(time / SWITCH), coils), ago = Math.floorMod(turn - i, coils);
        float left = 1 - (float) ago / coils;
        return left * left;
    }

    /** @param cos of the yaw of the body; @param v way in a tick: what is let go stays behind */
    public static void electric(FieldFrame f, double x, double y, double z, float cos, float sin, float size, float power, float vx, float vy, float vz) {
        int n = coils(power);
        for (int i = 0; i < n; i++) {
            float light = coil(i, n, f.time);
            if (light < 0.03F) continue;
            float half = size * (0.075F + 0.012F * i), down = 0.05F + (0.10F + 0.04F * sat(power)) * i, late = 0.25F * i;
            double cx = x - vx * late, cy = y - down - Math.max(0, vy) * late, cz = z - vz * late;
            float ax = cos * half, az = sin * half;   // along the shoulders; across them the same, turned
            f.tint(1, 0.72F, 0.38F, Math.min(1, light * (0.9F + 0.5F * sat(power))));
            for (int k = 0; k < 4; k++) {   // each edge by itself: a frame with corners
                float u0 = k == 0 || k == 3 ? -1 : 1, w0 = k < 2 ? -1 : 1, u1 = k < 2 ? 1 : -1, w1 = k == 0 || k == 3 ? -1 : 1;
                f.segment(FieldFrame.MOTE, cx + ax * u0 - az * w0, cy, cz + az * u0 + ax * w0, cx + ax * u1 - az * w1, cy, cz + az * u1 + ax * w1, 0.026F, 0.026F, 1, 1, 0);
            }
        }
    }

    /** @param pulls the graviton core */
    public static void quantum(FieldFrame f, double x, double y, double z, float size, float power, float coherence, float vx, float vz, boolean pulls) {
        if (power <= 0.02F) return;
        float p = sat(power), reach = size * (0.30F + 0.75F * p);
        f.light(0.35F + 0.65F * p);
        f.column(x, y, z, size * 0.075F, reach, 0.15F, f.time * (4 + 5 * p), coherence, -vx * 1.6F, -vz * 1.6F, pulls ? -0.45F : 0.15F + 0.5F * p, pulls);
    }

    /** Two adjacent antinodes on the nozzle axis. Their contrast falls as the suit loses coherence. */
    public static void fringe(FieldFrame f, double x, double y, double z, float dx, float dy, float dz,
                              float size, float power, float coherence) {
        float p = sat(power), c = sat(coherence);
        if (p <= .02F || size <= 0) return;
        float reach = size * (.09F + .25F * p);
        f.tint(.66F, .92F, 1, p * (.26F + .45F * c));
        var line = f.strand(FieldFrame.FILAMENT, .35F, c, f.time * (3 + 4 * p), .3F);
        line.point(x, y, z, .044F * size, 1);
        line.point(x + dx * reach * .45, y + dy * reach * .45, z + dz * reach * .45, .024F * size, .5F - .42F * c);
        line.point(x + dx * reach * .7, y + dy * reach * .7, z + dz * reach * .7, .029F * size, .62F);
        line.point(x + dx * reach, y + dy * reach, z + dz * reach, .008F * size, 0);
        line.end();
    }
}
