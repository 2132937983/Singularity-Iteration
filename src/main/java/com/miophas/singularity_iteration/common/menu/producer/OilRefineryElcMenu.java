package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_oil_refinery_elc;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The oil refinery. */
public class OilRefineryElcMenu extends ElectricMenu<mio_icif_oil_refinery_elc> {

    public final Value progress = progress(), maxProgress = maxProgress();
    public final Tank inputFluid = tank(mio_icif_oil_refinery_elc::getInputTank), outputFluid = tank(mio_icif_oil_refinery_elc::getOutputTank);

    public OilRefineryElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public OilRefineryElcMenu(int id, Inventory inventory, @Nullable mio_icif_oil_refinery_elc machine) {
        super(mio_icif_menus.OIL_REFINERY_ELC_MENU_TYPE.get(), id, inventory, machine, 9);
        input(0, 25, 17);
        output(1, 25, 48);
        slot(2, 127, 17, mio_icif_cells::isEmptyCell);
        output(3, 127, 48);
        battery(4, 76, 63);
        upgrades(5, 4);
        player(inventory, 126, 184);
    }
}
