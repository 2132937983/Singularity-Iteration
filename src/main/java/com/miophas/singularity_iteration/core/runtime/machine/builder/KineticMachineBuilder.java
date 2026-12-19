package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.machine.builder.IKineticMachineBuilder;
import net.minecraft.world.level.block.entity.BlockEntityType;

@SuppressWarnings("deprecation")
final class KineticMachineBuilder extends MachineBuilderBase<IKineticMachineBuilder> implements IKineticMachineBuilder {
    private KineticCallback kinetic;
    private RotorBreakCallback rotorBreak;

    KineticMachineBuilder(MachineBuilderAPIImpl api) { super(api, "kinetic_machine"); }

    @Override public IKineticMachineBuilder onKineticGenerate(KineticCallback callback) { kinetic = callback; return this; }
    @Override public IKineticMachineBuilder onRotorBreak(RotorBreakCallback callback) { rotorBreak = callback; return this; }

    @Override
    void connect(BlockEntityType<?> type) {
        MachineEvents.register(type, new MachineEvents(null, null, null, null, null, kinetic, rotorBreak));
    }

    // ==================== Settings without effect ====================

    @Override public IKineticMachineBuilder setKineticCapacity(long capacity) { positive(capacity, "kineticCapacity"); return noEffect("IKineticMachineBuilder.setKineticCapacity"); }
    @Override public IKineticMachineBuilder setKineticOutput(long rate) { positive(rate, "kineticOutput"); return noEffect("IKineticMachineBuilder.setKineticOutput"); }
    @Override public IKineticMachineBuilder setKineticTransferRate(long rate) { positive(rate, "transferRate"); return noEffect("IKineticMachineBuilder.setKineticTransferRate"); }
    @Override public IKineticMachineBuilder setKineticInputRate(long rate) { positive(rate, "inputRate"); return noEffect("IKineticMachineBuilder.setKineticInputRate"); }
    @Override public IKineticMachineBuilder setRequiresRotor(boolean required) { return noEffect("IKineticMachineBuilder.setRequiresRotor"); }
    @Override public IKineticMachineBuilder setRotorType(RotorType type) { notNull(type, "rotorType"); return noEffect("IKineticMachineBuilder.setRotorType"); }
    @Override public IKineticMachineBuilder setRotorWearRate(int rate) { notNegative(rate, "wearRate"); return noEffect("IKineticMachineBuilder.setRotorWearRate"); }
    @Override public IKineticMachineBuilder addRotorSlot(int index) { notNegative(index, "slot index"); return noEffect("IKineticMachineBuilder.addRotorSlot"); }
}
