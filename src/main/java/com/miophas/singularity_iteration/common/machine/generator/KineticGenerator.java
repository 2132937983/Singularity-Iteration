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
 * <p>{@link #euPerKu}: 0.1.11.460: a KU is work at the shaft, so what it is worth goes by the generator alone, never by what turned
 * the shaft. Until then wind and water had a rate of their own (0.35, 0.85 and 1.2) and an electric kinetic generator had another
 * (0.24). The wind and water machines now make 2.7 times the KU, and the electric one makes half as many.
 *
 * <p>{@link #maxExtract} must be at least the largest packet the generator announces: the FE ledger's output allowance follows
 * it, so a smaller value held the generator below the voltage it declares and left its buffer full.
 */
public enum KineticGenerator {
    BASIC(0.25, 100_000L, 4096L, CableTier.MV, 2700, 1400, 850, "block.mio_icif.generator.block_kinetic_generator",
        () -> mio_icif_block_entities.KINETIC_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.KINETIC_GENERATOR_MENU_TYPE.get()),
    TURBO(0.35, 200_000L, 2048L, CableTier.HV, 5400, 1650, Integer.MAX_VALUE, "container.mio_icif.turbo_kinetic_generator",
        () -> mio_icif_block_entities.TURBO_KINETIC_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.TURBO_KINETIC_GENERATOR_MENU_TYPE.get()),
    TWIN_TURBO(0.45, 400_000L, 8192L, CableTier.EV, 10_800, 4650, Integer.MAX_VALUE, "container.mio_icif.twin_turbo_kinetic_generator",
        () -> mio_icif_block_entities.TWIN_TURBO_KINETIC_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.TWIN_TURBO_KINETIC_GENERATOR_MENU_TYPE.get());

    /** EU of a KU, whatever turns the shaft. */
    public final double euPerKu;
    public final long capacity, maxExtract;
    /** Its lowest voltage. */
    public final CableTier voltage;
    /** KU a tick it takes; it keeps ten ticks of it. */
    public final int maxKu;
    /**
     * Above this many KU a tick its packets are one voltage higher: from wind or water, and from any other source. No line gets a
     * larger packet than the same rotor, or the same engine, gave it in an older version; the rest goes out in more packets.
     */
    public final int naturalStep, otherStep;
    final String name;
    final Supplier<BlockEntityType<KineticGeneratorBlockEntity>> type;
    final Supplier<MenuType<KineticGeneratorMenu<?>>> menu;

    KineticGenerator(double euPerKu, long capacity, long maxExtract, CableTier voltage, int maxKu, int naturalStep, int otherStep, String name,
                     Supplier<BlockEntityType<KineticGeneratorBlockEntity>> type, Supplier<MenuType<KineticGeneratorMenu<?>>> menu) {
        this.euPerKu = euPerKu;
        this.capacity = capacity;
        this.maxExtract = maxExtract;
        this.voltage = voltage;
        this.maxKu = maxKu;
        this.naturalStep = naturalStep;
        this.otherStep = otherStep;
        this.name = name;
        this.type = type;
        this.menu = menu;
    }

    /** The source tier for {@code ku} KU/t from wind or water ({@code natural}) or from another source. */
    public int sourceTier(double ku, boolean natural) {
        return voltage.getTier() + (ku > (natural ? naturalStep : otherStep) ? 2 : 1);
    }

    /** How many packets of that tier {@code eu} EU/t need. */
    public static int packets(double eu, int tier) {
        return (int) Math.clamp(Math.ceil(eu / EnergyNetGlobal.getPowerFromTier(tier)), 1, 64);
    }

    public KineticGeneratorBlockEntity create(BlockPos pos, BlockState state) {
        return new KineticGeneratorBlockEntity(this, pos, state);
    }
}
