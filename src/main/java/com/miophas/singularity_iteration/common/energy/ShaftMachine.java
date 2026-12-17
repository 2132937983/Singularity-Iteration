package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage;

/** A generator driven by a shaft, for its menu. */
public interface ShaftMachine {
    IKineticStorage getKineticStorage();
    double getLastProduction();
    int getLastKuInput();
    double getEuPerKu();
}
