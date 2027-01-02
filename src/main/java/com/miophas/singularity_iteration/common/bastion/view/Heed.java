// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

/**
 * 0.1.11.489 (BASTION IV): whether somebody wants something of what he stands before. Who walks past does not: a rack opens for who comes to it, looks at it or stands right before it, and
 * only after a moment. Once open it waits a while, so that it does not flap while somebody chooses.
 */
public final class Heed {
    /** Ticks that it takes to be sure, and that it stays open after the last one turned away. */
    public static final float SURE = 4, STAYS = 30;
    /** This near one need not look; from this speed on, blocks a tick, one is on the way to somewhere; as a cosine, how well one looks at it. */
    private static final double TOUCH = 1.6, RUNS = .12, LOOKS = .55;

    private float sure;
    private boolean open;

    /**
     * Whether a person counts. dx dz: from him to the nearest point of the front; lx lz: where he looks, of any length; vx vz: how he moves, blocks a tick; far: from how far it is asked.
     */
    public static boolean counts(double dx, double dz, double lx, double lz, double vx, double vz, double far) {
        double d = Math.hypot(dx, dz), v = Math.hypot(vx, vz), l = Math.hypot(lx, lz);
        if (d > far) return false;
        boolean comes = v > 1e-4 && dx * vx + dz * vz > LOOKS * d * v;
        if (v > RUNS) return comes;
        return d < TOUCH || l > 1e-4 && dx * lx + dz * lz > LOOKS * d * l;
    }

    /** dt ticks have gone by, and somebody counts, or nobody does. True: it is to be open. */
    public boolean step(boolean counts, float dt) {
        sure = counts ? Math.min(SURE + STAYS, open ? SURE + STAYS : sure + dt) : Math.max(0, open ? sure - dt : 0);
        if (!open && sure >= SURE) { open = true; sure = SURE + STAYS; }
        else if (open && sure <= 0) open = false;
        return open;
    }
}
