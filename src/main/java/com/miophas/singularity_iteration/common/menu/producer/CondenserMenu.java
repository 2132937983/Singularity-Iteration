package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The condenser: four vents, the container for the distilled water, a battery and one upgrade. */
public class CondenserMenu extends ElectricMenu<mio_icif_condenser> {

    public static final int VENT_X = 35, VENT_Y = 18, VENT_STEP = 20, CONTAINER_X = 138, CONTAINER_IN_Y = 18, CONTAINER_OUT_Y = 44, BATTERY_X = 10, BATTERY_Y = 58;

    public final Value progress = progress(), steamAmount = value(m -> m.getSteamTank().getFluidAmount()), distilledAmount = value(m -> m.getDistilledTank().getFluidAmount());

    public CondenserMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public CondenserMenu(int id, Inventory inventory, @Nullable mio_icif_condenser machine) {
        super(mio_icif_menus.CONDENSER_MENU_TYPE.get(), id, inventory, machine, 8);
        for (int i = 0; i < 4; i++) input(i, VENT_X + i * VENT_STEP, VENT_Y);
        input(4, CONTAINER_X, CONTAINER_IN_Y);
        output(5, CONTAINER_X, CONTAINER_OUT_Y);
        battery(6, BATTERY_X, BATTERY_Y);
        upgrades(7, 1);
        player(inventory, 162, 220);
    }
}
