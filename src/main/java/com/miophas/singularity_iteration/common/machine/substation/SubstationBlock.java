// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.substation;

import com.miophas.singularity_iteration.common.block.ConnectedFaces;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.477: a cabinet of a substation. Its front takes one line; cabinets side by side share their bus. */
public class SubstationBlock extends mio_icif_entity_block {
    public static final DirectionProperty FRONT = DirectionalBlock.FACING;
    public static final MapCodec<SubstationBlock> CODEC = simpleCodec(SubstationBlock::new);

    public SubstationBlock(Properties properties) {
        super(properties);
        registerDefaultState(ConnectedFaces.none(stateDefinition.any().setValue(FRONT, Direction.NORTH)));
    }

    /** Whether two blocks beside each other ({@code b} lies {@code side} of {@code a}) are cabinets of one station: not through a front. */
    public static boolean joins(BlockState a, Direction side, BlockState b) {
        return a.getBlock() instanceof SubstationBlock && b.getBlock() instanceof SubstationBlock
            && a.getValue(FRONT) != side && b.getValue(FRONT) != side.getOpposite();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        ConnectedFaces.add(builder);
        builder.add(FRONT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return ConnectedFaces.of(defaultBlockState().setValue(FRONT, context.getNearestLookingDirection().getOpposite()), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return ConnectedFaces.update(super.updateShape(state, direction, neighborState, level, pos, neighborPos), direction, neighborState);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SubstationBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, mio_icif_block_entities.SUBSTATION.get(), (l, pos, s, cabinet) -> cabinet.tick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SubstationBlockEntity cabinet) player.openMenu(cabinet);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
