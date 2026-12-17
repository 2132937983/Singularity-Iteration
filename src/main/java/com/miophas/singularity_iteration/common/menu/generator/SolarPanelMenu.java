package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.block.generator.SolarFootprint;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_solar_generator;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.common.energy.SolarRoutes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

/** Every solar panel; each kind has its own menu type. */
public class SolarPanelMenu extends GeneratorMenu<mio_icif_solar_generator> {
    /** 0.1.11.267: charge slot {@code i} of {@code count}, right of the sky: one, or four in a square. */
    public static int slotX(int i, int count) { return count == 1 ? 151 : 133 + i % 2 * 18; }
    public static int slotY(int i, int count) { return 18 + i / 2 * 18; }

    /** The light on the panel and that of a clear sky, W/m². */
    public final Value irradiance = value(m -> Math.round(m.getIrradiance())), clearSky = value(m -> Math.round(m.getClearSky()));
    /** Hundredths of an EU/t: now, at full light, and of all the panels joined to this one. */
    public final Value output = value(m -> Math.round(m.getOutput() * 100)), rated = value(m -> Math.round(m.ratedNow() * 100)),
        gridOutput = value(m -> Math.round(m.gridOutput() * 100));
    /** The cell in tenths of a degree; what the heat leaves, what the cloud lets through, the cooling and the night sky in thousandths. */
    public final Value cellTemperature = value(m -> Math.round(m.getCellTemperature() * 10)), derate = value(m -> Math.round(m.getDerate() * 1000)),
        cloud = value(m -> Math.round(m.getCloud() * 1000)), cooling = value(m -> Math.round(SolarRoutes.cooling(m.getProfile()) * 1000)),
        nightSky = value(m -> Math.round(m.getNightSky() * 1000));
    /** What shades the panel ({@code OPEN} to {@code NO_SKY} of the panel), the time of the day, the sun's height in tenths of a degree. */
    public final Value exposure = value(mio_icif_solar_generator::getExposure),
        dayTime = value(m -> m.getLevel() == null ? 0 : Math.floorMod(m.getLevel().getDayTime(), 24000L)), elevation = value(m -> Math.round(m.getElevation() * 10));
    public final Value today = value(m -> Math.round(m.getToday())), coreActive = flag(mio_icif_solar_generator::isCoreActive);
    /** The light that gives the full output, W/m²; direct light only; the cell keeps its temperature; photon resonance. */
    public final Value clip = value(m -> Math.round(m.getProfile().clip())), directOnly = flag(m -> m.getProfile().directOnly()),
        fixedCell = flag(m -> m.getProfile().fixedCell()), resonance = flag(m -> SolarRoutes.photonResonance(m.getProfile()));
    /** The panels joined to this one (1: alone) and what they store together; which edge of a wide panel this block is. */
    public final Value panels = value(mio_icif_solar_generator::getGridSize), tie = value(m -> SolarFootprint.tie(m.getBlockState()).ordinal());
    public final Wide stored = wide(mio_icif_solar_generator::gridStored), capacity = wide(mio_icif_solar_generator::gridCapacity);
    /** Light and output through the day, see {@link Recorder#pack}. */
    public final Values record = values(mio_icif_solar_generator.SAMPLES / 2, mio_icif_solar_generator::dayRecord);
    private final Values map = values(1 + mio_icif_solar_generator.MAP_INTS, mio_icif_solar_generator::map);

    public SolarPanelMenu(MenuType<?> type, int id, Inventory inventory, @Nullable mio_icif_solar_generator machine, int count) {
        super(type, id, inventory, machine, machine == null ? null : machine.getItemHandler(), count, mio_icif_solar_generator::getEnergyStorage);
        for (int i = 0; i < count; i++) charged(i, slotX(i, count), slotY(i, count));
        player(inventory);
    }

    /** 0.1.11.267: what is on the array map at (x, z), north up (see the block entity's CELL_ values; 0 none). */
    public int cell(int x, int z) {
        if (x < 0 || z < 0 || x >= mio_icif_solar_generator.MAP_W || z >= mio_icif_solar_generator.MAP_H) return 0;
        int i = x + mio_icif_solar_generator.MAP_W * z;
        return map.get(1 + i / 8) >>> 4 * (i % 8) & 15;
    }

    /** 0.1.11.267: this panel's cell on the map. */
    public int selfCell() { return map.get(0); }

    /** Whether all the joined panels are full. */
    public boolean full() { return capacity.get() > 0 && stored.get() >= capacity.get(); }
}
