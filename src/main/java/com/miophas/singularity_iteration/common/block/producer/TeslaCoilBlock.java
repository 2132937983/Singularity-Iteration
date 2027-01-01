// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.block.producer;

import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 0.1.11.461: the Tesla coil stands in the open: a foot, the windings, a ring on top. For levers, redstone and mobs it stays the whole
 * block that it was, so nothing that was built on or round one comes off.
 */
public class TeslaCoilBlock extends StandardMachineBlock {
    private static final VoxelShape SHAPE = Shapes.or(
        Block.box(0, 0, 0, 16, 3.6, 16),
        Block.box(0.4, 3.6, 0.4, 15.6, 5.3, 15.6),
        Block.box(5, 5.3, 5, 11, 12.4, 11),
        Block.box(1.4, 12.3, 1.4, 14.6, 15.7, 14.6));

    public TeslaCoilBlock(MachineDefinition<?> definition, Properties properties) {
        super(definition, properties.noOcclusion().isRedstoneConductor((state, level, pos) -> true));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.block(); }
    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }
}
