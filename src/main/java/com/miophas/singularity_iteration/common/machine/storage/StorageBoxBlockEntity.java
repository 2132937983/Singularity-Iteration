// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.storage;

import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.common.machine.Explain;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.runtime.machine.ChargepadHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The energy storage of a box or a charge pad; its numbers come from its {@link StorageTier}. */
public class StorageBoxBlockEntity extends AbstractEnergyStorageBlockEntity {
    private final StorageTier tier;

    public StorageBoxBlockEntity(BlockEntityType<?> type, StorageTier tier, BlockPos pos, BlockState state) {
        super(pos, state, type, tier.capacity, tier.rate(), tier.rate(), tier.voltage);
        this.tier = tier;
    }

    public StorageTier tier() { return tier; }

    /** 0.1.11.268: boxes of one tier next to each other are one bank, their charge pads included. */
    @Override
    protected boolean joinsBank() { return true; }

    @Override
    protected Object bankKind() { return tier; }

    @Override
    public int bankTierCode() { return tier.ordinal(); }

    @Override
    protected int ownPackets() { return tier.packets; }

    @Override
    public boolean peakStore() { return tier.peak; }

    /** 0.1.11.476: a flywheel turns as long as there is energy in it. E = ½Iω², so its speed is the root of its charge. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (tier == StorageTier.FLYWHEEL) out.running(out.level() > 0.005).speed(Math.sqrt(Math.max(0, out.level())));
    }

    @Override
    protected boolean usesClassicRedstoneThresholds() {
        return tier.classicRedstone && !(getBlockState().getBlock() instanceof ChargePadBlock);
    }

    /** The redstone modes that hold the output back: 5 and 6 while there is a signal, 7 while there is none. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (!shouldEmitEnergy())
            out.add(MachineProblem.of(hasRedstoneInput ? Cause.REDSTONE_STOP : Cause.REDSTONE_WAIT).about(Explain.about("output")));
    }

    /** A charge pad: the storage's own tick, then the players on it; the lamp follows whether it charges. */
    static void padTick(Level level, BlockPos pos, BlockState state, StorageBoxBlockEntity pad) {
        tick(level, pos, state, pad);
        boolean charging = ChargepadHelper.chargeNearbyPlayer(pad, pad.tier.rate());
        if (charging != state.getValue(ChargePadBlock.LIT)) level.setBlock(pos, state.setValue(ChargePadBlock.LIT, charging), 3);
    }
}
