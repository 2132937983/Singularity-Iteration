package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_drop_generator;
import com.miophas.singularity_iteration.common.energy.IncineratorPhysics;
import com.miophas.singularity_iteration.common.energy.Recorder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

/** The item generators. */
public class DropGeneratorMenu extends GeneratorMenu<mio_icif_drop_generator> {
    /** 0.1.11.181: the ash drawer under the grate. */
    public static final int ASH_X = 26, ASH_Y = 56;
    /** The ticks of fuel left, EU/t, EU for each tick of fuel at its best, how far it collects. */
    public final Value fuel = value(mio_icif_drop_generator::getFuel), working = flag(mio_icif_drop_generator::isWorking),
        output = value(mio_icif_drop_generator::getLastEu), production = value(mio_icif_drop_generator::getProduction), range = value(mio_icif_drop_generator::getScanRange);
    /** The chamber in °C, its efficiency in thousandths, the ash in the drawer. */
    public final Value chamber = value(m -> Math.round(m.getChamber())), efficiency = value(m -> Math.round(IncineratorPhysics.efficiency(m.getChamber()) * 1000)),
        ash = value(mio_icif_drop_generator::getAsh);
    /** The chamber. */
    public final Values chart = values(Recorder.SAMPLES, m -> m.getChart().samples());

    public DropGeneratorMenu(MenuType<?> type, int id, Inventory inventory, @Nullable mio_icif_drop_generator machine) {
        super(type, id, inventory, machine, machine == null ? null : machine.getAshHandler(), 1, mio_icif_drop_generator::getEnergyStorage);
        output(0, ASH_X, ASH_Y);
        player(inventory);
    }
}
