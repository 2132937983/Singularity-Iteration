package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.energy.SteamPhysics;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The steam turbine. */
public class SteamTurbineMenu extends FuelledMenu<mio_icif_steam_turbine> {
    public final Tank steam = tank(mio_icif_steam_turbine::getFuelTank);
    /** The steam in the tank: °C and tenths of a bar. */
    public final Value inletTemperature = value(m -> m.inlet() == null ? 0 : Math.round(m.inlet().temperature())),
        inletPressure = value(m -> m.inlet() == null ? 0 : Math.round(m.inlet().bar() * 10));
    /** Hundredths of an EU/t, thousandths of an EU for each mB, kJ/kg, hundredths of a bar, the steam left in the exhaust in thousandths. */
    public final Value output = value(m -> Math.round(m.lastOutput() * 100)), euPerMb = value(m -> Math.round(m.euPerMb() * 1000)),
        work = value(m -> m.inlet() == null ? 0 : Math.round(SteamPhysics.work(m.inlet(), m.backPressure(), SteamPhysics.TURBINE_EFFICIENCY))),
        backPressure = value(m -> Math.round(m.backPressure() * 100)),
        quality = value(m -> m.inlet() == null ? 1000 : Math.round(SteamPhysics.exhaustQuality(m.inlet(), m.backPressure(), SteamPhysics.TURBINE_EFFICIENCY) * 1000));
    /** The exhaust goes to a condenser; mB/t that went there and into the air. */
    public final Value condensing = flag(mio_icif_steam_turbine::isCondensing), condensed = value(mio_icif_steam_turbine::getLastCondensed),
        vented = value(mio_icif_steam_turbine::getLastVented);

    public SteamTurbineMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public SteamTurbineMenu(int id, Inventory inventory, @Nullable mio_icif_steam_turbine machine) {
        super(mio_icif_menus.STEAM_TURBINE_MENU_TYPE.get(), id, inventory, machine, fluid -> mio_icif_steam_turbine.stateOf(fluid) != null);
    }
}
