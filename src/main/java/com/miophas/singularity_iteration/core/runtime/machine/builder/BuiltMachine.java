package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.IMachineDefinition;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.IMachineProperties;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.ISlotLayout;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.MachineConfiguration;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** A machine from a builder. Its properties are its configuration, seen through the older interface. */
record BuiltMachine(String modId, MachineConfiguration configuration, @Nullable BlockEntityType<?> type, Consumer<BlockEntityType<?>> callbacks)
        implements IMachineDefinition, IMachineProperties {

    /** The same machine with its block entity type, its callbacks connected to it. */
    BuiltMachine with(String owner, BlockEntityType<?> entityType) {
        if (entityType != null) callbacks.accept(entityType);
        return new BuiltMachine(owner, configuration, entityType, callbacks);
    }

    @Override public String getId() { return configuration.name(); }
    @Override public String getModId() { return modId; }
    @Override public String getTranslationKey() { return configuration.translationKey(); }
    @Override public @Nullable BlockEntityType<?> getBlockEntityType() { return type; }
    @Override public IMachineProperties getProperties() { return this; }
    @Override public MachineConfiguration getConfiguration() { return configuration; }

    @Override public long getEnergyCapacity() { return configuration.energyCapacity(); }
    @Override public long getMaxReceive() { return configuration.maxReceive(); }
    @Override public long getMaxExtract() { return configuration.maxExtract(); }
    @Override public long getEnergyPerTick() { return configuration.energyPerTick(); }
    @Override public int getProcessTime() { return configuration.processTime(); }
    @Override public ICableTier getCableTier() { return configuration.cableTier(); }
    @Override public boolean supportsUpgrades() { return configuration.supportsUpgrades(); }
    @Override public boolean supportsFluids() { return configuration.supportsFluids(); }

    @Override
    public ISlotLayout getSlotLayout() {
        return new BuilderSlotLayout(configuration.inputSlots(), configuration.outputSlots(), configuration.hasBatterySlot(),
            configuration.upgradeSlots(), null, configuration.fluidTanks(), configuration.tankCapacity());
    }
}
