package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.machine.builder.IGeneratorBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.MachineConfiguration;
import net.minecraft.world.level.block.entity.BlockEntityType;

@SuppressWarnings("deprecation")
final class GeneratorBuilder extends MachineBuilderBase<IGeneratorBuilder> implements IGeneratorBuilder {
    private GenerationCallback start, generate;
    private FuelConsumeCallback fuel;

    GeneratorBuilder(MachineBuilderAPIImpl api) {
        super(api, "generator");
        startElectric(10000, 0, 32, 10);
    }

    @Override public IGeneratorBuilder setGenerationRate(long rate) { energyPerTick = positive(rate, "generationRate"); return this; }
    @Override public IGeneratorBuilder setRequiresFluidFuel(boolean required) { supportsFluids = required; return this; }

    /** A tank alone does not make the fuel a fluid; {@link #setRequiresFluidFuel} does. */
    @Override
    public IGeneratorBuilder addFluidTank(int capacity) {
        boolean before = supportsFluids;
        super.addFluidTank(capacity);
        supportsFluids = before;
        return this;
    }

    /** A generator takes nothing in, whatever its tier. */
    @Override
    public MachineConfiguration getConfiguration() {
        maxReceive = 0;
        return super.getConfiguration();
    }

    @Override public IGeneratorBuilder onGenerationStart(GenerationCallback callback) { start = callback; return this; }
    @Override public IGeneratorBuilder onGenerate(GenerationCallback callback) { generate = callback; return this; }
    @Override public IGeneratorBuilder onFuelConsume(FuelConsumeCallback callback) { fuel = callback; return this; }

    @Override
    void connect(BlockEntityType<?> type) {
        MachineEvents.register(type, new MachineEvents(start, generate, fuel, null, null, null, null));
    }

    // ==================== Settings without effect ====================

    @Override public IGeneratorBuilder setGeneratorType(GeneratorType type) { notNull(type, "type"); return noEffect("IGeneratorBuilder.setGeneratorType"); }
    @Override public IGeneratorBuilder setRequiresSky(boolean sky) { return noEffect("IGeneratorBuilder.setRequiresSky"); }
    @Override public IGeneratorBuilder setDayOnly(boolean only) { return noEffect("IGeneratorBuilder.setDayOnly"); }
    @Override public IGeneratorBuilder setNightOnly(boolean only) { return noEffect("IGeneratorBuilder.setNightOnly"); }
    @Override public IGeneratorBuilder setWeatherDependent(boolean weather) { return noEffect("IGeneratorBuilder.setWeatherDependent"); }
    @Override public IGeneratorBuilder setRequiresFuel(boolean required) { return noEffect("IGeneratorBuilder.setRequiresFuel"); }
    @Override public IGeneratorBuilder setRequiresRotor(boolean required) { return noEffect("IGeneratorBuilder.setRequiresRotor"); }
    @Override public IGeneratorBuilder addFuelSlot(int index) { notNegative(index, "slot index"); return noEffect("IGeneratorBuilder.addFuelSlot"); }
    @Override public IGeneratorBuilder setHeightEfficiency(boolean height) { return noEffect("IGeneratorBuilder.setHeightEfficiency"); }
    @Override public IGeneratorBuilder setBiomeEfficiency(boolean biome) { return noEffect("IGeneratorBuilder.setBiomeEfficiency"); }

    @Override
    public IGeneratorBuilder setBaseEfficiency(double efficiency) {
        if (efficiency <= 0 || efficiency > 100) throw new IllegalArgumentException("efficiency must be between 0 and 100");
        return noEffect("IGeneratorBuilder.setBaseEfficiency");
    }
}
