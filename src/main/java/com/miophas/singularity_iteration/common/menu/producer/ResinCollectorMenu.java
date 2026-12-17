package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.ResinCollectorBlockEntity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

public class ResinCollectorMenu extends MachineMenu<ResinCollectorBlockEntity> {
    public ResinCollectorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public ResinCollectorMenu(int id, Inventory inventory, @Nullable ResinCollectorBlockEntity machine) {
        super(mio_icif_menus.RESIN_COLLECTOR_MENU.get(), id, inventory, machine, ResinCollectorBlockEntity::getItemHandler, 1);
        input(0, 80, 35);
        player(inventory, 67, 125);
    }
}
