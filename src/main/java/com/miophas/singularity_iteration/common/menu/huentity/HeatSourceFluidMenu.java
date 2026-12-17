package com.miophas.singularity_iteration.common.menu.huentity;

import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The fluid heat exchanger: hot fluid in, cooled fluid out, up to ten heat conductors. */
public class HeatSourceFluidMenu extends MachineMenu<mio_icif_heat_source_fluid> {

    public final Tank inputFluid = tank(mio_icif_heat_source_fluid::getInputTank), outputFluid = tank(mio_icif_heat_source_fluid::getOutputTank);
    /** The HU that were taken last (kept while nothing takes any) and the most it can give now, 10 HU/t a conductor. */
    public final Value transmitHeat = value(mio_icif_heat_source_fluid::getTransmitHeat), maxHeatOutput = value(mio_icif_heat_source_fluid::getCurrentHeatOutput);
    public final Value heatStored = value(mio_icif_heat_source_fluid::getHeatStored), heatCapacity = value(mio_icif_heat_source_fluid::getHeatCapacity);

    public HeatSourceFluidMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public HeatSourceFluidMenu(int id, Inventory inventory, @Nullable mio_icif_heat_source_fluid machine) {
        super(mio_icif_menus.HEAT_SOURCE_FLUID_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 17);
        input(0, 8, 103);
        output(1, 26, 103);
        input(2, 134, 103);
        output(3, 152, 103);
        for (int i = 0; i < 10; i++) single(4 + i, 46 + i % 5 * 17, 50 + i / 5 * 22, stack -> stack.is(mio_icif_resources.HEATCONDUCTOR.get()));
        for (int i = 0; i < 3; i++) slot(14 + i, 62 + i * 18, 103, this::isUpgrade);
        player(inventory, 122, 180);
    }
}
