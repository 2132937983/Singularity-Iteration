// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.solar;

import com.miophas.singularity_iteration.common.energy.SolarProfile;
import com.miophas.singularity_iteration.common.energy.SolarRoutes;
import com.miophas.singularity_iteration.common.machine.solar.SolarFootprint.Cell;
import com.miophas.singularity_iteration.common.machine.solar.SolarFootprint.Tie;
import com.miophas.singularity_iteration.common.menu.generator.SolarPanelMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import static com.miophas.singularity_iteration.common.machine.solar.SolarFootprint.air;
import static com.miophas.singularity_iteration.common.machine.solar.SolarFootprint.cable;

/**
 * The table of the solar panels (0.1.11.414): one row a panel, read by its block, its block entity, its footprint, its menu
 * and the energy network. Until 0.1.11.413 a panel was a block class, a block entity class, a row of the footprint and a row of
 * a second table of the same numbers.
 *
 * <p>The outputs: route A (concentrator, 0.1.11.101) makes nothing at night; route B (photon resonance, 0.1.11.102) keeps a
 * share of it, see {@link SolarRoutes}. A panel sends {@link SolarProfile#packets} packets of its voltage a tick.
 */
public enum SolarPanel {
    /** The basic panel: 3 EU/t (1 before 0.1.11.455). The tilted panel stands into the cell above; it ties on all four sides (0.1.11.155). */
    BASIC("block_solar_generator", "active", 3, 0, 100_000L, CableTier.LV, 1, 1, SolarProfile.STANDARD,
        () -> mio_icif_block_entities.SOLAR_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.SOLAR_GENERATOR_MENU_TYPE.get(),
        Tie.ALL, air(0, 1, 0)),
    /** A flat panel over the front cell, the tilted one up and to the back. */
    ADVANCED("block_advanced_solar_panel", "active", 18, 0, 32_000L, CableTier.LV, 4, 4, SolarRoutes.ADVANCED,
        () -> mio_icif_block_entities.ADVANCED_SOLAR_PANEL_ENTITY_TYPE.get(), () -> mio_icif_menus.ADVANCED_SOLAR_PANEL_MENU_TYPE.get(),
        Tie.SIDES, cable(0, 0, -1), air(0, 1, 0), air(0, 1, 1)),
    HYBRID("block_hybrid_solar_panel", "active", 128, 0, 100_000L, CableTier.MV, 4, 4, SolarRoutes.HYBRID,
        () -> mio_icif_block_entities.HYBRID_SOLAR_PANEL_ENTITY_TYPE.get(), () -> mio_icif_menus.HYBRID_SOLAR_PANEL_MENU_TYPE.get(),
        Tie.SIDES, cable(0, 0, -1), air(0, 1, 0), air(0, 1, 1)),
    /** The flat panel lies one cell higher, the tilted one reaches two cells up at the back. */
    ULTIMATE_HYBRID("block_ultimate_hybrid_solar_panel", "active", 1024, 0, 1_000_000L, CableTier.HV, 4, 4, SolarRoutes.ULTIMATE_HYBRID,
        () -> mio_icif_block_entities.ULTIMATE_HYBRID_SOLAR_PANEL_ENTITY_TYPE.get(), () -> mio_icif_menus.ULTIMATE_HYBRID_SOLAR_PANEL_MENU_TYPE.get(),
        Tie.SIDES, air(0, 1, -1), air(0, 1, 0), air(0, 1, 1), air(0, 2, 1)),
    /** 8192 EU/t since 0.1.11.455 (7168 before). Wings on all four sides: it ties to no neighbour. */
    QUANTUM("block_quantum_solar_panel", "active", 8192, 0, 10_000_000L, CableTier.IV, 4, 4, SolarRoutes.QUANTUM,
        () -> mio_icif_block_entities.QUANTUM_SOLAR_PANEL_ENTITY_TYPE.get(), () -> mio_icif_menus.QUANTUM_SOLAR_PANEL_MENU_TYPE.get(),
        Tie.NONE, cable(-1, 0, 0), cable(1, 0, 0), cable(0, 0, -1), cable(0, 0, 1),
        air(0, 1, 0), air(-1, 1, 0), air(1, 1, 0), air(0, 1, -1), air(0, 1, 1)),
    /** Wings to the left and right. The three METS panels keep the four slots of old saves and charge from the first. */
    METS_ADVANCED("block_mets_advanced_solar_generator", "lit", 72, SolarRoutes.METS_NIGHT, 200_000L, CableTier.MV, 4, 1, SolarRoutes.METS,
        () -> mio_icif_block_entities.METS_ADVANCED_SOLAR_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.METS_ADVANCED_SOLAR_GENERATOR_MENU_TYPE.get(),
        Tie.FRONT_BACK, cable(-1, 0, 0), cable(1, 0, 0), air(0, 1, 0), air(-1, 1, 0), air(1, 1, 0)),
    /** HV packets since 0.1.11.103 (it was EV). */
    PHOTON_RESONANCE("block_photon_resonance_solar_generator", "lit", 512, SolarRoutes.PHOTON_NIGHT, 40_000_000L, CableTier.HV, 4, 1, SolarRoutes.PHOTON,
        () -> mio_icif_block_entities.PHOTON_RESONANCE_SOLAR_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.PHOTON_RESONANCE_SOLAR_GENERATOR_MENU_TYPE.get(),
        Tie.FRONT_BACK, cable(-1, 0, 0), cable(1, 0, 0), air(0, 1, 0), air(-1, 1, 0), air(1, 1, 0)),
    /** Its wings sit higher: the cells beside it are free. */
    ULTIMATE_PHOTON_RESONANCE("block_ultimate_photon_resonance_solar_generator", "lit", 4608, SolarRoutes.ULTIMATE_PHOTON_NIGHT, 400_000_000L, CableTier.IV, 4, 1, SolarRoutes.ULTIMATE_PHOTON,
        () -> mio_icif_block_entities.ULTIMATE_PHOTON_RESONANCE_SOLAR_GENERATOR_ENTITY_TYPE.get(), () -> mio_icif_menus.ULTIMATE_PHOTON_RESONANCE_SOLAR_GENERATOR_MENU_TYPE.get(),
        Tie.FRONT_BACK, air(0, 1, 0), air(-1, 1, 0), air(1, 1, 0));

    /** The block's registry path. */
    public final String path;
    /** The block state that shows the panel works. */
    public final BooleanProperty lamp;
    /** EU a tick in full sun, and at night under an open clear sky (0: none). */
    public final int dayPower, corePower;
    /** What one panel holds, EU. */
    public final long capacity;
    public final CableTier voltage;
    /** Inventory slots, and how many of them charge items (the others are hidden and emptied). */
    public final int slots, chargeSlots;
    /** How it uses the sky. */
    public final SolarProfile profile;
    final Supplier<BlockEntityType<SolarPanelBlockEntity>> type;
    final Supplier<MenuType<SolarPanelMenu>> menu;
    /** The faces it ties to the same panel with. */
    public final Tie tie;
    /** The cells around it its model reaches into (from the model; the screenshots of the panels in a stone frame agree). */
    public final List<Cell> cells;

    SolarPanel(String name, String lamp, int dayPower, float nightShare, long capacity, CableTier voltage, int slots, int chargeSlots, SolarProfile profile,
               Supplier<BlockEntityType<SolarPanelBlockEntity>> type, Supplier<MenuType<SolarPanelMenu>> menu, Tie tie, Cell... cells) {
        this.path = "generator/" + name;
        this.lamp = BooleanProperty.create(lamp);
        this.dayPower = dayPower;
        this.corePower = Math.round(dayPower * nightShare);
        this.capacity = capacity;
        this.voltage = voltage;
        this.slots = slots;
        this.chargeSlots = chargeSlots;
        this.profile = profile;
        this.type = type;
        this.menu = menu;
        this.tie = tie;
        this.cells = List.of(cells);
    }

    /** EU a tick one panel may send: its packets of its voltage. */
    public long maxExtract() { return voltage.powerRating * profile.packets(); }
}
