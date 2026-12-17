package com.miophas.singularity_iteration.common.menu.storage;

import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_gesu_core_entity;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

public class GESUCoreMenu extends StorageCoreMenu<mio_icif_gesu_core_entity> {
    public final Value inputModuleCount = value(mio_icif_gesu_core_entity::getInputModuleCount),
        outputModuleCount = value(m -> m.getOutputIvModuleCount() + m.getOutputLuvModuleCount());

    public GESUCoreMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public GESUCoreMenu(int id, Inventory inventory, @Nullable mio_icif_gesu_core_entity machine) {
        super(mio_icif_menus.GESU_CORE_MENU_TYPE.get(), id, inventory, machine, mio_icif_gesu_core_entity.CHARGE_SLOT, mio_icif_gesu_core_entity.DISCHARGE_SLOT);
    }
}
