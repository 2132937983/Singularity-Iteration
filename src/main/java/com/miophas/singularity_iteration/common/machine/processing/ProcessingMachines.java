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

    public static final MachineDefinition<MaceratorBlockEntity> MACERATOR = MachineDefinition.of(mio_icif_block_entities.POWDER_ELC_ENTITY_TYPE, MaceratorBlockEntity::tick)
        .menu("container.mio_icif.powder_elc", MaceratorMenu::new).comparator(byFill()).sound(mio_icif_sounds.LOOP_MACERATOR);
    public static final MachineDefinition<CompressorBlockEntity> COMPRESSOR = MachineDefinition.of(mio_icif_block_entities.COMPRESSOR_ELC_ENTITY_TYPE, CompressorBlockEntity::tick)
        .menu("container.mio_icif.compressor_elc", CompressorMenu::new).comparator(byFill()).sound(mio_icif_sounds.LOOP_COMPRESSOR);
    public static final MachineDefinition<ExtractorBlockEntity> EXTRACTOR = MachineDefinition.of(mio_icif_block_entities.EXTRACTOR_ELC_ENTITY_TYPE, ExtractorBlockEntity::tick)
        .menu("container.mio_icif.extrator_elc", ExtractorMenu::new).comparator(byFill()).sound(mio_icif_sounds.LOOP_EXTRACTOR);
    public static final MachineDefinition<ElectricFurnaceBlockEntity> ELECTRIC_FURNACE = MachineDefinition.of(mio_icif_block_entities.FURNACE_ELC_ENTITY_TYPE, ElectricFurnaceBlockEntity::tick)
        .menu("container.mio_icif.furnace_elc", ElectricFurnaceMenu::new).comparator(byFill()).sound(mio_icif_sounds.LOOP_ELECTRIC_FURNACE);
    public static final MachineDefinition<AdvancedMaceratorBlockEntity> ADVANCED_MACERATOR = MachineDefinition.of(mio_icif_block_entities.POWDER_ADVANCED_ELC_ENTITY_TYPE, AdvancedMaceratorBlockEntity::tick)
        .menu("container.mio_icif.powder_advanced_elc", AdvancedMaceratorMenu::new).sound(mio_icif_sounds.LOOP_MACERATOR);
    public static final MachineDefinition<AdvancedCompressorBlockEntity> ADVANCED_COMPRESSOR = MachineDefinition.of(mio_icif_block_entities.COMPRESSOR_ADVANCED_ELC_ENTITY_TYPE, AdvancedCompressorBlockEntity::tick)
        .menu("container.mio_icif.compressor_advanced_elc", AdvancedCompressorMenu::new).sound(mio_icif_sounds.LOOP_COMPRESSOR);

    public static final List<MachineDefinition<?>> ALL =
        List.of(MACERATOR, COMPRESSOR, EXTRACTOR, ELECTRIC_FURNACE, ADVANCED_MACERATOR, ADVANCED_COMPRESSOR);
}
