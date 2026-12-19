// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.storage;

import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.api.block.IChargepadBlock;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A storage box that charges the electric items of the player standing on it; it turns four ways (0.1.11.414). */
public class ChargePadBlock extends StorageBoxBlock implements IChargepadBlock {
    /** Shown while it charges a player. */
    public static final BooleanProperty LIT = StandardMachineBlock.LIT;
    private static final VoxelShape OCCLUSION_SHAPE = Shapes.box(0, 0, 0, 1, 0.9375, 1);

    public ChargePadBlock(StorageTier tier, Supplier<BlockEntityType<StorageBoxBlockEntity>> type, Properties properties) {
        super(tier, type, properties, (t, p) -> new ChargePadBlock(t, type, p));
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected DirectionProperty facing() { return FACING; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    protected Direction front(BlockPlaceContext context) { return context.getHorizontalDirection().getOpposite(); }

    @Override
    public boolean isCharging(BlockState state) { return state.getValue(LIT); }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) { return OCCLUSION_SHAPE; }

    @Override
    protected BlockEntityTicker<StorageBoxBlockEntity> ticker() { return StorageBoxBlockEntity::padTick; }

    @Override
    protected void addBlockTooltip(ItemStack stack, List<Component> tooltip) {
        super.addBlockTooltip(stack, tooltip);
        tooltip.add(Component.translatable("tooltip.mio_icif.energy_container.charger").withStyle(ChatFormatting.YELLOW));
    }
}
