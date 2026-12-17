package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage;
import net.minecraft.nbt.CompoundTag;

/**
 * 0.1.11.384: the kinetic buffer of the three kinetic generators (it was three copies). It only takes KU; the generator uses
 * them up. A saved amount is limited to the capacity: above it the space was negative and {@link #receiveKinetic} gave back a
 * negative amount, which the sender read as energy.
 */
public final class KineticReceiver implements IKineticStorage {
    private final long capacity, maxReceive;
    private final Runnable changed;
    private long stored, received;

    public KineticReceiver(long capacity, long maxReceive, Runnable changed) {
        this.capacity = capacity;
        this.maxReceive = maxReceive;
        this.changed = changed;
    }

    @Override
    public long receiveKinetic(long amount, boolean simulate) {
        long taken = Math.max(0, Math.min(amount, Math.min(capacity - stored, maxReceive)));
        if (!simulate && taken > 0) {
            stored += taken;
            received += taken;
            changed.run();
        }
        return taken;
    }

    @Override
    public long extractKinetic(long amount, boolean simulate) {
        long taken = Math.max(0, Math.min(amount, stored));
        if (!simulate && taken > 0) {
            stored -= taken;
            changed.run();
        }
        return taken;
    }

    /** KU received since the last call. */
    public long getAndResetReceivedThisTick() {
        long value = received;
        received = 0;
        return value;
    }

    @Override public long getKineticStored() { return stored; }
    @Override public long getMaxKineticStored() { return capacity; }
    @Override public boolean canReceiveKinetic() { return stored < capacity; }
    @Override public boolean canExtractKinetic() { return false; }
    @Override public long getMaxReceive() { return maxReceive; }
    @Override public long getMaxExtract() { return 0; }
    @Override public int getRPM() { return 0; }
    @Override public boolean isOverspeed() { return false; }
    @Override public long getKineticLossPerTick() { return 0; }

    public void saveToNBT(CompoundTag tag) { tag.putLong("KineticStored", stored); }
    public void loadFromNBT(CompoundTag tag) { stored = Math.clamp(tag.getLong("KineticStored"), 0, capacity); }
}
