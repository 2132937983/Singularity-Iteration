// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.menu.generator.SteamTurbineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.energy.SteamPhysics;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;

/**
 * 0.1.10.36: the steam turbine, the EU end of the steam reactor (IC2 Classic's steam turbine: at most 128 mB of steam a tick,
 * 64 EU/t, about 2 mB of steam per EU). 0.1.11.455: 96 EU/t, {@link #YIELD} times the EU of each mB. It is the semifluid generator with steam for fuel: the same tank, cell slots, battery
 * slot, screen and grid behaviour (it turns steam into EU only while its buffer has room), at MV.
 */
public class mio_icif_steam_turbine extends mio_icif_Semifluid_generator {
    public static final int STEAM_CAPACITY = 16_000;
    /** mB of steam per EU. */
    public static final double STEAM_PER_EU = 1.6;
    public static final long MAX_OUTPUT = 96L;
    /** EU of a mB of steam against what the enthalpy model gave before 0.1.11.455. */
    public static final double YIELD = 1.25;
    public static final long ENERGY_CAPACITY = 32_000L;
    /** 0.1.11.16: fuel is planned in units of 40 mB (EU per unit from the enthalpy drop, a whole number; 10 mB rounded it by up to 10 %). */
    public static final int MB_PER_UNIT = 40;

    // ---- 0.1.11.16: the enthalpy model (SteamPhysics) -----------------------------------------------------------------
    /** The exhaust goes to a working condenser beside it this tick (back pressure 0.1 bar) instead of the air (1 bar). */
    private boolean condensing;
    /** mB of exhaust the condenser took / mB vented on the last burning tick (for the screen). */
    private int lastCondensed, lastVented;

    public boolean isCondensing() { return condensing; }
    public int getLastCondensed() { return lastCondensed; }
    public int getLastVented() { return lastVented; }
    /** The steam in the tank; null without. */
    public @Nullable SteamPhysics.State inlet() { return fuelTank.isEmpty() ? null : stateOf(fuelTank.getFluid().getFluid()); }
    /** EU/t of the steam that went through in the last tick. */
    public double lastOutput() { return (lastCondensed + lastVented) * euPerMb() * outputScale(); }

    /** The steam state of a fluid (null for anything else). */
    public static SteamPhysics.State stateOf(@Nullable Fluid fluid) {
        return steam(fluid) ? SteamPhysics.STEAM
            : superheated(fluid) ? SteamPhysics.SUPERHEATED : null;
    }

    public double backPressure() {
        return condensing ? SteamPhysics.VACUUM : SteamPhysics.ATMOSPHERE;
    }

    /** EU per mB of the steam in the tank now, as paid. */
    public double euPerMb() {
        if (fuelTank.isEmpty()) return 0;
        var value = fuelValue(fuelTank.getFluid().getFluid());
        return value == null ? 0 : value.energyPerMb() / (double) MB_PER_UNIT;
    }

    @Override
    protected void beforeBurn() {
        burnCondenser = condenser();
        vacuumShare = 0;
        if (burnCondenser != null) {
            // 0.1.11.455: only the exhaust that the condenser has room for expands to its vacuum (room for 1 mB counted for all of it)
            int flow = (int) Math.clamp(fuelTank.getFluidAmount(), 1, 4L * MB_PER_UNIT);
            vacuumShare = burnCondenser.fill(new FluidStack(mio_icif_fluids.STEAM.get(), flow), IFluidHandler.FluidAction.SIMULATE) / (double) flow;
        }
        condensing = vacuumShare > 0;
        lastCondensed = lastVented = 0;
    }

    /** The share of the exhaust that the condenser takes this tick. */
    private double vacuumShare;
    /** 0.1.11.22: the condenser found this tick (afterBurn reuses it) and the side it was last on. */
    @Nullable private IFluidHandler burnCondenser;
    @Nullable private Direction condenserSide;

    /** A condenser beside it that takes steam now, or null. */
    @Nullable
    private IFluidHandler condenser() {
        if (level == null) return null;
        // 0.1.11.22: try the side the condenser was on first; elsewhere only the block is looked at, and the block
        // entity and its tank only on a condenser (it looked up six block entities twice a tick)
        if (condenserSide != null) {
            IFluidHandler h = condenserOn(condenserSide);
            if (h != null) return h;
            condenserSide = null;
        }
        for (Direction side : Direction.values()) {
            IFluidHandler h = condenserOn(side);
            if (h != null) {
                condenserSide = side;
                return h;
            }
        }
        return null;
    }

    @Nullable
    private IFluidHandler condenserOn(Direction side) {
        var at = worldPosition.relative(side);
        if (!level.isLoaded(at) || !level.getBlockState(at).is(mio_icif_blocks.CONDENSER.get())
                || !(level.getBlockEntity(at) instanceof mio_icif_condenser)) return null;
        IFluidHandler handler = NeighbourCaps.at(this, Capabilities.FluidHandler.BLOCK, at, side.getOpposite());
        if (handler != null && handler.fill(new FluidStack(mio_icif_fluids.STEAM.get(), 1), IFluidHandler.FluidAction.SIMULATE) > 0) return handler;
        return null;
    }

    /** The exhaust (the same mass of low-pressure steam) goes into the condenser; what it cannot take is vented. */
    @Override
    protected void afterBurn(int millibuckets) {
        IFluidHandler handler = condensing ? burnCondenser : null;
        burnCondenser = null;
        int taken = handler == null ? 0 : handler.fill(new FluidStack(mio_icif_fluids.STEAM.get(), millibuckets),
            IFluidHandler.FluidAction.EXECUTE);
        lastCondensed = taken;
        lastVented = millibuckets - taken;
    }

    public mio_icif_steam_turbine(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.STEAM_TURBINE_ENTITY_TYPE.get(), STEAM_CAPACITY, MAX_OUTPUT, ENERGY_CAPACITY, 128L, CableTier.MV);
    }

    public static boolean steam(@Nullable Fluid fluid) {
        return fluid != null && fluid.isSame(mio_icif_fluids.STEAM.get());
    }

    public static boolean superheated(@Nullable Fluid fluid) {
        return fluid != null && fluid.isSame(mio_icif_fluids.SUPERHEATEDSTEAM.get());
    }

    @Override protected boolean acceptsFuel(@Nullable Fluid fluid) { return steam(fluid) || superheated(fluid); }
    /** 0.1.11.16: EU per unit from the enthalpy drop to the back pressure. */
    @Override protected @Nullable SemifluidFuels.GeneratorValue fuelValue(Fluid fluid) {
        var state = stateOf(fluid);
        if (state == null) return null;
        double vented = SteamPhysics.euPerMb(state, SteamPhysics.ATMOSPHERE, SteamPhysics.TURBINE_EFFICIENCY),
            condensed = SteamPhysics.euPerMb(state, SteamPhysics.VACUUM, SteamPhysics.TURBINE_EFFICIENCY);
        double perMb = (vented + (condensed - vented) * vacuumShare) * YIELD;
        return new SemifluidFuels.GeneratorValue(Math.max(1, Math.round(perMb * MB_PER_UNIT)), MAX_OUTPUT);
    }
    @Override protected int millibucketsPerUnit() { return MB_PER_UNIT; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.mio_icif.generator.block_steam_turbine");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SteamTurbineMenu(containerId, playerInventory, this);
    }

    /** A condenser behind it lowers the use of steam. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.without("spec.mio_icif.fuel_tank");
        out.main("spec.mio_icif.output", ratedOutput(), SpecSheet.Unit.EU_PER_TICK);
        double units = MAX_OUTPUT * (double) MB_PER_UNIT;
        out.main("spec.mio_icif.steam_use", units / fuelValue(mio_icif_fluids.STEAM.get()).energyPerMb(), SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.steam_use_hot", units / fuelValue(mio_icif_fluids.SUPERHEATEDSTEAM.get()).energyPerMb(), SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.steam_tank", STEAM_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** 0.1.11.446: less steam than one unit of {@link #MB_PER_UNIT}. */
    @Override
    protected void explainSource(List<MachineProblem> out) {
        int steam = fuelTank.getFluidAmount();
        if (isBurning() || steam >= MB_PER_UNIT) return;
        MachineProblem problem = noFuel(this, Component.empty());
        out.add(problem.cause() == Cause.OUTPUT_FULL ? problem
            : Explain.noFluid(Explain.name(mio_icif_fluids.STEAM.get()), steam, MB_PER_UNIT).at(FUEL_BUCKET_SLOT));
    }

    /** 0.1.11.448: the flow is the steam that leaves without condensing. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(lastOutput() > 0).load(lastOutput() / MAX_OUTPUT).speed(Math.min(1, 0.5 + lastOutput() / MAX_OUTPUT / 2));
        int steam = getLastCondensed() + getLastVented();
        out.flow(steam > 0 ? (double) getLastVented() / steam : 0);
        out.heat(Double.NaN);   // the coolant of the engine it is built on says nothing here
    }
}
