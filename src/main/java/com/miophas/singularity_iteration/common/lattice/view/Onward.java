// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice.view;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/**
 * 0.1.11.484: what is left of a way that was told a moment ago, for somebody who has gone on since. The server says the corners twice a second; between two answers he passes some of them,
 * and a line back to one that he has passed would be wrong.
 */
public final class Onward {
    private Onward() { }

    /** From {@code now} over the corners that are still before it to the end. The end is always there. */
    public static List<Vector3f> rest(Vector3f now, List<Vector3f> corners) {
        List<Vector3f> out = new ArrayList<>();
        out.add(now);
        if (corners.isEmpty()) return out;
        int next = 0;
        float best = Float.MAX_VALUE;
        for (int i = 1; i < corners.size(); i++) {      // the stretch of the way that he is nearest to: he goes to its end
            float d = off(now, corners.get(i - 1), corners.get(i));
            if (d < best - 1e-4F) { best = d; next = i; }
        }
        if (next == 1 && behind(now, corners.get(0), corners.get(1))) next = 0;
        for (int i = next; i < corners.size(); i++) out.add(corners.get(i));
        return out;
    }

    /** The first corner is still before him: seen from it he is not on the side of the next one. */
    private static boolean behind(Vector3f p, Vector3f a, Vector3f b) { return new Vector3f(b).sub(a).dot(new Vector3f(p).sub(a)) <= 0; }

    private static float off(Vector3f p, Vector3f a, Vector3f b) {
        Vector3f v = new Vector3f(b).sub(a), w = new Vector3f(p).sub(a);
        float l = v.lengthSquared(), t = l < 1e-9F ? 0 : Math.max(0, Math.min(1, w.dot(v) / l));
        return w.distance(v.mul(t));
    }
}
