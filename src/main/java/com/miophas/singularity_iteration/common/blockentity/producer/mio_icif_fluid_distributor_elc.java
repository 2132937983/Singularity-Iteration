package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import net.minecraft.network.chat.Component;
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

import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;
import com.miophas.singularity_iteration.common.block.mio_icif_entity_block;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.fluid.SidedFluidHandler;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.sync.ClientSyncThrottle;

@SuppressWarnings("null")
public class mio_icif_fluid_distributor_elc extends AbstractProcessingMachineBlockEntity implements BlockEntityCapabilities.FluidOwner {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .fluidInput(1)
        .fluidOutput(1)
        .build();

    public static final int FLUID_INPUT_SLOT = 0;
    public static final int FLUID_OUTPUT_SLOT = 1;

    public static final long DEFAULT_CAPACITY = 0L;
    public static final long DEFAULT_MAX_RECEIVE = 0L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_COOK_TIME = 10;
    public static final long DEFAULT_ENERGY_PER_TICK = 0L;
    public static final int FLUID_TANK_CAPACITY = 1000;

    private boolean active = false;
    private final FluidTank fluidTank = new FluidTank(FLUID_TANK_CAPACITY);

    public boolean isActive() {
        return active;
    }

    public void toggleMode() { setActive(!active); }

    /** True: from the other sides to the front; false: from the front to the other sides. */
    public void setActive(boolean on) {
        if (on == active) return;
        active = on;
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState oldState = getBlockState();
            BlockState newState = oldState.setValue(StandardMachineBlock.LIT, active);
            level.setBlockAndUpdate(worldPosition, newState);
            level.sendBlockUpdated(worldPosition, oldState, newState, 3);
            invalidateCapabilities();   // which sides take and give has changed
        }
    }

    public FluidTank getFluidTank() {
        return fluidTank;
    }

    private boolean isInputSide(@org.jetbrains.annotations.Nullable Direction side) {
        if (side == null) return true;
        Direction facing = getFacing();
        if (active) {
            return side != facing;
        } else {
            return side == facing;
        }
    }

    @Override
    public IFluidHandler getFluidHandlerCapability(@org.jetbrains.annotations.Nullable Direction side) {
        if (isInputSide(side)) {
            return new SidedFluidHandler(fluidTank, true, false);
        }
        return null;
    }

    public Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(mio_icif_entity_block.FACING)) {
            return state.getValue(mio_icif_entity_block.FACING);
        }
        return Direction.NORTH;
    }

    public mio_icif_fluid_distributor_elc(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.FLUID_DISTRIBUTOR_ELC.get(),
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
        active = s.io("active", active, StateIO.SYNC);
        s.beside(tag -> fluidTank.writeToNBT(s.registries(), tag), tag -> fluidTank.readFromNBT(s.registries(), tag), StateIO.SYNC);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{FLUID_INPUT_SLOT, FLUID_OUTPUT_SLOT};
    }

    @Override
    protected boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == FLUID_INPUT_SLOT) return stack.getCapability(Capabilities.FluidHandler.ITEM) != null;
        return false;
    }

    @Override
    protected boolean canWork() {
        return true;
    }

    @Override
    protected void doWork() {
        int oldFluidAmount = fluidTank.getFluidAmount();

        processInputSlot();

        int before = fluidTank.getFluidAmount();
        FluidStack held = fluidTank.getFluid().copyWithAmount(1);
        if (before > 0) {
            moveFluid();
        }
        if (fluidTank.getFluidAmount() < before && level != null) {
            movedAt = level.getGameTime();
            moved = held;
        }

        // 坌步浝体状思到客户端（原版水的纹睆坯以坳时渲染，但自定义浝体需覝手动坌步）
        if (fluidTank.getFluidAmount() != oldFluidAmount) {
            // 0.1.10.10 (D1/D4): save mark and a throttled update (was: every tick while fluid flows)
            TickMarks.saved(this);
            if (level != null && !level.isClientSide) ClientSyncThrottle.request(this);
        }
    }

    /** One container from the input slot, filled from the tank, goes to the output slot (IC2's processFromTank). */
    private void processInputSlot() {
        ContainerToTank.fillOne(itemHandler, FLUID_INPUT_SLOT, FLUID_OUTPUT_SLOT, fluidTank);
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
        out.choice("setting.mio_icif.fluid_distributor_mode", active ? 1 : 0, 0, 2, i -> setActive(i == 1),
            i -> Component.translatable("gui.mio_icif.fluid_distributor.mode_" + (i == 1 ? "concentrate" : "distribute")));
    }

    /** It needs no energy; it waits for fluid or for a neighbour that takes it. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        out.removeIf(p -> p.cause() == Cause.NO_POWER);
        if (level == null || level.getGameTime() - movedAt <= 20) return;
        if (fluidTank.isEmpty()) out.add(MachineProblem.of(Cause.NO_FLUID));
        else if (!anyTaker()) out.add(MachineProblem.of(Cause.NO_TAKER).about(Explain.about("fluid_taker")));
    }

    /** Whether a neighbour on an output side takes the fluid of the tank now: the front when concentrating, else the other sides. */
    private boolean anyTaker() {
        Direction facing = getFacing();
        for (Direction dir : Direction.values()) {
            if ((dir == facing) != active) continue;
            IFluidHandler target = getAdjacentFluidHandler(worldPosition.relative(dir), dir.getOpposite());
            if (target != null && target.fill(fluidTank.getFluid().copy(), IFluidHandler.FluidAction.SIMULATE) > 0) return true;
        }
        return false;
    }

    private void moveFluid() {
        if (active) {
            Direction facing = getFacing();
            IFluidHandler target = getAdjacentFluidHandler(worldPosition.relative(facing), facing.getOpposite());
            if (target != null) {
                FluidStack fluid = fluidTank.getFluid();
                int amount = target.fill(fluid, IFluidHandler.FluidAction.SIMULATE);
                if (amount > 0) {
                    FluidStack drained = fluidTank.drain(amount, IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty()) {
                        target.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            }
        } else {
            Map<Direction, IFluidHandler> acceptingNeighbors = new EnumMap<>(Direction.class);
            int acceptedVolume = 0;
            Direction facing = getFacing();

            for (Direction dir : Direction.values()) {
                if (dir == facing) continue;
                IFluidHandler target = getAdjacentFluidHandler(worldPosition.relative(dir), dir.getOpposite());
                if (target != null) {
                    FluidStack fluid = fluidTank.getFluid();
                    int amount = target.fill(fluid, IFluidHandler.FluidAction.SIMULATE);
                    if (amount > 0) {
                        acceptingNeighbors.put(dir, target);
                        acceptedVolume += amount;
                    }
                }
            }

            while (!acceptingNeighbors.isEmpty()) {
                int amount = Math.min(acceptedVolume, fluidTank.getFluidAmount());
                if (amount <= 0) break;
                amount /= acceptingNeighbors.size();

                if (amount > 0) {
                    Iterator<Map.Entry<Direction, IFluidHandler>> it = acceptingNeighbors.entrySet().iterator();
                    while (it.hasNext()) {
                        Map.Entry<Direction, IFluidHandler> entry = it.next();
                        IFluidHandler target = entry.getValue();
                        FluidStack fluid = fluidTank.getFluid();
                        if (fluid.isEmpty()) break;
                        FluidStack copy = fluid.copy();
                        copy.setAmount(Math.min(amount, fluid.getAmount()));
                        int cAmount = target.fill(copy, IFluidHandler.FluidAction.EXECUTE);
                        fluidTank.drain(cAmount, IFluidHandler.FluidAction.EXECUTE);
                        acceptedVolume -= cAmount;
                        if (cAmount < copy.getAmount()) it.remove();
                    }
                    continue;
                }

                for (Map.Entry<Direction, IFluidHandler> entry : acceptingNeighbors.entrySet()) {
                    IFluidHandler target = entry.getValue();
                    FluidStack fluid = fluidTank.getFluid();
                    if (fluid.isEmpty()) break;
                    FluidStack copy = fluid.copy();
                    copy.setAmount(Math.min(acceptedVolume, fluid.getAmount()));
                    if (copy.getAmount() <= 0) break;
                    int cAmount = target.fill(copy, IFluidHandler.FluidAction.EXECUTE);
                    fluidTank.drain(cAmount, IFluidHandler.FluidAction.EXECUTE);
                    acceptedVolume -= cAmount;
                }
                break;
            }
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_fluid_distributor_elc blockEntity) {
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        boolean shouldBeLit = blockEntity.active;
        if (state.getValue(StandardMachineBlock.LIT) != shouldBeLit) {
            level.setBlock(pos, state.setValue(StandardMachineBlock.LIT, shouldBeLit), 3);
        }
    }

    /** 0.1.11.448: it works while fluid moves; the block state shows its mode. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(level != null && level.getGameTime() - movedAt <= 20);
        out.fluid(fluidTank.isEmpty() ? moved : fluidTank.getFluid());
    }
}