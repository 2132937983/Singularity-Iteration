package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.CompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.ExtractorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;

/**
 * 0.1.11.371 (architecture audit P3 pilot): the basic and advanced processing machines as {@link MachineDefinition}s.
 * Basic machines give a comparator signal by filled slots; the advanced ones never did and still do not.
 */
public final class ProcessingMachines {
    private ProcessingMachines() {}

    /** Basic machines: the share of non-empty slots, 0..15. */
    private static <E extends AbstractProcessingMachineBlockEntity>
            MachineDefinition.Comparator<E> byFill() {
        return machine -> MachineDefinition.filledSlots(machine.getItemHandler(), 15);
    }

    public static final MachineDefinition<MaceratorBlockEntity> MACERATOR = MachineDefinition.of("producer/block_powder_elc", 3.0f, mio_icif_block_entities.POWDER_ELC_ENTITY_TYPE,
        MaceratorBlockEntity::new, MaceratorBlockEntity::tick).comparator(byFill()).sound(mio_icif_sounds.LOOP_MACERATOR);
    public static final MachineDefinition<CompressorBlockEntity> COMPRESSOR = MachineDefinition.of("producer/block_compressor_elc", 3.0f, mio_icif_block_entities.COMPRESSOR_ELC_ENTITY_TYPE,
        CompressorBlockEntity::new, CompressorBlockEntity::tick).comparator(byFill()).sound(mio_icif_sounds.LOOP_COMPRESSOR);
    public static final MachineDefinition<ExtractorBlockEntity> EXTRACTOR = MachineDefinition.of("producer/block_extractor_elc", 3.0f, mio_icif_block_entities.EXTRACTOR_ELC_ENTITY_TYPE,
        ExtractorBlockEntity::new, ExtractorBlockEntity::tick).comparator(byFill()).sound(mio_icif_sounds.LOOP_EXTRACTOR);
    public static final MachineDefinition<ElectricFurnaceBlockEntity> ELECTRIC_FURNACE = MachineDefinition.of("producer/block_furnace_elc", 3.0f, mio_icif_block_entities.FURNACE_ELC_ENTITY_TYPE,
        ElectricFurnaceBlockEntity::new, ElectricFurnaceBlockEntity::tick).comparator(byFill()).sound(mio_icif_sounds.LOOP_ELECTRIC_FURNACE);
    public static final MachineDefinition<AdvancedMaceratorBlockEntity> ADVANCED_MACERATOR = MachineDefinition.of("producer/block_powder_advanced_elc", 5.0f, mio_icif_block_entities.POWDER_ADVANCED_ELC_ENTITY_TYPE,
        AdvancedMaceratorBlockEntity::new, AdvancedMaceratorBlockEntity::tick).sound(mio_icif_sounds.LOOP_MACERATOR);
    public static final MachineDefinition<AdvancedCompressorBlockEntity> ADVANCED_COMPRESSOR = MachineDefinition.of("producer/block_compressor_advanced_elc", 5.0f, mio_icif_block_entities.COMPRESSOR_ADVANCED_ELC_ENTITY_TYPE,
        AdvancedCompressorBlockEntity::new, AdvancedCompressorBlockEntity::tick).sound(mio_icif_sounds.LOOP_COMPRESSOR);

    public static final List<MachineDefinition<?>> ALL =
        List.of(MACERATOR, COMPRESSOR, EXTRACTOR, ELECTRIC_FURNACE, ADVANCED_MACERATOR, ADVANCED_COMPRESSOR);
}
