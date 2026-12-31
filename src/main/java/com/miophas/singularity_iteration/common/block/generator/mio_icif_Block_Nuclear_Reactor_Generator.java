package com.miophas.singularity_iteration.common.block.generator;

import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.cell.CellSounds;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_manager;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_reactor_mode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * Nuclear reactor generator block.
 *
 * Properties:
 * - The block does not make power by itself. The fuel rods inside it make the power.
 * - It has 54 slots for fuel rods, heat vents and other reactor components.
 * - It has a heat storage system. The maximum heat is 10000 HU.
 */
@SuppressWarnings("null")
public class mio_icif_Block_Nuclear_Reactor_Generator extends mio_icif_entity_block {

    // 定义方块状态：是否正在运行
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public mio_icif_Block_Nuclear_Reactor_Generator(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        // The parent class adds FACING. This class adds only ACTIVE.
        builder.add(ACTIVE);
        super.createBlockStateDefinition(builder);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new mio_icif_Block_Nuclear_Reactor_Generator(properties));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(ACTIVE, false);

        // 通知多方块结构管理器
        if (!context.getLevel().isClientSide()) {
            context.getLevel().scheduleTick(context.getClickedPos(), this, 1);
        }

        return state;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            // 延迟一 tick 通知，确保方块完全放弃
        level.scheduleTick(pos, this, 1);
        }
    }

    /** 0.1.10.12: the placing player owns the reactor (accident audit). */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof mio_icif_nuclear_reactor_generator reactor)
            reactor.setAuditOwner(player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        // 0.1.10.12: a running or hot reactor that is taken away leaves an audit incident (not its own accident)
        if (!level.isClientSide() && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof mio_icif_nuclear_reactor_generator reactor)
            reactor.recordRemoval();
        // R123 normal heated command-removal controls: dismantling below capacity has no blast.
        // Always complete vanilla removal so caches and inventories cannot outlive the block.
        super.onRemove(state, level, pos, newState, isMoving);
        if (!level.isClientSide() && !state.is(newState.getBlock()))
            mio_icif_multiblock_manager.notifyBlockChanged(level, pos);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        mio_icif_multiblock_manager.notifyBlockChanged(level, pos);
    }

    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == mio_icif_block_entities.NUCLEAR_REACTOR_GENERATOR_ENTITY_TYPE.get() ?
            (l, p, s, be) -> {
                if (be instanceof mio_icif_nuclear_reactor_generator reactor) {
                    mio_icif_nuclear_reactor_generator.tick(l, p, s, reactor);
                }
            } : null;
    }

    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return mio_icif_block_entities.NUCLEAR_REACTOR_GENERATOR_ENTITY_TYPE.get().create(pos, state);
    }

    /** Buckets / cells / tanks: pour coolant in (generator mode liquid cooling) or take hot coolant out. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getCapability(Capabilities.FluidHandler.ITEM) != null
            && level.getBlockEntity(pos) instanceof mio_icif_nuclear_reactor_generator reactor
            && reactor.getReactorMode() == mio_icif_reactor_mode.GENERATOR) {
            // 0.1.11.451: a cell sounds like a cell (FluidUtil plays the sound of a bucket)
            if (mio_icif_cells.isFluidCell(stack)
                    ? CellSounds.interactOne(player, hand, level.getCapability(Capabilities.FluidHandler.BLOCK, pos, hit.getDirection()), pos)
                    : FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!level.isClientSide) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof MenuProvider) {
                player.openMenu((MenuProvider) blockEntity);
            } else {
                player.sendSystemMessage(Component.translatable("message.mio_icif.generator.gui_open_failed", Component.translatable("block.mio_icif.generator.block_nuclear_reactor_generator")));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

