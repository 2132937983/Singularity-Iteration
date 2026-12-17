package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.energy.EngineMachine;
import com.miophas.singularity_iteration.common.energy.EngineGovernor;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/** The engines: the semifluid generators and the diesel generator. */
public class EngineMenu<E extends AbstractGeneratorBlockEntity & EngineMachine> extends FuelledMenu<E> {
    /** {@link EngineGovernor#state}; thousandths of the full load, rpm, tenths of a degree. */
    public final Value state = value(m -> m.getEngine().state()), load = value(m -> Math.round(m.getEngine().load() * 1000)),
        rpm = value(m -> Math.round(m.getEngine().rpm())), coolant = value(m -> Math.round(m.getEngine().coolant() * 10));
    /** Hundredths of an EU/t; thousandths of a mB/t; thousandths; tenths of an EU for each mB. */
    public final Value output = value(m -> Math.round(m.getEngine().lastOutput() * 100)), rated = value(m -> Math.round(m.engineRated() * 100)),
        fuelFlow = value(m -> Math.round(m.getEngine().fuelFlow() * 1000)), efficiency = value(m -> Math.round(m.getEngine().efficiency() * 1000)),
        euPerMb = value(m -> Math.round(m.engineEuPerMb() * m.getEngine().efficiency() * 10));
    public final Tank fuel = tank(m -> m.getFuelTank());
    public final Value cylinders = value(m -> m.getEngine().cylinders);
    /** Load and exhaust, see {@link Recorder#pack}; the oldest sample is at {@link #recordHead}. */
    public final Value recordHead = value(m -> m.getEngine().recordHead());
    public final Values record = values(EngineGovernor.SAMPLES / 2, m -> m.getEngine().record());

    public EngineMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, Predicate<Fluid> fuel) {
        super(type, id, inventory, machine, fuel);
    }
}
