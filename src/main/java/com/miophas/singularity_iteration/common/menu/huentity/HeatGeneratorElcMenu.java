package com.miophas.singularity_iteration.common.menu.huentity;

import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_generator_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The electric heat generator: a battery and ten coils. */
public class HeatGeneratorElcMenu extends ElectricMenu<mio_icif_heat_generator_elc> {

    public static final int BATTERY_SLOT = 0;

    public final Value coilCount = value(mio_icif_heat_generator_elc::getCoilCount), transmitHeat = value(mio_icif_heat_generator_elc::getTransmitHeat),
        maxHeatEmittedPerTick = value(mio_icif_heat_generator_elc::getMaxHeatEmittedPerTick);

    public HeatGeneratorElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public HeatGeneratorElcMenu(int id, Inventory inventory, @Nullable mio_icif_heat_generator_elc machine) {
        super(mio_icif_menus.HEAT_GENERATOR_ELC_MENU_TYPE.get(), id, inventory, machine, 11);
        battery(BATTERY_SLOT, 8, 62);
        for (int i = 0; i < 10; i++) input(1 + i, 44 + i % 5 * 18, 27 + i / 5 * 18);
        player(inventory, 126, 184);
    }
}
