package com.miophas.singularity_iteration.common.menu.huentity;

import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_rt_heat_generator;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.generator.RTGeneratorMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The radioisotope heat generator. */
public class RTHeatGeneratorMenu extends MachineMenu<mio_icif_rt_heat_generator> {
    public final Value heat = value(m -> m.getHeatStorage().getHeatStored()), maxHeat = value(m -> m.getHeatStorage().getMaxHeatStored());
    /** HU/t. */
    public final Value output = value(mio_icif_rt_heat_generator::getCurrentHeatRate), pellets = value(mio_icif_rt_heat_generator::getPellets);
    /** HU/t. */
    public final Values chart = values(Recorder.SAMPLES, m -> m.getChart().samples());

    public RTHeatGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public RTHeatGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_rt_heat_generator machine) {
        super(mio_icif_menus.RT_HEAT_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), RTGeneratorMenu.PELLETS);
        for (int i = 0; i < RTGeneratorMenu.PELLETS; i++) slot(i, RTGeneratorMenu.PELLET_X + i % 3 * RTGeneratorMenu.PELLET_DX,
            RTGeneratorMenu.PELLET_Y + i / 3 * RTGeneratorMenu.PELLET_DY, stack -> stack.is(mio_icif_resources.RTG_PELLET.get()));
        player(inventory, 162, 220);
    }
}
