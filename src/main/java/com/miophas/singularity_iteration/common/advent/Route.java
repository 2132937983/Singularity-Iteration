// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.463: how a suit holds together while it comes, and so how it moves. Each route answers the same questions: where does the
 * material come from, what moves it, what stops it, and what is left over.
 *
 * <ul>
 *   <li>{@link #CARRIER}: solid parts with a small thruster of their own. They have weight: they swing out, brake, and hit home.</li>
 *   <li>{@link #NANO}: only the frames fly. They carry the rest as stock and get thinner while it grows out of them over the body.</li>
 *   <li>{@link #QUANTUM}: a coherence constraint holds every part. It goes straight where it is led and does not swing past.</li>
 *   <li>{@link #ECLIPSE}: the whole suit comes as one point. Lengths shrink towards the point, so the parts grow as they leave it, and all lock together.</li>
 * </ul>
 */
public enum Route {
    CARRIER(1F, 0.16F, true), NANO(0.7F, 0.1F, true), QUANTUM(0F, 0.07F, false), ECLIPSE(0F, 0.05F, false);

    /** How far a part swings past its mark (0 not at all). */
    public final float swing;
    /** The gap (blocks) at which a part stands still for a moment before it goes home. */
    public final float gap;
    /** Its parts push themselves with a jet. */
    public final boolean jet;

    Route(float swing, float gap, boolean jet) {
        this.swing = swing;
        this.gap = gap;
        this.jet = jet;
    }

    static final Route[] VALUES = values();

    public static Route of(int i) { return VALUES[Math.floorMod(i, VALUES.length)]; }
}
