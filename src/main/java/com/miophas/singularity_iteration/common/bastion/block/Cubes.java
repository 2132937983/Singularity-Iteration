// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armory.ArmoryBlock;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** 0.1.11.488 (BASTION IV): the blocks of the world as the rules of a base see them ({@link Cell}). */
public final class Cubes {
    private Cubes() { }

    public static int cell(BlockGetter level, BlockPos pos, BlockState state) {
        Block b = state.getBlock();
        if (b instanceof CubeBlock c) return c.cell(state);
        if (b instanceof ArmoryBlock) return state.getValue(ArmoryBlock.HALF) == DoubleBlockHalf.LOWER ? Cell.of(Cell.CORE, state.getValue(ArmoryBlock.FACING).get3DDataValue()) : Cell.SOFT;
        if (state.isAir()) return Cell.AIR;
        return state.isSolidRender(level, pos) ? Cell.WALL : Cell.SOFT;
    }

    /** What is not loaded is not there. */
    public static Field field(Level level) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        return (x, y, z) -> level.isLoaded(p.set(x, y, z)) ? cell(level, p, level.getBlockState(p)) : Cell.AIR;
    }
}
