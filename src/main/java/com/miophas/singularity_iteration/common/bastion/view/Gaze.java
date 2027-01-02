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

    /** How far the world has stepped back, in blocks from the eye: it goes out like a front, slowly at first, so that one sees where it begins. k: 0..1 of the time it has. */
    public static float front(float k) { return k <= 0 ? 0 : k >= 1 ? 1e6F : Math.min(1e6F, 24 * k * k / (1 - k)); }
}
