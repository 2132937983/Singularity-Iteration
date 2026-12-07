// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import java.util.List;

/**
 * 0.1.11.248: how bright one face of an echo of the quantum art is. The faces of an echo are added up, so a wielder in a
 * suit of several layers (or a Wingman, with a skeleton under its armour) would shine nearly white. Each face gets less light
 * the more there is of them, so an echo is about as bright whatever its wielder wears.
 */
public final class EchoLight {
    private EchoLight() {}

    /** Area of a player without armour, with the blade and its sheath, in square blocks: full light. */
    public static final float PLAIN = 13.1F;
    private static final float LEAST = 0.2F;

    /** The area of flat convex faces (x y z of each corner). */
    public static float area(List<float[]> faces) {
        double sum = 0;
        for (float[] f : faces) {
            double x = 0, y = 0, z = 0;
            for (int i = 3; i + 5 < f.length; i += 3) {
                double ax = f[i] - f[0], ay = f[i + 1] - f[1], az = f[i + 2] - f[2], bx = f[i + 3] - f[0], by = f[i + 4] - f[1], bz = f[i + 5] - f[2];
                x += ay * bz - az * by;
                y += az * bx - ax * bz;
                z += ax * by - ay * bx;
            }
            sum += Math.sqrt(x * x + y * y + z * z) / 2;
        }
        return (float) sum;
    }

    /** What the light of each face is multiplied by. */
    public static float scale(float area) {
        return area <= PLAIN ? 1 : Math.max(LEAST, PLAIN / area);
    }
}
