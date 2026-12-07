package com.miophas.singularity_iteration.common.armory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * 0.1.11.306 (AR2 b): a hangar post. The top of a stack of posts shows the capital that the beams rest on ({@link #TOP}); a
 * post with another post on it shows the plain shaft.
 */
public class ArmoryHangarPostBlock extends ArmoryHangarPartBlock {
    public static final BooleanProperty TOP = BooleanProperty.create("top");

    public ArmoryHangarPostBlock(Properties properties) {
        super(properties, true);
        registerDefaultState(stateDefinition.any().setValue(TOP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TOP);
    }

    /** The state a post at {@code pos} should have. */
    public BlockState shaped(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(TOP, !level.getBlockState(pos.above()).is(this));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return shaped(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return direction == Direction.UP ? state.setValue(TOP, !neighbour.is(this)) : state;
    }
}
