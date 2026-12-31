package com.miophas.singularity_iteration.common.menu.huentity;

import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_solid_heat_generator;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The solid fuel heat generator. */
public class SolidHeatGeneratorMenu extends MachineMenu<mio_icif_solid_heat_generator> {

    public final Value working = flag(mio_icif_solid_heat_generator::isWorking);
    public final Value burnTime = value(mio_icif_solid_heat_generator::getBurnTime);
    private final Value maxBurnTime = value(mio_icif_solid_heat_generator::getMaxBurnTime);

    public SolidHeatGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public SolidHeatGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_solid_heat_generator machine) {
        super(mio_icif_menus.SOLID_HEAT_GENERATOR_MENU_TYPE.get(), id, inventory, machine, mio_icif_solid_heat_generator::getItemHandler, 2);
        slot(0, 80, 45, mio_icif_solid_heat_generator::isFuel);
        output(1, 113, 45);
        player(inventory, 126, 184);
    }

    /** How much of the fuel at work is burned, percent. */
    public int getBurnProgress() { return maxBurnTime.get() <= 0 ? 0 : (maxBurnTime.get() - burnTime.get()) * 100 / maxBurnTime.get(); }
}
