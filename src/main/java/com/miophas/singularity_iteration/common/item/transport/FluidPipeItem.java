package com.miophas.singularity_iteration.common.item.transport;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyTransfer;

import com.miophas.singularity_iteration.common.block.pipe.FluidPipeBlock;
import com.miophas.singularity_iteration.common.blockentity.pipe.FluidPipeBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_fluid;
import com.miophas.singularity_iteration.core.api.transport.PipeSize;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import java.util.List;
import java.util.Map;

public final class FluidPipeItem extends BlockItem {
    private final PipeSize size;
    public FluidPipeItem(Block block, PipeSize size, Item.Properties properties) {
        super(block, properties);
        this.size = size;
    }

    public PipeSize size() { return size; }

    @Override protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        return state == null ? null : state.setValue(FluidPipeBlock.SIZE, size);
    }

    @Override public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (result.consumesAction() && !level.isClientSide() && level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe) {
            var side = context.getClickedFace().getOpposite();
            var adjacent = pos.relative(side);
            if (level.getChunkSource().hasChunk(adjacent.getX() >> 4, adjacent.getZ() >> 4)
                    && (level.getBlockEntity(adjacent) instanceof mio_icif_pipe_fluid
                        || LegacyTransfer.legacyFluid(level.getCapability(Capabilities.Fluid.BLOCK, adjacent, side.getOpposite())) != null)) {
                pipe.unblockDirection(side);
                if (level.getBlockEntity(adjacent) instanceof mio_icif_pipe_fluid other) other.unblockDirection(side.getOpposite());
            }
        }
        return result;
    }

    // There is only one vanilla block -> item mapping; make its fallback deterministic.
    @Override public void registerBlocks(Map<Block, Item> map, Item item) {
        if (size == PipeSize.MEDIUM) super.registerBlocks(map, item);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        var grade = ((FluidPipeBlock) getBlock()).grade();
        tooltipOutput.accept(Component.translatable("tooltip.siteration.fluid_pipe.capacity", grade.capacity(size)));
        tooltipOutput.accept(Component.translatable("tooltip.siteration.fluid_pipe.rate", grade.transferPerTick(size)));
        tooltipOutput.accept(Component.translatable("tooltip.siteration.fluid_pipe.connection"));
    }
}
