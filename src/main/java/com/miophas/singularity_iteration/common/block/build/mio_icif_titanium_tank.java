package com.miophas.singularity_iteration.common.block.build;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;
import com.miophas.singularity_iteration.common.block.BlockStorageData;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_titanium_tank_entity;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("null")
public class mio_icif_titanium_tank extends mio_icif_entity_block {

    public static final BooleanProperty CONNECTED_UP = BooleanProperty.create("connected_up");
    public static final BooleanProperty CONNECTED_DOWN = BooleanProperty.create("connected_down");

    public static final MapCodec<mio_icif_titanium_tank> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(propertiesCodec()).apply(instance, mio_icif_titanium_tank::new));

    public mio_icif_titanium_tank(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(CONNECTED_UP, false)
            .setValue(CONNECTED_DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CONNECTED_UP, CONNECTED_DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        boolean up = level.getBlockState(pos.above()).getBlock() instanceof mio_icif_titanium_tank;
        boolean down = level.getBlockState(pos.below()).getBlock() instanceof mio_icif_titanium_tank;
        return this.defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(CONNECTED_UP, up)
            .setValue(CONNECTED_DOWN, down);
    }

    @Override
    public BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
                                     BlockPos currentPos, Direction direction, BlockPos neighborPos, BlockState neighborState, net.minecraft.util.RandomSource random) {
        if (direction == Direction.UP) {
            state = state.setValue(CONNECTED_UP, neighborState.getBlock() instanceof mio_icif_titanium_tank);
        } else if (direction == Direction.DOWN) {
            state = state.setValue(CONNECTED_DOWN, neighborState.getBlock() instanceof mio_icif_titanium_tank);
        }
        return state;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(state.getBlock())) {
            BlockPos above = pos.above();
            BlockPos below = pos.below();
            BlockState stateAbove = level.getBlockState(above);
            BlockState stateBelow = level.getBlockState(below);
            if (stateAbove.getBlock() instanceof mio_icif_titanium_tank) {
                level.setBlock(above, stateAbove.setValue(CONNECTED_DOWN, true), Block.UPDATE_ALL);
            }
            if (stateBelow.getBlock() instanceof mio_icif_titanium_tank) {
                level.setBlock(below, stateBelow.setValue(CONNECTED_UP, true), Block.UPDATE_ALL);
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof mio_icif_titanium_tank_entity tank) {
                tank.onBlockPlaced(level);
            }
        }
    }

    @Override
    public void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState newState, net.minecraft.world.level.block.entity.BlockEntity removedEntity) {
        if (!state.is(newState.getBlock())) {
            BlockPos above = pos.above();
            BlockPos below = pos.below();
            BlockState stateAbove = level.getBlockState(above);
            BlockState stateBelow = level.getBlockState(below);
            if (stateAbove.getBlock() instanceof mio_icif_titanium_tank) {
                level.setBlock(above, stateAbove.setValue(CONNECTED_DOWN, false), Block.UPDATE_ALL);
            }
            if (stateBelow.getBlock() instanceof mio_icif_titanium_tank) {
                level.setBlock(below, stateBelow.setValue(CONNECTED_UP, false), Block.UPDATE_ALL);
            }
        }
        super.beforeBlockEntityRemoval(state, level, pos, newState, removedEntity);
    }



    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new mio_icif_titanium_tank_entity(pos, state);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>();
        ItemStack dropStack = new ItemStack(this);
        BlockEntity blockEntity = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);

        if (blockEntity instanceof mio_icif_titanium_tank_entity tankEntity) {
            net.minecraft.core.HolderLookup.Provider registries = tankEntity.getLevel() != null ? tankEntity.getLevel().registryAccess() : null;
            if (registries != null) {
                CompoundTag blockEntityTag = BlockStorageData.saveWithId(tankEntity, registries);
                BlockStorageData.pack(dropStack, blockEntityTag);
            }
        }

        drops.add(dropStack);
        return drops;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        var customData = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (customData != null) {
            CompoundTag tag = BlockStorageData.copyTag(customData);
            if (tag.contains("FluidTank")) {
                CompoundTag fluidTag = tag.getCompoundOrEmpty("FluidTank");
                FluidStack fluidStack = LegacyNbt.parseOptionalFluidStack(context.registries(), fluidTag);
                if (!fluidStack.isEmpty()) {
                    tooltip.add(Component.translatable("tooltip.siteration.tank.fluid",
                            fluidStack.getHoverName(), fluidStack.getAmount(), mio_icif_titanium_tank_entity.TANK_CAPACITY)
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                } else {
                    tooltip.add(Component.translatable("tooltip.siteration.tank.empty")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            }
        }
        tooltip.add(Component.translatable("tooltip.siteration.tank.capacity", mio_icif_titanium_tank_entity.TANK_CAPACITY)
                .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        tooltip.forEach(tooltipOutput);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, mio_icif_block_entities.TITANIUM_TANK.get(), mio_icif_titanium_tank_entity::tick);
    }
}