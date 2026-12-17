package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_wind_generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WindRoseBuffer;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The wind generator. */
public class WindGeneratorMenu extends GeneratorMenu<mio_icif_wind_generator> {
    /** 0.1.11.181: the battery at the foot of the mast. */
    public static final int SLOT_X = 12, SLOT_Y = 58;
    public final Value generating = flag(mio_icif_wind_generator::isGenerating), output = value(mio_icif_wind_generator::getCurrentEnergyOutput);
    /** The wind, where it comes from (degrees), what the weather makes of it in hundredths. */
    public final Value wind = value(mio_icif_wind_generator::getWindStrength), bearing = value(mio_icif_wind_generator::getWindBearing),
        weather = value(m -> Math.round(m.weather() * 100));
    /** Its height less the obstacles around it, and the height where output starts. */
    public final Value height = value(mio_icif_wind_generator::getEffectiveHeight), obstacles = value(mio_icif_wind_generator::getObstacleCount),
        baseHeight = value(mio_icif_wind_generator::baseHeight);
    /** See {@link WindRoseBuffer#data}. */
    public final Values rose = values(WindRoseBuffer.DATA_INTS, m -> m.getRose().data());

    public WindGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public WindGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_wind_generator machine) {
        super(mio_icif_menus.WIND_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 1, mio_icif_wind_generator::getEnergyStorage);
        input(0, SLOT_X, SLOT_Y);
        player(inventory);
    }
}
