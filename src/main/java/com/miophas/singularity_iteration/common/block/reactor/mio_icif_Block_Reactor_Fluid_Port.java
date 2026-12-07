package com.miophas.singularity_iteration.common.block.reactor;

import com.miophas.singularity_iteration.core.prefab.blockentity.BlockEntityRemoval;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_fluid_port;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_manager;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Fluid port block of the fluid nuclear reactor.
 *
 * Functions:
 * - It is the fluid access interface of the fluid nuclear reactor multiblock structure.
 * - It gives a GUI to manage the fluid input and output.
 * - It has one free slot for plugin items (for future extensions).
 * - It has high blast resistance. It can resist a nuclear reactor explosion.
 */
@SuppressWarnings("null")
public class mio_icif_Block_Reactor_Fluid_Port extends BaseEntityBlock implements BlockEntityRemoval {

    public static final MapCodec<mio_icif_Block_Reactor_Fluid_Port> CODEC = simpleCodec(mio_icif_Block_Reactor_Fluid_Port::new);

    @Override
    public MapCodec<mio_icif_Block_Reactor_Fluid_Port> codec() {
        return CODEC;
    }

    public mio_icif_Block_Reactor_Fluid_Port(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return mio_icif_block_entities.REACTOR_FLUID_PORT_ENTITY_TYPE.get().create(pos, state);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            mio_icif_multiblock_manager.notifyBlockChanged(level, pos);
        }
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == mio_icif_block_entities.REACTOR_FLUID_PORT_ENTITY_TYPE.get() ?
            (l, p, s, be) -> {
                if (be instanceof mio_icif_reactor_fluid_port fluidPort) {
                    mio_icif_reactor_fluid_port.tick(l, p, s, fluidPort);
                }
            } : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof MenuProvider menuProvider) {
                player.openMenu(menuProvider);
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    public void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState newState, net.minecraft.world.level.block.entity.BlockEntity removedEntity) {
        if (!state.is(newState.getBlock())) {
            BlockEntity blockEntity = removedEntity;
            if (blockEntity instanceof mio_icif_reactor_fluid_port fluidPort) {
                // Drop the items in the slots.
                for (int i = 0; i < fluidPort.getItemHandler().getSlots(); i++) {
                    ItemStack stack = fluidPort.getItemHandler().getStackInSlot(i);
                    if (!stack.isEmpty()) {
                        Block.popResource(level, pos, stack);
                    }
                }
            }
            // Tell the multiblock structure manager.
            if (!level.isClientSide()) {
                mio_icif_multiblock_manager.notifyBlockChanged(level, pos);
            }
        }

    }
}


