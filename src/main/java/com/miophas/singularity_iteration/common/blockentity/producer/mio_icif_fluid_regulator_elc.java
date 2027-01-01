package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.common.machine.Explain;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.fluid.SidedFluidHandler;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;

@SuppressWarnings("null")
public class mio_icif_fluid_regulator_elc extends AbstractProcessingMachineBlockEntity implements BlockEntityCapabilities.FluidOwner {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()
        .fluidInput(1)
        .fluidOutput(1)
        .build();

    public static final int BATTERY_SLOT = 0;
    public static final int FLUID_INPUT_SLOT = 1;
    public static final int FLUID_OUTPUT_SLOT = 2;

    public static final long DEFAULT_CAPACITY = 10000L;
    public static final long DEFAULT_MAX_RECEIVE = 512L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_COOK_TIME = 1;
    public static final long DEFAULT_ENERGY_PER_TICK = 0L;
    public static final int FLUID_TANK_CAPACITY = 10000;
    public static final int MAX_FLOW_RATE = 1000;
    public static final int ENERGY_PER_OPERATION = 5;   // 10 before 0.1.11.455
    public static final int TICK_RATE = 20;

    private int outputmb = 0;
    private int mode = 0;
    private int updateTicker = 0;
    private boolean newActive = false;

    private final FluidTank fluidTank = new FluidTank(FLUID_TANK_CAPACITY);

    public int getOutputmb() {
        return outputmb;
    }

    public int getMode() {
        return mode;
    }

    public FluidTank getFluidTank() {
        return fluidTank;
    }

    public void onNetworkEvent(int event) {
        if (event == 1001 || event == 1002) setMode(event == 1001 ? 1 : 0);
        else setOutputmb(outputmb + event);
    }

    /** The flow in mB, a second or a tick ({@link #setMode}). */
    public void setOutputmb(int mb) {
        int next = Math.clamp(mb, 0, MAX_FLOW_RATE);
        if (next == outputmb) return;
        outputmb = next;
        setChanged();
    }

    /** 1: the flow counts for a tick; any other value: for a second. */
    public void setMode(int value) {
        int next = value == 1 ? 1 : 0;
        if (next == mode) return;
        mode = next;
        setChanged();
    }

    /** It pays for each time that it passes fluid on. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.flow", MAX_FLOW_RATE, SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.main("spec.mio_icif.per_operation", ENERGY_PER_OPERATION, SpecSheet.Unit.EU);
        out.detail("spec.mio_icif.tank", FLUID_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** It has no upgrades. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
        out.number("setting.mio_icif.flow_rate", outputmb, 0, 0, MAX_FLOW_RATE, v -> setOutputmb((int) v), v -> Component.literal(Quantity.fluid(v)));
        out.choice("setting.mio_icif.flow_rate_unit", mode == 1 ? 1 : 0, 0, 2, this::setMode,
            i -> Component.translatable("gui.mio_icif.fluid_regulator." + (i == 1 ? "per_tick" : "per_second")));
    }

    public Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(mio_icif_entity_block.FACING)) {
            return state.getValue(mio_icif_entity_block.FACING);
        }
        return Direction.NORTH;
    }

    @Override
    public IFluidHandler getFluidHandlerCapability(@org.jetbrains.annotations.Nullable Direction side) {
        if (side == null) return fluidTank;
        Direction facing = getFacing();
        if (side == facing) return null;
        return new SidedFluidHandler(fluidTank, true, false);
    }

    public mio_icif_fluid_regulator_elc(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.FLUID_REGULATOR_ELC.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_COOK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.EV);
        this.updateTicker = (int) (Math.random() * TICK_RATE);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        outputmb = s.io("outputmb", outputmb, StateIO.SYNC);
        mode = s.io("mode", mode, StateIO.SYNC);
        s.beside(tag -> fluidTank.writeToNBT(s.registries(), tag), tag -> fluidTank.readFromNBT(s.registries(), tag), StateIO.SYNC);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{BATTERY_SLOT};
    }

    @Override
    protected boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == BATTERY_SLOT) return isBattery(stack);
        if (slot == FLUID_INPUT_SLOT) return stack.getCapability(Capabilities.FluidHandler.ITEM) != null;
        return false;
    }

    @Override
    protected boolean canWork() {
        return true;
    }

    @Override
    protected void doWork() {
        processInputSlot();

        if (updateTicker++ % TICK_RATE != 0 && mode == 0) return;

        newActive = work();
        if (getBlockState().getValue(StandardMachineBlock.LIT) != newActive) {
            if (level != null && !level.isClientSide) {
                BlockState oldState = getBlockState();
                BlockState newState = oldState.setValue(StandardMachineBlock.LIT, newActive);
                level.setBlockAndUpdate(worldPosition, newState);
                level.sendBlockUpdated(worldPosition, oldState, newState, 3);
            }
        }
    }

    /** The conditions of {@link #work}; {@code newActive}: the last push moved fluid. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        out.removeIf(p -> p.cause() == Cause.NO_POWER);   // it pays for each push, not for each tick
        if (newActive) return;
        if (outputmb == 0) out.add(MachineProblem.of(Cause.SETTING).about(Explain.about("flow_rate")));
        long stored = energyStorage.getAmount();
        if (stored < ENERGY_PER_OPERATION) out.add(MachineProblem.of(Cause.NO_POWER).amount(stored, ENERGY_PER_OPERATION, MachineProblem.Unit.EU));
        if (fluidTank.isEmpty()) out.add(MachineProblem.of(Cause.NO_FLUID));
        else if (outputmb > 0) {
            Direction facing = getFacing();
            IFluidHandler target = getAdjacentFluidHandler(worldPosition.relative(facing), facing.getOpposite());
            if (target == null || target.fill(fluidTank.drain(outputmb, IFluidHandler.FluidAction.SIMULATE), IFluidHandler.FluidAction.SIMULATE) <= 0)
                out.add(MachineProblem.of(Cause.NO_TAKER).about(Explain.about("fluid_taker")));
        }
    }

    private boolean work() {
        if (outputmb == 0) return false;
        if (energyStorage.getAmount() < ENERGY_PER_OPERATION) return false;
        if (fluidTank.getFluidAmount() <= 0) return false;

        Direction facing = getFacing();
        IFluidHandler target = getAdjacentFluidHandler(worldPosition.relative(facing), facing.getOpposite());
        if (target == null) return false;

        FluidStack toDrain = fluidTank.drain(outputmb, IFluidHandler.FluidAction.SIMULATE);
        if (toDrain.isEmpty()) return false;

        int amount = target.fill(toDrain, IFluidHandler.FluidAction.SIMULATE);
        if (amount <= 0) return false;

        FluidStack drained = fluidTank.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        if (!drained.isEmpty()) {
            target.fill(drained, IFluidHandler.FluidAction.EXECUTE);
            apiUseEnergy(ENERGY_PER_OPERATION, false);
            return true;
        }
        return false;
    }

    /**
     * IC2 {@code wasserinputSlot.processIntoTank}: one whole container goes into the tank and its emptied
     * container (the item handler's {@code getContainer()}, e.g. an empty cell) to the output slot, only
     * when both fit. It used to move the fluid first and put a copy of the full container out, so a cell
     * that its handler empties as a copy (every SI cell) gave its fluid again and again.
     */
    private void processInputSlot() {
        ItemStack input = itemHandler.getStackInSlot(FLUID_INPUT_SLOT);
        if (input.isEmpty()) return;
        var container = input.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        if (container == null) return;
        FluidStack content = container.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
        if (content.isEmpty()) return;
        ItemStack emptied = container.getContainer();
        if (emptied.isEmpty()) {
            // the container is used up with its fluid
            if (ContainerToTank.fillOwnedTank(fluidTank, content)) {
                itemHandler.setStackInSlot(FLUID_INPUT_SLOT, input.copyWithCount(input.getCount() - 1));
            }
            return;
        }
        ContainerToTank.transfer(itemHandler, FLUID_INPUT_SLOT, FLUID_OUTPUT_SLOT,
            fluidTank, content, emptied);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_fluid_regulator_elc blockEntity) {
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
    }

    /** 0.1.11.456: what is seen in its window. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.fluid(fluidTank.getFluid());
    }
}
