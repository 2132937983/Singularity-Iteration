package com.miophas.singularity_iteration.core.prefab.blockentity;

import java.util.List;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.machine.IJadeDisplayDelegate;

import com.miophas.singularity_iteration.core.prefab.blockentity.GenericEnergyBlockEntity;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

/**
 * Base block entity for a part (module) of an energy multiblock.
 *
 * <p>The part stores the position of its core and a completed flag. The validator
 * sets both in its {@code onStructureFormed} callback and clears both in its
 * {@code onStructureBroken} callback ({@link #detachFromCore}). Both values are saved
 * to NBT.
 *
 * <p>Jade shows the core block entity when a player looks at a connected part.
 */
@SuppressWarnings("null")
public abstract class MultiblockEnergyPart extends GenericEnergyBlockEntity implements IJadeDisplayDelegate {

    // Position of the core of the structure. Null while the part is not connected.
    @Nullable
    private BlockPos corePosition = null;
    private boolean structureCompleted = false;

    protected MultiblockEnergyPart(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                   long capacity, long maxReceive, long maxExtract, ICableTier cableTier) {
        super(pos, state, type, capacity, maxReceive, maxExtract, cableTier);
    }

    /** Stores the core position. The validator calls this method when the structure forms. */
    public void setCorePosition(BlockPos pos) {
        this.corePosition = pos;
    }

    /** Stores the completed flag. The validator calls this method when the structure forms. */
    public void setStructureCompleted(boolean completed) {
        this.structureCompleted = completed;
    }

    /** @return {@code true} while the part belongs to a formed structure */
    public boolean isStructureCompleted() {
        return structureCompleted;
    }

    /** @return the core position, or {@code null} while the part is not connected */
    @Nullable
    public BlockPos getCorePosition() {
        return corePosition;
    }

    /**
     * Disconnects the part from its core.
     *
     * <p>This method clears the core position and the completed flag. It does not
     * tell the core or the manager.
     */
    public void detachFromCore() {
        this.corePosition = null;
        this.structureCompleted = false;
    }

    /**
     * Gets the block entity that Jade shows for this part.
     *
     * @return the core block entity while the part is connected, the level is set and the chunk of the core is loaded,
     *         otherwise {@code null}
     */
    @Override
    @Nullable
    public BlockEntity getJadeDisplayTarget() {
        if (!structureCompleted || corePosition == null || level == null || !level.isLoaded(corePosition)) {
            return null;
        }
        return level.getBlockEntity(corePosition);
    }

    /** A part says what its core says; without a core it belongs to no complete structure. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (structureCompleted && corePosition != null && level != null && !level.isLoaded(corePosition)) return;
        BlockEntity core = getJadeDisplayTarget();
        if (core == this) return;
        if (core instanceof StatefulBlockEntity machine) out.addAll(machine.problems());
        else if (core == null) out.add(MachineProblem.of(MachineProblem.Cause.STRUCTURE));
    }

    public long getStoredEnergy() {
        return getEnergyStorageInternal().getAmount();
    }

    public long getEnergyCapacity() {
        return getEnergyStorageInternal().getCapacity();
    }

    public long receiveEnergy(long amount, boolean simulate) {
        return getEnergyStorageInternal().receive(amount, simulate);
    }

    public long extractEnergy(long amount, boolean simulate) {
        return getEnergyStorageInternal().extract(amount, simulate);
    }

    /** Removes energy for internal use by the machine. It ignores the extract limit of the storage. */
    public long consumeEnergy(long amount, boolean simulate) {
        return getEnergyStorageInternal().consumeEnergyInternal(amount, simulate);
    }

    /** Adds energy that the machine makes. It ignores the receive limit of the storage. */
    public long generateEnergyInternal(long amount, boolean simulate) {
        return getEnergyStorageInternal().generateEnergyInternal(amount, simulate);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        structureCompleted = s.io("structureCompleted", structureCompleted, StateIO.PLACE);
        corePosition = s.pos("core", corePosition, StateIO.PLACE);
        s.off(StateIO.PLACE, "structureComplete");
    }

    /** 0.1.11.448: a port works while energy goes through it. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        var passed = EnergyNetGlobal.getNodeStats(level, worldPosition);
        out.running(passed != null && passed.energyIn() + passed.energyOut() > 0);
    }
}
