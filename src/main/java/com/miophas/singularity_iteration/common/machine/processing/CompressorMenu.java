package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The compressor (slot 3 of its inventory is not used). */
public class CompressorMenu extends ProcessingMenu<CompressorBlockEntity> {
    public static final int INPUT_SLOT = 0;

    public final Value energyPerOperation = value(m -> m.processCost().energy()), power = value(m -> m.processCost().power()), energyPermille = energyPermille();

    public CompressorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public CompressorMenu(int id, Inventory inventory, @Nullable CompressorBlockEntity machine) {
        super(mio_icif_menus.COMPRESSOR_ELC_MENU_TYPE.get(), id, inventory, machine, 8, CompressorBlockEntity::processStatus);
        input(INPUT_SLOT, MergedSlots.Press.IN_X, MergedSlots.Press.IN_Y);
        battery(1);
        output(2, MergedSlots.Press.OUT_X, MergedSlots.Press.OUT_Y);
        upgrades(4, 4);
        player(inventory);
    }
}
