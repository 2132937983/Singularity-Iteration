package com.miophas.singularity_iteration.core.runtime.generator;

import com.miophas.singularity_iteration.core.api.generator.IGeneratorAPI;
import com.miophas.singularity_iteration.core.api.generator.IGeneratorInfo;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IEnergyBlock;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import com.miophas.singularity_iteration.core.runtime.machine.MachineAPIImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.*;

/**
 * Implementation of the generator API.
 *
 * @deprecated A generator is now one type of machine. Use {@link MachineAPIImpl}.
 *             This class stays for backward compatibility.
 */
@SuppressWarnings("null")
@Deprecated(since = "0.1.7.14")
public class GeneratorAPIImpl implements IGeneratorAPI {

    @Override
    @Deprecated(since = "0.1.7.14")
    public <T extends BlockEntity> void registerGeneratorType(String id, BlockEntityType<T> type) {
        // Generator type registration is deprecated. A generator is now a machine type.
        // Use MachineBuilderAPI to create custom generators.
    }

    @Override
    @Deprecated(since = "0.1.7.14")
    public boolean isGenerator(Level world, BlockPos pos) {
        if (world.isClientSide) return false;
        BlockEntity be = world.getBlockEntity(pos);
        return be instanceof IGeneratorBlock;
    }

    @Override
    @Deprecated(since = "0.1.7.14")
    public IGeneratorInfo getGeneratorInfo(Level world, BlockPos pos) {
        if (world.isClientSide) return null;

        BlockEntity be = world.getBlockEntity(pos);
        if (!(be instanceof IGeneratorBlock generator)) {
            return null;
        }

        return new GeneratorInfoImpl(world, pos, generator);
    }

    @Override
    @Deprecated(since = "0.1.7.14")
    public Collection<BlockPos> getAllGenerators(Level world) {
        return MachineAPIImpl.find(world, IGeneratorBlock.class::isInstance);
    }

    @Override
    @Deprecated(since = "0.1.7.14")
    public Collection<BlockPos> getGeneratorsByType(Level world, String typeId) {
        // 0.1.11.386: the type counts (it returned every generator)
        return MachineAPIImpl.find(world, be -> be instanceof IGeneratorBlock g && g.getGeneratorTypeId().equals(typeId));
    }

    @Override
    @Deprecated(since = "0.1.7.14")
    public boolean forceStart(Level world, BlockPos pos) {
        return com.miophas.singularity_iteration.core.runtime.machine.GeneratorHelper.forceStartGenerator(world, pos);
    }

    @Override
    @Deprecated(since = "0.1.7.14")
    public boolean forceStop(Level world, BlockPos pos) {
        return com.miophas.singularity_iteration.core.runtime.machine.GeneratorHelper.forceStopGenerator(world, pos);
    }

    @Override
    @Deprecated(since = "0.1.7.14")
    public ICableTier getCableTier(Level world, BlockPos pos) {
        if (world.isClientSide) return null;

        BlockEntity be = world.getBlockEntity(pos);
        if (!(be instanceof IGeneratorBlock generator)) {
            return null;
        }

        return generator.getCableTier();
    }

    /**
     * Implementation of generator information.
     */
    private static class GeneratorInfoImpl implements IGeneratorInfo {
        private final Level world;
        private final BlockPos pos;
        private final IGeneratorBlock generator;

        public GeneratorInfoImpl(Level world, BlockPos pos, IGeneratorBlock generator) {
            this.world = world;
            this.pos = pos;
            this.generator = generator;
        }

        @Override
        public Level getWorld() {
            return world;
        }

        @Override
        public BlockPos getPos() {
            return pos;
        }

        @Override
        public String getTypeId() {
            return generator.getGeneratorTypeId();
        }

        @Override
        public long getGenerationRate() {
            return generator.getGenerationRate();
        }

        @Override
        public long getStoredEnergy() {
            if (generator instanceof IEnergyBlock energyBlock) {
                return energyBlock.getEnergyStorage().getAmount();
            }
            return 0;
        }

        @Override
        public long getMaxEnergy() {
            if (generator instanceof IEnergyBlock energyBlock) {
                return energyBlock.getEnergyStorage().getCapacity();
            }
            return 0;
        }

        @Override
        public ICableTier getCableTier() {
            return generator.getCableTier();
        }

        @Override
        public boolean isActive() {
            return generator.isGenerating();
        }

        @Override
        public long getOutputRate() {
            return generator.getGenerationRate();
        }

        @Override
        public double getEfficiency() {
            int maxBurn = generator.getMaxBurnTime();
            if (maxBurn <= 0) return 100.0;
            if (generator.getBurnTime() <= 0) return 0.0;
            return Math.min(100.0, (double) generator.getBurnTime() / maxBurn * 100.0);
        }

        @Override
        public long getRuntimeTicks() {
            return generator.getBurnTime();
        }

        @Override
        public long getTotalGenerated() {
            return generator.getTotalGenerated();
        }
    }
}
