package com.miophas.singularity_iteration.common.block.build;

import com.miophas.singularity_iteration.common.block.MachineItemData;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_tank_entity;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A fluid tank; tanks of one material join when they stand on each other. 0.1.11.410: one class for the five materials
 * (they were five copies). The fluid travels with the item, and an empty tank is the item it was when crafted.
 */
public class mio_icif_tank extends mio_icif_entity_block {
    public static final BooleanProperty CONNECTED_UP = BooleanProperty.create("connected_up");
    public static final BooleanProperty CONNECTED_DOWN = BooleanProperty.create("connected_down");

    private final int capacity;
    private final Supplier<BlockEntityType<mio_icif_tank_entity>> type;
    private final MapCodec<mio_icif_tank> codec;

    /** @param capacity in mB */
    public mio_icif_tank(Properties properties, int capacity, Supplier<BlockEntityType<mio_icif_tank_entity>> type) {
        super(properties);
        this.capacity = capacity;
        this.type = type;
        this.codec = simpleCodec(p -> new mio_icif_tank(p, capacity, type));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CONNECTED_UP, false).setValue(CONNECTED_DOWN, false));
    }

    public int capacity() { return capacity; }
    public BlockEntityType<mio_icif_tank_entity> entityType() { return type.get(); }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new mio_icif_tank_entity(pos, state); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.block(); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CONNECTED_UP, CONNECTED_DOWN);
    }

    private BlockState connected(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(CONNECTED_UP, level.getBlockState(pos.above()).is(this)).setValue(CONNECTED_DOWN, level.getBlockState(pos.below()).is(this));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connected(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return switch (direction) {
            case UP -> state.setValue(CONNECTED_UP, neighbour.is(this));
            case DOWN -> state.setValue(CONNECTED_DOWN, neighbour.is(this));
            default -> state;
        };
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide() || oldState.is(this)) return;
        // a command or a structure places the plain state; the neighbours follow by updateShape
        BlockState connected = connected(state, level, pos);
        if (connected != state) level.setBlock(pos, connected, UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof mio_icif_tank_entity tank) tank.onBlockPlaced(level);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(MachineItemData.filled(this, params));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        var data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data != null && context.registries() != null) {
            FluidStack fluid = FluidStack.parseOptional(context.registries(), data.copyTag().getCompound("FluidTank").getCompound("Fluid"));
            tooltip.add((fluid.isEmpty() ? Component.translatable("tooltip.mio_icif.tank.empty")
                : Component.translatable("tooltip.mio_icif.tank.fluid", fluid.getHoverName(), fluid.getAmount(), capacity)).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.mio_icif.tank.capacity", capacity).withStyle(ChatFormatting.DARK_GRAY));
    }
}
