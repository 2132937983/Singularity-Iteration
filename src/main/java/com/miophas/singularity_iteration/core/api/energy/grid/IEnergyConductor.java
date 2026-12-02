// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.grid;

/** Declared cable behavior supplied by the admitted SI wire implementation. */
public interface IEnergyConductor extends IEnergyEmitter, IEnergyAcceptor {
    double getConductionLoss();
    double getInsulationEnergyAbsorption();
    double getInsulationBreakdownEnergy();
    double getConductorBreakdownEnergy();
    void removeInsulation();
    void removeConductor();
    void onEnergyPass();
    /**
     * 0.1.11.283: whether {@link #onEnergyPass} can change anything a player meets (a bare cable shocks while it is powered).
     * The grid skips the pass calls of a cable island where every cable answers {@code false}. The default is {@code true}.
     */
    default boolean showsPower() { return true; }
}
