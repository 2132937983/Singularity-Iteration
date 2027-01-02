// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armory.GearCall;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 0.1.11.470 (BASTION): a wall with three places for weapons and tools. It is a wall like the others: it stands in their rows and turns with them. One points at a place and clicks:
 * an empty hand gets what hangs there, a thing in the hand goes there, and when both are full they change places. The block entity is in the first part.
 */
public final class GearWallBlock extends BastionModuleBlock implements EntityBlock {
    private GearWallBlock(Kit.Kind kind, Properties properties) { super(kind, properties); }

    public static BastionModuleBlock of(Kit.Kind kind, Properties properties) { return make(kind, properties, GearWallBlock::new); }

    /** What hangs in the wall of which the block at {@code pos} is a part; null: it is no part of one. */
    @Nullable
    public static GearWallBlockEntity store(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof GearWallBlock w ? w.store(level, state, pos) : null;
    }

    @Nullable
    private GearWallBlockEntity store(Level level, BlockState state, BlockPos pos) {
        BlockPos at = cell(stand(state, pos), 0);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof GearWallBlockEntity w ? w : null;
    }

    /** The place that one points at. */
    public static int place(Stand wall, BlockHitResult hit) { return GearWall.place(hit.getLocation().y - wall.y()); }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return part(state) == 0 ? new GearWallBlockEntity(pos, state) : null; }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || part(state) != 0 || type != BastionRegistry.GEAR_WALL_ENTITY.get()) return null;
        return (l, p, s, e) -> { if (e instanceof GearWallBlockEntity w) GearWallBlockEntity.tick(w, l.getGameTime()); };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        GearWallBlockEntity store = hand == InteractionHand.MAIN_HAND && GearWallBlockEntity.takes(stack) ? store(level, state, pos) : null;
        if (store == null) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;      // a wall in the hand is to be built here
        if (player instanceof ServerPlayer p) store.use(p, place(stand(state, pos), hit), stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GearWallBlockEntity store = store(level, state, pos);
        if (store == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            int at = place(stand(state, pos), hit);
            if (p.isSecondaryUseActive()) p.displayClientMessage(GearCall.carry(p, store, at), true);      // its suit takes it along
            else store.use(p, at, ItemStack.EMPTY);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        GearWallBlockEntity store = level.isClientSide || !(placer instanceof Player) ? null : store(level, state, pos);
        if (store != null) store.claim((Player) placer);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof GearWallBlockEntity store) store.drop();      // a machine that carries all of it has taken the block entity before
        super.onRemove(state, level, pos, next, moved);
    }
}
