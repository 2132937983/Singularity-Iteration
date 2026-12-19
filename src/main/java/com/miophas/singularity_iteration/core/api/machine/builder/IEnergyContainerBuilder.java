package com.miophas.singularity_iteration.core.api.machine.builder;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;

/**
 * <p><b>EN:</b> Collects the values of an energy storage block in one checked record. It registers nothing: read the record in
 * your own block and block entity.
 * <p><b>ZH:</b> 把储能方块的各项数值收进一条检查过的记录。它不注册任何东西：请在你自己的方块和方块实体里读取这条记录。
 * <p><b>JA:</b> 蓄電ブロックの値を検査済みの 1 つのレコードにまとめる。何も登録しない。自分のブロックとブロックエンティティで
 * このレコードを読むこと。
 */
public interface IEnergyContainerBuilder {

    IEnergyContainerBuilder setName(String name);

    IEnergyContainerBuilder setTranslationKey(String key);

    IEnergyContainerBuilder setEnergyCapacity(long capacity);

    IEnergyContainerBuilder setMaxReceive(long maxReceive);

    IEnergyContainerBuilder setMaxExtract(long maxExtract);

    IEnergyContainerBuilder setCableTier(ICableTier tier);

    IEnergyContainerBuilder setChargepad(boolean chargepad);

    IEnergyContainerBuilder setMaxTransferPerItem(long maxTransfer);

    String getName();

    long getEnergyCapacity();

    long getMaxReceive();

    long getMaxExtract();

    ICableTier getCableTier();

    boolean isChargepad();

    long getMaxTransferPerItem();

    EnergyContainerConfiguration build();

    /**
     * <p><b>EN:</b> The same as {@link #build()}: there is no registry of energy containers.
     * <p><b>ZH:</b> 和 {@link #build()} 一样：储能方块没有登记表。
     * <p><b>JA:</b> {@link #build()} と同じ。蓄電ブロックの登録表はない。
     *
     * @deprecated since 0.1.11.423, use {@link #build()}; nothing is registered.
     */
    @Deprecated(since = "0.1.11.423")
    EnergyContainerConfiguration buildAndRegister(String modId);

    interface EnergyContainerConfiguration {
        String getName();
        String getTranslationKey();
        long getEnergyCapacity();
        long getMaxReceive();
        long getMaxExtract();
        ICableTier getCableTier();
        boolean isChargepad();
        long getMaxTransferPerItem();
    }
}