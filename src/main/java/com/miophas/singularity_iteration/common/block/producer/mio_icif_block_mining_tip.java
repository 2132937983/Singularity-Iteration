// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.block.producer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The lowest block of a miner's pipes. 0.1.11.254: the end of the pipe with a bit under it (the miner draws the bit, which
 * turns and looks like its drill); it was a full cube.
 */
@SuppressWarnings("null")
public class mio_icif_block_mining_tip extends Block {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(6, 12, 6, 10, 16, 10), Block.box(3, 0, 3, 13, 12, 13));

    public mio_icif_block_mining_tip(Properties properties) { super(properties); }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
}
