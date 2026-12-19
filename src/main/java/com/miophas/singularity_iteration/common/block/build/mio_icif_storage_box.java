package com.miophas.singularity_iteration.common.block.build;

import com.miophas.singularity_iteration.common.block.MachineContents;
import com.miophas.singularity_iteration.common.block.MachineItemData;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_storage_box_entity;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A storage box. It keeps its contents when it is taken down, with any tool; an empty one is the item it was when crafted
 * (0.1.11.410: {@link MachineItemData#filled}).
 */
public class mio_icif_storage_box extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Half of what a client accepts as the data of one item. A box beyond it would disconnect everyone who sees it, so it spills. */
    public static final int MAX_PACKED_BYTES = 1024 * 1024;

    private final int slotCount;
    private final String storageType;
    private final MapCodec<mio_icif_storage_box> codec;

    /** @param storageType the material, as in the title keys {@code container.mio_icif.storage_box.*} */
    public mio_icif_storage_box(Properties properties, int slotCount, String storageType) {
        super(properties);
        this.slotCount = slotCount;
        this.storageType = storageType;
        this.codec = simpleCodec(p -> new mio_icif_storage_box(p, slotCount, storageType));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public int getSlotCount() { return slotCount; }
    public String getStorageType() { return storageType; }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new mio_icif_storage_box_entity(pos, state); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof mio_icif_storage_box_entity box) player.openMenu(box);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Opens with anything in the hand; the wrench acts before the block does. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        useWithoutItem(state, level, pos, player, hit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack box = MachineItemData.filled(this, params);
        var data = box.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null || MachineItemData.size(data.copyTag()) <= MAX_PACKED_BYTES) return List.of(box);
        List<ItemStack> drops = new ArrayList<>(MachineContents.of(box, params.getLevel().registryAccess()));
        drops.add(new ItemStack(this));
        return drops;
    }

    /** A tool that does not get the box (a hand on an iron one) gets the contents; they were lost with the box. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (!level.isClientSide && !willHarvest && !player.isCreative() && level.getBlockEntity(pos) instanceof mio_icif_storage_box_entity box) {
            Containers.dropContents(level, pos, box);
            box.dropOverflow();
            box.clearContent();   // nothing twice, should the block stay
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        int filled = MachineContents.entries(stack);
        if (filled > 0) {
            var tag = stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
            int slots = tag.contains("SlotCount") ? tag.getInt("SlotCount") : slotCount;
            tooltip.add(Component.translatable("tooltip.mio_icif.storage_box.items", filled, slots).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.mio_icif.storage_box.capacity", slotCount).withStyle(ChatFormatting.DARK_GRAY));
    }
}
