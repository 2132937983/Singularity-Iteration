package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matter_elc;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The matter generator (0.1.11.265: whole numbers). */
public class MatterElcMenu extends MachineMenu<mio_icif_matter_elc> {

    public static final int AMPLIFIER_X = 9, AMPLIFIER_Y = 18, OUTPUT_X = 150, OUTPUT_Y = 66, CONTAINER_X = 150, CONTAINER_Y = 18;
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240;

    /** The EU put into the next mB, the EU stored, the EU the amplifier still boosts, and the EU taken in the last tick. */
    public final Wide work = wide(m -> m.getFabricationProgress().whole()), stored = wide(m -> m.getEnergyStorage().getAmount()),
        credit = wide(m -> m.getAmplifierCredit().whole()), input = wide(mio_icif_matter_elc::getLastInput);
    public final Tank fluid = tank(mio_icif_matter_elc::getUuMatterTank);
    /** The amplifier at work, stopped by redstone, the tank full. */
    public final Value amplifying = flag(mio_icif_matter_elc::isAmplifying), stopped = flag(mio_icif_matter_elc::isStopped), full = flag(m -> m.getUuMatterAmount() >= m.getUuMatterCapacity());

    public MatterElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public MatterElcMenu(int id, Inventory inventory, @Nullable mio_icif_matter_elc machine) {
        super(mio_icif_menus.MATTER_ELC_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 7);
        input(0, AMPLIFIER_X, AMPLIFIER_Y);
        output(1, OUTPUT_X, OUTPUT_Y);
        input(2, CONTAINER_X, CONTAINER_Y);
        upgrades(3, 4);
        player(inventory, 160, 218);
    }
}
