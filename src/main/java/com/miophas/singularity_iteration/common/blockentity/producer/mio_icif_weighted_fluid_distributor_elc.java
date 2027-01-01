package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.settings.SideSettings;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.menu.producer.WeightedFluidDistributorElcMenu;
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

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.fluid.SidedFluidHandler;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import net.neoforged.neoforge.items.IItemHandler;

@SuppressWarnings("null")
public class mio_icif_weighted_fluid_distributor_elc extends AbstractProcessingMachineBlockEntity implements BlockEntityCapabilities.FluidOwner, PriorityDistributor {

    /**
 * 加权流体分配机方块实体
 * 参考IC2: 使用 FLUID_INPUT/FLUID_OUTPUT 槽类型(原版继承父类InvSlotConsumableLiquidByTank/InvSlotOutput)
 */
    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .fluidInput(1)
        .fluidOutput(1)
        .build();

    public static final long DEFAULT_CAPACITY = 0L;
    public static final long DEFAULT_MAX_RECEIVE = 0L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_COOK_TIME = 1;
    public static final long DEFAULT_ENERGY_PER_TICK = 0L;
    // 参考IC2: 高级流体分配机继承自流体分配机的1000mB液槽 (原版TileEntityWeightedFluidDistributor继承父类1000mB)
    public static final int FLUID_TANK_CAPACITY = 1000;

    private final FluidTank fluidTank = new FluidTank(FLUID_TANK_CAPACITY);
    private List<Direction> priority = new ArrayList<>();

    public mio_icif_weighted_fluid_distributor_elc(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.WEIGHTED_FLUID_DISTRIBUTOR_ELC.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_COOK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.beside(tag -> fluidTank.writeToNBT(s.registries(), tag), tag -> fluidTank.readFromNBT(s.registries(), tag), StateIO.SYNC);
        s.order("priority", priority, StateIO.SYNC);
        if (s.loading()) priority.remove(getFacing());
    }

    public FluidTank getFluidTank() {
        return fluidTank;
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
        if (side == facing) {
            return new SidedFluidHandler(fluidTank, true, false);
        }
        if (priority.contains(side)) {
            return new SidedFluidHandler(fluidTank, false, true);
        }
        return null;
    }

    public List<Direction> getPriority() {
        return priority;
    }

    public void setPriority(List<Direction> priorities) {
        Direction facing = getFacing();
        List<Direction> next = new ArrayList<>();
        for (Direction side : priorities) if (side != facing && !next.contains(side)) next.add(side);
        if (next.equals(priority)) return;
        priority.clear();
        priority.addAll(next);
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState oldState = getBlockState();
            level.sendBlockUpdated(worldPosition, oldState, oldState, 3);
            invalidateCapabilities();   // a side gives only while it is in the list
        }
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{0, 1};
    }

    @Override
    protected boolean isItemValidForSlot(int slot, ItemStack stack) {
        // FLUID_INPUT(0): 仅接受流体容器 FLUID_OUTPUT(1): 允许外部插入
        if (slot == 0) return stack.getCapability(Capabilities.FluidHandler.ITEM) != null;
        return false;
    }

    @Override
    protected boolean canWork() {
        if (energyStorage.getAmount() < energyPerTick) return false;
        return !priority.isEmpty() || hasFluidContainerToProcess();
    }

    private boolean hasFluidContainerToProcess() {
        IItemHandler handler = getItemHandler();
        ItemStack inputStack = handler.getStackInSlot(WeightedFluidDistributorElcMenu.FLUID_INPUT_SLOT);
        if (inputStack.isEmpty()) return false;
        return inputStack.getCapability(Capabilities.FluidHandler.ITEM) != null;
    }

    /** One empty container from the input slot, filled from the tank, goes to the output slot (IC2's processFromTank). */
    private void processFluidContainer() {
        var container = itemHandler.getStackInSlot(WeightedFluidDistributorElcMenu.FLUID_INPUT_SLOT).getCapability(Capabilities.FluidHandler.ITEM);
        if (container == null || !container.getFluidInTank(0).isEmpty()) return;
        ContainerToTank.fillOne(itemHandler,
            WeightedFluidDistributorElcMenu.FLUID_INPUT_SLOT, WeightedFluidDistributorElcMenu.FLUID_OUTPUT_SLOT, fluidTank);
    }

    /** Game time of the last fluid that went out (not saved): the tank is often empty right after it. */
    private long movedAt = Long.MIN_VALUE / 2;
    /** 0.1.11.457: and what it was, for the window. */
    private FluidStack moved = FluidStack.EMPTY;

    /** It uses no energy. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.without("spec.mio_icif.voltage_in", "spec.mio_icif.input", "spec.mio_icif.storage");
        out.main("spec.mio_icif.tank", FLUID_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** It takes no energy and has no upgrades. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority").without("setting.mio_icif.overclock");
        SideSettings.order(out, priority, this::setPriority);
    }

    /** It needs no energy; it waits for its output sides, for fluid or for a neighbour that takes it. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        out.removeIf(p -> p.cause() == Cause.NO_POWER);
        if (level == null || level.getGameTime() - movedAt <= 20) return;
        if (priority.isEmpty()) {
            if (!hasFluidContainerToProcess()) out.add(MachineProblem.of(Cause.SETTING).about(Explain.about("output_sides")));
        } else if (fluidTank.isEmpty()) out.add(MachineProblem.of(Cause.NO_FLUID));
        else if (!anyTaker()) out.add(MachineProblem.of(Cause.NO_TAKER).about(Explain.about("fluid_taker")));
    }

    /** Whether a neighbour on a chosen side takes the fluid of the tank now. */
    private boolean anyTaker() {
        for (Direction dir : priority) {
            IFluidHandler target = getAdjacentFluidHandler(worldPosition.relative(dir), dir.getOpposite());
            if (target != null && target.fill(fluidTank.getFluid().copy(), IFluidHandler.FluidAction.SIMULATE) > 0) return true;
        }
        return false;
    }

    @Override
    protected void doWork() {
        processFluidContainer();

        boolean didWork = false;
        if (fluidTank.getFluidAmount() > 0) for (Direction dir : priority) {
            IFluidHandler target = getAdjacentFluidHandler(worldPosition.relative(dir), dir.getOpposite());
            if (target == null) continue;

            FluidStack toDrain = fluidTank.getFluid().copy();
            int filled = target.fill(toDrain, IFluidHandler.FluidAction.SIMULATE);
            if (filled > 0) {
                FluidStack drained = fluidTank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty()) {
                    target.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    didWork = true;
                    if (level != null) movedAt = level.getGameTime();
                    moved = toDrain;
                }
                if (fluidTank.getFluidAmount() <= 0) break;
            }
        }

        if (getBlockState().getValue(StandardMachineBlock.LIT) != didWork) {
            if (level != null && !level.isClientSide) {
                BlockState oldState = getBlockState();
                BlockState newState = oldState.setValue(StandardMachineBlock.LIT, didWork);
                level.setBlockAndUpdate(worldPosition, newState);
                level.sendBlockUpdated(worldPosition, oldState, newState, 3);
            }
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_weighted_fluid_distributor_elc blockEntity) {
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
    }

    /** 0.1.11.448: it works while fluid moves; the block state shows its mode. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(level != null && level.getGameTime() - movedAt <= 20);
        out.fluid(fluidTank.isEmpty() ? moved : fluidTank.getFluid());
    }
}