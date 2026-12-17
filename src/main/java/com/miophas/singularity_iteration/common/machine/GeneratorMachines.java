package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_kinetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_turbo_kinetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_twin_turbo_kinetic_generator;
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

    public static final MachineDefinition<mio_icif_Thermal_Generator> THERMAL = MachineDefinition.of("generator/block_thermal_generator", 3.0f,
        mio_icif_block_entities.THERMAL_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.THERMAL_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_Thermal_Generator::tickThermal).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_geo_generator> GEOTHERMAL = MachineDefinition.of("generator/block_geo_generator", 3.0f,
        mio_icif_block_entities.GEO_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.GEO_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_geo_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_QuantumGenerator> QUANTUM = MachineDefinition.of("generator/block_quantum_generator", 3.0f,
        mio_icif_block_entities.QUANTUM_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.QUANTUM_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_QuantumGenerator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_wind_generator> WIND = MachineDefinition.of("generator/block_wind_generator", 3.0f,
        mio_icif_block_entities.WIND_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.WIND_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_wind_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_water_generator> WATER = MachineDefinition.of("generator/block_water_generator", 3.0f,
        mio_icif_block_entities.WATER_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.WATER_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_water_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_geomagnetic_generator> GEOMAGNETIC = MachineDefinition.of("generator/block_geomagnetic_generator", 3.0f,
        mio_icif_block_entities.GEOMAGNETIC_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.GEOMAGNETIC_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_geomagnetic_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_diesel_generator> DIESEL = MachineDefinition.of("generator/block_diesel_generator", 3.0f,
        mio_icif_block_entities.DIESEL_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.DIESEL_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_diesel_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_advanced_semifluid_generator> ADVANCED_SEMIFLUID = MachineDefinition.of("generator/block_advanced_semifluid_generator", 3.0f,
        mio_icif_block_entities.ADVANCED_SEMIFLUID_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.ADVANCED_SEMIFLUID_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_advanced_semifluid_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_drop_generator> DROP = MachineDefinition.of("generator/block_drop_generator", 3.0f,
        mio_icif_block_entities.DROP_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.DROP_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_drop_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_advanced_drop_generator> ADVANCED_DROP = MachineDefinition.of("generator/block_advanced_drop_generator", 3.0f,
        mio_icif_block_entities.ADVANCED_DROP_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.ADVANCED_DROP_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_advanced_drop_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_experience_generator> EXPERIENCE = MachineDefinition.of("generator/block_experience_generator", 3.0f,
        mio_icif_block_entities.EXPERIENCE_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.EXPERIENCE_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_experience_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_advanced_experience_generator> ADVANCED_EXPERIENCE = MachineDefinition.of("generator/block_advanced_experience_generator", 3.0f,
        mio_icif_block_entities.ADVANCED_EXPERIENCE_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.ADVANCED_EXPERIENCE_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_advanced_experience_generator::tick).states(StandardMachineBlock.ACTIVE);
    public static final MachineDefinition<mio_icif_rt_generator> RTG = MachineDefinition.of("generator/block_rt_generator", 3.0f,
        mio_icif_block_entities.RT_GENERATOR_ENTITY_TYPE, (pos, state) -> mio_icif_block_entities.RT_GENERATOR_ENTITY_TYPE.get().create(pos, state),
        mio_icif_rt_generator::tick).states(StandardMachineBlock.ACTIVE);

    // 0.1.11.379 (batch 4): these face the player in six directions.
    public static final MachineDefinition<mio_icif_stirling_generator> STIRLING = MachineDefinition.of("generator/block_stirling_generator", 3.0f,
        mio_icif_block_entities.STIRLING_GENERATOR_ENTITY_TYPE, mio_icif_stirling_generator::new,
        mio_icif_stirling_generator::tick).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_advanced_stirling_generator> ADVANCED_STIRLING = MachineDefinition.of("generator/block_advanced_stirling_generator", 3.0f,
        mio_icif_block_entities.ADVANCED_STIRLING_GENERATOR_ENTITY_TYPE, mio_icif_advanced_stirling_generator::new,
        mio_icif_advanced_stirling_generator::tick).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_kinetic_generator> KINETIC = MachineDefinition.of("generator/block_kinetic_generator", 3.0f,
        mio_icif_block_entities.KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_kinetic_generator::new,
        mio_icif_kinetic_generator::tick).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_turbo_kinetic_generator> TURBO_KINETIC = MachineDefinition.of("generator/block_turbo_kinetic_generator", 3.0f,
        mio_icif_block_entities.TURBO_KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_turbo_kinetic_generator::new,
        mio_icif_turbo_kinetic_generator::tick).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_twin_turbo_kinetic_generator> TWIN_TURBO_KINETIC = MachineDefinition.of("generator/block_twin_turbo_kinetic_generator", 3.0f,
        mio_icif_block_entities.TWIN_TURBO_KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_twin_turbo_kinetic_generator::new,
        mio_icif_twin_turbo_kinetic_generator::tick).states(StandardMachineBlock.ACTIVE).sixWay();

    public static final List<MachineDefinition<?>> ALL = List.of(THERMAL, GEOTHERMAL, QUANTUM, WIND, WATER, GEOMAGNETIC, DIESEL, ADVANCED_SEMIFLUID, DROP, ADVANCED_DROP, EXPERIENCE, ADVANCED_EXPERIENCE, RTG,
        STIRLING, ADVANCED_STIRLING, KINETIC, TURBO_KINETIC, TWIN_TURBO_KINETIC);
}
