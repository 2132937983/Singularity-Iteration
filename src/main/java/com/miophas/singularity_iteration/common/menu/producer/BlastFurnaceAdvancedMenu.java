package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace_advanced;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The advanced blast furnace. */
public class BlastFurnaceAdvancedMenu extends MachineMenu<mio_icif_blast_furnace_advanced> {

    public final Value heat = value(mio_icif_blast_furnace_advanced::getHeatStored), maxHeat = value(mio_icif_blast_furnace_advanced::getHeatCapacity), progress = value(mio_icif_blast_furnace_advanced::getProgress), maxProgress = value(mio_icif_blast_furnace_advanced::getMaxProgress),
        airAmount = value(mio_icif_blast_furnace_advanced::getAirAmount), airCapacity = value(mio_icif_blast_furnace_advanced::getAirCapacity);

    public BlastFurnaceAdvancedMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public BlastFurnaceAdvancedMenu(int id, Inventory inventory, @Nullable mio_icif_blast_furnace_advanced machine) {
        super(mio_icif_menus.BLAST_FURNACE_ADVANCED_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 7);
        input(0, 35, 33);
        output(1, 134, 56);
        output(2, 152, 56);
        slot(3, 26, 56, stack -> mio_icif_cells.isCellContainingFluid(stack, mio_icif_fluids.AIR.get()));
        output(4, 44, 56);
        upgrades(5, 2);
        player(inventory, 84, 142);
    }

    public boolean isHot() { return heat.get() >= maxHeat.get(); }
}
