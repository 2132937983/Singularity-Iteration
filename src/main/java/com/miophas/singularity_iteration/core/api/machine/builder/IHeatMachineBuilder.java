package com.miophas.singularity_iteration.core.api.machine.builder;

import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.IMachineDefinition;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Builder for heat machines.
 *
 * <p>Use it to create heat machines (HU system) in the mio_icif style.
 *
 * <p>Example:
 * <pre>{@code
 * IMachineDefinition machine = builder
 *     .setName("advanced_heat_exchanger")
 *     .addInputSlot(0, 64)
 *     .addOutputSlot(0, 64)   // each kind of slot counts from 0
 *     .setBlockProperties(BlockBehaviour.Properties.of().strength(3.0f))
 *     .build();
 * }</pre>
 *
 * <p>The deprecated settings are accepted, but nothing reads them; each logs a warning once (0.1.11.412). Do this in your own block entity.
 */
public interface IHeatMachineBuilder {

    // ========== Basic configuration ==========

    IHeatMachineBuilder setName(String name);

    IHeatMachineBuilder setTranslationKey(String translationKey);

    IHeatMachineBuilder setBlockProperties(BlockBehaviour.Properties properties);

    // ========== Heat configuration ==========

    /**
     * Sets the heat capacity.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setHeatCapacity(long capacity);

    /**
     * Sets the heat output (HU/t).
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setHeatOutput(long heatOutput);

    /**
     * Sets the heat transfer rate.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setHeatTransferRate(long transferRate);

    /**
     * Sets the heat input rate.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setHeatInputRate(long inputRate);

    /**
     * Sets the operating temperature.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setOperatingTemperature(long temperature);

    /**
     * Sets the maximum temperature.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setMaxTemperature(long maxTemperature);

    // ========== Work configuration ==========

    /**
     * Sets if the machine needs fuel.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setRequiresFuel(boolean requiresFuel);

    /**
     * Sets if the machine needs fluid cooling.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setRequiresCooling(boolean requiresCooling);

    /**
     * Sets the coolant type.
     *
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder setCoolantType(String fluidId);

    // ========== Slot configuration ==========

    IHeatMachineBuilder addInputSlot(int index, int maxStackSize);

    IHeatMachineBuilder addOutputSlot(int index, int maxStackSize);

    /**
     * <p><b>EN:</b> No effect: nothing reads it. Do it in your own block entity.
     * <p><b>ZH:</b> 没有作用：没有代码读它。请在你自己的方块实体里实现。
     * <p><b>JA:</b> 効果なし：どこからも読まれない。自分のブロックエンティティで実装すること。
     *
     * @deprecated since 0.1.11.423, no effect. Do it in your own block entity.
     */
    @Deprecated(since = "0.1.11.423")
    IHeatMachineBuilder addFuelSlot(int index);

    IHeatMachineBuilder addFluidTank(int capacity);

    /**
     * Sets the machine type.
     */
    IHeatMachineBuilder setMachineType(IMachineAPI.MachineType machineType);

    // ========== Event callbacks ==========

    IHeatMachineBuilder onHeatGenerate(HeatCallback callback);

    IHeatMachineBuilder onOverheat(OverheatCallback callback);

    // ========== Build ==========

    /**
     * Sets the registered BlockEntityType.
     *
     * <p>An addon mod creates the BlockEntityType during its own mod initialization.
     * Then it calls this method to attach the type to the builder, so that the definition from {@link #build()} contains a valid entityType.
     *
     * @param entityType the registered BlockEntityType
     * @return this builder
     */
    IHeatMachineBuilder withEntityType(BlockEntityType<?> entityType);

    IMachineDefinition build();

    /**
     * Builds and registers the heat machine.
     *
     * <p>If you set the BlockEntityType with {@link #withEntityType(BlockEntityType)},
     * the returned definition contains that entityType and is ready to use.
     *
     * @param modId the mod ID
     * @return the machine definition
     */
    IMachineDefinition buildAndRegister(String modId);

    /**
     * Gets the machine configuration record.
     *
     * <p>It gives all the parameters necessary to create the machine, so that addon mods can register their own BlockEntityType.
     *
     * @return the machine configuration record
     */
    IMachineBuilderAPI.MachineConfiguration getConfiguration();

    // ========== Callback interfaces ==========

    /** Run on the server by {@code AbstractHeatBlockEntity} when it makes heat ({@code amount} in HU; since 0.1.11.386). */
    @FunctionalInterface
    interface HeatCallback {
        void onHeatGenerate(Level world, BlockPos pos, long amount);
    }

    /** Run on the server by {@code AbstractHeatBlockEntity}, once each time the machine becomes too hot (since 0.1.11.386). */
    @FunctionalInterface
    interface OverheatCallback {
        void onOverheat(Level world, BlockPos pos, long currentHeat, long maxHeat);
    }
}