package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** A generator with a governed engine, for its menu. */
public interface EngineMachine {
    EngineGovernor getEngine();
    FluidTank getFuelTank();
    IEnergyStorageAccess getEnergyStorage();
    /** Full output with the fuel in the tank, EU/t; 0 without. */
    double engineRated();
    /** EU per mB of the fuel in the tank at full load; 0 without. */
    double engineEuPerMb();

    /** 0.1.11.455: how long the fuel in the tank lasts at the present output; -1 when it makes nothing. */
    static double secondsLeft(EngineMachine m) {
        double out = m.getEngine().lastOutput(), perMb = m.engineEuPerMb() * m.getEngine().efficiency();
        return out > 0 && perMb > 0 ? m.getFuelTank().getFluidAmount() * perMb / out / 20 : -1;
    }
}
