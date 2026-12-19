package com.miophas.singularity_iteration.core.api.machine.builder;

import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.IMachineDefinition;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Builder for kinetic machines.
 *
 * <p>Use it to create kinetic machines (KU system) in the mio_icif style.
 *
 * <p>Example:
 * <pre>{@code
 * IMachineDefinition machine = builder
 *     .setName("advanced_kinetic_generator")
 *     .addBatterySlot(0)
 *     .setBlockProperties(BlockBehaviour.Properties.of().strength(3.0f))
 *     .build();
 * }</pre>
 *
 * <p>The deprecated settings are accepted, but nothing reads them; each logs a warning once (0.1.11.412). Do this in your own block entity.
 */
public interface IKineticMachineBuilder {

    // ========== Basic configuration ==========

    IKineticMachineBuilder setName(String name);

    IKineticMachineBuilder setTranslationKey(String translationKey);

    IKineticMachineBuilder setBlockProperties(BlockBehaviour.Properties properties);

    // ========== Kinetic configuration ==========

    /**
     * Sets the kinetic capacity (KU).
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IKineticMachineBuilder setKineticCapacity(long capacity);

    /**
     * Sets the kinetic output (KU/t).
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IKineticMachineBuilder setKineticOutput(long kineticOutput);

    /**
     * Sets the kinetic transfer rate (KU/t).
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IKineticMachineBuilder setKineticTransferRate(long transferRate);

    /**
     * Sets the kinetic input rate (KU/t).
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IKineticMachineBuilder setKineticInputRate(long inputRate);

    // ========== Rotor configuration ==========

    /**
     * Sets whether the machine needs a rotor.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IKineticMachineBuilder setRequiresRotor(boolean requiresRotor);

    /**
     * Sets the rotor type.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IKineticMachineBuilder setRotorType(RotorType rotorType);

    /**
     * Sets the rotor wear rate.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IKineticMachineBuilder setRotorWearRate(int wearRate);

    // ========== Slot configuration ==========

    /**
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IKineticMachineBuilder addRotorSlot(int index);

    IKineticMachineBuilder addBatterySlot(int index);

    IKineticMachineBuilder addInputSlot(int index, int maxStackSize);

    IKineticMachineBuilder addOutputSlot(int index, int maxStackSize);

    /**
     * Sets the machine type.
     */
    IKineticMachineBuilder setMachineType(IMachineAPI.MachineType machineType);

    // ========== Event callbacks ==========

    IKineticMachineBuilder onKineticGenerate(KineticCallback callback);

    IKineticMachineBuilder onRotorBreak(RotorBreakCallback callback);

    // ========== Build ==========

    /**
     * Sets the registered BlockEntityType.
     *
     * <p>After an addon mod creates the BlockEntityType during its own mod initialization,
     * it uses this method to link the type to the builder. The definition that {@link #build()} returns then contains a valid entityType.
     *
     * @param entityType the registered BlockEntityType
     * @return this builder
     */
    IKineticMachineBuilder withEntityType(BlockEntityType<?> entityType);

    IMachineDefinition build();

    /**
     * Builds and registers the kinetic machine.
     *
     * <p>If a BlockEntityType was set through {@link #withEntityType(BlockEntityType)},
     * the returned definition contains that entityType and is ready to use.
     *
     * @param modId the mod ID
     * @return the machine definition
     */
    IMachineDefinition buildAndRegister(String modId);

    /**
     * Returns the machine configuration record.
     *
     * <p>It supplies all parameters that are necessary to create the machine, so that addon mods can register the BlockEntityType themselves.
     *
     * @return the machine configuration record
     */
    IMachineBuilderAPI.MachineConfiguration getConfiguration();

    // ========== Enums and callbacks ==========

    enum RotorType {
        WIND,       // Wind rotor
        WATER,      // Water rotor
        STEAM,      // Steam rotor
        MANUAL,     // Manual rotor
        STIRLING    // Stirling rotor
    }

    /** Run on the server by {@code AbstractKineticBlockEntity} when it makes kinetic energy ({@code amount} in KU; since 0.1.11.386). */
    @FunctionalInterface
    interface KineticCallback {
        void onKineticGenerate(Level world, BlockPos pos, long amount);
    }

    /** Run on the server when a subclass of {@code AbstractKineticBlockEntity} calls {@code rotorBroke} (since 0.1.11.386). */
    @FunctionalInterface
    interface RotorBreakCallback {
        void onRotorBreak(Level world, BlockPos pos, ItemStack rotor);
    }
}