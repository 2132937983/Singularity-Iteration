// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;

/**
 * 0.1.11.455: what a machine does with a number of overclockers, by the rules it runs by: an operation takes
 * base x 0.7^k ticks at base x 1.5^k EU/t; one that would take less than a tick is done several times a tick (at most 64),
 * each at the energy of an operation exactly one tick long.
 *
 * @param ticks        one operation; below 1 there are several a tick
 * @param operations   operations a tick, at most {@link AbstractProcessingMachineBlockEntity#MAX_OPERATIONS_PER_TICK}
 * @param power        EU a tick while it works at full power
 * @param perOperation EU of one operation
 * @param capped       more overclockers change nothing
 */
public record OverclockPlan(double ticks, double operations, double power, double perOperation, boolean capped) {
    public static OverclockPlan of(double baseTicks, double basePower, int overclockers) {
        double ticks = baseTicks * Math.pow(MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER, overclockers);
        double rate = basePower * Math.pow(MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER, overclockers);
        if (ticks >= 1) return new OverclockPlan(ticks, 1 / ticks, rate, rate * ticks, false);
        double wanted = 1 / ticks, done = Math.min(AbstractProcessingMachineBlockEntity.MAX_OPERATIONS_PER_TICK, wanted);
        double each = rate / Math.pow(wanted, AbstractProcessingMachineBlockEntity.PARALLEL_ENERGY_EXPONENT);
        return new OverclockPlan(ticks, done, done * each, each, wanted > done);
    }

    public double perMinute() { return operations * 1200; }

    /** Operations a minute when only {@code supply} EU a tick arrive: the machine slows down, it does not stop. */
    public double perMinute(double supply) { return power <= 0 ? perMinute() : perMinute() * Math.clamp(supply / power, 0, 1); }
}
