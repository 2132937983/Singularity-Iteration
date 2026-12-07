package com.miophas.singularity_iteration.core.prefab.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Performs a block's custom inventory drops and cleanup while its block entity still exists. */
public interface BlockEntityRemoval {
    void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState replacement, BlockEntity entity);
}
