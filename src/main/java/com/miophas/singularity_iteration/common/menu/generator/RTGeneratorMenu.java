package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_rt_generator;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.common.energy.RtgPhysics;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The radioisotope generator. */
public class RTGeneratorMenu extends GeneratorMenu<mio_icif_rt_generator> {
    public static final int PELLETS = 6;
    /** 0.1.11.181: the six pellets in their lead container, three by two (also the RT heat generator's). */
    public static final int PELLET_X = 14, PELLET_Y = 22, PELLET_DX = 19, PELLET_DY = 20;
    /** EU/t of the pellets at their best, and hundredths of an EU/t now. */
    public final Value base = value(mio_icif_rt_generator::getBaseRate), pellets = value(mio_icif_rt_generator::getPelletCount),
        output = value(m -> Math.round(m.getLastEu() * 100));
    /** The cold side: thousandths of the output it allows, tenths of a degree, its kind ({@link RtgPhysics}), whether it touches lava. */
    public final Value coldFactor = value(m -> Math.round(m.coldSide().factor() * 1000)), cold = value(m -> Math.round(m.coldSide().celsius() * 10)),
        coldKind = value(m -> m.coldSide().kind()), lava = flag(m -> m.coldSide().lava());
    /** Tenths of an EU/t. */
    public final Values chart = values(Recorder.SAMPLES, m -> m.getChart().samples());

    public RTGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public RTGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_rt_generator machine) {
        super(mio_icif_menus.RT_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), PELLETS, mio_icif_rt_generator::getEnergyStorage);
        for (int i = 0; i < PELLETS; i++) slot(i, PELLET_X + i % 3 * PELLET_DX, PELLET_Y + i / 3 * PELLET_DY, stack -> stack.is(mio_icif_resources.RTG_PELLET.get()));
        player(inventory);
    }
}
