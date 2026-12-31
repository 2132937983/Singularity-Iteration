package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.mio_icif_Thermal_Generator;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The thermal generator. */
public class ThermalGeneratorMenu extends GeneratorMenu<mio_icif_Thermal_Generator> {
    /** 0.1.11.181: the fuel in the furnace's feed door, the battery under the furnace. */
    public static final int FUEL_X = 15, FUEL_Y = 33, BATTERY_X = 15, BATTERY_Y = 88;
    /** It burns; the fire is kept low because the energy has no place; the heat in thousandths. */
    public final Value firing = flag(mio_icif_Thermal_Generator::isFiring), banked = flag(mio_icif_Thermal_Generator::isBanked), heat = value(m -> Math.round(m.getHeat() * 1000));
    /** Hundredths of an EU/t, now and at full heat. */
    public final Value output = value(m -> Math.round(m.getLastOutput() * 100)), maxOutput = value(m -> Math.round(m.maxOutput() * 100));
    /** Ticks: what is left of the item that burns, all it had, and of one more. */
    public final Value burnLeft = value(m -> (long) Math.ceil(Math.max(0, m.getBurnLeft()))), burnDuration = value(m -> m.burnDuration),
        nextBurn = value(m -> m.getFuelBurnTime(m.getItemHandler().getStackInSlot(0)));
    /** Heat and output in one revolution of the paper, see {@link Recorder#pack}; where the paper is. */
    public final Values record = values(mio_icif_Thermal_Generator.SAMPLES / 2, mio_icif_Thermal_Generator::record);
    public final Value time = value(m -> m.getLevel() == null ? 0 : m.getLevel().getGameTime() % mio_icif_Thermal_Generator.REVOLUTION);

    public ThermalGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public ThermalGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_Thermal_Generator machine) {
        super(mio_icif_menus.THERMAL_GENERATOR_MENU_TYPE.get(), id, inventory, machine, mio_icif_Thermal_Generator::getItemHandler, 2, mio_icif_Thermal_Generator::getEnergyStorage);
        slot(0, FUEL_X, FUEL_Y, stack -> mio_icif_Thermal_Generator.fuelBurnTime(stack) > 0);
        charged(1, BATTERY_X, BATTERY_Y);
        player(inventory);
    }

    /** The fuel in the slot. */
    public int fuelCount() { return slots.getFirst().hasItem() ? slots.getFirst().getItem().getCount() : 0; }
}
