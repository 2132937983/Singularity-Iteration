package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import net.minecraft.network.chat.Component;

@SuppressWarnings("null")
public class mio_icif_large_fabricator_tank_entity extends MultiblockEnergyPart implements BlockEntityCapabilities.FluidOwner {

    private static final long BUFFER_CAPACITY = 0L;
    private static final ICableTier MAX_TIER =
        MioIcifAPI.instance().getEnergyNetAPI().getCableTier("max");

    public static final int TANK_CAPACITY = 128000;

    protected final FluidTank uuMatterTank;

    public mio_icif_large_fabricator_tank_entity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.LARGE_FABRICATOR_TANK.get(), BUFFER_CAPACITY, 0, 0, MAX_TIER);
        this.uuMatterTank = new FluidTank(TANK_CAPACITY, fluidStack ->
            fluidStack.getFluid() == mio_icif_fluids.UUMATTER.get());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_large_fabricator_tank_entity blockEntity) {
        if (level.isClientSide()) return;
    }

    public FluidTank getUuMatterTank() {
        return uuMatterTank;
    }

    @Override
    @Nullable
    public BlockEntity getJadeDisplayTarget() {
        return null;
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.tank", TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** The input modules are the load, not this block. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** What the core says; super finds no core, because Jade shows none for this module. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        out.removeIf(p -> p.cause() == MachineProblem.Cause.STRUCTURE);
        mio_icif_large_fabricator_core_entity.explainModule(this, out);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.large_fabricator_tank");
    }

    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return uuMatterTank;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("UuMatterTank", uuMatterTank);
    }

}