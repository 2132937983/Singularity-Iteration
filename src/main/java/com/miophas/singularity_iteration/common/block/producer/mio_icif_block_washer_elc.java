package com.miophas.singularity_iteration.common.block.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 洗矿机方块类
 * 使用电力和水清洗矿石，产出更多资源的机器方块
 */
@SuppressWarnings("null")
public class mio_icif_block_washer_elc extends mio_icif_entity_block {

    // 运行状态属性，用于控制方块的光照和纹理变化
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    // 方块编码器，用于数据生成和序列化
    public static final MapCodec<mio_icif_block_washer_elc> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(propertiesCodec()).apply(instance, mio_icif_block_washer_elc::new));

    public mio_icif_block_washer_elc(Properties properties) {
        super(properties);
        // Default state: not lit.
        this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        // Add the LIT property to the block state definition.
        builder.add(LIT);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // 使用模型渲染
        return RenderShape.MODEL;
    }

    /**
     * 玩家右键点击方块时的处理
     * 打开 GUI 界面
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof mio_icif_washer_elc washer) {
                MenuProvider menuProvider = new SimpleMenuProvider(
                    (containerId, playerInventory, playerEntity) -> new com.miophas.singularity_iteration.common.menu.producer.WasherElcMenu(containerId, playerInventory, washer),
                    Component.translatable("container.siteration.washer_elc")
                );
                player.openMenu(menuProvider);
            } else {
                player.sendSystemMessage(Component.literal("This block does not have a GUI!"));
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    /**
     * Handles the removal of the block.
     * Drops the items that are in the block entity.
     */
    @Override
    public void beforeBlockEntityRemoval(BlockState state, Level level, BlockPos pos, BlockState newState, net.minecraft.world.level.block.entity.BlockEntity removedEntity) {
        if (level.isClientSide()) {
            super.beforeBlockEntityRemoval(state, level, pos, newState, removedEntity);
            return;
        }
        if (state.getBlock() != newState.getBlock()) {
            BlockEntity blockEntity = removedEntity;
            if (blockEntity instanceof mio_icif_washer_elc washer) {
                // Drop all items in the inventory.
                for (int i = 0; i < washer.getItemHandler().getSlots(); i++) {
                    ItemStack stack = washer.getItemHandler().getStackInSlot(i);
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                    }
                }
            }
            super.beforeBlockEntityRemoval(state, level, pos, newState, removedEntity);
        }
    }

    /**
     * 是否有模拟输出信号（用于红石比较器）
     */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /**
     * Returns the analog output signal strength for a redstone comparator.
     * The value comes from the inventory fill level and the stored fluid amount.
     */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, net.minecraft.core.Direction direction) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof mio_icif_washer_elc washer) {
            // Calculate how full the inventory is.
            var handler = washer.getItemHandler();
            int totalSlots = handler.getSlots();
            int filledSlots = 0;
            for (int i = 0; i < totalSlots; i++) {
                if (!handler.getStackInSlot(i).isEmpty()) {
                    filledSlots++;
                }
            }
            // 物品栏占50%权重，流体储量占50%权重
            int itemSignal = (filledSlots * 7) / totalSlots; // 0-7
            int fluidSignal = (washer.getFluidAmount() * 8) / washer.getFluidCapacity(); // 0-8
            return Math.min(15, itemSignal + fluidSignal);
        }
        return 0;
    }

    /**
     * 创建新的方块实体
     */
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new mio_icif_washer_elc(pos, state, mio_icif_block_entities.WASHER_ELC_ENTITY_TYPE.get());
    }

    /**
     * Returns the block entity ticker.
     * The ticker runs the block entity logic each tick.
     */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) {
            return null;
        }
        return (lvl, pos, blockState, blockEntity) -> {
            if (blockEntity instanceof mio_icif_washer_elc washer) {
                mio_icif_washer_elc.tick(lvl, pos, blockState, washer);
            }
        };
    }
}

