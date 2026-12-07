package com.miophas.singularity_iteration.common.block.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_core_entity;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_manager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

@SuppressWarnings("null")
public abstract class mio_icif_Block_Fabricator_Multiblock_Base extends mio_icif_entity_block {

    protected mio_icif_Block_Fabricator_Multiblock_Base(Properties properties) {
        super(properties);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            mio_icif_multiblock_manager.notifyBlockChanged(level, pos);
        }
    }

    @Override
    public void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState newState, net.minecraft.world.level.block.entity.BlockEntity removedEntity) {
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            BlockEntity be = removedEntity;
            if (be instanceof MultiblockEnergyPart part) {
                BlockPos corePos = part.getCorePosition();
                if (corePos != null) {
                    BlockEntity coreBe = level.getBlockEntity(corePos);
                    if (coreBe instanceof mio_icif_large_fabricator_core_entity core) {
                        core.onMultiblockBroken();
                        detachAllPartsFromCore(level, corePos);
                    }
                }
                part.detachFromCore();
            } else if (be instanceof mio_icif_large_fabricator_core_entity core) {
                core.onMultiblockBroken();
                detachAllPartsFromCore(level, pos);
            }
            mio_icif_multiblock_manager.notifyBlockChanged(level, pos);
        }
        super.beforeBlockEntityRemoval(state, level, pos, newState, removedEntity);
    }

    private static void detachAllPartsFromCore(Level level, BlockPos corePos) {
        for (Direction direction : Direction.values()) {
            BlockPos partPos = corePos.relative(direction);
            BlockEntity partBe = level.getBlockEntity(partPos);
            if (partBe instanceof MultiblockEnergyPart part) {
                part.detachFromCore();
            }
        }
    }
}