package com.miophas.singularity_iteration.common.block.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.block.MachineItemData;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * 模式存储机方块类
 * 用于存储模式扫描机的扫描结果
 */
@SuppressWarnings("null")
public class mio_icif_block_pattern_storage extends mio_icif_entity_block {

    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    public static final MapCodec<mio_icif_block_pattern_storage> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(propertiesCodec()).apply(instance, mio_icif_block_pattern_storage::new));

    public mio_icif_block_pattern_storage(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof mio_icif_pattern_storage storage
                && MachineMenuAccess.valid(player, storage)) player.openMenu(storage);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** With patterns in it {@link #onRemove} drops it. */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof mio_icif_pattern_storage storage && storage.hasPatterns()
            ? List.of() : super.getDrops(state, params);
    }

    /** 0.1.11.411: patterns stay in the item whatever takes the block away, as in the scanner; only a wrench kept them before. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide() && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof mio_icif_pattern_storage storage && storage.hasPatterns())
            popResource(level, pos, MachineItemData.apply(new ItemStack(this), MachineItemData.capture(storage, level.registryAccess(), false)));
        super.onRemove(state, level, pos, newState, movedByPiston);   // the memory slot falls out by itself
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof mio_icif_pattern_storage storage) {
            // 根据存储数量返回信号强度
            int count = storage.getStoredCount();
            int max = mio_icif_pattern_storage.MAX_PATTERNS;
            return (count * 15) / max;
        }
        return 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new mio_icif_pattern_storage(pos, state, mio_icif_block_entities.PATTERN_STORAGE_ENTITY_TYPE.get());
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) {
            return null;
        }
        return (lvl, pos, blockState, blockEntity) -> {
            if (blockEntity instanceof mio_icif_pattern_storage storage) {
                mio_icif_pattern_storage.tick(lvl, pos, blockState, storage);
                // 更新方块状态
            boolean hasData = storage.getStoredCount() > 0;
                if (blockState.getValue(LIT) != hasData) {
                    lvl.setBlock(pos, blockState.setValue(LIT, hasData), 3);
                }
            }
        };
    }
}