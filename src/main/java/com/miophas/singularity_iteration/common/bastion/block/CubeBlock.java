// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 0.1.11.488 (BASTION IV): one block of a base. By itself it is a whole block; what it is for and how it looks beside others follows from where it stands, and nowhere is that kept:
 * {@link com.miophas.singularity_iteration.common.bastion.cube.Skin} and {@link com.miophas.singularity_iteration.common.bastion.cube.Finder} read it from the blocks themselves.
 */
public class CubeBlock extends Block {
    /** {@link Cell#SHELL} and so on. */
    protected final int what;

    public CubeBlock(int what, Properties properties) { super(properties); this.what = what; }

    public int cell(BlockState state) { return what; }

    /** One does not see through it, whatever stands behind it. */
    protected boolean shut(BlockState state) { return what != Cell.GLASS; }

    @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) { return shut(state) ? super.getOcclusionShape(state, level, pos) : Shapes.empty(); }
    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return !shut(state); }
    @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return shut(state) ? super.getShadeBrightness(state, level, pos) : 1; }
    @Override protected boolean skipRendering(BlockState state, BlockState beside, Direction side) { return false; }      // its model leaves out what nobody sees

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        if (!before.is(this)) Drives.changed(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        if (!next.is(this)) Drives.changed(level, pos);
    }

    /** One that looks somewhere: a lamp, a drive. */
    public static class Faced extends CubeBlock {
        public static final DirectionProperty FACING = BlockStateProperties.FACING;

        public Faced(int what, Properties properties) { super(what, properties); registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
        @Override public int cell(BlockState state) { return Cell.of(what, state.getValue(FACING).get3DDataValue()); }
        @Override protected BlockState rotate(BlockState state, Rotation turn) { return state.setValue(FACING, turn.rotate(state.getValue(FACING))); }
        @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(FACING, mirror.mirror(state.getValue(FACING))); }

        /** It goes on like the one beside it. By itself it looks out of what it was put on; in a hole in a floor or a ceiling, out of that. */
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            Direction on = c.getClickedFace();
            if (!c.isSecondaryUseActive()) for (Direction d : Direction.values()) {
                BlockState beside = c.getLevel().getBlockState(c.getClickedPos().relative(d));
                if (beside.is(this) && beside.getValue(FACING).getAxis() != d.getAxis()) return beside;
            }
            float pitch = c.getPlayer() == null ? 0 : c.getPlayer().getXRot();
            return defaultBlockState().setValue(FACING, on.getAxis().isVertical() || Math.abs(pitch) < 45 ? on : pitch < 0 ? Direction.DOWN : Direction.UP);
        }
    }
}
