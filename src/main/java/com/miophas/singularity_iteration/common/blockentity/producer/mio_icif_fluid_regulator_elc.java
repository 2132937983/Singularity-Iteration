package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;
import com.miophas.singularity_iteration.core.platform.neoforge.LegacyTransfer;

import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_fluid_regulator_elc;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.menu.producer.FluidRegulatorElcMenu;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

@SuppressWarnings("null")
public class mio_icif_fluid_regulator_elc extends AbstractProcessingMachineBlockEntity {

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
    public static final int ENERGY_PER_OPERATION = 10;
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

    public String getModeGui() {
        return mode == 0 ? "ic2.generic.text.sec" : "ic2.generic.text.tick";
    }

    public FluidTank getFluidTank() {
        return fluidTank;
    }

    public void onNetworkEvent(int event) {
        if (event == 1001 || event == 1002) {
            if (event == 1001 && mode == 0) mode = 1;
            if (event == 1002 && mode == 1) mode = 0;
            setChanged();
            return;
        }
        outputmb += event;
        if (outputmb > MAX_FLOW_RATE) outputmb = MAX_FLOW_RATE;
        if (outputmb < 0) outputmb = 0;
        setChanged();
    }

    public Direction getFacing() {
        BlockState state = getBlockState();
        if (state.hasProperty(com.miophas.singularity_iteration.common.block.mio_icif_entity_block.FACING)) {
            return state.getValue(com.miophas.singularity_iteration.common.block.mio_icif_entity_block.FACING);
        }
        return Direction.NORTH;
    }

    @Override
    public net.neoforged.neoforge.fluids.capability.IFluidHandler getFluidHandlerCapability(@org.jetbrains.annotations.Nullable Direction side) {
        if (side == null) return fluidTank;
        Direction facing = getFacing();
        if (side == facing) return null;
        return new com.miophas.singularity_iteration.core.prefab.fluid.SidedFluidHandler(fluidTank, true, false);
    }

    public mio_icif_fluid_regulator_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.FLUID_REGULATOR_ELC.get());
    }

    public mio_icif_fluid_regulator_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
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
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("outputmb", outputmb);
        tag.putInt("mode", mode);
        LegacyNbt.writeTank(fluidTank, registries, tag);
    }

    @Override
    public void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        outputmb = tag.contains("outputmb") ? tag.getIntOr("outputmb", 0) : 0;
        mode = tag.contains("mode") ? tag.getIntOr("mode", 0) : 0;
        LegacyNbt.readTank(fluidTank, registries, tag);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("outputmb", outputmb);
        tag.putInt("mode", mode);
        LegacyNbt.writeTank(fluidTank, registries, tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        if (tag.contains("outputmb")) outputmb = tag.getIntOr("outputmb", 0);
        if (tag.contains("mode")) mode = tag.getIntOr("mode", 0);
        LegacyNbt.readTank(fluidTank, registries, tag);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{BATTERY_SLOT};
    }

    @Override
    protected boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == BATTERY_SLOT) return isBattery(stack);
        if (slot == FLUID_INPUT_SLOT) return LegacyTransfer.itemFluid(stack) != null;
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
        if (getBlockState().getValue(mio_icif_block_fluid_regulator_elc.LIT) != newActive) {
            if (level != null && !level.isClientSide()) {
                BlockState oldState = getBlockState();
                BlockState newState = oldState.setValue(mio_icif_block_fluid_regulator_elc.LIT, newActive);
                level.setBlockAndUpdate(worldPosition, newState);
                level.sendBlockUpdated(worldPosition, oldState, newState, 3);
            }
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
        var container = LegacyTransfer.itemFluid(input.copyWithCount(1));
        if (container == null) return;
        FluidStack content = container.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
        if (content.isEmpty()) return;
        ItemStack emptied = container.getContainer();
        if (emptied.isEmpty()) {
            // the container is used up with its fluid
            if (com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank.fillOwnedTank(fluidTank, content)) {
                itemHandler.setStackInSlot(FLUID_INPUT_SLOT, input.copyWithCount(input.getCount() - 1));
            }
            return;
        }
        com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank.transfer(itemHandler, FLUID_INPUT_SLOT, FLUID_OUTPUT_SLOT,
            fluidTank, content, emptied);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_fluid_regulator_elc blockEntity) {
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
    }

    @Override
    public net.minecraft.network.chat.Component getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("container.siteration.fluid_regulator_elc");
    }

    @org.jetbrains.annotations.Nullable
    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int containerId, net.minecraft.world.entity.player.Inventory playerInventory, net.minecraft.world.entity.player.Player player) {
        return new FluidRegulatorElcMenu(containerId, playerInventory, this);
    }

}