// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

/**
 * 0.1.11.448: how the inside of a machine moves. A rotor of ten tonnes needs time to get up and longer to come to rest, a
 * transformer hums at once. Seconds to reach about 95 % of the speed, to run down freely, and to be braked; then the playing
 * speed close to standstill, and how fast the metal takes up and gives back heat (0: nothing in it gets hot).
 *
 * <p>0.1.11.452: the last number is the speed close to standstill of what is worked out ({@code Score}): its casing keeps its own
 * voice, so it can turn far slower than a recording played slowly.
 */
public enum Body {
    TURBINE(9, 18, 8, 0.32, 0.02, 0.06),
    MILL(1.6, 4.2, 1.2, 0.5, 0, 0.12),
    ENGINE(1.2, 1.9, 0.9, 0.55, 0.012, 0.3),
    FIRE(3, 7, 4, 0.94, 0.016, 0.9),
    PRESS(0.5, 0.8, 0.4, 0.85, 0, 0.4),
    FLOW(0.9, 1.3, 0.6, 0.86, 0, 0.6),
    HUM(0.35, 0.6, 0.35, 1, 0, 1),
    FIELD(2.2, 3.4, 1.6, 0.8, 0, 0.45);

    final double up, down, brake, rest, heat, crawl;

    Body(double up, double down, double brake, double rest, double heat, double crawl) {
        this.up = up;
        this.down = down;
        this.brake = brake;
        this.rest = rest;
        this.heat = heat;
        this.crawl = crawl;
    }
}
