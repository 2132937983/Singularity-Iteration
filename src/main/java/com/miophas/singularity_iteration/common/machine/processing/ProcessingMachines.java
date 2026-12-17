package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_compressor_advanced_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_compressor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_extrator_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_furnace_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_powder_advanced_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_powder_elc;
import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.List;

/**
 * 0.1.11.371 (architecture audit P3 pilot): the basic and advanced processing machines as {@link MachineDefinition}s.
 * Basic machines give a comparator signal by filled slots; the advanced ones never did and still do not.
 */
public final class ProcessingMachines {
    private ProcessingMachines() {}

    public static final MachineDefinition<mio_icif_powder_elc> MACERATOR = new MachineDefinition<>(
        "producer/block_powder_elc", 3.0f, mio_icif_block_entities.POWDER_ELC_ENTITY_TYPE, mio_icif_powder_elc::new,
        mio_icif_powder_elc::tick, true, mio_icif_sounds.LOOP_MACERATOR);
    public static final MachineDefinition<mio_icif_compressor_elc> COMPRESSOR = new MachineDefinition<>(
        "producer/block_compressor_elc", 3.0f, mio_icif_block_entities.COMPRESSOR_ELC_ENTITY_TYPE, mio_icif_compressor_elc::new,
        mio_icif_compressor_elc::tick, true, mio_icif_sounds.LOOP_COMPRESSOR);
    public static final MachineDefinition<mio_icif_extrator_elc> EXTRACTOR = new MachineDefinition<>(
        "producer/block_extractor_elc", 3.0f, mio_icif_block_entities.EXTRACTOR_ELC_ENTITY_TYPE, mio_icif_extrator_elc::new,
        mio_icif_extrator_elc::tick, true, mio_icif_sounds.LOOP_EXTRACTOR);
    public static final MachineDefinition<mio_icif_furnace_elc> ELECTRIC_FURNACE = new MachineDefinition<>(
        "producer/block_furnace_elc", 3.0f, mio_icif_block_entities.FURNACE_ELC_ENTITY_TYPE, mio_icif_furnace_elc::new,
        mio_icif_furnace_elc::tick, true, mio_icif_sounds.LOOP_ELECTRIC_FURNACE);
    public static final MachineDefinition<mio_icif_powder_advanced_elc> ADVANCED_MACERATOR = new MachineDefinition<>(
        "producer/block_powder_advanced_elc", 5.0f, mio_icif_block_entities.POWDER_ADVANCED_ELC_ENTITY_TYPE,
        mio_icif_powder_advanced_elc::new, mio_icif_powder_advanced_elc::tick, false, mio_icif_sounds.LOOP_MACERATOR);
    public static final MachineDefinition<mio_icif_compressor_advanced_elc> ADVANCED_COMPRESSOR = new MachineDefinition<>(
        "producer/block_compressor_advanced_elc", 5.0f, mio_icif_block_entities.COMPRESSOR_ADVANCED_ELC_ENTITY_TYPE,
        mio_icif_compressor_advanced_elc::new, mio_icif_compressor_advanced_elc::tick, false, mio_icif_sounds.LOOP_COMPRESSOR);

    public static final List<MachineDefinition<?>> ALL =
        List.of(MACERATOR, COMPRESSOR, EXTRACTOR, ELECTRIC_FURNACE, ADVANCED_MACERATOR, ADVANCED_COMPRESSOR);
}
