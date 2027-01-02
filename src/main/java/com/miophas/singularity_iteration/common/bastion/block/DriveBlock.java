// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Field;
import com.miophas.singularity_iteration.common.bastion.cube.Finder;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 0.1.11.488 (BASTION IV): a drive. What it looks at opens: {@link Finder} has the rules, {@link DriveBlockEntity} does it. Put down, it looks by itself for what it could open. */
public final class DriveBlock extends CubeBlock.Faced implements EntityBlock {
    public DriveBlock(Properties properties) { super(Cell.DRIVE, properties); }

    /** What a drive here would open, looking to this side. */
    public static Finder ahead(Field f, BlockPos at, Direction to) {
        int c = Cell.of(Cell.DRIVE, to.get3DDataValue());
        return Finder.of((x, y, z) -> x == at.getX() && y == at.getY() && z == at.getZ() ? c : f.at(x, y, z), at.getX(), at.getY(), at.getZ());
    }

    /** To the largest thing that it can open from here; the block that was pointed at comes first. With the sneak key only that one counts. */
    public static Direction looks(Field f, BlockPos at, Direction pointed, boolean only) {
        Direction best = pointed;
        int most = ahead(f, at, pointed).opening() == null ? 0 : Integer.MAX_VALUE;
        if (!only) for (Direction d : Direction.values()) {
            var o = d == pointed ? null : ahead(f, at, d).opening();
            if (o != null && o.wide() * o.high() > most) { most = o.wide() * o.high(); best = d; }
        }
        return best;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, looks(Cubes.field(c.getLevel()), c.getClickedPos(), c.replacingClickedOnBlock() ? c.getNearestLookingDirection() : c.getClickedFace().getOpposite(), c.isSecondaryUseActive()));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DriveBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != BastionRegistry.DRIVE_ENTITY.get()) return null;
        return (l, p, s, e) -> { if (e instanceof DriveBlockEntity d) d.tick(l.getGameTime()); };
    }

    /** Whoever holds something to build with builds on. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof BlockItem ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof DriveBlockEntity d) d.use(p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DriveBlockEntity d) d.signals();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player p && level.getBlockEntity(pos) instanceof DriveBlockEntity d) d.claim(p);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof DriveBlockEntity d) d.lets();
        super.onRemove(state, level, pos, next, moved);
    }
}
