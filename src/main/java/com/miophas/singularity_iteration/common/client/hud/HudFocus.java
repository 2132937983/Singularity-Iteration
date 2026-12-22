// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

/**
 * Who may speak (0.1.11.444). The visor has one voice at a time: what can kill the wearer comes first, then what the wearer is doing
 * (flying, aiming), then the state of the suit, then everything else. A lower one gets dimmer, it does not jump away.
 */
public final class HudFocus {
    /** How much the visor shows by itself. */
    public enum Density {
        /** Only danger and what just changed. */
        QUIET,
        /** What matters now. */
        ADAPTIVE,
        /** Everything, always. */
        FULL
    }

    /** 0..1: gauges and actions of the suit, the flight ring, squad, sensor cards, marks on creatures. */
    public float suit = 1, flight, squad = 1, cards = 1, marks = 1;
    /** 0..1: what stands on the left may show; a large panel over it takes its place for a while. */
    public float aside = 1;
    private float quietFor = 100;

    /**
     * @param danger  something can kill within seconds
     * @param flying  in maneuver flight; @param still its ring is not needed (it hovers without input)
     * @param busy    a gauge or an action of the suit is not at rest
     * @param detail  the detail view is held
     */
    public void step(float seconds, Density density, boolean danger, boolean flying, boolean still, boolean busy, boolean detail) {
        quietFor = busy || detail ? 0 : quietFor + seconds;
        boolean full = density == Density.FULL, quiet = density == Density.QUIET;
        float back = danger ? 0.45F : 1;
        suit = to(suit, full || detail ? 1 : quietFor < (quiet ? 1.2F : 3) ? 1 : 0, seconds, quietFor == 0 ? 9 : 2.5F);
        flight = to(flight, !flying ? 0 : still && !full ? 0 : 1, seconds, flying && !still ? 9 : 3);
        squad = to(squad, detail ? 1 : (quiet ? 0.55F : 1) * (flying ? 0.75F : 1) * back, seconds, 5);
        cards = to(cards, detail ? 1 : (quiet ? 0.6F : 1) * back, seconds, 5);
        marks = to(marks, danger ? 0.8F : 1, seconds, 5);
    }

    public void cover(float seconds, boolean covered) { aside = to(aside, covered ? 0 : 1, seconds, covered ? 14 : 5); }

    private static float to(float v, float aim, float seconds, float speed) {
        float next = aim + (v - aim) * (float) Math.exp(-Math.min(1, seconds) * speed);
        return Math.abs(next - aim) < 0.004F ? aim : next;
    }
}
