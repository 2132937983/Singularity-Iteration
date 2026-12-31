package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_electrolyzer_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The electrolyzer. */
public class ElectrolyzerElcMenu extends ElectricMenu<mio_icif_electrolyzer_elc> {

    /** 1 charging, 2 discharging, 0 idle. */
    public final Value status = value(m -> m.isCharging() ? 1 : m.isDischarging() ? 2 : 0);

    public ElectrolyzerElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public ElectrolyzerElcMenu(int id, Inventory inventory, @Nullable mio_icif_electrolyzer_elc machine) {
        super(mio_icif_menus.ELECTROLYZER_MENU_TYPE.get(), id, inventory, machine, 2);
        input(0, 54, 35);
        output(1, 112, 35);
        player(inventory, 126, 184);
    }
}
