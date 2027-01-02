// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 0.1.11.470 (BASTION): where a lift stops: a frame in the floor with a way through it. The way has a cover, a step lower than the floor; it is free while the deck goes through; and
 * when the deck is here it is floor.
 */
public final class LiftBlock extends BastionModuleBlock implements EntityBlock {
    /** What is in the way. */
    public enum Fill implements StringRepresentable {
        COVER, FREE, DECK;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Fill> FILL = EnumProperty.create("fill", Fill.class);

    private final boolean[][] through;
    private final VoxelShape[][] decks;

    private LiftBlock(Kit.Kind kind, Properties properties) {
        super(kind, properties);
        through = new boolean[kind.turns()][];
        decks = new VoxelShape[kind.turns()][];
        for (int t = 0; t < through.length; t++) {
            Kit.Layout l = Kit.layout(kind, t);
            through[t] = new boolean[l.cells().length];
            decks[t] = new VoxelShape[l.cells().length];
            for (int p = 0; p < through[t].length; p++) {
                through[t][p] = Way.through(l, p);
                VoxelShape s = Shapes.empty();
                for (float[] b : l.solid(p, false)) s = Shapes.or(s, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
                for (float[] b : l.solid(p, true, Kit.PLATE)) s = Shapes.or(s, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
                decks[t][p] = s.optimize();
            }
        }
        registerDefaultState(defaultBlockState().setValue(FILL, Fill.COVER));
    }

    public static BastionModuleBlock of(Kit.Kind kind, Properties properties) { return make(kind, properties, LiftBlock::new); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FILL);
    }

    boolean through(int turn, int part) { return through[turn][part]; }

    /** The landing of which the block at {@code pos} is a part; null: it is none. */
    @Nullable
    public static LiftBlockEntity landing(Level level, BlockPos pos) {
        BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : null;
        if (state == null || !(state.getBlock() instanceof LiftBlock b)) return null;
        BlockPos at = cell(b.stand(state, pos), 0);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof LiftBlockEntity e ? e : null;
    }

    @Override
    protected boolean openTo(BlockState state) { return state.getValue(FILL) == Fill.FREE; }

    @Override
    protected BlockState kept(BlockState from, BlockState to) { return from.is(this) ? to.setValue(FILL, from.getValue(FILL)) : to; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FILL)) {
            case COVER -> super.getShape(state, level, pos, context);
            case FREE -> super.getCollisionShape(state, level, pos, context);
            case DECK -> decks[layout(state).turn()][part(state)];
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return getShape(state, level, pos, context); }

    // ------------------------------------------------------------------ who works it
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return part(state) == 0 ? new LiftBlockEntity(pos, state) : null; }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || part(state) != 0 || type != BastionRegistry.LANDING_ENTITY.get()) return null;
        return (l, p, s, e) -> { if (e instanceof LiftBlockEntity g) g.tick(l.getGameTime()); };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof BlockItem ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        LiftBlockEntity at = landing(level, pos);
        if (at == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) at.use(p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        LiftBlockEntity at = level.isClientSide || block == this ? null : landing(level, pos);
        if (at != null) at.ask();
    }
}
