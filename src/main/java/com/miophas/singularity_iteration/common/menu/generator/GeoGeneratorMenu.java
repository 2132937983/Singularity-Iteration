package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geo_generator;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/** The geothermal generator. */
public class GeoGeneratorMenu extends GeneratorMenu<mio_icif_geo_generator> {
    /** 0.1.11.181: lava in over the filler, the empty bucket under it, the battery at the end of the output cable. */
    public static final int CONTAINER_X = 10, CONTAINER_IN_Y = 17, CONTAINER_OUT_Y = 47, BATTERY_X = 150, BATTERY_Y = 57;
    public final Value lava = value(mio_icif_geo_generator::getLavaAmount), maxLava = value(mio_icif_geo_generator::getLavaCapacity),
        burning = flag(m -> m.getLavaAmount() > 0 && m.getEnergyStorage().getAmount() < m.getEnergyStorage().getCapacity());
    /** The lava around: hundredths of an EU/t, how much still and flowing, what the depth gives in thousandths. */
    public final Value worldHeat = value(m -> Math.round(m.getWorldHeat() * 100)), sources = value(mio_icif_geo_generator::getLavaSources),
        flowing = value(mio_icif_geo_generator::getLavaFlowing), depthFactor = value(m -> Math.round(m.getDepthFactor() * 1000));
    public final Value height = value(m -> m.getBlockPos().getY()), nether = flag(m -> m.getLevel() != null && m.getLevel().dimension() == Level.NETHER);

    public GeoGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public GeoGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_geo_generator machine) {
        super(mio_icif_menus.GEO_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 3, mio_icif_geo_generator::getEnergyStorage);
        slot(0, CONTAINER_X, CONTAINER_IN_Y, stack -> holds(stack, fluid -> fluid.isSame(Fluids.LAVA)) && (machine == null ? lava.get() < maxLava.get() : machine.getLavaAmount() < machine.getLavaCapacity()));
        output(1, CONTAINER_X, CONTAINER_OUT_Y);
        charged(2, BATTERY_X, BATTERY_Y);
        player(inventory);
    }
}
