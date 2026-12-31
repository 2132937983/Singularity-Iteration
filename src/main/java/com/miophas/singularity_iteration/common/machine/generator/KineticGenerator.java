// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.generator;

import com.miophas.singularity_iteration.common.menu.generator.KineticGeneratorMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The table of the kinetic generators (0.1.11.414): one block entity class for the three, which were three copies.
 *
 * <p>{@link #otherEuPerKu}: 0.1.11.12: EU per KU from any kinetic source but the wind and water kinetic generators (steam,
 * Stirling, electric). It was a tenth of their rate, below the basic kinetic generator's; now always above it. The basic
 * generator takes every source alike.
 *
 * <p>{@link #maxExtract} must be at least the largest packet the generator announces: the FE ledger's output allowance follows
 * it, so a smaller value held the generator below the voltage it declares and left its buffer full.
 */
public enum KineticGenerator {
    BASIC(0.35, 0.25, 0.25, 100_000L, 4096L, CableTier.MV, 1000, "block.mio_icif.generator.block_kinetic_generator",
        () -> mio_icif_block_entities.KINETIC_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.KINETIC_GENERATOR_MENU_TYPE.get()),
    TURBO(0.85, 0.35, 0.85, 200_000L, 2048L, CableTier.HV, 2000, "container.mio_icif.turbo_kinetic_generator",
        () -> mio_icif_block_entities.TURBO_KINETIC_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.TURBO_KINETIC_GENERATOR_MENU_TYPE.get()),
    TWIN_TURBO(1.2, 0.45, 1.2, 400_000L, 8192L, CableTier.EV, 4000, "container.mio_icif.twin_turbo_kinetic_generator",
        () -> mio_icif_block_entities.TWIN_TURBO_KINETIC_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.TWIN_TURBO_KINETIC_GENERATOR_MENU_TYPE.get());

    /**
     * 0.1.11.455: the most EU per KU from an electric kinetic generator, which makes 4 KU of an EU: 0.96 of the EU come back.
     * It was 1.0 with the basic generator, 1.4 with the turbo and 1.8 with the twin turbo: energy out of nothing.
     */
    public static final double MOTOR_EU_PER_KU = 0.24;
    /** EU per KU from a wind or water kinetic generator, and from any other source. */
    public final double euPerKu, otherEuPerKu;
    /**
     * EU per KU of wind and water that its voltage goes by (0.1.11.455): the rate before that version. A line that carried what this
     * generator made then carries it now: what it makes more goes out in more packets, not in larger ones.
     */
    public final double voltageEuPerKu;
    /** Heat engines give this many times the KU of before 0.1.11.455 for the same heat; the voltage does not go by it either. */
    static final double ENGINE_GAIN = 1.6;
    public final long capacity, maxExtract;
    /** Its lowest voltage; a larger output is sent at a higher one. */
    public final CableTier voltage;
    /** KU a tick it takes; it keeps ten ticks of it. */
    public final int maxKu;
    final String name;
    final Supplier<BlockEntityType<KineticGeneratorBlockEntity>> type;
    final Supplier<MenuType<KineticGeneratorMenu<?>>> menu;

    KineticGenerator(double euPerKu, double otherEuPerKu, double voltageEuPerKu, long capacity, long maxExtract, CableTier voltage, int maxKu, String name,
                     Supplier<BlockEntityType<KineticGeneratorBlockEntity>> type, Supplier<MenuType<KineticGeneratorMenu<?>>> menu) {
        this.euPerKu = euPerKu;
        this.otherEuPerKu = otherEuPerKu;
        this.voltageEuPerKu = voltageEuPerKu;
        this.capacity = capacity;
        this.maxExtract = maxExtract;
        this.voltage = voltage;
        this.maxKu = maxKu;
        this.name = name;
        this.type = type;
        this.menu = menu;
    }

    /** What drives it: wind or water, an electric kinetic generator, or anything else (an engine that heat drives). */
    public enum Drive { NATURAL, MOTOR, ENGINE }

    /** The source tier for {@code ku} KU/t: its base voltage, or a higher one that a packet of this much needs. */
    public int sourceTier(double ku, Drive drive) {
        double perKu = drive == Drive.NATURAL ? voltageEuPerKu : drive == Drive.MOTOR ? otherEuPerKu : otherEuPerKu / ENGINE_GAIN;
        return Math.max(EnergyNetGlobal.getTierFromPower(ku * perKu), voltage.getTier() + 1);
    }

    /** EU of a KU. */
    public double euPerKu(Drive drive) {
        return drive == Drive.NATURAL ? euPerKu : drive == Drive.MOTOR ? Math.min(MOTOR_EU_PER_KU, otherEuPerKu) : otherEuPerKu;
    }

    /** How many packets of that tier {@code eu} EU/t need. */
    public static int packets(double eu, int tier) {
        return (int) Math.clamp(Math.ceil(eu / EnergyNetGlobal.getPowerFromTier(tier)), 1, 64);
    }

    public KineticGeneratorBlockEntity create(BlockPos pos, BlockState state) {
        return new KineticGeneratorBlockEntity(this, pos, state);
    }
}
