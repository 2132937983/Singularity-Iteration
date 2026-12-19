package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.tile.IEnergyConductor;
import com.miophas.singularity_iteration.core.api.machine.builder.IEnergyContainerBuilder;

import static com.miophas.singularity_iteration.core.runtime.machine.builder.MachineBuilderBase.notEmpty;
import static com.miophas.singularity_iteration.core.runtime.machine.builder.MachineBuilderBase.notNull;
import static com.miophas.singularity_iteration.core.runtime.machine.builder.MachineBuilderBase.positive;

final class EnergyContainerBuilder implements IEnergyContainerBuilder {
    private String name = "unnamed_container", translationKey = "block.unnamed.container";
    private long capacity = 40000, maxReceive = 32, maxExtract = 32, maxTransferPerItem = 512;
    private ICableTier tier = IEnergyConductor.LV_TIER;
    private boolean chargepad;

    private record Configuration(String getName, String getTranslationKey, long getEnergyCapacity, long getMaxReceive, long getMaxExtract,
                                 ICableTier getCableTier, boolean isChargepad, long getMaxTransferPerItem) implements EnergyContainerConfiguration {}

    @Override public IEnergyContainerBuilder setName(String name) { this.name = notEmpty(name, "name"); return this; }
    @Override public IEnergyContainerBuilder setTranslationKey(String key) { translationKey = notEmpty(key, "translationKey"); return this; }
    @Override public IEnergyContainerBuilder setEnergyCapacity(long capacity) { this.capacity = positive(capacity, "capacity"); return this; }
    @Override public IEnergyContainerBuilder setMaxReceive(long rate) { maxReceive = positive(rate, "maxReceive"); return this; }
    @Override public IEnergyContainerBuilder setMaxExtract(long rate) { maxExtract = positive(rate, "maxExtract"); return this; }
    @Override public IEnergyContainerBuilder setChargepad(boolean chargepad) { this.chargepad = chargepad; return this; }
    @Override public IEnergyContainerBuilder setMaxTransferPerItem(long rate) { maxTransferPerItem = positive(rate, "maxTransfer"); return this; }

    @Override
    public IEnergyContainerBuilder setCableTier(ICableTier tier) {
        this.tier = notNull(tier, "tier");
        maxReceive = maxExtract = tier.getPowerRating();
        return this;
    }

    @Override public String getName() { return name; }
    @Override public long getEnergyCapacity() { return capacity; }
    @Override public long getMaxReceive() { return maxReceive; }
    @Override public long getMaxExtract() { return maxExtract; }
    @Override public ICableTier getCableTier() { return tier; }
    @Override public boolean isChargepad() { return chargepad; }
    @Override public long getMaxTransferPerItem() { return maxTransferPerItem; }

    @Override
    public EnergyContainerConfiguration build() {
        return new Configuration(name, translationKey, capacity, maxReceive, maxExtract, tier, chargepad, maxTransferPerItem);
    }

    /** The same as {@link #build}: there is no registry of energy containers. */
    @Override public EnergyContainerConfiguration buildAndRegister(String modId) { return build(); }
}
