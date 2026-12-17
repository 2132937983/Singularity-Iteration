package com.miophas.singularity_iteration.common.block.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Pattern scanner block.
 * It scans an item and calculates the UU fluid and the electricity that are necessary to replicate the item. */
@SuppressWarnings("null")
public class mio_icif_block_scanner_elc extends mio_icif_entity_block {

    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    public static final BooleanProperty SCANNING = BooleanProperty.create("scanning");
    public static final BooleanProperty COMPLETE = BooleanProperty.create("complete");

    public static final MapCodec<mio_icif_block_scanner_elc> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(propertiesCodec()).apply(instance, mio_icif_block_scanner_elc::new));

    public mio_icif_block_scanner_elc(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(LIT, false)
            .setValue(SCANNING, false)
            .setValue(COMPLETE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT, SCANNING, COMPLETE);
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
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof MenuProvider) {
                player.openMenu((MenuProvider) blockEntity);
            } else {
                player.sendSystemMessage(Component.literal("This block does not have a GUI!"));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (state.getBlock() != newState.getBlock()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            // 0.1.10.14: an unfinished scan ends here and the shared removal spills the slots (IC2); only a
            // finished pattern waiting to be stored is still packed into the dropped scanner.
            if (blockEntity instanceof mio_icif_scanner_elc scanner && !level.isClientSide()) scanner.abandonScan();
            if (blockEntity instanceof mio_icif_scanner_elc scanner&&scanner.hasStoredScanData()) {
                if(!level.isClientSide()) {
                    var packed=new ItemStack(this);
                    packed.set(DataComponents.BLOCK_ENTITY_DATA,
                        CustomData.of(scanner.saveWithId(level.registryAccess())));
                    level.addFreshEntity(new ItemEntity(level,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,packed));
                }
                level.removeBlockEntity(pos);
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }
    }

    @Override
    public List<ItemStack> getDrops(BlockState state,LootParams.Builder params) {
        var tile=params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if(tile instanceof mio_icif_scanner_elc scanner&&scanner.hasStoredScanData())return List.of();
        return super.getDrops(state,params);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof mio_icif_scanner_elc scanner) {
            if (scanner.isScanComplete()) {
                return 15;
            }
            if (scanner.isWorking()) {
                // Return the signal strength from the progress.
                return (scanner.getProgress() * 14) / scanner.getMaxProgress() + 1;
            }
        }
        return 0;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new mio_icif_scanner_elc(pos, state, mio_icif_block_entities.SCANNER_ELC_ENTITY_TYPE.get());
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) {
            return null;
        }
        return (lvl, pos, blockState, blockEntity) -> {
            if (blockEntity instanceof mio_icif_scanner_elc scanner) {
                mio_icif_scanner_elc.tick(lvl, pos, blockState, scanner);

                // Update the block state.
            boolean isScanning = scanner.isWorking();
                boolean isComplete = scanner.isScanComplete();
                boolean hasPower = scanner.getEnergyStorage().getAmount() > 0;

                if (blockState.getValue(SCANNING) != isScanning ||
                    blockState.getValue(COMPLETE) != isComplete ||
                    blockState.getValue(LIT) != hasPower) {
                    lvl.setBlock(pos, blockState
                        .setValue(SCANNING, isScanning)
                        .setValue(COMPLETE, isComplete)
                        .setValue(LIT, hasPower), 3);
                }
            }
        };
    }
}


