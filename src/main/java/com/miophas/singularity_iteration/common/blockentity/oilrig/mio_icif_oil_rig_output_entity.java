package com.miophas.singularity_iteration.common.blockentity.oilrig;

import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;

@SuppressWarnings("null")
public class mio_icif_oil_rig_output_entity extends StatefulBlockEntity implements BlockEntityCapabilities.FluidOwner {

    private static final int TANK_CAPACITY = 128000;

    private final FluidTank fluidTank = new FluidTank(TANK_CAPACITY);

    public mio_icif_oil_rig_output_entity(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.OIL_RIG_OUTPUT.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_oil_rig_output_entity blockEntity) {
        if (level.isClientSide()) return;
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.tank", TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        OilRigCoreBlockEntity.explainModule(this, out);
    }

    public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
        return fluidTank.fill(resource, action);
    }

    public FluidStack drain(int maxDrain, IFluidHandler.FluidAction action) {
        return fluidTank.drain(maxDrain, action);
    }

    public FluidStack getFluid() {
        return fluidTank.getFluid();
    }

    public int getFluidAmount() {
        return fluidTank.getFluidAmount();
    }

    public int getFluidCapacity() {
        return fluidTank.getCapacity();
    }

    public int getFluidProgress() {
        if (fluidTank.getCapacity() <= 0) return 0;
        return (fluidTank.getFluidAmount() * 100) / fluidTank.getCapacity();
    }

    @Nullable
    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return fluidTank;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("fluidTank", fluidTank);
    }

}