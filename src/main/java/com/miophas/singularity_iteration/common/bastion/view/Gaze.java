// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import java.util.List;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): which of several things one looks at. What is small and in the middle goes before what is large and around it, and what one has looked at is not let go of at once:
 * two things beside each other must not take turns while the hand trembles.
 */
public final class Gaze {
    /** at: the middle of a thing, counted from the eye; size: from there to its edge. */
    public record Spot(Vector3f at, float size) { }

    /** Degrees beside the edge of a thing at which it is still meant; and what one has to go beyond that to let go of it. */
    public static final float NEAR = 2.5F, KEEP = 2;
    /** A thing that one stands right before does not fill the whole view. */
    private static final float WIDEST = 28;

    private Gaze() { }

    /** look: where one looks, one block long; was: what it was before, or -1. -1: none of them. */
    public static int pick(Vector3f look, List<Spot> spots, int was) {
        int best = -1;
        float least = Float.MAX_VALUE;
        for (int i = 0; i < spots.size(); i++) {
            Spot s = spots.get(i);
            float far = s.at.length();
            if (far < .05F) continue;
            float off = (float) Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, s.at.dot(look) / far))));
            float wide = Math.min(WIDEST, (float) Math.toDegrees(Math.atan2(s.size, far))), beside = Math.max(0, off - wide), keep = i == was ? KEEP : 0;
            if (beside > NEAR + keep) continue;
            float cost = beside + .3F * off + .02F * far - keep;
            if (cost < least) { least = cost; best = i; }
        }
        return best;
    }

    /**
     * 0.1.11.478: degrees between where one looks and the nearest place of a line from a to b, counted from the eye; 180 for one behind him. where[0]: that place, 0 at a, 1 at b.
     */
    public static float line(Vector3f look, Vector3f a, Vector3f b, float[] where) {
        float vx = b.x - a.x, vy = b.y - a.y, vz = b.z - a.z;
        float along = look.x * vx + look.y * vy + look.z * vz, far = look.dot(a), length = vx * vx + vy * vy + vz * vz, skew = length - along * along;
        float t = skew < 1e-6F ? 0 : Math.max(0, Math.min(1, (far * along - (a.x * vx + a.y * vy + a.z * vz)) / skew));
        where[0] = t;
        float x = a.x + t * vx, y = a.y + t * vy, z = a.z + t * vz, size = (float) Math.sqrt(x * x + y * y + z * z), ahead = x * look.x + y * look.y + z * look.z;
        return size < 1e-4F ? 0 : ahead <= 0 ? 180 : (float) Math.toDegrees(Math.acos(Math.min(1, ahead / size)));
    }

    /** How far the world has stepped back, in blocks from the eye: it goes out like a front, slowly at first, so that one sees where it begins. k: 0..1 of the time it has. */
    public static float front(float k) { return k <= 0 ? 0 : k >= 1 ? 1e6F : Math.min(1e6F, 24 * k * k / (1 - k)); }
}
