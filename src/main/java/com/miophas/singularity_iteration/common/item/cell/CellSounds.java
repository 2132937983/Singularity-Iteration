// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.cell;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.prefab.fluid.FluidContainerInteraction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.451: the one sound of a fluid cell that is filled or emptied, in the world, at a tank or from a dispenser. */
public final class CellSounds {
    private CellSounds() {}

    /** A fluid above this (K) hisses when it is poured out: lava, superheated steam. */
    private static final int HOT = 600;

    /** @param self the player whose own client does the same and plays it there; null: the server lets everybody near hear it */
    public static void filled(Level level, @Nullable Player self, BlockPos pos) { play(level, self, pos, mio_icif_sounds.CELL_FILL); }

    /** @param self as for {@link #filled} */
    public static void emptied(Level level, @Nullable Player self, BlockPos pos, Fluid fluid) {
        play(level, self, pos, fluid.getFluidType().getTemperature() > HOT ? mio_icif_sounds.CELL_HOT : mio_icif_sounds.CELL_EMPTY);
    }

    private static void play(Level level, @Nullable Player self, BlockPos pos, Supplier<SoundEvent> sound) {
        level.playSound(self, pos, sound.get(), SoundSource.BLOCKS, 1.0F, 0.95F + level.random.nextFloat() * 0.1F);
    }

    /** One cell at a time and filled first, as {@link FluidUtil#interactWithFluidHandler} does it, without the sound of a bucket. */
    public static boolean interactOne(Player player, InteractionHand hand, @Nullable IFluidHandler tank, BlockPos pos) {
        ItemStack held = player.getItemInHand(hand);
        if (tank == null) return false;
        FluidStack before = mio_icif_cells.getCellFluid(held).copy();
        FluidActionResult done = FluidUtil.tryFillContainer(held, tank, Integer.MAX_VALUE, null, true);
        boolean filled = done.isSuccess();
        if (!filled) done = FluidUtil.tryEmptyContainer(held, tank, Integer.MAX_VALUE, null, true);
        if (!done.isSuccess()) return false;
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
            if (held.isEmpty()) player.setItemInHand(hand, done.getResult());
            else ItemHandlerHelper.giveItemToPlayer(player, done.getResult());
        }
        if (player.level().isClientSide) return true;
        if (filled) filled(player.level(), null, pos);
        else emptied(player.level(), null, pos, before.getFluid());
        return true;
    }

    /** {@link FluidContainerInteraction#interact}, heard when the container is a cell (a whole stack sounds once). */
    public static boolean interact(Player player, InteractionHand hand, @Nullable IFluidHandler tank, BlockPos pos) {
        ItemStack held = player.getItemInHand(hand);
        boolean cell = mio_icif_cells.isFluidCell(held), single = held.getCount() == 1;
        FluidStack before = mio_icif_cells.getCellFluid(held).copy();
        if (!FluidContainerInteraction.interact(player, hand, tank)) return false;
        if (!cell || player.level().isClientSide) return true;
        if (before.isEmpty() || single && mio_icif_cells.getCellFluid(player.getItemInHand(hand)).getAmount() > before.getAmount()) filled(player.level(), null, pos);
        else emptied(player.level(), null, pos, before.getFluid());
        return true;
    }
}
