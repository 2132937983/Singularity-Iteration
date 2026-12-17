package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.tool.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class AbstractKineticBlockEntity extends BlockEntity implements MenuProvider, IMioIcifCapabilities.IKineticStorage, IWrenchable {
    /**
     * 0.1.10.10 (D7): counts server-side setChanged() calls for /mio_icif perf. 0.1.11.23: the kinetic moves of this class
     * (friction / loss each tick, transfers) mark the chunk for saving and refresh a comparator signal (TickMarks.saved)
     * instead of a full setChanged.
     */
    @Override
    public void setChanged() {
        if (level != null && !level.isClientSide)
            com.miophas.singularity_iteration.core.runtime.PerfCounters.add(com.miophas.singularity_iteration.core.runtime.PerfCounters.Kind.SET_CHANGED);
        super.setChanged();
    }

    
    protected final IMioIcifCapabilities.IKineticStorage kineticStorage;
    
    public AbstractKineticBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        this(type, pos, state, 10000, 100, 100, 10000, 0.005f);
    }
    
    public AbstractKineticBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
                                   int capacity, int maxReceive, int maxExtract,
                                   int maxRPM, float frictionFactor) {
        super(type, pos, state);
        this.kineticStorage = new com.miophas.singularity_iteration.core.runtime.energy.PlatformKineticStorage(capacity, maxReceive, maxExtract, maxRPM, frictionFactor);
    }
    
    public IMioIcifCapabilities.IKineticStorage getKineticStorage() {
        return this;
    }

    @Override
    public long receiveKinetic(long toReceive, boolean simulate) {
        long received = kineticStorage.receiveKinetic(toReceive, simulate);
        if (!simulate && received > 0) com.miophas.singularity_iteration.core.runtime.TickMarks.saved(this);
        return received;
    }

    @Override
    public long extractKinetic(long toExtract, boolean simulate) {
        long extracted = kineticStorage.extractKinetic(toExtract, simulate);
        if (!simulate && extracted > 0) com.miophas.singularity_iteration.core.runtime.TickMarks.saved(this);
        return extracted;
    }

    @Override
    public long getKineticStored() {
        return kineticStorage.getKineticStored();
    }

    @Override
    public long getMaxKineticStored() {
        return kineticStorage.getMaxKineticStored();
    }

    @Override
    public boolean canExtractKinetic() {
        return kineticStorage.canExtractKinetic();
    }

    @Override
    public boolean canReceiveKinetic() {
        return kineticStorage.canReceiveKinetic();
    }

    @Override
    public int getRPM() {
        return kineticStorage.getRPM();
    }

    @Override
    public boolean isOverspeed() {
        return kineticStorage.isOverspeed();
    }

    @Override
    public long getKineticLossPerTick() {
        return kineticStorage.getKineticLossPerTick();
    }

    @Override
    public long getMaxReceive() {
        return kineticStorage.getMaxReceive();
    }

    @Override
    public long getMaxExtract() {
        return kineticStorage.getMaxExtract();
    }

    @Override
    public void setKinetic(long kinetic) {
        long before = kineticStorage.getKineticStored();
        kineticStorage.setKinetic(kinetic);
        if (kineticStorage.getKineticStored() != before) com.miophas.singularity_iteration.core.runtime.TickMarks.saved(this);
    }

    @Override
    public void applyFrictionLoss() {
        long before = kineticStorage.getKineticStored();
        kineticStorage.applyFrictionLoss();
        if (kineticStorage.getKineticStored() != before) com.miophas.singularity_iteration.core.runtime.TickMarks.saved(this);
    }

    @Override
    public long generateKineticInternal(long amount, boolean simulate) {
        long generated = kineticStorage.generateKineticInternal(amount, simulate);
        if (!simulate && generated > 0) {
            com.miophas.singularity_iteration.core.runtime.TickMarks.saved(this);
            com.miophas.singularity_iteration.core.runtime.machine.builder.MachineEvents.turned(this, generated);   // 0.1.11.386
        }
        return generated;
    }

    /**
     * 0.1.11.386: a subclass with a rotor calls this when the rotor breaks; it runs the builder's {@code onRotorBreak}.
     * <p><b>ZH:</b> 带转子的子类在转子损坏时调用本方法，它会触发构建器的 {@code onRotorBreak}。
     * <p><b>JA:</b> ローターを持つサブクラスは、ローターが壊れたときに呼ぶ。ビルダーの {@code onRotorBreak} を実行する。
     */
    protected final void rotorBroke(net.minecraft.world.item.ItemStack rotor) {
        com.miophas.singularity_iteration.core.runtime.machine.builder.MachineEvents.rotorBroke(this, rotor);
    }
    
    public static void tick(Level level, BlockPos pos, BlockState state, AbstractKineticBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        
        long kineticBefore = blockEntity.kineticStorage.getKineticStored();
        blockEntity.kineticStorage.applyFrictionLoss();
        long kineticAfter = blockEntity.kineticStorage.getKineticStored();
        if (kineticBefore != kineticAfter) {
            com.miophas.singularity_iteration.core.runtime.TickMarks.saved(blockEntity);
        }
        
        blockEntity.distributeKinetic();
    }
    
    protected void distributeKinetic() {
        if (level == null || level.isClientSide || isRemoved() || kineticStorage.getKineticStored() <= 0) {
            return;
        }

        int myRPM = kineticStorage.getRPM();

        for (Direction direction : Direction.values()) {
            BlockPos adjacentPos = worldPosition.relative(direction);
            if (!level.isLoaded(adjacentPos)) continue;

            IMioIcifCapabilities.IKineticStorage adjacentKinetic = com.miophas.singularity_iteration.core.runtime.NeighbourCaps.get(this, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, direction);

            if (adjacentKinetic == null) {
                adjacentKinetic = MioIcifAPI.instance().getCapabilities().adaptKineticStorage(
                    level.getBlockEntity(adjacentPos));
            }

            if (adjacentKinetic != null && adjacentKinetic.canReceiveKinetic()) {
                int adjacentRPM = adjacentKinetic.getRPM();

                if (myRPM > adjacentRPM) {
                    long rpmDiff = (long) myRPM - adjacentRPM;

                    long maxTransfer = Math.min(kineticStorage.getMaxExtract(),
                                               adjacentKinetic.getMaxKineticStored() - adjacentKinetic.getKineticStored());
                    long kineticToTransfer = Math.min(maxTransfer, rpmDiff / 10);

                    if (kineticToTransfer > 0) {
                        long extracted = kineticStorage.extractKinetic(kineticToTransfer, false);
                        if (extracted > 0) {
                            long received = adjacentKinetic.receiveKinetic(extracted, false);
                            if (received < extracted) {
                                // Returning our reserved units must bypass the external input limit.
                                kineticStorage.generateKineticInternal(extracted - Math.max(0, received), false);
                            }
                            if (received > 0) {
                                var target = level.getBlockEntity(adjacentPos);
                                if (target != null) target.setChanged();
                            }
                            com.miophas.singularity_iteration.core.runtime.TickMarks.saved(this);
                        }
                    }
                }
            }
        }

    }
    
    @Nullable
    public IMioIcifCapabilities.IKineticStorage getKineticStorageCapability(@Nullable Direction side) {
        return this;
    }
    
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("kinetic", kineticStorage.getKineticStored());
    }
    
    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("kinetic", net.minecraft.nbt.Tag.TAG_INT)) {
            kineticStorage.setKinetic(tag.getInt("kinetic"));
        } else if (tag.contains("kinetic", net.minecraft.nbt.Tag.TAG_LONG)) {
            kineticStorage.setKinetic(tag.getLong("kinetic"));
        }
    }
    
    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.kinetic_block");
    }
    
    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return null;
    }
}
