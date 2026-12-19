package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.machine.builder.IHeatMachineBuilder;
import net.minecraft.world.level.block.entity.BlockEntityType;

@SuppressWarnings("deprecation")
final class HeatMachineBuilder extends MachineBuilderBase<IHeatMachineBuilder> implements IHeatMachineBuilder {
    private long operating = 100, max = 1000;
    private HeatCallback heat;
    private OverheatCallback overheat;

    HeatMachineBuilder(MachineBuilderAPIImpl api) {
        super(api, "heat_machine");
        inputs = outputs = 1;
    }

    @Override public IHeatMachineBuilder onHeatGenerate(HeatCallback callback) { heat = callback; return this; }
    @Override public IHeatMachineBuilder onOverheat(OverheatCallback callback) { overheat = callback; return this; }

    @Override
    void validate() {
        if (max <= operating) throw new IllegalStateException("maxTemperature must be greater than operatingTemperature");
    }

    @Override
    void connect(BlockEntityType<?> type) {
        MachineEvents.register(type, new MachineEvents(null, null, null, heat, overheat, null, null));
    }

    // ==================== Settings without effect ====================

    @Override public IHeatMachineBuilder setHeatCapacity(long capacity) { positive(capacity, "heatCapacity"); return noEffect("IHeatMachineBuilder.setHeatCapacity"); }
    @Override public IHeatMachineBuilder setOperatingTemperature(long degrees) { operating = positive(degrees, "operatingTemperature"); return noEffect("IHeatMachineBuilder.setOperatingTemperature"); }
    @Override public IHeatMachineBuilder setMaxTemperature(long degrees) { max = positive(degrees, "maxTemperature"); return noEffect("IHeatMachineBuilder.setMaxTemperature"); }
    @Override public IHeatMachineBuilder setHeatOutput(long rate) { positive(rate, "heatOutput"); return noEffect("IHeatMachineBuilder.setHeatOutput"); }
    @Override public IHeatMachineBuilder setHeatTransferRate(long rate) { positive(rate, "transferRate"); return noEffect("IHeatMachineBuilder.setHeatTransferRate"); }
    @Override public IHeatMachineBuilder setHeatInputRate(long rate) { positive(rate, "inputRate"); return noEffect("IHeatMachineBuilder.setHeatInputRate"); }
    @Override public IHeatMachineBuilder setRequiresFuel(boolean required) { return noEffect("IHeatMachineBuilder.setRequiresFuel"); }
    @Override public IHeatMachineBuilder setRequiresCooling(boolean required) { return noEffect("IHeatMachineBuilder.setRequiresCooling"); }
    @Override public IHeatMachineBuilder setCoolantType(String fluidId) { notEmpty(fluidId, "fluidId"); return noEffect("IHeatMachineBuilder.setCoolantType"); }
    @Override public IHeatMachineBuilder addFuelSlot(int index) { notNegative(index, "slot index"); return noEffect("IHeatMachineBuilder.addFuelSlot"); }
}
