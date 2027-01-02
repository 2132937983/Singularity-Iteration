// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 0.1.11.470 (BASTION): a wall or a roof with a way through it. Two of its states are for those who move: shut, and open; how far its leaves have come is in the block entity of the
 * first part. Only the cells that the way goes through ever change.
 */
public final class GateBlock extends BastionModuleBlock implements EntityBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    private final boolean[][] through;

    private GateBlock(Kit.Kind kind, Properties properties) {
        super(kind, properties);
        through = new boolean[kind.turns()][];
        for (int t = 0; t < through.length; t++) {
            Kit.Layout l = Kit.layout(kind, t);
            through[t] = new boolean[l.cells().length];
            for (int p = 0; p < through[t].length; p++) through[t][p] = Way.through(l, p);
        }
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    public static BastionModuleBlock of(Kit.Kind kind, Properties properties) { return make(kind, properties, GateBlock::new); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN);
    }

    boolean through(int turn, int part) { return through[turn][part]; }

    @Nullable
    static GateBlockEntity gate(Level level, BlockPos pos) {
        BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : null;
        if (state == null || !(state.getBlock() instanceof GateBlock g)) return null;
        BlockPos at = cell(g.stand(state, pos), 0);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof GateBlockEntity e ? e : null;
    }

    /** For the client: what one looks at. */
    @Nullable
    public static GateBlockEntity of(Level level, BlockPos pos) { return gate(level, pos); }

    // ------------------------------------------------------------------ open or shut
    @Override
    protected boolean openTo(BlockState state) { return state.getValue(OPEN); }

    @Override
    protected BlockState kept(BlockState from, BlockState to) { return from.is(this) ? to.setValue(OPEN, from.getValue(OPEN)) : to; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? super.getCollisionShape(state, level, pos, context) : super.getShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(OPEN) && context instanceof EntityCollisionContext c && c.getEntity() instanceof WingmanEntity w && !w.level().isClientSide
            && through[stand(state, pos).turn()][part(state)] && gate(w.level(), pos) instanceof GateBlockEntity g && g.lets(w)) return Shapes.empty();      // it opens when that one comes
        return getShape(state, level, pos, context);
    }

    // ------------------------------------------------------------------ who works it
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return part(state) == 0 ? new GateBlockEntity(pos, state) : null; }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || part(state) != 0 || type != BastionRegistry.GATE_ENTITY.get()) return null;
        return (l, p, s, e) -> { if (e instanceof GateBlockEntity g) g.tick(l.getGameTime()); };
    }

    /** Whoever holds something to build with builds on at its frame. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof BlockItem ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GateBlockEntity gate = gate(level, pos);
        if (gate == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) gate.use(p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        GateBlockEntity gate = level.isClientSide || block == this ? null : gate(level, pos);
        if (gate != null) gate.ask();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        GateBlockEntity gate = level.isClientSide || !(placer instanceof Player) ? null : gate(level, pos);
        if (gate != null) gate.claim((Player) placer);
    }
}
