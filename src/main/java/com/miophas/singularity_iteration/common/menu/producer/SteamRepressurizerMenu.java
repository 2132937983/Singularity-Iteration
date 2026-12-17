package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_repressurizer;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The steam repressurizer: two tanks and its heat. */
public class SteamRepressurizerMenu extends MachineMenu<mio_icif_steam_repressurizer> {

    public final Tank input = tank(mio_icif_steam_repressurizer::getInputTank), output = tank(mio_icif_steam_repressurizer::getOutputTank);
    public final Value heat = value(mio_icif_steam_repressurizer::getHeatStored), maxHeat = value(m -> mio_icif_steam_repressurizer.HEAT_CAPACITY);

    public SteamRepressurizerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public SteamRepressurizerMenu(int id, Inventory inventory, @Nullable mio_icif_steam_repressurizer machine) {
        super(mio_icif_menus.STEAM_REPRESSURIZER_MENU_TYPE.get(), id, inventory, machine, null, 0);
        player(inventory, 162, 220);
    }
}
