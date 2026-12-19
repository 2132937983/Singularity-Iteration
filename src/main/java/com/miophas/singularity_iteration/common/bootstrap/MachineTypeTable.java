package com.miophas.singularity_iteration.common.bootstrap;

import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MachineType;
import com.miophas.singularity_iteration.core.runtime.machine.MachineTypes;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import static com.miophas.singularity_iteration.common.registry.mio_icif_block_entities.*;

/**
 * 0.1.11.423: the machine type that the public API gives for each machine of the mod. A machine that stands here is found by
 * {@code IMachineAPI.getMachinesByType}; generators, pipes and the energy converter need no entry ({@link MachineTypes}), and
 * the blast furnace, the advanced metal former and the neutron polymerizer name theirs in their own configuration.
 */
final class MachineTypeTable {
    private MachineTypeTable() {}

    static void install() {
        MachineTypes.install(() -> {
            Map<BlockEntityType<?>, MachineType> types = new HashMap<>();
            put(types, MachineType.MACERATOR, POWDER_ELC_ENTITY_TYPE, POWDER_ADVANCED_ELC_ENTITY_TYPE);
            put(types, MachineType.COMPRESSOR, COMPRESSOR_ELC_ENTITY_TYPE, COMPRESSOR_ADVANCED_ELC_ENTITY_TYPE);
            put(types, MachineType.EXTRACTOR, EXTRACTOR_ELC_ENTITY_TYPE);
            put(types, MachineType.SMELTER, FURNACE_ELC_ENTITY_TYPE);
            put(types, MachineType.INDUCTION, INDUCTION_ELC_ENTITY_TYPE);
            put(types, MachineType.THERMAL_CENTRIFUGE, CENTRIFUGE_ELC_ENTITY_TYPE);
            put(types, MachineType.WASHER, WASHER_ELC_ENTITY_TYPE);
            put(types, MachineType.RECYCLER, RECYCLER_ELC_ENTITY_TYPE);
            put(types, MachineType.METAL_FORMER, METAL_FORMER_ENTITY_TYPE);
            put(types, MachineType.ELECTROLYZER, ELECTROLYZER);
            put(types, MachineType.CUTTER, BLOCK_CUTTER_ENTITY_TYPE);
            put(types, MachineType.LATHE, LATHE_ENTITY_TYPE);
            put(types, MachineType.FERMENTER, FERMENTER_ELC_ENTITY_TYPE);
            put(types, MachineType.CANNER, CANNER_ELC_ENTITY_TYPE);
            put(types, MachineType.MATTER_FABRICATOR, MATTER_ELC_ENTITY_TYPE, LARGE_FABRICATOR_CORE);
            put(types, MachineType.REPLICATOR, REPLICATOR_ELC_ENTITY_TYPE);
            put(types, MachineType.SCANNER, SCANNER_ELC_ENTITY_TYPE);
            put(types, MachineType.TELEPORTER, TELEPORTER_ELC_ENTITY_TYPE);
            put(types, MachineType.PUMP, PUMP_ELC_ENTITY_TYPE);
            put(types, MachineType.MINER, MINER_ELC_ENTITY_TYPE);
            put(types, MachineType.ADVANCED_MINER, ADVANCED_MINER_ELC_ENTITY_TYPE);
            put(types, MachineType.CONDENSER, CONDENSER_ENTITY_TYPE);
            put(types, MachineType.TERRAFORMER, TERRA_ELC_ENTITY_TYPE);
            put(types, MachineType.HARVESTER, HARVEST_ELC_ENTITY_TYPE);
            put(types, MachineType.MATRON, MATRON_ELC_ENTITY_TYPE);
            put(types, MachineType.MAGNETIZER, MAGNETIZER_ENTITY_TYPE);
            put(types, MachineType.TESLA_COIL, TESLA_ENTITY_TYPE);
            put(types, MachineType.FUSION_REACTOR, FUSION_CONTROLLER_ENTITY_TYPE);
            put(types, MachineType.PROCESSOR, OIL_REFINERY_ELC_ENTITY_TYPE, MOLECULAR_TRANSFORMER_ENTITY_TYPE, SOLAR_DISTILLER_ENTITY_TYPE, BATCH_CRAFTER);
            put(types, MachineType.GENERATOR, CREATIVE_GENERATOR_ENTITY_TYPE);
            return Map.copyOf(types);
        });
    }

    @SafeVarargs
    private static void put(Map<BlockEntityType<?>, MachineType> types, MachineType type, Supplier<? extends BlockEntityType<?>>... machines) {
        for (var machine : machines) types.put(machine.get(), type);
    }
}
