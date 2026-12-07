package com.miophas.singularity_iteration.common.block.energycontainer;

import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_batbox_charger_entity;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

import java.util.List;

 // 充电座方块，当玩家站在上面时，为玩家身上的所有电力设备充电
 
@SuppressWarnings("null")
public class mio_icif_batbox_charger extends mio_icif_entity_block implements com.miophas.singularity_iteration.core.api.block.IChargepadBlock {

    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    private static final VoxelShape OCCLUSION_SHAPE = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.9375, 1.0);

    public static final MapCodec<mio_icif_batbox_charger> CODEC = simpleCodec(mio_icif_batbox_charger::new);

    public mio_icif_batbox_charger(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
        this.registerDefaultState(com.miophas.singularity_iteration.common.block.ConnectedFaces.none(this.defaultBlockState()));   // 0.1.11.269
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        com.miophas.singularity_iteration.common.block.ConnectedFaces.add(builder);   // 0.1.11.269
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    public boolean isCharging(BlockState state) {
        return state.getValue(LIT);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state) {
        return OCCLUSION_SHAPE;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        // 创建充电座的方块实体
        // 容量 40000 EU，输入/输出速率 32 EU/tick，LV等级
        return new mio_icif_batbox_charger_entity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // 注册 tick 逻辑
        return level.isClientSide() ? null :
            (l, p, s, blockEntity) -> {
                if (blockEntity instanceof mio_icif_batbox_charger_entity charger) {
                    mio_icif_batbox_charger_entity.tick(l, p, s, charger);
                }
            };
    }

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
            tooltip.add(Component.translatable("tooltip.siteration.energy_container.stored", storedEnergy, 40000)
                    .withStyle(ChatFormatting.GREEN));
        }
        tooltip.add(Component.translatable("tooltip.siteration.energy_container.capacity", 40000)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.siteration.energy_container.io_rate", 32)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.siteration.energy_container.charger")
                .withStyle(ChatFormatting.YELLOW));
    }

    // ==================== 红石信号支持 ====================

    /**
     * 检查方块是否可以发出红石信号
     */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /**
     * 获取方块发出的红石信号强度
     * 根据方块实体的红石模式决定是否发出信号
     */
    @Override
    protected int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction direction) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity container) {
            return container.getRedstoneSignalStrength();
        }
        return 0;
    }

    /**
     * 获取方块发出的直接红石信号强度（用于比较器等）
     */
    @Override
    protected int getDirectSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    /** 0.1.11.269: the faces linked to the blocks around it. */
    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return com.miophas.singularity_iteration.common.block.ConnectedFaces.of(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
    }

    /** 0.1.11.269: a face follows the block beside it (connected textures). */
    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
                                     net.minecraft.core.BlockPos pos, net.minecraft.core.Direction direction, net.minecraft.core.BlockPos neighborPos, BlockState neighborState, net.minecraft.util.RandomSource random) {
        return com.miophas.singularity_iteration.common.block.ConnectedFaces.update(super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random), direction, neighborState);
    }
}