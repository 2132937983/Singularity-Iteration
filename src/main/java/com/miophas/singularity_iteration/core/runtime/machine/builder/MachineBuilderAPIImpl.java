package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.core.api.machine.builder.IElectricMachineBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IEnergyContainerBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IGeneratorBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IHeatMachineBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IKineticMachineBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementation of the machine builder API: it hands out the builders and the slot layouts, and keeps the machine
 * definitions and callbacks that add-ons register. The builders share {@link MachineBuilderBase} (0.1.11.423).
 */
public class MachineBuilderAPIImpl implements IMachineBuilderAPI {

    private static final Logger LOGGER = LoggerFactory.getLogger(MachineBuilderAPIImpl.class);

    /** The builder settings that were used and that no machine reads, so each is named once. */
    private static final Set<String> NO_EFFECT = ConcurrentHashMap.newKeySet();
    /** The callbacks of electric machines, by block entity type; the other kinds are in {@link MachineEvents}. */
    private static final Map<BlockEntityType<?>, MachineCallbacks> CALLBACKS = new ConcurrentHashMap<>();
    /** By {@code modId:name}; so are the machine definitions. */
    private static final Map<String, String> CUSTOM_TYPES = new ConcurrentHashMap<>();
    private final Map<String, IMachineDefinition> machines = new ConcurrentHashMap<>();

    static void warnNoEffect(String setting) {
        if (NO_EFFECT.add(setting)) LOGGER.warn("{} has no effect: nothing reads it. Do it in your own block entity.", setting);
    }

    /** The callbacks of an electric machine; each can be null. */
    public static class MachineCallbacks {
        public final IElectricMachineBuilder.MachineWorkCallback onWorkStart;
        public final IElectricMachineBuilder.MachineWorkCompleteCallback onWorkComplete;
        public final IElectricMachineBuilder.MachineTickCallback onTick;

        public MachineCallbacks(IElectricMachineBuilder.MachineWorkCallback onWorkStart,
                                IElectricMachineBuilder.MachineWorkCompleteCallback onWorkComplete,
                                IElectricMachineBuilder.MachineTickCallback onTick) {
            this.onWorkStart = onWorkStart;
            this.onWorkComplete = onWorkComplete;
            this.onTick = onTick;
        }
    }

    /** Registers the callbacks of a machine. A new registration replaces the old callbacks for the same entity type. */
    public static void registerCallbacks(BlockEntityType<?> entityType, MachineCallbacks callbacks) {
        CALLBACKS.put(entityType, callbacks);
    }

    /** Returns the callbacks of a machine, or null if none are registered. */
    public static MachineCallbacks getCallbacks(BlockEntityType<?> entityType) {
        return CALLBACKS.get(entityType);
    }

    @Override public IElectricMachineBuilder createElectricMachineBuilder() { return new ElectricMachineBuilder(this); }
    @Override public IGeneratorBuilder createGeneratorBuilder() { return new GeneratorBuilder(this); }
    @Override public IHeatMachineBuilder createHeatMachineBuilder() { return new HeatMachineBuilder(this); }
    @Override public IKineticMachineBuilder createKineticMachineBuilder() { return new KineticMachineBuilder(this); }
    @Override public IEnergyContainerBuilder createEnergyContainerBuilder() { return new EnergyContainerBuilder(); }

    @Override
    public BlockEntityType<?> registerMachine(String modId, IMachineDefinition machine) {
        MachineBuilderBase.notEmpty(modId, "modId");
        MachineBuilderBase.notNull(machine, "machine");
        if (machines.put(modId + ":" + machine.getId(), machine) != null)
            LOGGER.warn("Machine {}:{} is already registered, overwriting", modId, machine.getId());
        LOGGER.info("Registered machine: {}:{} with {} slots", modId, machine.getId(),
            machine.getProperties().getSlotLayout().getTotalSlots());
        return machine.getBlockEntityType();
    }

    /** 0.1.11.423: this also connects the callbacks of the builder to the block entity type. */
    @Override
    public BlockEntityType<?> registerMachine(String modId, IMachineDefinition machine, BlockEntityType<?> blockEntityType) {
        return machine instanceof BuiltMachine built ? registerMachine(modId, built.with(modId, blockEntityType))
            : IMachineBuilderAPI.super.registerMachine(modId, machine, blockEntityType);
    }

    @Override public IMachineDefinition getMachineDefinition(String modId, String machineId) { return machines.get(modId + ":" + machineId); }
    @Override public boolean isMachineRegistered(String modId, String machineId) { return getMachineDefinition(modId, machineId) != null; }

    @Override
    public IMachineAPI.MachineType registerCustomMachineType(String modId, String name) {
        if (modId == null || modId.isEmpty() || name == null || name.isEmpty()) {
            throw new IllegalArgumentException("modId and name must not be empty");
        }
        CUSTOM_TYPES.put(modId + ":" + name, name);
        return IMachineAPI.MachineType.CUSTOM;
    }

    @Override
    public Optional<String> getRegisteredCustomMachineTypeName(String modId, String name) {
        return Optional.ofNullable(CUSTOM_TYPES.get(modId + ":" + name));
    }

    @Override
    public ISlotLayout createStandardLayout(int inputSlots, int outputSlots, boolean hasBatterySlot, int upgradeSlots) {
        return layout(inputSlots, outputSlots, hasBatterySlot, upgradeSlots, null, 0, 0);
    }

    @Override
    public ISlotLayout createFluidLayout(int inputSlots, int outputSlots, boolean hasBatterySlot, int upgradeSlots, int fluidTanks, int tankCapacity) {
        return layout(inputSlots, outputSlots, hasBatterySlot, upgradeSlots, null, fluidTanks, tankCapacity);
    }

    @Override
    public ISlotLayout createLayoutWithSpecialSlots(int inputSlots, int outputSlots, boolean hasBatterySlot, int upgradeSlots, ISlotLayout.SlotType[] specialSlots) {
        return layout(inputSlots, outputSlots, hasBatterySlot, upgradeSlots, specialSlots, 0, 0);
    }

    private static ISlotLayout layout(int inputs, int outputs, boolean battery, int upgrades, ISlotLayout.SlotType[] special, int tanks, int tankCapacity) {
        MachineBuilderBase.notNegative(Math.min(Math.min(inputs, outputs), Math.min(upgrades, tanks)), "Slot/tank counts");
        MachineBuilderBase.notNegative(tankCapacity, "Tank capacity");
        return new BuilderSlotLayout(inputs, outputs, battery, upgrades, special, tanks, tankCapacity);
    }

    @Override
    public IMachineDefaults getDefaultsForTier(ICableTier tier) {
        return new TierDefaults(MachineBuilderBase.notNull(tier, "tier"));
    }
}
