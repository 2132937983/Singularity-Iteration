// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import java.util.function.Predicate;

/** A baked panel has one local skin, optional tier-specific parts and optionally a mating part. */
final class PanelMotion {
    private PanelMotion() {}

    static boolean visible(int tier, int required, String pair, Predicate<String> present) {
        if (tier <= 0 || required != 0 && tier != required) return false;
        if (pair.isEmpty()) return true;
        boolean inverse = pair.charAt(0) == '!';
        return present.test(inverse ? pair.substring(1) : pair) != inverse;
    }

    // Always read the unposed originals. Adjacent passes can ask for different interpolation times.
    static void apply(float[][] source, float[][] dest, float[] move, float[] turn, float t) {
        float x = 1, y = 0, z = 0, px = 0, py = 0, pz = 0, s = 0, c = 1;
        if (turn != null) {
            double angle = Math.toRadians(turn[0] * t);
            s = (float) Math.sin(angle);
            c = (float) Math.cos(angle);
            x = turn[1]; y = turn[2]; z = turn[3];
            px = turn[4]; py = turn[5]; pz = turn[6];
        }
        float d = 1 - c;
        float xx = c+x*x*d, xy = x*y*d-z*s, xz = x*z*d+y*s;
        float yx = x*y*d+z*s, yy = c+y*y*d, yz = y*z*d-x*s;
        float zx = x*z*d-y*s, zy = y*z*d+x*s, zz = c+z*z*d;
        float dx = px-(xx*px+xy*py+xz*pz), dy = py-(yx*px+yy*py+yz*pz), dz = pz-(zx*px+zy*py+zz*pz);
        if (move != null) {
            dx += move[0]*t; dy += move[1]*t; dz += move[2]*t;
        }
        for (int n = 0; n < source.length; n++) {
            float[] q = source[n], out = dest[n];
            // Four positions and a direction. UV and assembly segment stay unchanged.
            for (int k = 0; k <= 20; k += 5) {
                float a = q[k], b = q[k+1], f = q[k+2];
                out[k]   = xx*a+xy*b+xz*f+(k == 20 ? 0 : dx);
                out[k+1] = yx*a+yy*b+yz*f+(k == 20 ? 0 : dy);
                out[k+2] = zx*a+zy*b+zz*f+(k == 20 ? 0 : dz);
            }
        }
    }
}
