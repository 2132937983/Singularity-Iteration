package com.miophas.singularity_iteration.common.blockentity.producer;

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
import net.minecraft.world.level.block.entity.BlockEntityType;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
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
        this(pos, state, mio_icif_block_entities.WEIGHTED_FLUID_DISTRIBUTOR_ELC.get());
    }

    public mio_icif_weighted_fluid_distributor_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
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
        this.priority.clear();
        Direction facing = getFacing();
        for (Direction side : priorities) if (side != facing && !priority.contains(side)) priority.add(side);
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState oldState = getBlockState();
            level.sendBlockUpdated(worldPosition, oldState, oldState, 3);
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

    @Override
    protected void doWork() {
        processFluidContainer();

        if (priority.isEmpty() || fluidTank.getFluidAmount() <= 0) {
            return;
        }

        boolean didWork = false;
        for (Direction dir : priority) {
            IFluidHandler target = getAdjacentFluidHandler(worldPosition.relative(dir), dir.getOpposite());
            if (target == null) continue;

            FluidStack toDrain = fluidTank.getFluid().copy();
            int filled = target.fill(toDrain, IFluidHandler.FluidAction.SIMULATE);
            if (filled > 0) {
                FluidStack drained = fluidTank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty()) {
                    target.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    didWork = true;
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

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.weighted_fluid_distributor_elc");
    }

    @org.jetbrains.annotations.Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new WeightedFluidDistributorElcMenu(containerId, playerInventory, this);
    }

}