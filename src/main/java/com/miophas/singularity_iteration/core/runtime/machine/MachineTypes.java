package com.miophas.singularity_iteration.core.runtime.machine;

import com.google.common.base.Suppliers;
import com.miophas.singularity_iteration.core.api.machine.IEnergyConverter;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MachineType;
import com.miophas.singularity_iteration.core.api.machine.IMachineConfigurable;
import com.miophas.singularity_iteration.core.api.machine.IPipeBlock;
import com.miophas.singularity_iteration.core.api.machine.ITransformerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Map;
import java.util.function.Supplier;

/**
 * 0.1.11.423: which {@link MachineType} a block entity is. The mod names its machines in one table; the kind of a block
 * entity that is not in it comes from its builder configuration or from what it is (a generator, a converter, a pipe).
 * Before, every machine of the mod answered {@code CUSTOM}, so no search by type found one.
 */
public final class MachineTypes {
    private static volatile Supplier<Map<BlockEntityType<?>, MachineType>> table = Map::of;

    private MachineTypes() {}

    /** Sets the table of the mod; it is read once, at the first question after the registries are filled. */
    public static void install(Supplier<Map<BlockEntityType<?>, MachineType>> types) {
        table = Suppliers.memoize(types::get);
    }

    public static MachineType of(BlockEntity be) {
        if (be instanceof IMachineConfigurable configurable) {
            var configuration = configurable.getConfiguration();
            if (configuration != null && configuration.machineType() != null
                && configuration.machineType() != MachineType.CUSTOM) return configuration.machineType();
        }
        MachineType named = table.get().get(be.getType());
        if (named != null) return named;
        return switch (be) {
            case ITransformerBlock transformer -> MachineType.TRANSFORMER;
            case IEnergyConverter converter -> MachineType.ENERGY_CONVERTER;
            case IGeneratorBlock generator -> MachineType.GENERATOR;
            case IPipeBlock pipe -> MachineType.PIPE;
            default -> MachineType.CUSTOM;
        };
    }
}
