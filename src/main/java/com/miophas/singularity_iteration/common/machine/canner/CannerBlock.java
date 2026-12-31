// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.canner;

import net.minecraft.world.level.material.Fluid;
import com.miophas.singularity_iteration.common.item.cell.CellSounds;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.machine.StandardMachines;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** The canner's block: a sneaking player moves fluid by hand, on the left side with the input tank, on the right with the output tank. */
@SuppressWarnings("null")
public final class CannerBlock extends StandardMachineBlock {
    public static final BooleanProperty HAS_FLUID = BooleanProperty.create("has_fluid");
    public static final MapCodec<CannerBlock> CODEC = simpleCodec(CannerBlock::new);
    private static final int UNIT = 1000;

    public CannerBlock(Properties properties) { super(StandardMachines.CANNER, properties); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    /** Left and right as seen from the front; a click on another side counts by its half, the exact centre is the output. */
    private static boolean isLeftSide(Direction facing, BlockPos pos, BlockHitResult hit) {
        Direction left = facing.getClockWise();
        if (hit.getDirection() == left) return true;
        if (hit.getDirection() == left.getOpposite()) return false;
        Vec3 offset = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        return offset.x * left.getStepX() + offset.z * left.getStepZ() > 0.0D;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof CannerBlockEntity canner)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!player.isShiftKeyDown() || stack.isEmpty()) {
            player.openMenu(canner);
            return ItemInteractionResult.SUCCESS;
        }
        FluidTank tank = isLeftSide(state.getValue(FACING), pos, hit) ? canner.getInputFluidTank() : canner.getOutputFluidTank();
        boolean cell = mio_icif_cells.isFluidCell(stack);
        Fluid content = mio_icif_cells.getCellFluid(stack).getFluid();
        boolean filled = tank.getFluidAmount() >= UNIT && isEmptyContainer(stack) && fill(tank, player, hand, stack);
        ItemInteractionResult result = filled ? ItemInteractionResult.SUCCESS : empty(tank, player, hand, stack);
        if (result == ItemInteractionResult.SUCCESS) {
            canner.setChanged();
            if (!cell) level.playSound(null, pos, filled ? SoundEvents.BUCKET_FILL : SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            else if (filled) CellSounds.filled(level, null, pos);
            else CellSounds.emptied(level, null, pos, content);
        }
        return result;
    }

    private static boolean isEmptyContainer(ItemStack stack) {
        return mio_icif_cells.isEmptyCell(stack)
            || FluidUtil.getFluidContained(stack).filter(f -> !f.isEmpty()).isEmpty() && FluidUtil.getFluidHandler(stack).isPresent();
    }

    /** Fills the held container from the tank; of a stack of cells, as many as the tank has fluid for. */
    private static boolean fill(FluidTank tank, Player player, InteractionHand hand, ItemStack stack) {
        ItemStack cell = mio_icif_cells.isEmptyCell(stack) ? mio_icif_cells.getFilledCellForFluidStack(tank.getFluid().getFluid()) : ItemStack.EMPTY;
        if (!cell.isEmpty()) {
            int cells = Math.min(Math.min(stack.getCount(), cell.getMaxStackSize()), tank.getFluidAmount() / UNIT);
            tank.drain(cells * UNIT, IFluidHandler.FluidAction.EXECUTE);
            give(player, hand, stack, cells, cell.copyWithCount(cells));
            return true;
        }
        var container = FluidUtil.getFluidHandler(stack.copyWithCount(1));
        if (container.isEmpty() || !ContainerToTank.fillCopiedContainer(tank, container.get(), UNIT)) return false;
        give(player, hand, stack, 1, container.get().getContainer());
        return true;
    }

    /** Empties the held container into the tank; works on a copy, so nothing is lost when the tank refuses. */
    private static ItemInteractionResult empty(FluidTank tank, Player player, InteractionHand hand, ItemStack stack) {
        ItemStack left;
        boolean moved;
        if (mio_icif_cells.isFluidCell(stack)) {
            FluidStack content = mio_icif_cells.getCellFluid(stack);
            left = mio_icif_cells.getEmptyCellForStack(stack);
            moved = !content.isEmpty() && !left.isEmpty() && ContainerToTank.fillOwnedTank(tank, content);
        } else {
            var container = FluidUtil.getFluidHandler(stack.copyWithCount(1));
            if (container.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            moved = ContainerToTank.emptyCopiedContainer(tank, container.get());
            left = container.get().getContainer();
        }
        if (!moved) return ItemInteractionResult.FAIL;
        give(player, hand, stack, 1, left);
        return ItemInteractionResult.SUCCESS;
    }

    /** Takes {@code used} items of the hand and gives {@code result}; a creative player keeps what is in the hand. */
    private static void give(Player player, InteractionHand hand, ItemStack stack, int used, ItemStack result) {
        if (player.getAbilities().instabuild) return;
        if (stack.getCount() == 1) {
            player.setItemInHand(hand, result);
            return;
        }
        stack.shrink(used);
        if (!result.isEmpty() && !player.getInventory().add(result)) player.drop(result, false);
    }
}
