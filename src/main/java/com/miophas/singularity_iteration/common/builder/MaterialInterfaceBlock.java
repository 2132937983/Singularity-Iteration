// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.builder;

import com.mojang.serialization.MapCodec;
import com.miophas.singularity_iteration.core.prefab.blockentity.BlockEntityRemoval;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Armory Material Interface block (0.1.8.0). See {@link MaterialInterfaceBlockEntity}. */
@SuppressWarnings("null")
public class MaterialInterfaceBlock extends BaseEntityBlock implements BlockEntityRemoval {
    public static final MapCodec<MaterialInterfaceBlock> CODEC = simpleCodec(MaterialInterfaceBlock::new);

    public MaterialInterfaceBlock(Properties properties) { super(properties); }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MaterialInterfaceBlockEntity(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof MaterialInterfaceBlockEntity be) player.openMenu(be);
        return InteractionResult.CONSUME;
    }

    @Override
    public void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState newState, BlockEntity entity) {
        if (!state.is(newState.getBlock()) && entity instanceof MaterialInterfaceBlockEntity be) {
            Containers.dropContents(level, pos, be.container());
        }
    }
}
