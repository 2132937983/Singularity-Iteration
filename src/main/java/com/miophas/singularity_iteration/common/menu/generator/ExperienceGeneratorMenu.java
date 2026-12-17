package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_experience_generator;
import com.miophas.singularity_iteration.common.energy.Recorder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

/** The experience generators. */
public class ExperienceGeneratorMenu extends GeneratorMenu<mio_icif_experience_generator> {
    /** The points in stock, EU/t, EU for each point, how far it collects. */
    public final Value stock = value(mio_icif_experience_generator::getFuel), working = flag(mio_icif_experience_generator::isWorking),
        output = value(mio_icif_experience_generator::getLastEu), production = value(mio_icif_experience_generator::getProduction),
        range = value(mio_icif_experience_generator::getScanRange);
    /** EU/t. */
    public final Values chart = values(Recorder.SAMPLES, m -> m.getChart().samples());

    public ExperienceGeneratorMenu(MenuType<?> type, int id, Inventory inventory, @Nullable mio_icif_experience_generator machine) {
        super(type, id, inventory, machine, null, 0, mio_icif_experience_generator::getEnergyStorage);
        player(inventory);
    }
}
