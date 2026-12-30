// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

/**
 * 0.1.11.448: how the inside of a machine moves. A rotor of ten tonnes needs time to get up and longer to come to rest, a
 * transformer hums at once. Seconds to reach about 95 % of the speed, to run down freely, and to be braked; then the playing
 * speed close to standstill, and how fast the metal takes up and gives back heat (0: nothing in it gets hot).
 */
public enum Body {
    TURBINE(9, 18, 8, 0.32, 0.02),
    MILL(1.6, 4.2, 1.2, 0.5, 0),
    ENGINE(1.2, 1.9, 0.9, 0.55, 0.012),
    FIRE(3, 7, 4, 0.94, 0.016),
    PRESS(0.5, 0.8, 0.4, 0.85, 0),
    FLOW(0.9, 1.3, 0.6, 0.86, 0),
    HUM(0.35, 0.6, 0.35, 1, 0),
    FIELD(2.2, 3.4, 1.6, 0.8, 0);

    final double up, down, brake, rest, heat;

    Body(double up, double down, double brake, double rest, double heat) {
        this.up = up;
        this.down = down;
        this.brake = brake;
        this.rest = rest;
        this.heat = heat;
    }
}
