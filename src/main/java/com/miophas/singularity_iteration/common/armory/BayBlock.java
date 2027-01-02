// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.bastion.block.CubeBlock;
import com.miophas.singularity_iteration.common.bastion.cube.Berth;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.488 (BASTION IV): a bay: one block. In a floor it holds a suit that stands over it; in a wall it holds a Wingman, where nobody stands in his way when he leaves. It holds with
 * what it has: {@link com.miophas.singularity_iteration.common.bastion.cube.Swarm} units. What it does with whom is the same as in a {@link CradleBlock}, and so is the block entity.
 */
public final class BayBlock extends CubeBlock implements EntityBlock {
    /** Where it looks, and for one in a floor where its suit looks. */
    public enum Place implements StringRepresentable {
        FLOOR_SOUTH(Direction.UP, Direction.SOUTH), FLOOR_WEST(Direction.UP, Direction.WEST), FLOOR_NORTH(Direction.UP, Direction.NORTH), FLOOR_EAST(Direction.UP, Direction.EAST),
        SOUTH(Direction.SOUTH, Direction.SOUTH), WEST(Direction.WEST, Direction.WEST), NORTH(Direction.NORTH, Direction.NORTH), EAST(Direction.EAST, Direction.EAST);

        final Direction side, front;

        Place(Direction side, Direction front) { this.side = side; this.front = front; }

        public static Place of(boolean floor, Direction front) {
            for (Place p : values()) if (p.front == front && floor == (p.side == Direction.UP)) return p;
            return FLOOR_SOUTH;
        }

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Place> PLACE = EnumProperty.create("place", Place.class);

    public BayBlock(Properties properties) { super(Cell.BAY, properties); registerDefaultState(defaultBlockState().setValue(PLACE, Place.FLOOR_SOUTH)); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(PLACE); }
    @Override public int cell(BlockState state) { return Cell.of(Cell.BAY, state.getValue(PLACE).side.get3DDataValue()); }
    private static BlockState turned(BlockState s, Direction front) { return s.setValue(PLACE, Place.of(s.getValue(PLACE).side == Direction.UP, front)); }
    @Override protected BlockState rotate(BlockState state, Rotation turn) { return turned(state, turn.rotate(state.getValue(PLACE).front)); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return turned(state, mirror.mirror(state.getValue(PLACE).front)); }

    /** On a floor, or in a hole in one: in the floor, and the suit looks at who builds. At a wall: in the wall. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        float pitch = c.getPlayer() == null ? 90 : c.getPlayer().getXRot();
        boolean floor = c.getClickedFace().getAxis().isVertical() || pitch > 45;
        return defaultBlockState().setValue(PLACE, Place.of(floor, floor ? c.getHorizontalDirection().getOpposite() : c.getClickedFace()));
    }

    /** It is in a wall, and for a Wingman. */
    static boolean wall(BlockState s) { return s.getBlock() instanceof BayBlock && s.getValue(PLACE).side != Direction.UP; }

    /** 0.1.11.489: what has to be free for who stands in it. */
    public static AABB room(BlockState state, BlockPos pos) {
        Vec3 f = bay(state, pos).feet();
        return new AABB(f.x - .4, Math.max(f.y, wall(state) ? f.y : pos.getY() + 1.01), f.z - .4, f.x + .4, f.y + 1.9, f.z + .4);
    }

    static Bay bay(BlockState state, BlockPos pos) {
        Direction d = state.getValue(PLACE).front;
        boolean wall = wall(state);
        double out = wall ? .5 + Berth.REACH : Berth.FORE, y = wall ? .5 - Berth.BELOW + Berth.FLOATS : 1 + Berth.FLOATS;
        return new Bay(new Vec3(pos.getX() + .5 + d.getStepX() * out, pos.getY() + y, pos.getZ() + .5 + d.getStepZ() * out), switch (d) { case EAST -> 2; case NORTH -> 4; case WEST -> 6; default -> 0; });
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ArmorShowcaseBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ArmoryRegistry.SHOWCASE_ENTITY.get()) return null;
        return (l, p, s, e) -> { if (e instanceof ArmorShowcaseBlockEntity store) ArmorShowcaseBlockEntity.serverTick(l, p, s, store); };
    }

    @Nullable
    private static ArmorShowcaseBlockEntity store(Level level, BlockPos pos) { return level.getBlockEntity(pos) instanceof ArmorShowcaseBlockEntity s ? s : null; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ArmorShowcaseBlockEntity store = stack.isEmpty() ? null : store(level, pos);
        if (store == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!store.takes(stack)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;      // a wall in the hand is to be built here, and not to be put on
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (store.admits(player)) store.useItem(player, hand, stack);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ArmorShowcaseBlockEntity store = store(level, pos);
        if (store == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer p && store.admits(p)) store.dress(p);
        return InteractionResult.CONSUME;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player p && store(level, pos) instanceof ArmorShowcaseBlockEntity store) store.claim(p);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof ArmorShowcaseBlockEntity store) {
            store.releasePod();
            store.dropContents();
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
