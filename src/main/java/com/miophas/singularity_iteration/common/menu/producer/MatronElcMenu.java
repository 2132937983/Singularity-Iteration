package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matron_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The crop matron. */
public class MatronElcMenu extends ElectricMenu<mio_icif_matron_elc> {

    public final Tank water = tank(mio_icif_matron_elc::getWaterTank);
    public final Value weedExAmount = value(m -> m.getWeedExTank().getFluidAmount());

    public MatronElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public MatronElcMenu(int id, Inventory inventory, @Nullable mio_icif_matron_elc machine) {
        super(mio_icif_menus.MATRON_ELC_MENU_TYPE.get(), id, inventory, machine, 21);
        battery(0, 134, 80);
        input(1, 26, 71);
        output(2, 26, 89);
        for (int i = 0; i < 7; i++) input(10 + i, 26 + i * 18, 27);   // weed-ex
        for (int i = 0; i < 7; i++) input(3 + i, 26 + i * 18, 50);   // fertilizer
        upgrades(17, 4);
        player(inventory, 110, 168);
    }
}
