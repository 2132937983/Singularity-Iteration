// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.logistics;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.core.prefab.blockentity.BlockEntityRemoval;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Ejector Pipe block (0.1.8.0). FACING is the nozzle; it points away from the block it was placed on. */
@SuppressWarnings("null")
public class EjectorPipeBlock extends BaseEntityBlock implements BlockEntityRemoval {
    public static final MapCodec<EjectorPipeBlock> CODEC = simpleCodec(EjectorPipeBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    private static final VoxelShape[] SHAPES = new VoxelShape[6];
    static {
        for (Direction d : Direction.values()) {
            // body along the axis, wider nozzle at the front
            VoxelShape body = switch (d.getAxis()) {
                case X -> Block.box(0, 5, 5, 16, 11, 11);
                case Y -> Block.box(5, 0, 5, 11, 16, 11);
                default -> Block.box(5, 5, 0, 11, 11, 16);
            };
            VoxelShape nozzle = switch (d) {
                case NORTH -> Block.box(4, 4, 0, 12, 12, 4);
                case SOUTH -> Block.box(4, 4, 12, 12, 12, 16);
                case WEST -> Block.box(0, 4, 4, 4, 12, 12);
                case EAST -> Block.box(12, 4, 4, 16, 12, 12);
                case UP -> Block.box(4, 12, 4, 12, 16, 12);
                default -> Block.box(4, 0, 4, 12, 4, 12);
            };
            SHAPES[d.ordinal()] = Shapes.or(body, nozzle);
        }
    }

    public EjectorPipeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).ordinal()];
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new EjectorPipeBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, LogisticsRegistry.EJECTOR_ENTITY.get(), EjectorPipeBlockEntity::serverTick);
    }

    @Override
    public void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState newState, BlockEntity entity) {
        if (!state.is(newState.getBlock()) && entity instanceof EjectorPipeBlockEntity be) be.dropContents(level);
    }
}
