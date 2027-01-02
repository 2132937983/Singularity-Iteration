// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.470 (BASTION): the bay of a suit: a module of a base with a suit in it. What it holds and whose it is, that it can show a suit of an Armory, and what the remote does
 * with it is all that of the {@link ArmorShowcaseBlockEntity}; the block entity is in the cell under the suit.
 *
 * <ul>
 *   <li>use with a piece of armour, a weapon or a tool: it goes into the bay (what was there comes out)</li>
 *   <li>use with an empty hand: the suit goes on; with an empty bay, what one wears goes into it; once more while it does: it stops</li>
 *   <li>use with an Armory Remote: shows a suit of that Armory (again: the next one; sneaking: none)</li>
 * </ul>
 * 0.1.11.483: a bay that is put down near an Armory of the same owner takes one of its suits by itself. A dock is a bay high on a wall, for a Wingman.
 * A magazine is a bay with a drum behind it: it has the six suits of an Armory and nothing of its own. The one that is clicked turns to the front; the one at the front goes on.
 */
public final class CradleBlock extends BastionModuleBlock implements EntityBlock {
    private CradleBlock(Kit.Kind kind, Properties properties) { super(kind, properties); }

    public static BastionModuleBlock of(Kit.Kind kind, Properties properties) { return make(kind, properties, CradleBlock::new); }

    /** The part under the suit. */
    private boolean foot(BlockState state) {
        Kit.Layout l = layout(state);
        int[] c = l.cells()[part(state)];
        int middle = kind().w() / 2;
        return c[0] == middle && c[1] == 0 && c[2] == middle;
    }

    private BlockPos foot(BlockState state, BlockPos pos) {
        Stand s = stand(state, pos);
        return new BlockPos(s.x() + kind().w() / 2, s.y(), s.z() + kind().w() / 2);
    }

    Bay bay(BlockState state, BlockPos pos) {
        Stand s = stand(state, pos);
        double a = Math.toRadians(s.kind().yaw(s.turn())), front = Kit.front(s.kind());
        return new Bay(new Vec3(s.mx() + Math.sin(a) * front, s.y() + Kit.HANGS, s.mz() + Math.cos(a) * front), s.turn());
    }

    /** Six suits on a drum: one of them is in the bay. */
    boolean drum() { return kind().name().equals(BastionRegistry.MAGAZINE); }

    /** It hangs on a wall and is for a Wingman. */
    boolean dock() { return kind().name().equals(BastionRegistry.DOCK); }

    /** What the bay holds of which the block at {@code pos} is a part; null: it is no part of one. */
    @Nullable
    public static ArmorShowcaseBlockEntity store(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CradleBlock c ? c.store(level, state, pos) : state.getBlock() instanceof BayBlock && level.getBlockEntity(pos) instanceof ArmorShowcaseBlockEntity s ? s : null;
    }

    @Nullable
    private ArmorShowcaseBlockEntity store(Level level, BlockState state, BlockPos pos) {
        BlockPos at = foot(state, pos);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof ArmorShowcaseBlockEntity s ? s : null;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return foot(state) ? new ArmorShowcaseBlockEntity(pos, state) : null; }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || !foot(state) || type != ArmoryRegistry.SHOWCASE_ENTITY.get()) return null;
        return (l, p, s, e) -> { if (e instanceof ArmorShowcaseBlockEntity store) ArmorShowcaseBlockEntity.serverTick(l, p, s, store); };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ArmorShowcaseBlockEntity store = stack.isEmpty() ? null : store(level, state, pos);
        if (store == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (drum() && store.takes(stack) && !(stack.getItem() instanceof ArmoryRemoteItem)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;      // it has no place for it: as with an empty hand
        if (!store.takes(stack)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;      // a wall in the hand is to be built here, and not to be put on
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (store.admits(player)) store.useItem(player, hand, stack);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        ArmorShowcaseBlockEntity store = store(level, state, pos);
        if (store == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer p && store.admits(p)) {
            if (!drum()) store.dress(p);
            else store.drum(p, hit.getLocation());
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        ArmorShowcaseBlockEntity store = level.isClientSide || !(placer instanceof Player) ? null : store(level, state, pos);
        if (store != null) {
            store.claim((Player) placer);
            if (drum() && placer instanceof ServerPlayer p) store.find(p);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof ArmorShowcaseBlockEntity store) {      // a machine that carries all of it has taken the block entity before
            store.releasePod();
            store.dropContents();
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
