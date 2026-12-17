package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess;

/** A Stirling generator, for its menu. */
public interface StirlingMachine {
    StirlingPhysics.Head head();
    /** EU for each HU now. */
    double ratio();
    IEnergyStorageAccess getEnergyStorage();
}
