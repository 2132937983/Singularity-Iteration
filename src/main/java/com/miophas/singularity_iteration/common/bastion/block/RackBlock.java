// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armory.GearCall;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Rack;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 0.1.11.488 (BASTION IV): a rack: one block of a wall, and a place behind it for one weapon, tool or instrument. Blocks in a row share their length ({@link Rack}), so a long thing needs
 * neighbours that hold nothing, or something short. What lies in a block belongs to that block: taken down, it drops that one thing.
 */
public final class RackBlock extends CubeBlock implements EntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public RackBlock(Properties properties) { super(Cell.RACK, properties); registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public int cell(BlockState state) { return Cell.of(Cell.RACK, state.getValue(FACING).get3DDataValue()); }
    @Override protected BlockState rotate(BlockState state, Rotation turn) { return state.setValue(FACING, turn.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.setValue(FACING, mirror.mirror(state.getValue(FACING))); }

    /** Like the one above, below or beside it; otherwise it looks at its builder. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        if (!c.isSecondaryUseActive()) for (Direction d : Direction.values()) {
            BlockState beside = c.getLevel().getBlockState(c.getClickedPos().relative(d));
            if (beside.is(this) && beside.getValue(FACING).getAxis() != d.getAxis()) return beside;
        }
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Nullable
    public static GearWallBlockEntity store(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof RackBlock && level.getBlockEntity(pos) instanceof GearWallBlockEntity w ? w : null;
    }

    /** The racks that share their length with this one, from the left end, as who looks at them sees it. */
    public static List<GearWallBlockEntity> row(Level level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof RackBlock)) return List.of();      // it was taken away a moment ago
        int[] r = Rack.row(Cubes.field(level), pos.getX(), pos.getY(), pos.getZ());
        Direction right = level.getBlockState(pos).getValue(FACING).getCounterClockWise();
        List<GearWallBlockEntity> out = new ArrayList<>();
        for (int i = -r[0]; i <= r[1]; i++) if (store(level, pos.relative(right, i)) instanceof GearWallBlockEntity w) out.add(w);
        return out;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new GearWallBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != BastionRegistry.RACK_ENTITY.get()) return null;
        return (l, p, s, e) -> { if (e instanceof GearWallBlockEntity w) GearWallBlockEntity.tick(w, l.getGameTime()); };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        GearWallBlockEntity store = hand == InteractionHand.MAIN_HAND && GearWallBlockEntity.takes(stack) ? store(level, pos) : null;
        if (store == null) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;      // a wall in the hand is to be built here
        if (player instanceof ServerPlayer p) store.use(p, 0, stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GearWallBlockEntity store = store(level, pos);
        if (store == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            if (p.isSecondaryUseActive()) p.displayClientMessage(GearCall.carry(p, store, 0), true);      // its suit takes it along
            else store.use(p, 0, ItemStack.EMPTY);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player p && store(level, pos) instanceof GearWallBlockEntity store) store.claim(p);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof GearWallBlockEntity store) store.drop();
        super.onRemove(state, level, pos, next, moved);
    }
}
