package com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.inventory.ItemHandlerContainer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.blockentity.generator.SemifluidFuels;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.common.util.FluidContainerSlots;
import com.miophas.singularity_iteration.core.api.util.BoundedUnits;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.energy.ThermalOutput;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 流体加热机
 * 通过燃烧沼气液体来产生热能
 */
@SuppressWarnings("null")
public class mio_icif_fluid_heat_generator extends AbstractHeatBlockEntity implements ItemHandlerContainer, WorldlyContainer, BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.HeatOwner {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .extra(1)
        .output(1)
        .build();

    public static final int FUEL_BUCKET_SLOT = 0;
    public static final int EMPTY_BUCKET_SLOT = 1;
    public static final int TOTAL_SLOTS = 2;

    public static final int FUEL_CAPACITY = 10000; // 对齐原版 IC2 流体加热机储罐容量 10000 mB
    /** Menu data values (0.1.10.19: 7, the fuel fluid id at index 6). */
    public static final int FUEL_PER_BUCKET = 1000;
    public static final int HU_PER_BUCKET = 64000;

    // Uses the inherited inventory; no shadow copy.
    protected final FluidTank fuelTank;

    private int burnTime = 0;
    private long scexHeatCredit;
    /** 0.1.11.11: the fuel the credit came from (not saved: after a reload an empty tank drops its last few HU). */
    private SemifluidFuels.HeatValue lastHeatValue;
    private int maxBurnTime = 0;
    private boolean isWorking = false;

    /**
     * 最近一次**实际输出**的 HU/t。对齐 IC2 {@code TileEntityHeatSourceInventory#transmitHeat}：
     * 只在真的输出成功时更新，没有输出时保持上一次读数，原版 GUI 显示的正是它。
     */
    private int transmitHeat = 0;
    /** 当前燃料的产热能力（HU/t），无燃料为 0；供 GUI 显示输出上限。 */
    private int currentHeatOutput = 0;
    public int getTransmitHeat() { return transmitHeat; }
    public int getCurrentHeatOutput() { return currentHeatOutput; }

    private int currentFuelBurning = 0;
    private int currentFuelHeatGenerated = 0;

    public mio_icif_fluid_heat_generator(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.FLUID_HEAT_GENERATOR.get(), pos, state, 1, 0, 0, 20, 1000, 0);

        this.slotLayout = LAYOUT;
        this.itemHandler = createItemHandler(LAYOUT);
        this.itemHandler.setValidator((slot, stack, slotType) -> mio_icif_fluid_heat_generator.this.isItemValidForSlot(slot, stack));

        this.fuelTank = new FluidTank(FUEL_CAPACITY, fluidStack ->
            SemifluidFuels.accepts(fluidStack.getFluid())) {
                @Override protected void onContentsChanged() { ContainerToTank.markUnsaved(mio_icif_fluid_heat_generator.this); }
            };
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_fluid_heat_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        blockEntity.handleFuelBucketSlot();
        blockEntity.burnFluid();

        boolean wasActive = state.getValue(StandardMachineBlock.ACTIVE);
        boolean shouldBeActive = blockEntity.isWorking;

        if (wasActive != shouldBeActive) {
            BlockState newState = state.setValue(StandardMachineBlock.ACTIVE, shouldBeActive);
            level.setBlock(pos, newState, 3);
        }
    }

    private void scexFillFuel() {
        var input = itemHandler.getStackInSlot(FUEL_BUCKET_SLOT);
        FluidStack content = fuelContentOf(input);
        if (content == null) return;
        ItemStack empty = emptyContainerFor(input);
        if (empty.isEmpty()) return;
        if (ContainerToTank.transfer(itemHandler, FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT, fuelTank, content, empty)) setChanged();
    }

    private void burnFluid() {
        long previousCredit = scexHeatCredit;
        boolean previousWorking = isWorking;
        FluidStack fuel = fuelTank.getFluid();
        SemifluidFuels.HeatValue value = fuel.isEmpty() ? null : SemifluidFuels.heatValue(fuel.getFluid());
        // 0.1.11.11: the heat of the last mB drawn is still sent out when the tank has just run dry (it was erased)
        if (value == null && scexHeatCredit > 0 && lastHeatValue != null) value = lastHeatValue;
        if (value != null) lastHeatValue = value;
        if (value == null) {
            isWorking = false;
            burnTime = 0;
            transmitHeat = 0;
            currentHeatOutput = 0;
            if (previousWorking || previousCredit != 0) {
                scexHeatCredit = 0;
                setChanged();
            }
            return;
        }
        // 对齐原版 IC2：燃烧值取自燃料表，速率 = heatPerTick；燃烧缓冲达到速率时不再耗液。
        long rate = value.heatPerTick();
        if (scexHeatCredit < rate && fuelTank.getFluidAmount() > 0) {
            if (fuelTank.drain(1, IFluidHandler.FluidAction.EXECUTE).getAmount() == 1) {
                scexHeatCredit += value.heatPerMb();
            }
        }
        long accepted = ThermalOutput.offer(
            ThermalOutput.front(this),
            Math.min(rate, scexHeatCredit));
        scexHeatCredit -= accepted;
        untaken = accepted > 0 ? 0 : untaken + 1;
        // 输出读数用粘滞的“最近一次实际输出”，不要用实时 credit：
        // 1 mB = heatPerMb(=2×rate) HU，credit 每 tick 就在 0 与 rate 之间交替，直接显示会变成 0/32 方波。
        if (accepted > 0) transmitHeat = (int) Math.min(Integer.MAX_VALUE, accepted);
        else if (untaken > 20) transmitHeat = 0;   // 0.1.11.455: nobody takes it
        currentHeatOutput = (int) Math.min(Integer.MAX_VALUE, rate);
        // 火焰进度按“燃料罐还能烧多久”折算（credit 每 2 tick 归零，不能拿来驱动火焰，否则火焰隔 tick 闪烁）。
        long heatPerMb = value.heatPerMb();
        long tickRate = Math.max(1L, rate);
        maxBurnTime = (int) Math.min(Integer.MAX_VALUE, Math.max(1L, (long) FUEL_CAPACITY * heatPerMb / tickRate));
        long remainingHu = scexHeatCredit + (long) fuelTank.getFluidAmount() * heatPerMb;
        burnTime = (int) Math.min(Integer.MAX_VALUE, (remainingHu + tickRate - 1) / tickRate);
        currentFuelBurning = 0;
        currentFuelHeatGenerated = 0;
        // 原版激活状态 = “还在燃烧”（有合法燃料即在产热），而不是“本 tick 真的推出去”：否则隔 tick 抖动方块状态。
        isWorking = true;
        if (previousCredit != scexHeatCredit || previousWorking != isWorking || accepted > 0) setChanged();
    }

    private void handleFuelBucketSlot() {
        ItemStack held = itemHandler.getStackInSlot(FUEL_BUCKET_SLOT);
        if (!held.isEmpty() && fuelContentOf(held) == null) {
            if (FluidContainerSlots.emptyInto(itemHandler, FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT, fuelTank, SemifluidFuels::accepts)) setChanged();
            return;
        }
        scexFillFuel();
    }

    private boolean isFuelBucket(ItemStack stack) {
        // 0.1.10.6: also partly filled cells and containers of other mods (through the fluid capability)
        return fuelContentOf(stack) != null || FluidContainerSlots.holds(stack, SemifluidFuels::accepts);
    }

    /** 取出容器内的半流质燃料内容（整桶/整单元），非燃料容器返回 null。 */
    @Nullable
    private FluidStack fuelContentOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (mio_icif_cells.isFluidCell(stack)) {
            FluidStack content = mio_icif_cells.getCellFluid(stack);
            int capacity = mio_icif_cells.getCellCapacity(stack);
            if (content.isEmpty() || capacity <= 0 || content.getAmount() < capacity
                    || !SemifluidFuels.accepts(content.getFluid())) return null;
            return content.copyWithAmount(capacity);
        }
        if (stack.getItem() instanceof BucketItem bucket && SemifluidFuels.accepts(bucket.content)) {
            return new FluidStack(bucket.content, FUEL_PER_BUCKET);
        }
        return null;
    }

    /** 排空后返回的空容器物品。 */
    private static ItemStack emptyContainerFor(ItemStack stack) {
        if (mio_icif_cells.isFluidCell(stack)) {
            ItemStack empty = mio_icif_cells.getEmptyCellForStack(stack);
            return empty.isEmpty() ? new ItemStack(mio_icif_cells.CELL_EMPTY.get()) : empty;
        }
        return new ItemStack(Items.BUCKET);
    }

    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == FUEL_BUCKET_SLOT) {
            return isFuelBucket(stack);
        }
        return false;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("Items", itemHandler);
        burnTime = s.io("burnTime", burnTime);
        maxBurnTime = s.io("maxBurnTime", maxBurnTime);
        isWorking = s.io("isWorking", isWorking);
        scexHeatCredit = s.io("scex_heat_credit_hu", scexHeatCredit);
        s.tank("fuelTank", fuelTank);
        currentFuelBurning = s.io("currentFuelBurning", currentFuelBurning);
        currentFuelHeatGenerated = s.io("currentFuelHeatGenerated", currentFuelHeatGenerated);
        if (s.loading()) {
            burnTime = Math.max(0, burnTime);
            scexHeatCredit = BoundedUnits.clamp(scexHeatCredit, HU_PER_BUCKET);
        }
    }

    /** 0.1.10.42: the heat is offered on the front face only (where the machine it heats sits). */
    @Nullable
    @Override
    public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        return side == null || side == getBlockState().getValue(BlockStateProperties.FACING) ? this : null;
    }

    @Nullable
    @Override
    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    @Nullable
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return itemHandler;
    }

    public IFluidHandler getFuelHandler() {
        return fuelTank;
    }

    @Nullable
    @Override
    protected IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return fuelTank;
    }

    @Nullable
    public IFluidHandler getFuelHandlerCapability(@Nullable Direction side) {
        return fuelTank;
    }

    public int getFuelAmount() {
        return fuelTank.getFluidAmount();
    }

    public int getFuelCapacity() {
        return fuelTank.getCapacity();
    }

    public int getBurnTime() {
        return burnTime;
    }

    public int getMaxBurnTime() {
        return maxBurnTime;
    }

    public boolean isWorking() {
        return isWorking;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot == FUEL_BUCKET_SLOT) {
            return isFuelBucket(stack);
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (slot == EMPTY_BUCKET_SLOT) {
            return true;
        }
        if (slot == FUEL_BUCKET_SLOT) {
            return true;
        }
        return false;
    }

    /** The container is these slots; see {@link ItemHandlerContainer}. */
    @Override
    public IItemHandlerModifiable containerItems() { return itemHandler; }

    // ---- 0.1.11.446: why it gives no heat ------------------------------------------------------------------------------

    /** Ticks without a taker before a heater says so: a machine in front that heats up in steps is full for a moment now and then. */
    static final int UNTAKEN_TICKS = 20;
    /** Ticks in a row in which nothing took the heat (not saved). */
    private int untaken;

    /** The fuel sets the heat; the best one is the limit. It stores no heat. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        int best = 0;
        for (Fluid fuel : SemifluidFuels.acceptedFluids()) best = Math.max(best, SemifluidFuels.heatValue(fuel).heatPerTick());
        out.without("spec.mio_icif.heat_buffer");
        out.main("spec.mio_icif.heat_out", best, SpecSheet.Unit.HU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.fuel_tank", FUEL_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (isWorking) explainFront(out, this, untaken);
        else if (isFuelBucket(itemHandler.getStackInSlot(FUEL_BUCKET_SLOT)) && !itemHandler.getStackInSlot(EMPTY_BUCKET_SLOT).isEmpty())
            out.add(Explain.outputFull(itemHandler, EMPTY_BUCKET_SLOT));
        else out.add(MachineProblem.of(Cause.NO_FUEL).about(Explain.about("semifluid_fuel")).at(FUEL_BUCKET_SLOT));
    }

    /** The heaters: no machine in front, or one that has taken nothing for a while. */
    static void explainFront(List<MachineProblem> out, BlockEntity heater, int untaken) {
        if (untaken < 2) return;   // a machine that takes it itself may come before or after this one in a tick
        if (ThermalOutput.front(heater) == null) out.add(MachineProblem.of(Cause.NO_TAKER).about(Explain.about("front_no_heat_machine")));
        else if (untaken >= UNTAKEN_TICKS) out.add(MachineProblem.of(Cause.NO_TAKER).about(Explain.about("front_heat_full")));
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (getCurrentHeatOutput() > 0) out.load((double) getTransmitHeat() / getCurrentHeatOutput());
        out.fluid(fuelTank.getFluid());   // 0.1.11.456
    }
}
