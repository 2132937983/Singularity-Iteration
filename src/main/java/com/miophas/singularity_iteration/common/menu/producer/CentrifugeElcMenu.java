package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The thermal centrifuge. */
public class CentrifugeElcMenu extends ProcessingMenu<mio_icif_centrifuge_elc> {
    /** The casing's heat, the most it holds and what the input needs, HU. */
    public final Value heat = value(mio_icif_centrifuge_elc::getHeatStorage), maxHeat = value(m -> mio_icif_centrifuge_elc.MAX_HEAT),
        requiredHeat = value(mio_icif_centrifuge_elc::requiredHeat);
    public final Value rotorSpeedPermille = value(m -> Math.round(m.getRotorSpeed() * 1000)), energyPermille = energyPermille();

    public CentrifugeElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public CentrifugeElcMenu(int id, Inventory inventory, @Nullable mio_icif_centrifuge_elc machine) {
        super(mio_icif_menus.CENTRIFUGE_ELC_MENU_TYPE.get(), id, inventory, machine, 9, mio_icif_centrifuge_elc::processStatus);
        input(0, MergedSlots.Centrifuge.IN_X, MergedSlots.Centrifuge.IN_Y);
        for (int i = 0; i < 3; i++) output(1 + i, MergedSlots.Centrifuge.OUT_X, MergedSlots.Centrifuge.OUT_TOP_Y + i * MergedSlots.Centrifuge.OUT_STEP);
        battery(4);
        upgrades(5, 4);
        player(inventory);
    }
}
