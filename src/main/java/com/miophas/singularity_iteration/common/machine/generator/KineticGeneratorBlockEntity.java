// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.generator;

import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.core.runtime.energy.KineticOutput;
import com.miophas.singularity_iteration.common.energy.ShaftMachine;
import com.miophas.singularity_iteration.common.menu.generator.KineticGeneratorMenu;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.energy.grid.*;
import com.miophas.singularity_iteration.core.runtime.energy.grid.*;
import com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage;
import com.miophas.singularity_iteration.common.energy.KineticReceiver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.api.advancement.MioAchievements;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;

@SuppressWarnings("null")
public class KineticGeneratorBlockEntity extends AbstractGeneratorBlockEntity implements ShaftMachine {

    private final KineticGenerator model;
    private final KineticReceiver kineticStorage;

    private double lastProduction;
    private int lastKuInputRate;
    /** Whether wind or water turns it, for its voltage and its turn on the grid; not saved, each tick looks. */
    private boolean natural = true;

    public KineticGeneratorBlockEntity(KineticGenerator model, BlockPos pos, BlockState state) {
        super(pos, state, model.type.get(), SlotLayout.builder().extra(2).build(), 0, model.capacity, 0, model.maxExtract, model.voltage);
        this.model = model;
        this.kineticStorage = new KineticReceiver(model.maxKu * 10, model.maxKu, () -> TickMarks.saved(this));
    }

    public KineticGenerator model() { return model; }

    /** 0.1.11.475: behind wind or water it runs for nothing; behind steam, a Stirling engine or a motor somebody pays for each turn. */
    @Override public DispatchClass dispatchClass() { return natural ? DispatchClass.MUST_RUN : DispatchClass.DISPATCHABLE; }

    public static void tick(Level level, BlockPos pos, BlockState state, KineticGeneratorBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        AbstractEnergyBlockEntity.tick(level, pos, state, blockEntity);

        blockEntity.lastProduction = 0;
        blockEntity.lastKuInputRate = (int) blockEntity.kineticStorage.getAndResetReceivedThisTick();

        var front = level.getBlockEntity(pos.relative(state.getValue(BlockStateProperties.FACING)));
        if (front != null) blockEntity.natural = natural(front);   // with nothing in front it stays, for the KU left in the buffer

        blockEntity.pullKineticFromFront();

        long euBefore = blockEntity.getEnergyStorage().getAmount();
        blockEntity.convertKineticToEnergy();
        long euAfter = blockEntity.getEnergyStorage().getAmount();
        blockEntity.lastProduction = euAfter - euBefore;
        // 0.1.11.79: EU made from kinetic energy: "Full of Kinetics" for players nearby (checked once a second)
        if (blockEntity.lastProduction > 0 && level.getGameTime() % 20 == 0) MioAchievements.at(level, pos, "kinetic_running", "running");

        blockEntity.chargeItems();

        boolean shouldBeActive = blockEntity.isBurning();
        boolean isActive = state.getValue(StandardMachineBlock.ACTIVE);
        if (shouldBeActive != isActive) {
            level.setBlock(pos, state.setValue(StandardMachineBlock.ACTIVE, shouldBeActive), 3);
        }

        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        TickMarks.saved(blockEntity);
    }

    /** Whether wind or water turns this kinetic source. */
    public static boolean natural(@Nullable BlockEntity source) {
        return source instanceof mio_icif_Wind_Kinetic_Generator || source instanceof mio_icif_Water_Kinetic_Generator;
    }

    private void pullKineticFromFront() {
        long space = kineticStorage.getMaxKineticStored() - kineticStorage.getKineticStored();
        if (space <= 0) return;

        Direction facing = getBlockState().getValue(
            BlockStateProperties.FACING);

        IMioIcifCapabilities.IKineticStorage source = KineticOutput.neighbour(this, facing);

        if (source == null || !source.canExtractKinetic()) return;

        long toPull = Math.min(space, kineticStorage.getMaxReceive());
        if (toPull <= 0) return;

        long extracted = source.extractKinetic(toPull, true);
        if (extracted <= 0) return;

        long received = kineticStorage.receiveKinetic(extracted, false);
        if (received > 0) {
            source.extractKinetic(received, false);
        }
    }

    private void convertKineticToEnergy() {
        long kineticStored = kineticStorage.getKineticStored();
        if (kineticStored <= 0) {
            return;
        }

        long energySpace = model.capacity - getEnergyStorage().getAmount();
        if (energySpace <= 0) {
            return;
        }

        long maxEuFromKinetic = (long) (kineticStored * model.euPerKu);
        // 0.1.11.455: the room for what comes in after the multiplier (it burnt KU for EU that did not fit)
        double scale = GeneratorOutput.multiplier(this);
        if (scale <= 0) return;
        long euToGenerate = Math.min(maxEuFromKinetic, scale == 1 ? energySpace : (long) Math.floor(energySpace / scale));

        if (euToGenerate > 0) {
            long kuToConsume = (long) Math.ceil(euToGenerate / model.euPerKu);
            kuToConsume = Math.min(kuToConsume, kineticStored);
            kineticStorage.extractKinetic(kuToConsume, false);

            apiGenerateEnergy(scaleOutput(euToGenerate), false);   // 0.1.8.4 output multiplier: EU per KU
        }
    }

    public IKineticStorage getKineticStorage() {
        return kineticStorage;
    }

    public IKineticStorage getKineticStorageCapability(@Nullable Direction side) {
        if (side == null) {
            return null;
        }
        Direction facing = getBlockState().getValue(
            BlockStateProperties.FACING);
        if (side == facing) {
            return kineticStorage;
        }
        return null;
    }

    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        return 0;
    }

    @Override
    public boolean isBurning() {
        return kineticStorage.getKineticStored() > 0 || getEnergyStorage().getAmount() > 0;
    }

    public double getLastProduction() {
        return lastProduction;
    }

    /** 0.1.11.17: KU received in the last tick (the mimic screen). */
    public int getLastKuInput() { return lastKuInputRate; }

    /** 0.1.11.412: with the output multiplier, as the generator really gives. */
    public double getEuPerKu() {
        return model.euPerKu * GeneratorOutput.multiplier(this);
    }

    /**
     * 实际发电量（每 tick 注入 EU 缓冲的量），与其它发电机一致。
     * 不要用 min(缓冲, 档位功率)：下游把缓冲抽空时那会显示 0，看起来像没在发电。
     */
    @Override
    public long getPowerOutput() {
        return (long) lastProduction;
    }

    @Override
    public int getSourceTier() {
        return model.sourceTier(lastKuInputRate, natural);
    }

    /** 0.1.11.455: what it makes above one packet goes out in more packets of the same voltage. */
    @Override
    public int getPacketCount() {
        return KineticGenerator.packets(lastKuInputRate * getEuPerKu(), getSourceTier());
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(model.name);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new KineticGeneratorMenu<>(model.menu.get(), containerId, playerInventory, this);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.beside(kineticStorage::saveToNBT, kineticStorage::loadFromNBT, StateIO.SYNC);
    }

    /** The output follows the KU. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", model.maxKu * model.euPerKu * outputScale(), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.main("spec.mio_icif.kinetic_in", model.maxKu, SpecSheet.Unit.KU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.words("spec.mio_icif.conversion", Component.translatable("spec.mio_icif.conversion.value", "1 KU", Quantity.exact(model.euPerKu * outputScale(), 2) + " EU"), true);
        out.detail("spec.mio_icif.kinetic_buffer", kineticStorage.getMaxKineticStored(), SpecSheet.Unit.KU);
    }

    /** 0.1.11.446: no kinetic energy from the front. */
    @Override
    protected void explainSource(List<MachineProblem> out) {
        if (lastProduction <= 0 && lastKuInputRate == 0 && kineticStorage.getKineticStored() == 0) {
            boolean source = KineticOutput.neighbour(this, getBlockState().getValue(BlockStateProperties.FACING)) != null;
            out.add(MachineProblem.of(Cause.NO_KINETIC).about(Explain.about(source ? "kinetic_source_idle" : "no_kinetic_source")));
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load((double) getLastKuInput() / model().maxKu);
    }
}
