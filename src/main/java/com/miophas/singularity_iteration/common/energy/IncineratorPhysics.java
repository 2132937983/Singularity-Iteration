// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

/**
 * 0.1.11.19: the furnace of the item generators (incinerators). The chamber heats toward {@link #FLAME} °C while it
 * burns (time constant {@link #HEAT_TAU} ticks) and cools toward the air ({@link #COOL_TAU}) when it does not; an item
 * that does not burn takes {@link #QUENCH} K out of it. The share of the fuel's energy turned into EU follows the
 * chamber: all of it up to {@link #IGNITION} °C (nothing before 0.1.11.455), rising in a straight line to 1.5 times at {@link #DESIGN} °C. Burning
 * items leave ash: one per item, two per item that does not burn.
 */
public final class IncineratorPhysics {
    private IncineratorPhysics() {}

    public static final double AMBIENT = 20, FLAME = 1000, IGNITION = 300, DESIGN = 850, QUENCH = 25;
    public static final double HEAT_TAU = 200, COOL_TAU = 400;
    public static final int ASH_CAPACITY = 64, ASH_BURNT = 1, ASH_INERT = 2;

    /** 0.1.11.455: what a chamber at {@link #DESIGN} °C gets out of the same fuel on top. */
    public static final double HOT_BONUS = 0.5;

    public static double efficiency(double celsius) {
        return 1 + HOT_BONUS * Math.clamp((celsius - IGNITION) / (DESIGN - IGNITION), 0.0, 1.0);
    }

    /**
     * Fuel ticks of an item whose value goes by its rarity: a hot chamber gets out of it what it did before 0.1.11.455, a cold one two
     * thirds instead of nothing. It must not gain: a neutron polymerizer makes iridium of titanium for 0.8 of the EU that it burns to.
     */
    public static int rarityTicks(int before) { return (int) Math.ceil(before / (1 + HOT_BONUS)); }

    public static double step(double celsius, boolean burning) {
        return burning ? celsius + (FLAME - celsius) / HEAT_TAU : celsius + (AMBIENT - celsius) / COOL_TAU;
    }

    public static double quench(double celsius) {
        return Math.max(AMBIENT, celsius - QUENCH);
    }
}
