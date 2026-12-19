package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.menu.generator.WindGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.WaterGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.ThermalGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.StirlingGeneratorMenu;
import com.miophas.singularity_iteration.common.blockentity.generator.SemifluidFuels;
import com.miophas.singularity_iteration.common.menu.generator.RTGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.QuantumGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.GeomagneticGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.GeoGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.ExperienceGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.EngineMenu;
import com.miophas.singularity_iteration.common.menu.generator.DropGeneratorMenu;
import com.miophas.singularity_iteration.common.machine.generator.KineticGeneratorBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_drop_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_experience_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_drop_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_experience_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geo_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geomagnetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_rt_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_water_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_wind_generator;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_Thermal_Generator;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import java.util.List;

/**
 * 0.1.11.378 (architecture audit P3 rollout, batch 3): generators whose old block class only did what
 * {@link StandardMachineBlock} does, with the {@code active} state. Each block entity is its own menu and gives its own
 * comparator signal (IComparatorSource); the loop sounds stay in the machine sound table. Registry IDs, states and
 * hardness are unchanged. Not here: the semifluid generator (the steam turbine block extends its class), solar panels (placement footprint) and the reactor.
 */
public final class GeneratorMachines {
    private GeneratorMachines() {}

    public static final MachineDefinition<mio_icif_Thermal_Generator> THERMAL = MachineDefinition.of(mio_icif_block_entities.THERMAL_GENERATOR_ENTITY_TYPE, mio_icif_Thermal_Generator::tickThermal)
        .menu("container.mio_icif.thermal_generator", ThermalGeneratorMenu::new).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_geo_generator> GEOTHERMAL = MachineDefinition.of(mio_icif_block_entities.GEO_GENERATOR_ENTITY_TYPE, mio_icif_geo_generator::tick)
        .menu("container.mio_icif.geo_generator", GeoGeneratorMenu::new).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_QuantumGenerator> QUANTUM = MachineDefinition.of(mio_icif_block_entities.QUANTUM_GENERATOR_ENTITY_TYPE, mio_icif_QuantumGenerator::tick)
        .menu("container.mio_icif.quantum_generator", QuantumGeneratorMenu::new).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_wind_generator> WIND = MachineDefinition.of(mio_icif_block_entities.WIND_GENERATOR_ENTITY_TYPE, mio_icif_wind_generator::tick)
        .menu("container.mio_icif.wind_generator", WindGeneratorMenu::new).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_water_generator> WATER = MachineDefinition.of(mio_icif_block_entities.WATER_GENERATOR_ENTITY_TYPE, mio_icif_water_generator::tick)
        .menu("container.mio_icif.water_generator", WaterGeneratorMenu::new).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_geomagnetic_generator> GEOMAGNETIC = MachineDefinition.of(mio_icif_block_entities.GEOMAGNETIC_GENERATOR_ENTITY_TYPE, mio_icif_geomagnetic_generator::tick)
        .menu("container.mio_icif.geomagnetic_generator", GeomagneticGeneratorMenu::new).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_diesel_generator> DIESEL = MachineDefinition.of(mio_icif_block_entities.DIESEL_GENERATOR_ENTITY_TYPE, mio_icif_diesel_generator::tick)
        .menu("container.mio_icif.diesel_generator", (id, inventory, machine) -> new EngineMenu<>(mio_icif_menus.DIESEL_GENERATOR_MENU_TYPE.get(), id, inventory, machine, mio_icif_menus.DIESEL)).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_advanced_semifluid_generator> ADVANCED_SEMIFLUID = MachineDefinition.of(mio_icif_block_entities.ADVANCED_SEMIFLUID_GENERATOR_ENTITY_TYPE, mio_icif_advanced_semifluid_generator::tick)
        .menu("container.mio_icif.advanced_semifluid_generator", (id, inventory, machine) -> new EngineMenu<>(mio_icif_menus.ADVANCED_SEMIFLUID_GENERATOR_MENU_TYPE.get(), id, inventory, machine, SemifluidFuels::accepts)).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_drop_generator> DROP = MachineDefinition.of(mio_icif_block_entities.DROP_GENERATOR_ENTITY_TYPE, mio_icif_drop_generator::tick)
        .menu("container.mio_icif.drop_generator", (id, inventory, machine) -> new DropGeneratorMenu(mio_icif_menus.DROP_GENERATOR_MENU_TYPE.get(), id, inventory, machine)).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_advanced_drop_generator> ADVANCED_DROP = MachineDefinition.of(mio_icif_block_entities.ADVANCED_DROP_GENERATOR_ENTITY_TYPE, mio_icif_advanced_drop_generator::tick)
        .menu("container.mio_icif.advanced_drop_generator", (id, inventory, machine) -> new DropGeneratorMenu(mio_icif_menus.ADVANCED_DROP_GENERATOR_MENU_TYPE.get(), id, inventory, machine)).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_experience_generator> EXPERIENCE = MachineDefinition.of(mio_icif_block_entities.EXPERIENCE_GENERATOR_ENTITY_TYPE, mio_icif_experience_generator::tick)
        .menu("container.mio_icif.experience_generator", (id, inventory, machine) -> new ExperienceGeneratorMenu(mio_icif_menus.EXPERIENCE_GENERATOR_MENU_TYPE.get(), id, inventory, machine)).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_advanced_experience_generator> ADVANCED_EXPERIENCE = MachineDefinition.of(mio_icif_block_entities.ADVANCED_EXPERIENCE_GENERATOR_ENTITY_TYPE, mio_icif_advanced_experience_generator::tick)
        .menu("container.mio_icif.advanced_experience_generator", (id, inventory, machine) -> new ExperienceGeneratorMenu(mio_icif_menus.ADVANCED_EXPERIENCE_GENERATOR_MENU_TYPE.get(), id, inventory, machine)).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_rt_generator> RTG = MachineDefinition.of(mio_icif_block_entities.RT_GENERATOR_ENTITY_TYPE, mio_icif_rt_generator::tick)
        .menu("container.mio_icif.rt_generator", RTGeneratorMenu::new).states(StandardMachineBlock.ACTIVE);

    // 0.1.11.379 (batch 4): these face the player in six directions.
    public static final MachineDefinition<mio_icif_stirling_generator> STIRLING = MachineDefinition.of(mio_icif_block_entities.STIRLING_GENERATOR_ENTITY_TYPE, mio_icif_stirling_generator::tick)
        .menu("block.mio_icif.generator.block_stirling_generator", (id, inventory, machine) -> new StirlingGeneratorMenu<>(mio_icif_menus.STIRLING_GENERATOR_MENU_TYPE.get(), id, inventory, machine)).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_advanced_stirling_generator> ADVANCED_STIRLING = MachineDefinition.of(mio_icif_block_entities.ADVANCED_STIRLING_GENERATOR_ENTITY_TYPE, mio_icif_advanced_stirling_generator::tick)
        .menu("container.mio_icif.advanced_stirling_generator", (id, inventory, machine) -> new StirlingGeneratorMenu<>(mio_icif_menus.ADVANCED_STIRLING_GENERATOR_MENU_TYPE.get(), id, inventory, machine)).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<KineticGeneratorBlockEntity> KINETIC = MachineDefinition.of(mio_icif_block_entities.KINETIC_GENERATOR_ENTITY_TYPE, KineticGeneratorBlockEntity::tick).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<KineticGeneratorBlockEntity> TURBO_KINETIC = MachineDefinition.of(mio_icif_block_entities.TURBO_KINETIC_GENERATOR_ENTITY_TYPE, KineticGeneratorBlockEntity::tick).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<KineticGeneratorBlockEntity> TWIN_TURBO_KINETIC = MachineDefinition.of(mio_icif_block_entities.TWIN_TURBO_KINETIC_GENERATOR_ENTITY_TYPE, KineticGeneratorBlockEntity::tick).states(StandardMachineBlock.ACTIVE).sixWay();

    public static final List<MachineDefinition<?>> ALL = List.of(THERMAL, GEOTHERMAL, QUANTUM, WIND, WATER, GEOMAGNETIC, DIESEL, ADVANCED_SEMIFLUID, DROP, ADVANCED_DROP, EXPERIENCE, ADVANCED_EXPERIENCE, RTG,
        STIRLING, ADVANCED_STIRLING, KINETIC, TURBO_KINETIC, TWIN_TURBO_KINETIC);
}
