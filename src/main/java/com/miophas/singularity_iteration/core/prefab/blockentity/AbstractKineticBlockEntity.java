package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.runtime.energy.KineticOutput;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.tool.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.runtime.PerfCounters;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.energy.PlatformKineticStorage;
import com.miophas.singularity_iteration.core.runtime.machine.builder.MachineEvents;
import net.minecraft.world.item.ItemStack;

@SuppressWarnings("null")
public class AbstractKineticBlockEntity extends StatefulBlockEntity implements MenuProvider, IMioIcifCapabilities.IKineticStorage, IWrenchable {
    /**
     * 0.1.10.10 (D7): counts server-side setChanged() calls for /mio_icif perf. 0.1.11.23: the kinetic moves of this class
     * (friction / loss each tick, transfers) mark the chunk for saving and refresh a comparator signal (TickMarks.saved)
     * instead of a full setChanged.
     */
    @Override
    public void setChanged() {
        if (level != null && !level.isClientSide)
            PerfCounters.add(PerfCounters.Kind.SET_CHANGED);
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
        this.kineticStorage = new PlatformKineticStorage(capacity, maxReceive, maxExtract, maxRPM, frictionFactor);
    }
    
    public IMioIcifCapabilities.IKineticStorage getKineticStorage() {
        return this;
    }

    @Override
    public long receiveKinetic(long toReceive, boolean simulate) {
        long received = kineticStorage.receiveKinetic(toReceive, simulate);
        if (!simulate && received > 0) TickMarks.saved(this);
        return received;
    }

    @Override
    public long extractKinetic(long toExtract, boolean simulate) {
        long extracted = kineticStorage.extractKinetic(toExtract, simulate);
        if (!simulate && extracted > 0) TickMarks.saved(this);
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
        if (kineticStorage.getKineticStored() != before) TickMarks.saved(this);
    }

    /** Its shaft side. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        if (getMaxExtract() > 0) out.main("spec.mio_icif.kinetic_out", getMaxExtract(), SpecSheet.Unit.KU_PER_TICK, SpecSheet.Sense.UP_TO);
        if (getMaxReceive() > 0) out.main("spec.mio_icif.kinetic_in", getMaxReceive(), SpecSheet.Unit.KU_PER_TICK, SpecSheet.Sense.UP_TO);
        if (getMaxKineticStored() > 0) out.detail("spec.mio_icif.kinetic_buffer", getMaxKineticStored(), SpecSheet.Unit.KU);
    }

    @Override
    public void applyFrictionLoss() {
        long before = kineticStorage.getKineticStored();
        kineticStorage.applyFrictionLoss();
        if (kineticStorage.getKineticStored() != before) TickMarks.saved(this);
    }

    @Override
    public long generateKineticInternal(long amount, boolean simulate) {
        long generated = kineticStorage.generateKineticInternal(amount, simulate);
        if (!simulate && generated > 0) {
            TickMarks.saved(this);
            MachineEvents.turned(this, generated);   // 0.1.11.386
        }
        return generated;
    }

    /**
     * 0.1.11.386: a subclass with a rotor calls this when the rotor breaks; it runs the builder's {@code onRotorBreak}.
     * <p><b>ZH:</b> 带转子的子类在转子损坏时调用本方法，它会触发构建器的 {@code onRotorBreak}。
     * <p><b>JA:</b> ローターを持つサブクラスは、ローターが壊れたときに呼ぶ。ビルダーの {@code onRotorBreak} を実行する。
     */
    protected final void rotorBroke(ItemStack rotor) {
        MachineEvents.rotorBroke(this, rotor);
    }
    
    public static void tick(Level level, BlockPos pos, BlockState state, AbstractKineticBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        
        long kineticBefore = blockEntity.kineticStorage.getKineticStored();
        blockEntity.kineticStorage.applyFrictionLoss();
        long kineticAfter = blockEntity.kineticStorage.getKineticStored();
        if (kineticBefore != kineticAfter) {
            TickMarks.saved(blockEntity);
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

            IMioIcifCapabilities.IKineticStorage adjacentKinetic = KineticOutput.neighbour(this, direction);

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
                            TickMarks.saved(this);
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
    protected void state(StateIO s) {
        super.state(s);
        long kinetic = s.io("kinetic", kineticStorage.getKineticStored());
        if (s.loading()) kineticStorage.setKinetic(kinetic);
    }

    @Override
    public Component getDisplayName() {
        return MachineMenuBlock.titleOf(this, "container.mio_icif.kinetic_block");   // 0.1.11.415: the block's table first
    }
    
    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return MachineMenuBlock.menuOf(containerId, playerInventory, this);
    }
}
