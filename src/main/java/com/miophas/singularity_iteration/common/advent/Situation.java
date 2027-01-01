// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.463: what goes on round the wearer when a suit is called.
 *
 * @param speed    how fast the wearer moves, in blocks a tick
 * @param fall     how fast the wearer goes down (negative: up)
 * @param height   blocks of air below the feet
 * @param airborne not on the ground, not in water, not riding
 * @param space    free blocks round the body (the way out to the nearest wall, 4 is open country)
 * @param water    under water
 * @param calm     ticks since the last fight (a hit taken or given)
 * @param health   0..1
 * @param distance blocks to the suit (endless in another world)
 * @param since    ticks since this player last called a suit
 */
public record Situation(float speed, float fall, float height, boolean airborne, float space, boolean water, int calm, float health, double distance, int since) {
    public static final Situation QUIET = new Situation(0, 0, 0, false, 4, false, 10000, 1, 10, 100000);

    /** Ticks until the wearer hits the ground, or a large number. */
    public int landing() {
        if (!airborne || fall < 0.3F) return 1000;
        double v = fall, gone = 0;
        for (int t = 1; t < 400; t++) {
            v = (v + 0.08) * 0.98;
            gone += v;
            if (gone >= height) return t;
        }
        return 1000;
    }

    public boolean falling() { return airborne && fall > 0.45F && height > 7; }

    public boolean flying() { return airborne && !falling() && speed > 0.55F; }

    public boolean fighting() { return calm < 120; }

    public boolean desperate() { return calm < 60 && health < 0.35F; }
}
