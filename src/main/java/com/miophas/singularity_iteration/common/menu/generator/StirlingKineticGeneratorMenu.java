package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The Stirling kinetic generator. */
public class StirlingKineticGeneratorMenu extends MachineMenu<mio_icif_Stirling_Kinetic_Generator> {
    /** 0.1.11.181: the containers over and under their fillers. */
    public static final int COL1 = 10, COL2 = 30, ROW_WATER = 17, ROW_HOT = 57;
    public final Value water = value(mio_icif_Stirling_Kinetic_Generator::getWaterAmount), hotWater = value(mio_icif_Stirling_Kinetic_Generator::getHotWaterAmount),
        capacity = value(mio_icif_Stirling_Kinetic_Generator::getMaxFluidAmount);
    /** The heater and the cooler in tenths of a degree, the Carnot factor in thousandths, the heat through them in tenths of a HU/t. */
    public final Value hot = value(m -> Math.round(m.head().hot() * 10)), cold = value(m -> Math.round(m.head().cold() * 10)),
        factor = value(m -> Math.round(m.head().factor() * 1000)), flow = value(m -> Math.round(m.head().flow() * 10));
    /** KU/t given, rpm, KU in the flywheel. */
    public final Value output = value(mio_icif_Stirling_Kinetic_Generator::getLastDelivered), rpm = value(mio_icif_Stirling_Kinetic_Generator::getRPM),
        overspeed = flag(mio_icif_Stirling_Kinetic_Generator::isOverspeed), flywheel = value(mio_icif_Stirling_Kinetic_Generator::getKUBuffer);

    public StirlingKineticGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public StirlingKineticGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_Stirling_Kinetic_Generator machine) {
        super(mio_icif_menus.STIRLING_KINETIC_GENERATOR_MENU_TYPE.get(), id, inventory, machine, mio_icif_Stirling_Kinetic_Generator::getItemHandler, 7);
        input(mio_icif_Stirling_Kinetic_Generator.COOL_FLUID_INPUT_SLOT, COL1, ROW_WATER);
        input(mio_icif_Stirling_Kinetic_Generator.COOL_OUTPUT_SLOT, COL2, ROW_WATER);
        input(mio_icif_Stirling_Kinetic_Generator.HOT_FLUID_INPUT_SLOT, COL1, ROW_HOT);
        input(mio_icif_Stirling_Kinetic_Generator.HOT_OUTPUT_SLOT, COL2, ROW_HOT);
        upgrades(mio_icif_Stirling_Kinetic_Generator.UPGRADE_SLOT_START, mio_icif_Stirling_Kinetic_Generator.UPGRADE_SLOT_COUNT);
        player(inventory, 162, 220);
    }
}
