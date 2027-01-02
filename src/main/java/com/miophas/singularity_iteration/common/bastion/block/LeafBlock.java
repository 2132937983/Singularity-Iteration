// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.488 (BASTION IV): shell and deck: what a wall and a floor are made of, and what opens when a drive beside it says so. The state says to which kind of opening a block belongs:
 * across which axis it opens, along which its plates go, and whether it is shut, moves and is still a wall, or is out of the way. Everything else the drive knows ({@link DriveBlockEntity}).
 */
public final class LeafBlock extends CubeBlock implements LiquidBlockContainer {
    /** 0: a block like any other. Otherwise 1 + 3 * (2 * normal + which of the other two axes) + {@link Cell#SHUT} to {@link Cell#OPEN} - 1. */
    public static final IntegerProperty GAP = IntegerProperty.create("gap", 0, 18);

    public LeafBlock(int what, Properties properties) { super(what, properties); registerDefaultState(defaultBlockState().setValue(GAP, 0)); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(GAP); }

    public static int gap(int normal, int axis, int how) { return Cell.mark(normal, axis, how); }
    private static int how(int gap) { return Cell.markHow(gap); }
    private static int normal(int gap) { return Cell.markNormal(gap); }
    private static int axis(int gap) { return Cell.markAxis(gap); }

    public static int how(BlockState state) { return how(state.getValue(GAP)); }

    @Override
    public int cell(BlockState state) {
        int g = state.getValue(GAP);
        return g == 0 ? what : Cell.of(what, Cell.side(normal(g), true), how(g), axis(g));
    }

    @Override protected boolean shut(BlockState state) { return how(state) < Cell.MOVES; }

    /** A quarter turn changes x and z for each other. */
    @Override
    protected BlockState rotate(BlockState state, Rotation turn) {
        int g = state.getValue(GAP);
        if (g == 0 || turn == Rotation.NONE || turn == Rotation.CLOCKWISE_180) return state;
        return state.setValue(GAP, gap(2 - normal(g), 2 - axis(g), how(g)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state; }

    // ------------------------------------------------------------------ what it is for the game
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return how(state) == Cell.OPEN ? Shapes.empty() : Shapes.block(); }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int how = how(state);
        if (how != Cell.PLAIN && how != Cell.OPEN && context instanceof EntityCollisionContext c && c.getEntity() instanceof WingmanEntity w && !w.level().isClientSide
            && Drives.of(w.level(), pos) instanceof DriveBlockEntity d && d.lets(w)) return Shapes.empty();      // it opens when that one comes
        return how == Cell.OPEN ? Shapes.empty() : Shapes.block();
    }

    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) { return how(state) == Cell.OPEN; }
    @Override public PushReaction getPistonPushReaction(BlockState state) { return state.getValue(GAP) == 0 ? null : PushReaction.BLOCK; }

    /** 0.1.11.491: an open door is no hole for water: it would wash the wall away. */
    @Override protected boolean canBeReplaced(BlockState state, Fluid fluid) { return false; }
    @Override public boolean canPlaceLiquid(@Nullable Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) { return false; }
    @Override public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) { return false; }

    /** 0.1.11.491: a piece of a door that somebody copied here without its drive looks for one, and is a wall when there is none. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        if (state.getValue(GAP) != 0 && !before.is(this) && !level.isClientSide) level.scheduleTick(pos, this, LOOKS);
    }

    private static final int LOOKS = 20;

    /** Nobody works it any more: it is a wall again as soon as nobody stands in it. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(GAP) == 0 || Drives.of(level, pos) != null) return;
        if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), e -> !e.isSpectator()).isEmpty()) level.scheduleTick(pos, this, 10);
        else level.setBlock(pos, defaultBlockState(), UPDATE_ALL);
    }

    // ------------------------------------------------------------------ a click on what opens
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof BlockItem ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(GAP) == 0) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            DriveBlockEntity d = Drives.of(level, pos);
            if (d == null) return InteractionResult.PASS;
            d.use(p);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
