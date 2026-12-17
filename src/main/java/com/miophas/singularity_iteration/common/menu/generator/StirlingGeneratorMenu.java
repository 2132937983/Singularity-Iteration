package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.energy.StirlingMachine;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** The Stirling generators. */
public class StirlingGeneratorMenu<E extends BlockEntity & StirlingMachine> extends GeneratorMenu<E> {
    /** The heater and the cooler in tenths of a degree, the Carnot factor in thousandths, the heat through them in tenths of a HU/t. */
    public final Value hot = value(m -> Math.round(m.head().hot() * 10)), cold = value(m -> Math.round(m.head().cold() * 10)),
        factor = value(m -> Math.round(m.head().factor() * 1000)), flow = value(m -> Math.round(m.head().flow() * 10));
    /** Cooled by water; the air in tenths of a degree; the heat it is built for, HU/t; thousandths of an EU for each HU. */
    public final Value water = flag(m -> m.head().water()), ambient = value(m -> Math.round(m.head().ambientTemperature() * 10)),
        ratedHeat = value(m -> Math.round(m.head().rated())), ratio = value(m -> Math.round(m.ratio() * 1000));

    public StirlingGeneratorMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine) {
        super(type, id, inventory, machine, null, 0, m -> m.getEnergyStorage());
        player(inventory);
    }
}
