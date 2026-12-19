package com.miophas.singularity_iteration.core.runtime.fluid;

import com.miophas.singularity_iteration.core.api.fluid.IFluidHandlerAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Implementation of the fluid handler API, over the block capability without a side. It answers on the server only.
 */
public class FluidHandlerAPIImpl implements IFluidHandlerAPI {

    private record Tank(int getTankIndex, FluidStack getFluid, int getCapacity) implements IFluidTankInfo {
        static Tank of(IFluidHandler tanks, int tank) { return new Tank(tank, tanks.getFluidInTank(tank).copy(), tanks.getTankCapacity(tank)); }
        @Override public int getAmount() { return getFluid.getAmount(); }
    }

    private static @Nullable IFluidHandler at(Level world, BlockPos pos) {
        return world.isClientSide ? null : world.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
    }

    /** The tanks at {@code pos} when one of them has the number {@code tank}, else null. */
    private static @Nullable IFluidHandler withTank(Level world, BlockPos pos, int tank) {
        IFluidHandler tanks = at(world, pos);
        return tanks != null && tank >= 0 && tank < tanks.getTanks() ? tanks : null;
    }

    @Override
    public boolean hasFluidHandler(Level world, BlockPos pos) {
        return at(world, pos) != null;
    }

    @Override
    public int getTankCount(Level world, BlockPos pos) {
        IFluidHandler tanks = at(world, pos);
        return tanks == null ? 0 : tanks.getTanks();
    }

    @Override
    public @Nullable IFluidTankInfo getFluidTankInfo(Level world, BlockPos pos, int tank) {
        IFluidHandler tanks = withTank(world, pos, tank);
        return tanks == null ? null : Tank.of(tanks, tank);
    }

    @Override
    public Collection<IFluidTankInfo> getAllFluidTanks(Level world, BlockPos pos) {
        IFluidHandler tanks = at(world, pos);
        return tanks == null ? List.of() : IntStream.range(0, tanks.getTanks()).<IFluidTankInfo>mapToObj(tank -> Tank.of(tanks, tank)).toList();
    }

    /** {@code IFluidHandler.fill} names no tank: the block puts the fluid where it belongs; {@code tank} only has to accept it. */
    @Override
    public int fillFluid(Level world, BlockPos pos, int tank, FluidStack fluid, boolean simulate) {
        IFluidHandler tanks = withTank(world, pos, tank);
        return tanks == null || fluid.isEmpty() || !tanks.isFluidValid(tank, fluid) ? 0 : tanks.fill(fluid, action(simulate));
    }

    /** 0.1.11.423: a tank number that does not exist, or an amount of 0 or less, drains nothing (the first one could crash). */
    @Override
    public FluidStack drainFluid(Level world, BlockPos pos, int tank, int maxDrain, boolean simulate) {
        IFluidHandler tanks = withTank(world, pos, tank);
        if (tanks == null || maxDrain <= 0 || tanks.getFluidInTank(tank).isEmpty()) return FluidStack.EMPTY;
        FluidStack held = tanks.getFluidInTank(tank);
        return tanks.drain(held.copyWithAmount(Math.min(maxDrain, held.getAmount())), action(simulate));
    }

    private static FluidAction action(boolean simulate) {
        return simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE;
    }
}
