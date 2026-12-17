package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_water_generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WaterPhysics;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** The water generator. */
public class WaterGeneratorMenu extends MachineMenu<mio_icif_water_generator> {

    /** 0.1.11.181: the bucket over the tank's filler, the battery at the end of the output cable. */
    public static final int BUCKET_X = 10, BUCKET_Y = 17, BATTERY_X = 146, BATTERY_Y = 58;

    public final Value energy = value(m -> m.getEnergyStorage().getAmount()), maxEnergy = value(m -> m.getEnergyStorage().getCapacity()),
        output = value(mio_icif_water_generator::getCurrentEnergyOutput);
    public final Value water = value(mio_icif_water_generator::getWaterAmount), maxWater = value(mio_icif_water_generator::getMaxWaterAmount);
    /** The water in front: there at all, the EU/t it gives, its speed in thousandths, where it comes from ({@link WaterPhysics.Source}, 3: it was placed). */
    public final Value inFront = flag(mio_icif_water_generator::hasWaterInFront), faceOutput = value(mio_icif_water_generator::getFaceOutput),
        faceSpeed = value(m -> Math.round(m.getFaceSpeed() * 1000)), source = value(mio_icif_water_generator::waterSource);

    public WaterGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public WaterGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_water_generator machine) {
        super(mio_icif_menus.WATER_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 2);
        slot(0, BUCKET_X, BUCKET_Y, stack -> stack.is(Items.WATER_BUCKET));
        slot(1, BATTERY_X, BATTERY_Y, MioIcifAPI.instance().getItemAPI()::isBattery);   // it is charged here: no redstone
        player(inventory, 162, 220);
    }
}
