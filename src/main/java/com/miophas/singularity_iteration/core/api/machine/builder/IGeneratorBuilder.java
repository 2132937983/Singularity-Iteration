package com.miophas.singularity_iteration.core.api.machine.builder;

import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.IMachineDefinition;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Generator builder.
 *
 * <p>Use it to make generators in the mio_icif style.
 *
 * <p>Example:
 * <pre>{@code
 * IMachineDefinition generator = builder
 *     .setName("advanced_solar")
 *     .setGenerationRate(128)
 *     .setEnergyCapacity(100000)
 *     .setCableTier(CableTier.HV)
 *     .addBatterySlot(0)
 *     .setBlockProperties(BlockBehaviour.Properties.of().strength(2.0f))
 *     .build();
 * }</pre>
 *
 * <p>The deprecated settings are accepted, but nothing reads them; each logs a warning once (0.1.11.412). Do this in your own block entity.
 */
public interface IGeneratorBuilder {

    // ========== Basic configuration ==========

    IGeneratorBuilder setName(String name);

    IGeneratorBuilder setTranslationKey(String translationKey);

    IGeneratorBuilder setBlockProperties(BlockBehaviour.Properties properties);

    // ========== Energy configuration ==========

    /**
     * Sets the generation rate in EU/t.
     */
    IGeneratorBuilder setGenerationRate(long generationRate);

    /**
     * Sets the energy capacity in EU.
     */
    IGeneratorBuilder setEnergyCapacity(long capacity);

    /**
     * Sets the maximum output rate in EU/t.
     */
    IGeneratorBuilder setMaxExtract(long maxExtract);

    /**
     * Sets the cable tier.
     */
    IGeneratorBuilder setCableTier(ICableTier tier);

    /**
     * Applies the default template values for the given tier.
     */
    IGeneratorBuilder useDefaultsForTier(ICableTier tier);

    // ========== Generator type configuration ==========

    /**
     * Sets the generator type.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Return the type from {@code IGeneratorBlock.getGeneratorTypeId} of your block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在方块实体的 {@code IGeneratorBlock.getGeneratorTypeId} 里返回类型。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。ブロックエンティティの {@code IGeneratorBlock.getGeneratorTypeId} で種類を返すこと。
     *
     * @deprecated since 0.1.11.423, no effect. Return the type from {@code IGeneratorBlock.getGeneratorTypeId} of your block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setGeneratorType(GeneratorType type);

    /**
     * Sets if the generator needs a clear view of the sky (for example solar).
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setRequiresSky(boolean requiresSky);

    /**
     * Sets if the generator works only during the day.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setDayOnly(boolean dayOnly);

    /**
     * Sets if the generator works only during the night.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setNightOnly(boolean nightOnly);

    /**
     * Sets if the weather has an effect on the generator.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setWeatherDependent(boolean weatherDependent);

    /**
     * Sets if the generator needs fuel.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setRequiresFuel(boolean requiresFuel);

    /**
     * Sets if the generator needs fluid fuel.
     */
    IGeneratorBuilder setRequiresFluidFuel(boolean requiresFluidFuel);

    /**
     * Sets if the generator needs a rotor (wind or water).
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setRequiresRotor(boolean requiresRotor);

    // ========== Slot configuration ==========

    /**
     * Adds a fuel slot at the given slot index.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder addFuelSlot(int index);

    /**
     * Adds the battery slot; {@code index} is not used. The generator charges the item in this slot.
     */
    IGeneratorBuilder addBatterySlot(int index);

    /**
     * Adds a fluid tank with the given capacity in mB. All tanks get the largest capacity that you ask for.
     */
    IGeneratorBuilder addFluidTank(int capacity);

    // ========== Efficiency configuration ==========

    /**
     * Sets the base efficiency.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setBaseEfficiency(double efficiency);

    /**
     * Sets if the efficiency changes with height (wind generator).
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setHeightEfficiency(boolean heightEfficiency);

    /**
     * Sets if the efficiency changes with the biome.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IGeneratorBuilder setBiomeEfficiency(boolean biomeEfficiency);

    /**
     * Sets the machine type.
     */
    IGeneratorBuilder setMachineType(IMachineAPI.MachineType machineType);

    // ========== Event callbacks ==========

    /**
     * Sets the callback for the start of generation.
     */
    IGeneratorBuilder onGenerationStart(GenerationCallback callback);

    /**
     * Sets the callback that runs for each tick of generation.
     */
    IGeneratorBuilder onGenerate(GenerationCallback callback);

    /**
     * Sets the callback for fuel consumption.
     */
    IGeneratorBuilder onFuelConsume(FuelConsumeCallback callback);

    // ========== Build ==========

    /**
     * Sets the registered BlockEntityType.
     *
     * <p>An addon mod creates its BlockEntityType during its own mod initialization.
     * Then it calls this method to link the type to the builder.
     * After this, the definition that {@link #build()} returns contains a valid entityType.
     *
     * @param entityType the registered BlockEntityType
     * @return this builder
     */
    IGeneratorBuilder withEntityType(BlockEntityType<?> entityType);

    IMachineDefinition build();

    /**
     * Builds and registers the generator.
     *
     * <p>If you set a BlockEntityType with {@link #withEntityType(BlockEntityType)},
     * the returned definition contains that entityType. You can use it directly.
     *
     * @param modId the mod ID
     * @return the machine definition
     */
    IMachineDefinition buildAndRegister(String modId);

    /**
     * Gets the machine configuration record.
     *
     * <p>The record contains all parameters that are necessary to create the machine.
     * Addon mods use it to register their own BlockEntityType.
     *
     * @return the machine configuration record
     */
    IMachineBuilderAPI.MachineConfiguration getConfiguration();

    // ========== Enums and callbacks ==========

    enum GeneratorType {
        SOLAR,          // Solar
        WIND,           // Wind
        WATER,          // Water
        THERMAL,        // Thermal
        KINETIC,        // Kinetic
        NUCLEAR,        // Nuclear
        SEMI_FLUID,     // Semi-fluid
        GEO,            // Geothermal
        RTG,            // Radioisotope
        FUSION,         // Fusion
        CUSTOM          // Custom
    }

    /**
     * Run on the server by {@code AbstractGeneratorBlockEntity}: at the start of a burn and in each tick that makes energy
     * ({@code amount} in EU; since 0.1.11.386, before that it never ran).
     */
    @FunctionalInterface
    interface GenerationCallback {
        void onGenerate(Level world, BlockPos pos, long amount);
    }

    /** Run on the server by {@code AbstractGeneratorBlockEntity} when it takes one fuel item (since 0.1.11.386). */
    @FunctionalInterface
    interface FuelConsumeCallback {
        void onFuelConsume(Level world, BlockPos pos, ItemStack fuel, int burnTime);
    }
}