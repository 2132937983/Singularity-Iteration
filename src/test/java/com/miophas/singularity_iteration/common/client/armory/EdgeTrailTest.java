// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.1.11.467: the light of an edge, picture by picture, at any rate of pictures. */
final class EdgeTrailTest {
    private static final float[] RGB = {1, 1, 1};

    /** A stroke of half a turn in eight ticks, drawn every {@code dt} ticks. */
    private static EdgeTrail stroke(float dt, int pictures) {
        EdgeTrail trail = new EdgeTrail();
        for (int i = 0; i < pictures; i++) {
            trail.age(dt);
            double a = Math.PI * i * dt / 8;
            Vec3 tip = new Vec3(Math.cos(a) * 1.6, 1.2, Math.sin(a) * 1.6);
            trail.sweep(tip, tip.scale(0.5), RGB);
        }
        return trail;
    }

    /** Before, the third slow picture in a row took points off a path that had none left, and the game stopped. */
    @Test
    void slowPicturesDoNotBreakThePath() {
        for (float dt = 0.1F; dt < 12; dt += 0.1F) {
            EdgeTrail trail = stroke(dt, 40);
            trail.age(EdgeTrail.LASTS * 2 + dt);
            assertTrue(trail.empty(), "light that has faded is still there at " + dt);
        }
    }

    @Test
    void picturesOfUnevenLengthDoNotEither() {
        EdgeTrail trail = new EdgeTrail();
        float[] steps = {2.9F, 2.9F, 0.2F, 2.2F, 2.2F, 2.9F, 0.05F, 2.9F, 1.4F, 2.9F, 2.9F};
        for (int i = 0; i < 400; i++) {
            trail.age(steps[i % steps.length]);
            if (i % 17 == 0) trail.rests();
            Vec3 tip = new Vec3(Math.sin(i * 1.3) * 2, 1, Math.cos(i * 0.9) * 2);
            trail.sweep(tip, tip.scale(0.4), RGB);
        }
        assertTrue(trail.path.size() <= 240);
    }

    /** The same stroke leaves the same length of light whether it was seen in many pictures or in few. */
    @Test
    void theLengthDoesNotHangOnThePictures() {
        assertEquals(length(stroke(1 / 6F, 48)), length(stroke(1 / 3F, 24)), 0.35);
    }

    private static double length(EdgeTrail trail) {
        double out = 0;
        EdgeTrail.Point last = null;
        for (EdgeTrail.Point p : trail.path) {
            if (last != null && !p.first()) out += p.tip().distanceTo(last.tip());
            last = p;
        }
        return out;
    }
}
