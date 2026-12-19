package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.menu.generator.WindKineticGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.WaterKineticGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.StirlingKineticGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.huentity.SolidHeatGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.huentity.RTHeatGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.kuentity.KineticGeneratorElcMenu;
import com.miophas.singularity_iteration.common.menu.huentity.HeatSourceFluidMenu;
import com.miophas.singularity_iteration.common.menu.huentity.HeatGeneratorElcMenu;
import com.miophas.singularity_iteration.common.menu.huentity.FluidHeatGeneratorMenu;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_fluid_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_generator_elc;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_rt_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_solid_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Kinetic_Generator_elc;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import java.util.List;

/**
 * 0.1.11.379 (architecture audit P3 rollout, batch 4): the heat (HU) and kinetic (KU) generators whose old block class only
 * did what {@link StandardMachineBlock} does. All face the player in six directions and have the {@code active} state;
 * registry IDs, states and hardness are unchanged. Not here: the manual generator (a click turns it) and the steam
 * kinetic generator (a click with a fluid container fills it).
 */
public final class HeatKineticMachines {
    private HeatKineticMachines() {}

    // Heat (HU).
    public static final MachineDefinition<mio_icif_solid_heat_generator> SOLID_HEAT = MachineDefinition.of(mio_icif_block_entities.SOLID_HEAT_GENERATOR, mio_icif_solid_heat_generator::tick)
        .menu("container.mio_icif.solid_heat_generator", SolidHeatGeneratorMenu::new).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_fluid_heat_generator> FLUID_HEAT = MachineDefinition.of(mio_icif_block_entities.FLUID_HEAT_GENERATOR, mio_icif_fluid_heat_generator::tick)
        .menu("container.mio_icif.fluid_heat_generator", FluidHeatGeneratorMenu::new).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_rt_heat_generator> RADIOISOTOPE_HEAT = MachineDefinition.of(mio_icif_block_entities.RT_HEAT_GENERATOR, mio_icif_rt_heat_generator::tick)
        .menu("container.mio_icif.rt_heat_generator", RTHeatGeneratorMenu::new).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_heat_generator_elc> ELECTRIC_HEAT = MachineDefinition.of(mio_icif_block_entities.HEAT_GENERATOR_ELC, mio_icif_heat_generator_elc::tick)
        .menu("block.mio_icif.hugenerator.block_heat_generator_elc", HeatGeneratorElcMenu::new).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_heat_source_fluid> HEAT_EXCHANGER = MachineDefinition.of(mio_icif_block_entities.HEAT_SOURCE_FLUID, mio_icif_heat_source_fluid::tick)
        .menu("container.mio_icif.heat_source_fluid", HeatSourceFluidMenu::new).states(StandardMachineBlock.ACTIVE).sixWay();

    // Motion (KU).
    public static final MachineDefinition<mio_icif_Wind_Kinetic_Generator> WIND_KINETIC = MachineDefinition.of(mio_icif_block_entities.WIND_KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_Wind_Kinetic_Generator::tick)
        .menu("container.mio_icif.wind_kinetic_generator", WindKineticGeneratorMenu::new).states(StandardMachineBlock.ACTIVE).sixWay()
        .comparator(mio_icif_Wind_Kinetic_Generator::comparatorSignal);
    public static final MachineDefinition<mio_icif_Water_Kinetic_Generator> WATER_KINETIC = MachineDefinition.of(mio_icif_block_entities.WATER_KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_Water_Kinetic_Generator::tick)
        .menu("container.mio_icif.water_kinetic_generator", WaterKineticGeneratorMenu::new).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_Kinetic_Generator_elc> ELECTRIC_KINETIC = MachineDefinition.of(mio_icif_block_entities.KINETIC_GENERATOR_ELC_ENTITY_TYPE, mio_icif_Kinetic_Generator_elc::tick)
        .menu("container.mio_icif.kinetic_generator_elc", KineticGeneratorElcMenu::new).states(StandardMachineBlock.ACTIVE).sixWay();
    public static final MachineDefinition<mio_icif_Stirling_Kinetic_Generator> STIRLING_KINETIC = MachineDefinition.of(mio_icif_block_entities.STIRLING_KINETIC_GENERATOR_ENTITY_TYPE, mio_icif_Stirling_Kinetic_Generator::tick)
        .menu("container.mio_icif.stirling_kinetic_generator", StirlingKineticGeneratorMenu::new).states(StandardMachineBlock.ACTIVE).sixWay()
        .spilling(mio_icif_Stirling_Kinetic_Generator::getItemHandler);

    public static final List<MachineDefinition<?>> ALL = List.of(SOLID_HEAT, FLUID_HEAT, RADIOISOTOPE_HEAT, ELECTRIC_HEAT, HEAT_EXCHANGER,
        WIND_KINETIC, WATER_KINETIC, ELECTRIC_KINETIC, STIRLING_KINETIC);
}
