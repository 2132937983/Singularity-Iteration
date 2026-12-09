package com.miophas.singularity_iteration.common.block.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_industrial_workbench;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 工业工作台方块类
 * 提供3x3合成、工具合成（锻造锤+材料、剪线钳+材料）和存储功能
 */
public class mio_icif_block_industrial_workbench extends mio_icif_entity_block {

    public static final MapCodec<mio_icif_block_industrial_workbench> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(propertiesCodec()).apply(instance, mio_icif_block_industrial_workbench::new));

    public mio_icif_block_industrial_workbench(Properties properties) {
        super(properties);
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return ItemInteractionResult.SUCCESS;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof MenuProvider) {
            player.openMenu((MenuProvider) blockEntity);
            return ItemInteractionResult.SUCCESS;
        } else {
            player.sendSystemMessage(Component.literal("This block does not have a GUI!"));
            return ItemInteractionResult.FAIL;
        }
    }


    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new mio_icif_industrial_workbench(pos, state, mio_icif_block_entities.INDUSTRIAL_WORKBENCH_ENTITY_TYPE.get());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        // 工业工作台不需要tick更新
        return null;
    }

    /**
     * 0.1.11.362: the inventory the shared removal hook spills (it had its own copy of that hook). The two tool outputs are
     * previews of the hammer and cutter results, made from the tool and input slots; they are emptied first; the old hook
     * spilled them as well as the inputs, so breaking the workbench gave the result for free.
     */
    @Override
    protected net.neoforged.neoforge.items.IItemHandler spilledInventory(net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        if (!(blockEntity instanceof com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_industrial_workbench owner))
            return super.spilledInventory(blockEntity);
        var items = owner.getItemHandler();
        items.setStackInSlot(com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_industrial_workbench.LEFT_OUTPUT_SLOT, ItemStack.EMPTY);
        items.setStackInSlot(com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_industrial_workbench.RIGHT_OUTPUT_SLOT, ItemStack.EMPTY);
        return items;
    }
}
