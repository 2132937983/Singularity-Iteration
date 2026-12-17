package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The extractor. */
public class ExtractorMenu extends ProcessingMenu<ExtractorBlockEntity> {
    public static final int INPUT_SLOT = 0;

    public final Value power = power(), energyPermille = energyPermille();

    public ExtractorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public ExtractorMenu(int id, Inventory inventory, @Nullable ExtractorBlockEntity machine) {
        super(mio_icif_menus.EXTRACTOR_ELC_MENU_TYPE.get(), id, inventory, machine, 7, ExtractorBlockEntity::processStatus);
        input(INPUT_SLOT, MergedSlots.Screw.IN_X, MergedSlots.Screw.IN_Y);
        output(1, MergedSlots.Screw.OUT_X, MergedSlots.Screw.OUT_Y);
        battery(2);
        upgrades(3, 4);
        player(inventory);
    }
}
