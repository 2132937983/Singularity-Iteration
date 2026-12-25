package com.miophas.singularity_iteration.common.blockentity.pipe;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.EnergyPortPolicy;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponent;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Extracts one item per cycle without power, with optional EU-powered batches. */
public class mio_icif_pipe_item_extract extends mio_icif_pipe_item implements EnergyComponentHost {
    public static final int BASE_TRANSFER_RATE = 1;
    public static final int BASE_TRANSFER_COOLDOWN = 20;
    public static final long EU_PER_ITEM = 2;
    public static final long ENERGY_CAPACITY = 128;
    public static final long MAX_RECEIVE = 128;

    private final EnergyComponent energy = new EnergyComponent(this, ENERGY_CAPACITY, MAX_RECEIVE, 0,
            CableTier.MV, EnergyPortPolicy::consumer);
    private int currentTransferRate = BASE_TRANSFER_RATE;

    public mio_icif_pipe_item_extract(BlockPos pos, BlockState state) {
        this(mio_icif_block_entities.PIPE_ITEM_INPUT_ENTITY_TYPE.get(), pos, state);
    }

    public mio_icif_pipe_item_extract(@Nullable BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type != null ? type : mio_icif_block_entities.PIPE_ITEM_INPUT_ENTITY_TYPE.get(), pos, state, PipeMode.INPUT);
    }

    @Override public EnergyComponent energyComponent() { return energy; }
    @Override public void setLevel(Level level) { super.setLevel(level); energy.setLevel(level); }
    @Override public void onLoad() { super.onLoad(); energy.onLoad(); }
    @Override public void setRemoved() { energy.setRemoved(); super.setRemoved(); }
    @Override public void clearRemoved() { super.clearRemoved(); energy.clearRemoved(); }
    @Override public void onChunkUnloaded() { energy.onChunkUnloaded(); super.onChunkUnloaded(); }

    public int getCurrentTransferRate() { return currentTransferRate; }

    @Override
    protected int extractionLimit() {
        currentTransferRate = (int) Math.min(MAX_TRANSFER_RATE, BASE_TRANSFER_RATE + energy.stored() / EU_PER_ITEM);
        return currentTransferRate;
    }

    @Override
    protected int extractionCooldown() {
        return currentTransferRate > BASE_TRANSFER_RATE ? TRANSFER_COOLDOWN : BASE_TRANSFER_COOLDOWN;
    }

    @Override
    protected void extracted(int count) {
        energy.consume(Math.max(0, count - BASE_TRANSFER_RATE) * EU_PER_ITEM, false);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        currentTransferRate = s.io("current_transfer_rate", currentTransferRate);
        if (s.loading()) currentTransferRate = Math.clamp(currentTransferRate, BASE_TRANSFER_RATE, MAX_TRANSFER_RATE);
        s.beside(energy::save, t -> energy.load(energyOf(t, ENERGY_CAPACITY)));
        s.off(StateIO.PLACE, "scex_fe_uncertain_output");
    }

    /** With energy it moves as much as the item pipe carries. */
    @Override
    protected void specs(SpecSheet out) {
        out.voltage("spec.mio_icif.voltage_in", energy.tier());
        super.specs(out);
        out.main("spec.mio_icif.energy_per_item", EU_PER_ITEM, SpecSheet.Unit.EU);
        out.words("spec.mio_icif.transfer_idle", items(BASE_TRANSFER_RATE, BASE_TRANSFER_COOLDOWN), false);
        out.detail("spec.mio_icif.input", MAX_RECEIVE, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.storage", energy.capacity(), SpecSheet.Unit.EU);
    }
}
