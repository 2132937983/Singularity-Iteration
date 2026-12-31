// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.field;

/**
 * 0.1.11.448: what a wall is made of. The numbers are those of building acoustics: density, the thickness that takes part in the
 * vibration of one leaf, what a porous stuff swallows per metre, how much of a sound a surface keeps (absorption coefficients at
 * 110, 900 and 5000 Hz) and how many decibels a vibration loses per block on its way through the building.
 */
public enum Substance {
    AIR(0, 1, 0, 0, 0, 0, 0, 0, 99),
    MASONRY(2300, 1, 0, 0, 0, 0.02, 0.03, 0.05, 0.35),
    METAL(7800, 0.2, 0, 0, 0, 0.05, 0.05, 0.06, 0.12),
    /** Steel, concrete and foam poured together: the shell of a bunker. */
    REINFORCED(4200, 1, 0, 0, 0, 0.02, 0.03, 0.04, 0.3),
    /** The casing of a machine: hollow, full of parts. */
    CASING(7800, 0.1, 0, 0, 0, 0.1, 0.12, 0.1, 0.2),
    WOOD(600, 0.3, 0, 0, 0, 0.14, 0.09, 0.08, 0.9),
    GLASS(2500, 0.08, 0, 0, 0, 0.12, 0.04, 0.03, 0.5),
    EARTH(1500, 1, 0, 4, 8, 0.15, 0.4, 0.6, 3),
    WOOL(120, 1, 3, 14, 28, 0.2, 0.75, 0.85, 9),
    FOAM(60, 1, 2, 8, 14, 0.2, 0.6, 0.65, 6),
    LEAVES(40, 1, 0.5, 2, 6, 0.08, 0.25, 0.45, 5),
    SNOW(200, 1, 2, 8, 16, 0.25, 0.7, 0.9, 6),
    WATER(1000, 0.5, 0, 0, 0, 0.01, 0.01, 0.02, 1.2);

    /** kg per cubic metre and metres. */
    final double density, leaf;
    final double[] porous, absorption;
    /** Decibels a vibration loses per block. */
    final double conduct;

    Substance(double density, double leaf, double low, double mid, double high, double a, double b, double c, double conduct) {
        this.density = density;
        this.leaf = leaf;
        porous = new double[] {low, mid, high};
        absorption = new double[] {a, b, c};
        this.conduct = conduct;
    }

    /**
     * Loss in decibels through {@code thickness} blocks. The mass law gives the real loss, 20 log(f m) - 48; a real brick wall
     * would leave nothing of the plant next door, so the game keeps 55 % of what goes beyond the first 30 dB. The order of the
     * materials, the 6 dB per doubling of the mass and the slope over the frequency (both scaled) stay as they are in nature.
     */
    double loss(double thickness, int band) {
        double mass = density * Math.min(thickness, leaf);
        double law = mass <= 0 ? 0 : 20 * Math.log10(com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp.CENTRE_HZ[band] * mass) - 48;
        return 0.55 * Math.max(0, law - 30) + porous[band] * thickness;
    }
}
