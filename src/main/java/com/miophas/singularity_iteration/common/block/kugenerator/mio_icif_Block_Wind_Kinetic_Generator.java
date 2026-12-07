package com.miophas.singularity_iteration.common.block.kugenerator;

import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 风力动能发生机
 * 通过风力产生动能（KU），需要放置转子才能工作
 *
 * 特点：
 * - 需要放置转子才能产生动能
 * - 转子有耐久度，会随时间消耗
 * - 不同材质转子有不同的效率和使用时间
 * - 需要前方有足够空间
 */
@SuppressWarnings("null")
public class mio_icif_Block_Wind_Kinetic_Generator extends mio_icif_entity_block {

    // 六面朝向属性（上、下、北、南、东、西）
    public static final EnumProperty<Direction> FACING = DirectionalBlock.FACING;

    // 定义方块状态：是否正在工作
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public mio_icif_Block_Wind_Kinetic_Generator(Properties properties) {
        super(properties);
        // 注册默认状态
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        // 六面 FACING 与 ACTIVE（不再使用父类的水平朝向）
        builder.add(FACING, ACTIVE);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new mio_icif_Block_Wind_Kinetic_Generator(properties));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // 正面朝向玩家，支持六个方向放置
        return this.defaultBlockState()
            .setValue(FACING, context.getNearestLookingDirection().getOpposite())
            .setValue(ACTIVE, false);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // 创建并返回 ticker 用于更新方块实体
        return createTickerHelper(type, mio_icif_block_entities.WIND_KINETIC_GENERATOR_ENTITY_TYPE.get(),
            (lvl, pos, blockState, blockEntity) -> {
                if (blockEntity instanceof mio_icif_Wind_Kinetic_Generator generator) {
                    mio_icif_Wind_Kinetic_Generator.tick(lvl, pos, blockState, generator);
                }
            });
    }

    /**
     * 创建并返回 ticker 用于更新方块实体
     */
    @SuppressWarnings("unchecked")
    @Nullable
    protected static <E extends BlockEntity, A extends BlockEntity> BlockEntityTicker<A> createTickerHelper(
            BlockEntityType<A> type, BlockEntityType<E> entityType, BlockEntityTicker<? super E> ticker) {
        return type == entityType ? (BlockEntityTicker<A>) ticker : null;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        // 创建方块实体
        return mio_icif_block_entities.WIND_KINETIC_GENERATOR_ENTITY_TYPE.get().create(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        // 打开GUI
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof mio_icif_Wind_Kinetic_Generator generator) {
            player.openMenu(generator);
            return InteractionResult.CONSUME;
        }

        return InteractionResult.PASS;
    }

    /** 0.1.11.9: comparator output = the rotor's output as a share of its output at its maximum wind. */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction) {
        return level.getBlockEntity(pos) instanceof mio_icif_Wind_Kinetic_Generator g ? g.comparatorSignal() : 0;
    }
}
