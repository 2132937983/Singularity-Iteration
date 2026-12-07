package com.miophas.singularity_iteration.common.block.energycontainer;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_mfe_entity;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import com.mojang.serialization.MapCodec;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * MFE (Multi-Functional Energy Storage Unit) 多功能储能单元，中等容量的能量存储方块
 * 容量 4,000,000 EU，输入/输出速率 512 EU/tick
 */
@SuppressWarnings("null")
public class mio_icif_mfe extends mio_icif_entity_block {

    public static final MapCodec<mio_icif_mfe> CODEC = simpleCodec(mio_icif_mfe::new);
    public static final EnumProperty<Direction> FACING = DirectionalBlock.FACING;

    public mio_icif_mfe(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        this.registerDefaultState(com.miophas.singularity_iteration.common.block.ConnectedFaces.none(this.defaultBlockState()));   // 0.1.11.269
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        com.miophas.singularity_iteration.common.block.ConnectedFaces.add(builder);   // 0.1.11.269
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // The front faces the player (as a vanilla dispenser).
        Direction direction = context.getNearestLookingDirection().getOpposite();
        return com.miophas.singularity_iteration.common.block.ConnectedFaces.of(this.defaultBlockState().setValue(FACING, direction), context.getLevel(), context.getClickedPos());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        // 创建 MFE 的方块实体
        // 容量 4000000 EU，输入/输出速率 512 EU/tick
        return new mio_icif_mfe_entity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) {
            return null;
        }
        return (lvl, pos, blockState, blockEntity) -> {
                if (blockEntity instanceof mio_icif_mfe_entity mfeEntity) {
                    AbstractEnergyStorageBlockEntity.tick(lvl, pos, blockState, mfeEntity);
                }
        };
    }

    /**
     * 右键打开GUI
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof MenuProvider) {
                player.openMenu((MenuProvider) blockEntity);
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected void addBlockTooltip(ItemStack stack, List<Component> tooltip) {
        long storedEnergy = mio_icif_entity_block.getStoredEnergyFromStack(stack);
        if (storedEnergy >= 0) {
            tooltip.add(Component.translatable("tooltip.siteration.energy_container.stored", storedEnergy, 4000000)
                    .withStyle(ChatFormatting.GREEN));
        }
        tooltip.add(Component.translatable("tooltip.siteration.energy_container.capacity", 4000000)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.siteration.energy_container.io_rate", 512)
                .withStyle(ChatFormatting.GRAY));
    }
    
    // ==================== 红石信号支持 ====================
    
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }
    
    @Override
    protected int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction direction) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity container) {
            return container.getRedstoneSignalStrength();
        }
        return 0;
    }
    
    @Override
    protected int getDirectSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    /** 0.1.11.269: a face follows the block beside it (connected textures). */
    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
                                     net.minecraft.core.BlockPos pos, net.minecraft.core.Direction direction, net.minecraft.core.BlockPos neighborPos, BlockState neighborState, net.minecraft.util.RandomSource random) {
        return com.miophas.singularity_iteration.common.block.ConnectedFaces.update(super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random), direction, neighborState);
    }
}