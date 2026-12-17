package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geomagnetic_generator;
import com.miophas.singularity_iteration.common.energy.GeomagPhysics;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The geomagnetic generator, with the world's magnetic storms of the last three days. */
public class GeomagneticGeneratorMenu extends GeneratorMenu<mio_icif_geomagnetic_generator> {
    /** 0.1.11.181: the battery under the pickup coil. */
    public static final int BATTERY_X = 145, BATTERY_Y = 58;
    /** The points of the trace, the Kp bars, the ticks they show. */
    public static final int TRACE = 72, KP = 24, SPAN = 3 * GeomagPhysics.DAY;
    public final Value complete = flag(mio_icif_geomagnetic_generator::isStructureComplete), output = value(mio_icif_geomagnetic_generator::getPowerOutput);
    /** Thousandths, tenths, and thousandths of what the place (depth, solid ground, biome) could give. */
    public final Value disturbance = value(m -> Math.round(m.getDisturbance() * 1000)), kp = value(m -> Math.round(m.getKp() * 10)),
        site = value(m -> Math.round(m.getSiteRatio() * 1000));
    /** The time of the day at the end of the trace. */
    public final Value end = value(m -> Math.floorMod(grid(m), (long) GeomagPhysics.DAY));
    private final Values history = values(TRACE + KP, this::history);
    private long historyGrid = Long.MIN_VALUE;

    public GeomagneticGeneratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public GeomagneticGeneratorMenu(int id, Inventory inventory, @Nullable mio_icif_geomagnetic_generator machine) {
        super(mio_icif_menus.GEOMAGNETIC_GENERATOR_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 1, mio_icif_geomagnetic_generator::getEnergyStorage);
        charged(0, BATTERY_X, BATTERY_Y);
        player(inventory);
    }

    /** Point {@code i} of the trace, thousandths. */
    public int trace(int i) { return history.get(i); }
    /** The Kp of three hours, tenths. */
    public int kpBar(int i) { return history.get(TRACE + i); }

    /** The trace moves one point at a time: it is worked out and sent only then. */
    private static long grid(mio_icif_geomagnetic_generator machine) {
        int step = SPAN / TRACE;
        return machine.getLevel() == null ? 0 : Math.floorDiv(machine.getLevel().getDayTime(), (long) step) * step;
    }

    private int @Nullable [] history(mio_icif_geomagnetic_generator machine) {
        long grid = grid(machine), seed = machine.getLevel() == null ? 0 : GeomagPhysics.seed(machine.getLevel());
        if (grid == historyGrid) return null;
        historyGrid = grid;
        int[] history = new int[TRACE + KP];
        for (int i = 0; i < TRACE; i++) history[i] = (int) Math.round(GeomagPhysics.disturbance(seed, grid - SPAN + (long) SPAN * (i + 1) / TRACE) * 1000);
        for (int i = 0; i < KP; i++) history[TRACE + i] = (int) Math.round(GeomagPhysics.kp(seed, grid - SPAN + 3000L * i + 1500) * 10);
        return history;
    }
}
