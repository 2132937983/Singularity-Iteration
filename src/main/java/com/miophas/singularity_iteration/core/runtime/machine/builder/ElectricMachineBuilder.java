package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.builder.IElectricMachineBuilder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;

final class ElectricMachineBuilder extends MachineBuilderBase<IElectricMachineBuilder> implements IElectricMachineBuilder {
    private MachineWorkCallback workStart;
    private MachineWorkCompleteCallback workComplete;
    private MachineTickCallback tick;

    ElectricMachineBuilder(MachineBuilderAPIImpl api) {
        super(api, "machine");
        startElectric(10000, 32, 32, 10);
        processTime = 200;
        inputs = outputs = 1;
    }

    @Override public IElectricMachineBuilder setEnergyPerTick(long energy) { energyPerTick = positive(energy, "energyPerTick"); return this; }
    @Override public IElectricMachineBuilder setProcessTime(int ticks) { processTime = (int) positive(ticks, "processTime"); return this; }
    @Override public IElectricMachineBuilder setRecipeType(RecipeType<?> type) { recipeType = type; return this; }
    @Override public IElectricMachineBuilder setSupportsUpgrades(boolean supports) { supportsUpgrades = supports; return this; }
    @Override public IElectricMachineBuilder setSupportsFluids(boolean supports) { supportsFluids = supports; return this; }

    @Override
    public IElectricMachineBuilder useDefaultsForTier(ICableTier tier) {
        super.useDefaultsForTier(tier);
        TierDefaults defaults = new TierDefaults(tier);
        energyPerTick = defaults.getDefaultEnergyPerTick();
        processTime = defaults.getDefaultProcessTime();
        return upgrades(defaults.getDefaultUpgradeSlots());   // 0.1.11.423: they were there, but the machine said it takes none
    }

    private IElectricMachineBuilder upgrades(int count) {
        upgrades = count;
        supportsUpgrades = count > 0;
        return this;
    }

    @Override
    public IElectricMachineBuilder addUpgradeSlots(int startIndex, int count) {
        notNegative(Math.min(startIndex, count), "slot index and count");
        upgrades(count);
        supportsUpgrades = true;
        return this;
    }

    @Override
    public IElectricMachineBuilder useStandardLayout(int inputSlots, int outputSlots, boolean hasBattery, int upgradeSlots) {
        notNegative(Math.min(inputSlots, Math.min(outputSlots, upgradeSlots)), "slot counts");
        inputs = inputSlots;
        outputs = outputSlots;
        battery = hasBattery;
        return upgrades(upgradeSlots);
    }

    @Override public IElectricMachineBuilder onWorkStart(MachineWorkCallback callback) { workStart = callback; return this; }
    @Override public IElectricMachineBuilder onWorkComplete(MachineWorkCompleteCallback callback) { workComplete = callback; return this; }
    @Override public IElectricMachineBuilder onTick(MachineTickCallback callback) { tick = callback; return this; }

    @Override
    void validate() {
        if (getConfiguration().getTotalSlots() == 0) throw new IllegalStateException("machine must have at least one slot");
    }

    /** {@code GenericMachineBlockEntity.onLoad} takes them. */
    @Override
    void connect(BlockEntityType<?> type) {
        if (workStart != null || workComplete != null || tick != null)
            MachineBuilderAPIImpl.registerCallbacks(type, new MachineBuilderAPIImpl.MachineCallbacks(workStart, workComplete, tick));
    }
}
