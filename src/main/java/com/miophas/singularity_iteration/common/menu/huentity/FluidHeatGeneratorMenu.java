package com.miophas.singularity_iteration.common.menu.huentity;

import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_fluid_heat_generator;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The liquid fuel heat generator. */
public class FluidHeatGeneratorMenu extends MachineMenu<mio_icif_fluid_heat_generator> {

    public static final int FUEL_BUCKET_SLOT = 0, EMPTY_BUCKET_SLOT = 1;

    public final Value burnTime = value(mio_icif_fluid_heat_generator::getBurnTime);
    private final Value maxBurnTime = value(mio_icif_fluid_heat_generator::getMaxBurnTime);
    public final Tank fuel = tank(m -> m.getFuelHandler().getFluidInTank(0), mio_icif_fluid_heat_generator::getFuelCapacity);
    /** The HU that went out in the last tick, and the most this fuel gives. */
    public final Value transmitHeat = value(mio_icif_fluid_heat_generator::getTransmitHeat), maxHeatOutput = value(mio_icif_fluid_heat_generator::getCurrentHeatOutput);

    public FluidHeatGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public FluidHeatGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_fluid_heat_generator machine) {
        super(mio_icif_menus.FLUID_HEAT_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 2);
        input(FUEL_BUCKET_SLOT, 27, 21);
        output(EMPTY_BUCKET_SLOT, 27, 54);
        player(inventory, 84, 142);
    }

    /** How much of the fuel at work is burned, percent. */
    public int getBurnProgress() { return maxBurnTime.get() <= 0 ? 0 : (maxBurnTime.get() - burnTime.get()) * 100 / maxBurnTime.get(); }
}
