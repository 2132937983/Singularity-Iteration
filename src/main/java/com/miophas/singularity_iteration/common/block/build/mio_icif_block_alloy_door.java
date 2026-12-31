package com.miophas.singularity_iteration.common.block.build;

import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

@SuppressWarnings("null")
public class mio_icif_block_alloy_door extends DoorBlock {

    public static final MapCodec<mio_icif_block_alloy_door> CODEC = RecordCodecBuilder.mapCodec(
        p -> p.group(
            BlockSetType.CODEC.fieldOf("block_set_type").forGetter(mio_icif_block_alloy_door::type),
            propertiesCodec()
        ).apply(p, mio_icif_block_alloy_door::new)
    );

    public mio_icif_block_alloy_door(BlockSetType type, Properties properties) {
        super(type, properties);
    }

    @Override
    public MapCodec<? extends DoorBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            pos = pos.below();
            state = level.getBlockState(pos);
        }
        setOpen(player, level, state, pos, !state.getValue(OPEN));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** 0.1.11.451: the door was silent for a hand (level events that the game does not have any more). */
    @Override
    public void setOpen(@Nullable Entity entity, Level level, BlockState state, BlockPos pos, boolean open) {
        if (!state.is(this) || state.getValue(OPEN) == open) return;
        level.setBlock(pos, state.setValue(OPEN, open), 10);
        moved(entity, level, pos, open);
    }

    /** As the vanilla door, with the sound of the hatch: the block set type can only name sounds that are registered already. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        boolean powered = level.hasNeighborSignal(pos)
            || level.hasNeighborSignal(pos.relative(state.getValue(HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN));
        if (defaultBlockState().is(block) || powered == state.getValue(POWERED)) return;
        if (powered != state.getValue(OPEN)) moved(null, level, pos, powered);
        level.setBlock(pos, state.setValue(POWERED, powered).setValue(OPEN, powered), 2);
    }

    private static void moved(@Nullable Entity entity, Level level, BlockPos pos, boolean open) {
        level.playSound(entity, pos, (open ? mio_icif_sounds.BUILD_HATCH_OPEN : mio_icif_sounds.BUILD_HATCH_CLOSE).get(), SoundSource.BLOCKS,
            1.0F, level.getRandom().nextFloat() * 0.1F + 0.95F);
        level.gameEvent(entity, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
    }
}

