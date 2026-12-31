package com.miophas.singularity_iteration.common.menu.kuentity;

import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Kinetic_Generator_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The electric kinetic generator: a battery and ten motors. */
public class KineticGeneratorElcMenu extends ElectricMenu<mio_icif_Kinetic_Generator_elc> {

    /** The KU that went out in the last tick, and the most these motors give. */
    public final Value kineticGeneration = value(mio_icif_Kinetic_Generator_elc::getKineticDeliveredLastTick), maxKineticGeneration = value(mio_icif_Kinetic_Generator_elc::getMaxKineticForMotors);

    public KineticGeneratorElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public KineticGeneratorElcMenu(int id, Inventory inventory, @Nullable mio_icif_Kinetic_Generator_elc machine) {
        super(mio_icif_menus.KINETIC_GENERATOR_ELC_MENU_TYPE.get(), id, inventory, machine, 11);
        battery(0, 8, 62);
        for (int i = 0; i < 10; i++) input(1 + i, 44 + i % 5 * 18, 27 + i / 5 * 18);
        player(inventory, 126, 184);
    }
}
