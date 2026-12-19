package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.tile.IEnergyConductor;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.IMachineDefinition;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.MachineConfiguration;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.423: what the electric, generator, heat and kinetic builders share (each had its own copy): the names, the energy
 * values, the slots and tanks, and the building. {@code B} is the builder's own interface, which every setter returns.
 */
abstract class MachineBuilderBase<B> {
    private final MachineBuilderAPIImpl api;

    private String name;
    private String translationKey;
    private BlockBehaviour.Properties blockProperties = BlockBehaviour.Properties.of().strength(3.5f).requiresCorrectToolForDrops();
    private @Nullable BlockEntityType<?> entityType;
    private IMachineAPI.@Nullable MachineType machineType;

    // EU; a heat or kinetic machine has none and leaves them at 0 and null
    long energyCapacity, maxReceive, maxExtract, energyPerTick;
    @Nullable ICableTier cableTier;
    private boolean capacitySet, receiveSet, extractSet;   // set by hand: setCableTier leaves them

    int processTime;
    @Nullable RecipeType<?> recipeType;
    boolean supportsUpgrades, supportsFluids, battery;
    int inputs, outputs, upgrades;
    private int tanks, tankCapacity;

    MachineBuilderBase(MachineBuilderAPIImpl api, String kind) {
        this.api = api;
        name = "unnamed_" + kind;
        translationKey = "block.unnamed." + kind;
    }

    @SuppressWarnings("unchecked")
    final B self() { return (B) this; }

    /** 0.1.11.412: this setting was kept and never read, without a word. The block entity of the add-on has to do it. */
    final B noEffect(String setting) {
        MachineBuilderAPIImpl.warnNoEffect(setting);
        return self();
    }

    // ==================== Checks ====================

    static <T> T notNull(T value, String what) {
        if (value == null) throw new IllegalArgumentException(what + " cannot be null");
        return value;
    }

    static String notEmpty(String value, String what) {
        if (value == null || value.isEmpty()) throw new IllegalArgumentException(what + " cannot be null or empty");
        return value;
    }

    static long positive(long value, String what) {
        if (value <= 0) throw new IllegalArgumentException(what + " must be positive");
        return value;
    }

    static long notNegative(long value, String what) {
        if (value < 0) throw new IllegalArgumentException(what + " cannot be negative");
        return value;
    }

    // ==================== Shared settings ====================

    public B setName(String name) { this.name = notEmpty(name, "name"); return self(); }
    public B setTranslationKey(String key) { translationKey = notEmpty(key, "translationKey"); return self(); }
    public B setBlockProperties(BlockBehaviour.Properties properties) { blockProperties = notNull(properties, "properties"); return self(); }
    public B withEntityType(BlockEntityType<?> type) { entityType = type; return self(); }
    public B setMachineType(IMachineAPI.MachineType type) { machineType = type; return self(); }

    public B setEnergyCapacity(long capacity) { energyCapacity = positive(capacity, "energyCapacity"); capacitySet = true; return self(); }
    public B setMaxReceive(long rate) { maxReceive = notNegative(rate, "maxReceive"); receiveSet = true; return self(); }
    public B setMaxExtract(long rate) { maxExtract = notNegative(rate, "maxExtract"); extractSet = true; return self(); }

    public B setCableTier(ICableTier tier) {
        cableTier = notNull(tier, "tier");
        long rating = tier.getPowerRating();
        if (!capacitySet) energyCapacity = rating * 100;
        if (!receiveSet) maxReceive = rating;
        if (!extractSet) maxExtract = rating;
        return self();
    }

    public B useDefaultsForTier(ICableTier tier) {
        cableTier = notNull(tier, "tier");
        TierDefaults defaults = new TierDefaults(tier);
        energyCapacity = defaults.getDefaultCapacity();
        maxReceive = defaults.getDefaultMaxReceive();
        maxExtract = defaults.getDefaultMaxExtract();
        return self();
    }

    public B addInputSlot(int index, int maxStackSize) { inputs = Math.max(inputs, (int) notNegative(index, "slot index") + 1); return self(); }
    public B addOutputSlot(int index, int maxStackSize) { outputs = Math.max(outputs, (int) notNegative(index, "slot index") + 1); return self(); }
    public B addBatterySlot(int index) { battery = true; return self(); }

    /** All tanks of a built machine have the same size: the largest one asked for. */
    public B addFluidTank(int capacity) {
        tankCapacity = Math.max(tankCapacity, (int) positive(capacity, "tank capacity"));
        tanks++;
        supportsFluids = true;
        return self();
    }

    // ==================== Building ====================

    /** What the machine cannot be built without. */
    void validate() {}

    /** Hands the callbacks to the block entity type; the base classes of {@code core.prefab} run them. */
    abstract void connect(BlockEntityType<?> type);

    public MachineConfiguration getConfiguration() {
        return new MachineConfiguration(name, translationKey, blockProperties, energyCapacity, maxReceive, maxExtract, energyPerTick,
            cableTier, processTime, recipeType, supportsUpgrades, supportsFluids, inputs, outputs, battery, upgrades, tanks, tankCapacity, machineType);
    }

    public IMachineDefinition build() { return build("generic"); }

    public IMachineDefinition buildAndRegister(String modId) {
        IMachineDefinition definition = build(notEmpty(modId, "modId"));
        api.registerMachine(modId, definition);
        return definition;
    }

    /**
     * 0.1.11.423: without {@link #withEntityType} the definition has no type yet, as the API says; give it to
     * {@code registerMachine(modId, definition, type)}, which connects the callbacks then. It threw, so that method could
     * never be used.
     */
    private IMachineDefinition build(String modId) {
        validate();
        if (entityType != null) connect(entityType);
        return new BuiltMachine(modId, getConfiguration(), entityType, this::connect);
    }

    /** Electric machines and generators. */
    final void startElectric(long capacity, long receive, long extract, long perTick) {
        energyCapacity = capacity;
        maxReceive = receive;
        maxExtract = extract;
        energyPerTick = perTick;
        cableTier = IEnergyConductor.LV_TIER;
    }
}
