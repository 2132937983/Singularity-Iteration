package com.miophas.singularity_iteration.common.block.oilrig;

import com.miophas.singularity_iteration.common.blockentity.oilrig.OilRigCoreBlockEntity;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_manager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public abstract class mio_icif_Block_OilRig_Multiblock_Base extends mio_icif_entity_block {

    protected mio_icif_Block_OilRig_Multiblock_Base(Properties properties) {
        super(properties);
    }

    /** 0.1.11.383: the rig drills as its placer, so claims can refuse it. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) return;
        if (level.getBlockEntity(pos) instanceof OilRigCoreBlockEntity core) core.setActionOwnerFromPlacer(placer);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide()) {
            mio_icif_multiblock_manager.notifyBlockChanged(level, pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof MultiblockEnergyPart part) {
                BlockPos corePos = part.getCorePosition();
                if (corePos != null && level.getBlockEntity(corePos) instanceof OilRigCoreBlockEntity core) breakRig(level, core);
                part.detachFromCore();
            } else if (be instanceof OilRigCoreBlockEntity core) {
                breakRig(level, core);
            }
            mio_icif_multiblock_manager.notifyBlockChanged(level, pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    private static void breakRig(Level level, OilRigCoreBlockEntity core) {
        core.onMultiblockBroken();
        for (int[] offset : core.modules()) {
            if (level.getBlockEntity(core.getBlockPos().offset(offset[0], offset[1], offset[2])) instanceof MultiblockEnergyPart part) part.detachFromCore();
        }
    }
}
