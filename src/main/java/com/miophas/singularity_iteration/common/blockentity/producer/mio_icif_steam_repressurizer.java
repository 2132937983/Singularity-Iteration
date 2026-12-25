package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_steam_repressurizer;
import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.prefab.fluid.FluidTankGroup;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.runtime.energy.PlatformHeatStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import com.miophas.singularity_iteration.common.menu.producer.SteamRepressurizerMenu;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_stirling_generator;
import net.minecraft.world.level.material.Fluid;

/**
 * IC2 2.8.221 steam repressurizer: 10 mB input + 1 HU per batch, producing ordinary steam. 0.1.11.11: at most
 * 10 / 20 mB (was 16 / 32): IC2 converted into another mod's steam, but here the output is the same steam as the input,
 * so a chain of repressurizers multiplied steam and made energy from nothing. Heat is drawn on demand from all six neighbours.
 * IC2's external registered "steam" output is mapped to this mod's ordinary steam.
 */
@SuppressWarnings("null")
public class mio_icif_steam_repressurizer extends AbstractHeatBlockEntity implements BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.FluidOwner, BlockEntityCapabilities.HeatOwner {
    public static final int INPUT_TANK_CAPACITY = 10_000;
    public static final int OUTPUT_TANK_CAPACITY = 10_000;
    public static final int INPUT_BATCH = 10;
    public static final int HEAT_PER_BATCH = 1;
    public static final int NORMAL_OUTPUT_BATCH = 10;   // 0.1.11.11: the config defaults (were 16 / 32)
    public static final int SUPERHEATED_OUTPUT_BATCH = 20;

    // IC2 can retain < aim HU, then draw aim HU (not aim - currentHeat).
    // At a full input tank aim <= 1000, so its ordinary buffer never exceeds 1999 HU.
    public static final int HEAT_CAPACITY = 2000;
    private static final int SAVE_VERSION = 1;
    // Recovery inventory only: no new items, no upgrades, no slots in the GUI.
    // Existing cells/upgrades remain extractable through automation or block drops.
    private static final SlotLayout LEGACY_LAYOUT = SlotLayout.builder().extra(4).build();

    protected final FluidTank inputTank;
    protected final FluidTank outputTank;
    private final IFluidHandler combinedFluidHandler;
    private boolean isWorking;


    public mio_icif_steam_repressurizer(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.STEAM_REPRESSURIZER_ENTITY_TYPE.get());
    }

    public mio_icif_steam_repressurizer(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(type, pos, state, LEGACY_LAYOUT,
            new PlatformHeatStorage(HEAT_CAPACITY, 0, 0, 20, 700, 0));
        itemHandler.setValidator((slot, stack, slotType) -> false);
        inputTank = new FluidTank(INPUT_TANK_CAPACITY, fluid ->
            fluid.getFluid() == mio_icif_fluids.STEAM.get()
                || fluid.getFluid() == mio_icif_fluids.SUPERHEATEDSTEAM.get()) {
            @Override protected void onContentsChanged() { setChanged(); }
        };
        outputTank = new FluidTank(OUTPUT_TANK_CAPACITY,
            fluid -> fluid.getFluid() == mio_icif_fluids.STEAM.get()) {
            @Override protected void onContentsChanged() { setChanged(); }
        };
        combinedFluidHandler = FluidTankGroup.inputOutput(inputTank, outputTank);
    }

    public static void tick(Level level, BlockPos pos, BlockState state,
                            mio_icif_steam_repressurizer machine) {
        if (level.isClientSide()) return;
        int batches = machine.inputTank.getFluidAmount() / INPUT_BATCH;
        if (batches > 0 && machine.getHeatStored() < (long) batches * HEAT_PER_BATCH) machine.drawHeat(batches * HEAT_PER_BATCH);
        machine.isWorking = machine.repressurizeSteam() > 0;
        // Keep the project's lit model, but never claim work without an actual conversion.
        machine.syncLit(machine.isWorking);   // 0.1.11.362: off only after a pause (LitLamp)
    }

    private void drawHeat(int aim) {
        if (level == null) return;
        long remaining = aim;
        for (Direction side : Direction.values()) {
            if (side == front()) continue;
            BlockPos neighbour = worldPosition.relative(side);
            if (!level.hasChunkAt(neighbour)) continue;
            var source = NeighbourCaps.at(this, IMioIcifCapabilities.HEAT_STORAGE_BLOCK,
                neighbour, side.getOpposite());
            if (source == null || !source.canExtractHeat()) continue;
            long request = Math.min(remaining, heatStorage.generateHeatInternal(remaining, true));
            long offered = source.extractHeat(request, true);
            long drawn = source.extractHeat(Math.min(request, Math.max(0, offered)), false);
            if (drawn > 0) {
                generateHeatInternal(drawn, false);
                remaining -= drawn;
                if (remaining <= 0) break;
            }
        }
    }

    /** Steam from one batch of this fluid; -1 when it takes no such fluid. */
    private static int outputPerBatch(Fluid input) {
        return input == mio_icif_fluids.STEAM.get() ? Singularity_Iteration_Config.REPRESSURIZER_STEAM_OUTPUT.get()
            : input == mio_icif_fluids.SUPERHEATEDSTEAM.get() ? Singularity_Iteration_Config.REPRESSURIZER_SUPERHEATED_OUTPUT.get() : -1;
    }

    private int repressurizeSteam() {
        FluidStack input = inputTank.getFluid();
        if (input.isEmpty() || input.getAmount() < INPUT_BATCH) return 0;
        int outputPerBatch = outputPerBatch(input.getFluid());
        if (outputPerBatch < 0) return 0;
        var product = new FluidStack(mio_icif_fluids.STEAM.get(), outputPerBatch);
        int freeOutput = outputTank.fill(product.copyWithAmount(Integer.MAX_VALUE),
            IFluidHandler.FluidAction.SIMULATE);
        int batches = (int) Math.min(getHeatStored() / HEAT_PER_BATCH, Math.min(input.getAmount() / INPUT_BATCH,
            freeOutput / outputPerBatch));
        if (batches <= 0) return 0;
        consumeHeatInternal((long) batches * HEAT_PER_BATCH, false);
        inputTank.drain(batches * INPUT_BATCH, IFluidHandler.FluidAction.EXECUTE);
        outputTank.fill(product.copyWithAmount(batches * outputPerBatch), IFluidHandler.FluidAction.EXECUTE);
        return batches;
    }

    /**
     * The repressurizer's conversions for recipe viewers: a batch of steam or superheated steam and
     * {@link #HEAT_PER_BATCH} HU give the configured amount of ordinary steam.
     */
    public static List<MachineConversion> conversions() {
        var machine = mio_icif_blocks.STEAM_REPRESSURIZER.get();
        return List.of(
            MachineConversion.of(machine).fluidIn(INPUT_BATCH, mio_icif_fluids.STEAM.get())
                .fluidOut(mio_icif_fluids.STEAM.get(), Singularity_Iteration_Config.REPRESSURIZER_STEAM_OUTPUT.get())
                .note("conversion.mio_icif.steam_repressurizer.heat", HEAT_PER_BATCH).build(),
            MachineConversion.of(machine).fluidIn(INPUT_BATCH, mio_icif_fluids.SUPERHEATEDSTEAM.get())
                .fluidOut(mio_icif_fluids.STEAM.get(), Singularity_Iteration_Config.REPRESSURIZER_SUPERHEATED_OUTPUT.get())
                .note("conversion.mio_icif.steam_repressurizer.heat", HEAT_PER_BATCH).build());
    }

    // It draws HU from sources that let it, and takes what the solid, fluid and RT heaters push (0.1.11.446: they only push, so
    // those three never heated it). Either way only what the steam in its tank needs: no steam, no heat.
    private long wantedHeat() {
        return Math.max(0, (long) inputTank.getFluidAmount() / INPUT_BATCH * HEAT_PER_BATCH - getHeatStored());
    }
    @Override public long receiveHeat(long amount, boolean simulate) {
        long taken = Math.min(Math.max(0, amount), wantedHeat());
        return taken == 0 ? 0 : generateHeatInternal(taken, simulate);
    }
    @Override public boolean canReceiveHeat() { return wantedHeat() > 0; }
    @Override public boolean isOverheated() { return false; }
    /** 0.1.10.42: heat enters on every face but the front. */
    @Override public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        return side == null || side != front() ? this : null;
    }

    private Direction front() { return getBlockState().getValue(mio_icif_block_steam_repressurizer.FACING); }
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) { return itemHandler; }
    @Override public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return combinedFluidHandler;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("inputTank", inputTank);
        s.tank("outputTank", outputTank);
        s.items("items", itemHandler);
        if (s.loading()) {
            CompoundTag tag = s.tag();
            if (tag.getInt("repressurizerVersion") < SAVE_VERSION) {
                long extraHeat = Math.max(0, tag.getInt("currentHeat"));
                setHeat(getHeatStored() + Math.min(extraHeat, Long.MAX_VALUE - getHeatStored()));
                // Old implementation incorrectly produced superheated steam. Retain the volume,
                // migrate it to the correct product, and never truncate a legacy >10k mB balance.
                if (!outputTank.isEmpty() && outputTank.getFluid().getFluid() == mio_icif_fluids.SUPERHEATEDSTEAM.get()) {
                    outputTank.setFluid(new FluidStack(mio_icif_fluids.STEAM.get(), outputTank.getFluidAmount()));
                }
            }
            isWorking = false;
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            tag.putInt("repressurizerVersion", SAVE_VERSION);
        }
    }

    @Override public Component getDisplayName() {
        return Component.translatable("container.mio_icif.steam_repressurizer");
    }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SteamRepressurizerMenu(id, inventory, this);
    }
    public FluidTank getInputTank() { return inputTank; }
    public FluidTank getOutputTank() { return outputTank; }
    public IFluidHandler getCombinedFluidHandler() { return combinedFluidHandler; }
    public boolean isWorking() { return isWorking; }
    public int getInputFluidTypeId() {
        return inputTank.isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(inputTank.getFluid().getFluid());
    }
    public int getOutputFluidTypeId() {
        return outputTank.isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(outputTank.getFluid().getFluid());
    }

    @Override public ItemStackHandler getItemHandler() { return itemHandler; }

    /** 0.1.11.446: steam for one batch, room for its output, or heat from a side other than the front. */
    @Override protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (isWorking) return;
        int have = inputTank.getFluidAmount();
        if (have < INPUT_BATCH) out.add(Explain.noFluid(Explain.name(mio_icif_fluids.STEAM.get()), have, INPUT_BATCH));
        else if (outputTank.getSpace() < outputPerBatch(inputTank.getFluid().getFluid())) out.add(Explain.tankFull(outputTank));
        if (getHeatStored() < HEAT_PER_BATCH) out.add(mio_icif_stirling_generator.noHeat(this, side -> side != front()));
    }

    /** It can work off a full input tank in one tick. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        String steam = INPUT_BATCH + " mB", heat = HEAT_PER_BATCH + " HU";
        out.words("spec.mio_icif.conversion_steam", Component.translatable("spec.mio_icif.conversion.two", steam, heat,
            Singularity_Iteration_Config.REPRESSURIZER_STEAM_OUTPUT.get() + " mB"), true);
        out.words("spec.mio_icif.conversion_hot", Component.translatable("spec.mio_icif.conversion.two", steam, heat,
            Singularity_Iteration_Config.REPRESSURIZER_SUPERHEATED_OUTPUT.get() + " mB"), true);
        out.main("spec.mio_icif.heat_in", INPUT_TANK_CAPACITY / INPUT_BATCH * HEAT_PER_BATCH, SpecSheet.Unit.HU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.tank_in", INPUT_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
        out.detail("spec.mio_icif.tank_out", OUTPUT_TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }
}
