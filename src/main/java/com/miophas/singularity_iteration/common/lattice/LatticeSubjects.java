// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice;

import com.miophas.singularity_iteration.common.blockentity.batbox.GesuInductionPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.GesuInputPort;
import com.miophas.singularity_iteration.common.blockentity.batbox.GesuOutputPort;
import com.miophas.singularity_iteration.common.blockentity.batbox.StorageCoreBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuInductionPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuInputPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuOutputPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuRelayBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuWirelessPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.energy_converter.mio_icif_energy_converter_entity;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionControllerBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionPowerPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.SteamTunnelBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.SteamTunnelFluidPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.SteamTunnelPowerPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_creative_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_drop_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_experience_generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.mio_icif_lathe;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_output_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_panel_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.AbstractReactorCoolantInjector;
import com.miophas.singularity_iteration.common.blockentity.producer.ResinCollectorBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.TradeTerminalBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_barrel_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_chunk_loader;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_regulator_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_future_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_industrial_workbench;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_buffer_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_solar_distiller;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_teleporter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_tesla;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_weighted_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_chamber;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_fluid_port;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_nuke;
import com.miophas.singularity_iteration.common.blockentity.wiring.mio_icif_wireless_power_transmission_node;
import com.miophas.singularity_iteration.common.machine.storage.StorageBoxBlockEntity;
import com.miophas.singularity_iteration.common.machine.substation.SubstationBlockEntity;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRegistry;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractKineticBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractTankBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.GenericEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;

/**
 * 0.1.11.482: the blocks of the mod that the lattice reads, and what each is for. All of them answer through the same probe, because every machine can already say what it does and why it
 * stands. What belongs to one player (armories, stands, walls, gates) is not here: the view of his own things shows it. Cables and pipes are the ways between the blocks, not subjects.
 */
public final class LatticeSubjects {
    private LatticeSubjects() { }

    private static final MachineProbe MACHINE = new MachineProbe();

    private static void add(Class<? extends StatefulBlockEntity> type, LatticeCategory category) { LatticeRegistry.register(type, category, MACHINE); }

    /** Both sides, once, during the common setup. */
    public static void register() {
        // the bases: every machine, maker and store
        add(GenericEnergyBlockEntity.class, LatticeCategory.PRODUCTION);
        add(AbstractProcessingMachineBlockEntity.class, LatticeCategory.PRODUCTION);
        add(AbstractGeneratorBlockEntity.class, LatticeCategory.ENERGY);
        add(AbstractEnergyStorageBlockEntity.class, LatticeCategory.STORAGE);
        add(MultiblockEnergyCore.class, LatticeCategory.PRODUCTION);
        add(MultiblockEnergyPart.class, LatticeCategory.PRODUCTION);
        add(AbstractHeatBlockEntity.class, LatticeCategory.ENERGY);
        add(AbstractKineticBlockEntity.class, LatticeCategory.ENERGY);
        add(AbstractTankBlockEntity.class, LatticeCategory.STORAGE);
        // energy that is made, kept or sent in its own way
        add(mio_icif_QuantumGenerator.class, LatticeCategory.ENERGY);
        add(mio_icif_creative_generator.class, LatticeCategory.ENERGY);
        add(mio_icif_drop_generator.class, LatticeCategory.ENERGY);
        add(mio_icif_experience_generator.class, LatticeCategory.ENERGY);
        add(mio_icif_energy_converter_entity.class, LatticeCategory.ENERGY);
        add(mio_icif_wireless_power_transmission_node.class, LatticeCategory.ENERGY);
        add(FusionControllerBlockEntity.class, LatticeCategory.ENERGY);
        add(FusionPowerPortBlockEntity.class, LatticeCategory.ENERGY);
        add(SteamTunnelBlockEntity.class, LatticeCategory.ENERGY);
        add(SteamTunnelPowerPortBlockEntity.class, LatticeCategory.ENERGY);
        add(SteamTunnelFluidPortBlockEntity.class, LatticeCategory.ENERGY);
        add(mio_icif_reactor_nuke.class, LatticeCategory.ENERGY);
        add(mio_icif_reactor_chamber.class, LatticeCategory.ENERGY);
        add(mio_icif_reactor_fluid_port.class, LatticeCategory.ENERGY);
        add(AbstractReactorCoolantInjector.class, LatticeCategory.ENERGY);
        add(StorageCoreBlockEntity.class, LatticeCategory.STORAGE);
        add(TesuInductionPortBlockEntity.class, LatticeCategory.STORAGE);
        add(TesuInputPortBlockEntity.class, LatticeCategory.STORAGE);
        add(TesuOutputPortBlockEntity.class, LatticeCategory.STORAGE);
        add(TesuRelayBlockEntity.class, LatticeCategory.STORAGE);
        add(TesuWirelessPortBlockEntity.class, LatticeCategory.STORAGE);
        add(GesuInputPort.class, LatticeCategory.STORAGE);
        add(GesuOutputPort.class, LatticeCategory.STORAGE);
        add(GesuInductionPortBlockEntity.class, LatticeCategory.STORAGE);
        // goods
        add(StorageBoxBlockEntity.class, LatticeCategory.STORAGE);
        add(mio_icif_barrel_entity.class, LatticeCategory.STORAGE);
        add(mio_icif_pattern_storage.class, LatticeCategory.STORAGE);
        add(mio_icif_item_distributor_elc.class, LatticeCategory.LOGISTICS);
        add(mio_icif_item_buffer_elc.class, LatticeCategory.LOGISTICS);
        add(mio_icif_sorter_elc.class, LatticeCategory.LOGISTICS);
        add(mio_icif_fluid_distributor_elc.class, LatticeCategory.LOGISTICS);
        add(mio_icif_weighted_fluid_distributor_elc.class, LatticeCategory.LOGISTICS);
        add(mio_icif_fluid_regulator_elc.class, LatticeCategory.LOGISTICS);
        add(mio_icif_teleporter_elc.class, LatticeCategory.LOGISTICS);
        add(TradeTerminalBlockEntity.class, LatticeCategory.LOGISTICS);
        add(mio_icif_oil_rig_output_entity.class, LatticeCategory.LOGISTICS);
        // work without a power line, and what guards a place
        add(ResinCollectorBlockEntity.class, LatticeCategory.PRODUCTION);
        add(mio_icif_solar_distiller.class, LatticeCategory.PRODUCTION);
        add(mio_icif_lathe.class, LatticeCategory.PRODUCTION);
        add(mio_icif_industrial_workbench.class, LatticeCategory.PRODUCTION);
        add(mio_icif_oil_rig_panel_entity.class, LatticeCategory.PRODUCTION);
        add(mio_icif_future_elc.class, LatticeCategory.PRODUCTION);
        add(mio_icif_chunk_loader.class, LatticeCategory.OTHER);
        add(mio_icif_laser_tower.class, LatticeCategory.DEFENSE);
        add(mio_icif_tesla.class, LatticeCategory.DEFENSE);
        // what only passes power on
        var passing = new MachineProbe.Passing();
        LatticeRegistry.register(IndependentTransformerBlockEntity.class, LatticeCategory.ENERGY, passing);
        LatticeRegistry.register(SubstationBlockEntity.class, LatticeCategory.ENERGY, passing);
    }
}
