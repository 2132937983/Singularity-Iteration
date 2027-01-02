package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.common.energy.StirlingMachine;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.grid.*;
import com.miophas.singularity_iteration.core.runtime.energy.grid.*;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.energy.StirlingPhysics;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.core.runtime.ComparatorSignals;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.runtime.energy.DemandEnergySource;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

@SuppressWarnings("null")
public class mio_icif_advanced_stirling_generator extends AbstractHeatBlockEntity implements StirlingMachine, IComparatorSource, IGridDispatch, IRemoteSwitchable, IEnergySource, IGeneratorBlock,
        DemandEnergySource, BlockEntityCapabilities.HeatOwner, BlockEntityCapabilities.EnergyOwner {

    private final CustomEUEnergyStorage energyStorage;

    private static final int HEAT_CAPACITY = 100000;
    private static final int MAX_HEAT_RECEIVE = 2000;
    private static final int MAX_HEAT_EXTRACT = 2000;
    private static final int BASE_TEMP = 20;
    private static final int MAX_TEMP = 2000;
    private static final float LOSS_FACTOR = 0.005f;

    private static final long ENERGY_CAPACITY = 1000000;
    private static final long MAX_ENERGY_EXTRACT = 256;   // two MV packets a tick
    private static final long MAX_ENERGY_RECEIVE = 0;

    public static final int HU_PER_CONVERSION = 100;
    public static final int EU_PER_CONVERSION = 100;   // 85 before 0.1.11.455

    private long heatBuffer = 0;
    /** 0.1.11.17: the heater and cooler (StirlingPhysics); rated flow 150 HU/t (about 150 EU/t at the design point). */
    public static final double RATED_HU = 150;
    private final StirlingPhysics.Head head = new StirlingPhysics.Head(RATED_HU);
    private double euCarry;
    private long lastHu;
    public StirlingPhysics.Head head() { return head; }
    public long getLastHu() { return lastHu; }
    /** EU per HU now: 1 at the design point, times the heater factor and the output multiplier. */
    public double ratio() { return (double) EU_PER_CONVERSION / HU_PER_CONVERSION * head.factor() * GeneratorOutput.multiplier(this); }
    /** EU made by the last tick's conversion (shown as EU/t; was the EU value of all the buffered heat). */
    private long lastEu;
    private boolean isWorking = false;

    private static final CableTier CABLE_TIER = CableTier.MV;

    public mio_icif_advanced_stirling_generator(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.ADVANCED_STIRLING_GENERATOR_ENTITY_TYPE.get(), pos, state, HEAT_CAPACITY, MAX_HEAT_RECEIVE, MAX_HEAT_EXTRACT,
                BASE_TEMP, MAX_TEMP, LOSS_FACTOR);

        this.energyStorage = new CustomEUEnergyStorage(ENERGY_CAPACITY, MAX_ENERGY_RECEIVE, MAX_ENERGY_EXTRACT, CABLE_TIER);
        // 0.1.11.11: an endpoint of the independent network when it runs (it was only ever on the old grid)
        this.energyStorage.scexSetNetworkControlled(IndependentSiEnergy.controls(state));
        this.energyStorage.setAsPowerSource(MAX_ENERGY_EXTRACT);
    }

    // ---- independent network: the stored EU is the offer (heat is converted every tick, as before)
    @Override public CustomEUEnergyStorage ownedEnergy() { return energyStorage; }
    @Override public int outputFaces() { return 63 ^ (1 << front().get3DDataValue()); }
    @Override public EnergyAmount potentialEnergy() { return energyStorage.scexExactAmount(); }
    @Override public void prepareEnergy(EnergyAmount requested) { }

    /** The heat input face (the front: the old emitsEnergyTo excluded it). */
    private Direction front() {
        return getBlockState().getValue(BlockStateProperties.FACING).getOpposite();
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        energyStorage.setBlockContext(level, worldPosition);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_advanced_stirling_generator blockEntity) {
        ComparatorSignals.refresh(blockEntity);   // 0.1.11.13
        if (level.isClientSide()) {
            return;
        }

        AbstractHeatBlockEntity.tick(level, pos, state, blockEntity);

        blockEntity.receiveHeatFromSides();

        blockEntity.convertHeatToEnergy();
        blockEntity.head.tick(level, pos, blockEntity.lastHu, false);   // 0.1.11.17

        boolean wasWorking = blockEntity.isWorking;
        blockEntity.isWorking = blockEntity.lastEu > 0;

        if (wasWorking != blockEntity.isWorking) {
            blockEntity.updateBlockState(blockEntity.isWorking);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) IndependentSiEnergy.changed(this);
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide) IndependentSiEnergy.changed(this);
        super.setRemoved();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (level != null && !level.isClientSide) IndependentSiEnergy.changed(this);
    }

    /**
     * 主动从相邻热源抽取 HU（对齐原版 IC2：热源不主动“推”，而是用热方按面抽取）。
     * 热源只会对其“正面”方向暴露热量，因此能抽到的必然是正面朝向本机的热源。
     */
    private void receiveHeatFromSides() {
        if (level == null || level.isClientSide()) return;
        long needed = heatStorage.getMaxHeatStored() - heatStorage.getHeatStored();
        if (needed <= 0) return;

        long perTick = Math.max(0, heatStorage.getMaxReceive());
        for (Direction direction : Direction.values()) {
            if (needed <= 0 || perTick <= 0) return;
            BlockPos neighborPos = worldPosition.relative(direction);
            if (!level.isLoaded(neighborPos)) continue;

            IMioIcifCapabilities.IHeatStorage adjacentHeat = NeighbourCaps.get(this, IMioIcifCapabilities.HEAT_STORAGE_BLOCK, direction);
            if (adjacentHeat == null || !adjacentHeat.canExtractHeat()) continue;

            long toExtract = Math.min(needed, Math.min(adjacentHeat.getHeatStored(), perTick));
            if (toExtract <= 0) continue;

            long extracted = adjacentHeat.extractHeat(toExtract, false);
            if (extracted <= 0) continue;

            long received = heatStorage.receiveHeat(extracted, false);
            if (received < extracted) {
                heatStorage.generateHeatInternal(extracted - received, false);
            }
            needed -= extracted;
            setChanged();
        }
    }

    /**
     * 0.1.11.11: heat goes into the conversion buffer only as far as the EU storage has room for it. The buffer used to
     * take 2000 HU every tick whatever the room, so a full machine kept pulling heat (and burning fuel upstream) for
     * nothing; now the heat storage fills up and the pull stops.
     */
    private void convertHeatToEnergy() {
        long energySpace = energyStorage.getCapacity() - energyStorage.getAmount();
        long convertibleHu = energySpace / EU_PER_CONVERSION * HU_PER_CONVERSION;
        long take = Math.min(heatStorage.getHeatStored(), Math.min(heatStorage.getMaxExtract(), Math.max(0, convertibleHu - heatBuffer)));
        if (take > 0) {
            heatBuffer += heatStorage.extractHeat(take, false);
            setChanged();
        }
        lastEu = 0;
        lastHu = 0;
        if (heatBuffer >= HU_PER_CONVERSION && energySpace >= EU_PER_CONVERSION) {
            long conversions = Math.min(heatBuffer / HU_PER_CONVERSION, energySpace / EU_PER_CONVERSION);
            heatBuffer -= conversions * HU_PER_CONVERSION;
            lastHu = conversions * HU_PER_CONVERSION;
            // 0.1.11.17: 100 EU per 100 HU at the design point, times the heater factor (the fraction carried)
            double made = conversions * EU_PER_CONVERSION * head.factor() + euCarry;
            long whole = (long) Math.floor(made);
            euCarry = made - whole;
            long eu = GeneratorOutput.eu(this, whole);   // 0.1.8.4 output multiplier
            energyStorage.scexGenerateEnergy(EnergyAmount.of(eu), false);
            lastEu = eu;
            setChanged();
        }
    }

    private void updateBlockState(boolean working) {
        if (level == null || level.isClientSide()) {
            return;
        }

        BlockState currentState = level.getBlockState(worldPosition);
        Boolean currentActive = currentState.getValue(
                StandardMachineBlock.ACTIVE);
        if (currentActive != working) {
            level.setBlock(worldPosition, currentState.setValue(
                StandardMachineBlock.ACTIVE,
                working), 3);
        }
    }

    public CustomEUEnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    public IEUEnergyStorage getEnergyStorageCapability(@Nullable Direction side) {
        return energyStorage;
    }

    public IMioIcifCapabilities.IHeatStorage getHeatStorage() {
        return heatStorage;
    }

    public long getEnergyOutput() {
        if (!isWorking) {
            return 0;
        }
        return lastEu;
    }

    @Override
    public double getOfferedEnergy() {
        return 0;
    }

    @Override
    public int getSourceTier() {
        return EnergyNetGlobal.cableTierToSourceTier(CABLE_TIER);
    }

    public long extractPowerForConsumer(long amount, boolean simulate) {
        long request = Math.min(amount, MAX_ENERGY_EXTRACT);
        return energyStorage.extract(request, simulate);
    }

    @Override
    protected void distributeHeat() {
    }

    /** 0.1.10.10 (D3): one heat view per side (it was a new object on every capability lookup). */
    private final HeatStorageWrapper[] heatViews = new HeatStorageWrapper[7];

    @Override
    public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        int index = side == null ? 6 : side.ordinal();
        if (heatViews[index] == null) heatViews[index] = new HeatStorageWrapper(heatStorage, side);
        return heatViews[index];
    }

    public long getHeatBuffer() {
        return heatBuffer;
    }

    public long getEnergyStored() {
        return energyStorage.getAmount();
    }

    public long getEnergyCapacity() {
        return energyStorage.getCapacity();
    }

    public boolean isWorking() {
        return isWorking;
    }

    /** 0.1.11.475: the energy terminal can cut it from the grid, as every other generator. Its store fills, then it stops. */
    private boolean remoteOff;
    @Override public boolean isRemotelyDisabled() { return remoteOff; }
    @Override public void setRemotelyDisabled(boolean disabled) {
        if (remoteOff == disabled) return;
        remoteOff = disabled;
        setChanged();
        IndependentSiEnergy.conductorPortsChanged(this);
        IndependentSiEnergy.changed(this);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        remoteOff = s.opt("remote_disabled", remoteOff, false, StateIO.PLACE);
        isWorking = s.io("IsWorking", isWorking);
        euCarry = s.io("scex_eu_carry", euCarry);
        heatBuffer = s.io("HeatBuffer", heatBuffer);
        long energy = s.io("Energy", energyStorage.getAmount());
        if (s.loading()) energyStorage.setEnergy(energy);
        s.beside(head::save, head::load);
    }

    @Override
    public ICableTier getCableTier() {
        return CABLE_TIER;
    }

    @Override
    public boolean isBurning() {
        return isWorking;
    }

    @Override
    public int getBurnTime() {
        return 0;
    }

    @Override
    public int getMaxBurnTime() {
        return 0;
    }

    @Override
    public long getPowerOutput() {
        return getEnergyOutput();   // it said 0 always
    }

    @Override
    public ItemStack getFuelSlotItem() {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack getChargeSlotItem() {
        return ItemStack.EMPTY;
    }

    @Override
    public IItemHandler getItemHandler() {
        return null;
    }

    @Override
    public int getDefaultBurnTime() {
        return 0;
    }

    @Override
    public void setBurnTime(int ticks) {
    }

    @SuppressWarnings("unused")
    private class HeatStorageWrapper implements IMioIcifCapabilities.IHeatStorage {
        private final IMioIcifCapabilities.IHeatStorage internal;
        private final Direction side;

        public HeatStorageWrapper(IMioIcifCapabilities.IHeatStorage internal, Direction side) {
            this.internal = internal;
            this.side = side;
        }

        @Override
        public long receiveHeat(long maxReceive, boolean simulate) {
            return internal.receiveHeat(maxReceive, simulate);
        }

        @Override
        public long extractHeat(long maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public long getHeatStored() {
            return internal.getHeatStored();
        }

        @Override
        public long getMaxHeatStored() {
            return internal.getMaxHeatStored();
        }

        @Override
        public boolean canReceiveHeat() {
            return internal.canReceiveHeat() && energyStorage.getAmount() < energyStorage.getCapacity();
        }

        @Override
        public boolean canExtractHeat() {
            return false;
        }

        @Override
        public int getTemperature() {
            return internal.getTemperature();
        }

        @Override
        public boolean isOverheated() {
            return internal.isOverheated();
        }

        @Override
        public long getHeatLossPerTick() {
            return internal.getHeatLossPerTick();
        }

        @Override
        public long getMaxReceive() {
            return internal.getMaxReceive();
        }

        @Override
        public long getMaxExtract() {
            return 0;
        }
    }

    /** 0.1.10.22 (G3): burns fuel only while the grid takes its energy, so the merit order uses it after the must-run sources. */
    @Override
    public DispatchClass dispatchClass() { return DispatchClass.DISPATCHABLE; }

    /** 0.1.11.13: comparator by the share of the energy storage filled. */
    @Override
    public int comparatorSignal() {
        return IComparatorSource.fill(energyStorage.getAmount(), energyStorage.getCapacity());
    }

    /** 0.1.11.455: up to two packets a tick, for what it makes above 128 EU/t; the voltage stays as it was. */
    @Override
    public int getPacketCount() { return 2; }

    /** The conversion is that at the rated heat; it gives no heat to other machines. */
    @Override
    protected void specs(SpecSheet out) {
        out.voltage("spec.mio_icif.voltage_out", CABLE_TIER);
        out.main("spec.mio_icif.output", MAX_ENERGY_EXTRACT, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        super.specs(out);
        out.without("spec.mio_icif.heat_out");
        out.words("spec.mio_icif.conversion", Component.translatable("spec.mio_icif.conversion.value", HU_PER_CONVERSION + " HU",
            Quantity.exact(EU_PER_CONVERSION * GeneratorOutput.multiplier(this), 1) + " EU"), true);
        out.detail("spec.mio_icif.heat_rated", RATED_HU, SpecSheet.Unit.HU_PER_TICK);
        out.detail("spec.mio_icif.storage", ENERGY_CAPACITY, SpecSheet.Unit.EU);
    }

    /** 0.1.11.446 */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (remoteOff) out.add(MachineProblem.of(Cause.REMOTE_OFF));
        long stored = energyStorage.getAmount(), cap = energyStorage.getCapacity();
        if (cap - stored < EU_PER_CONVERSION) {
            out.add(MachineProblem.of(Cause.STORE_FULL).amount(stored, cap, Unit.EU));
        } else if (isWorking || head.flow() >= 1) {   // a weak source fills one conversion in some ticks: the mean flow counts
            mio_icif_stirling_generator.explainHeater(out, head);
        } else {
            long heat = heatBuffer + heatStorage.getHeatStored();
            if (heat < HU_PER_CONVERSION) out.add(mio_icif_stirling_generator.noHeat(this, side -> true).amount(heat, HU_PER_CONVERSION, Unit.HU));
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load(head.share()).heat((head.hot() - 20) / 630);
    }

    /** 0.1.11.455: rated at the design point of the heater. */
    @Override public RunReport runReport() {
        return level == null ? null : energyStorage.scexFlow().maker(level.getGameTime(), head.rated() * EU_PER_CONVERSION / HU_PER_CONVERSION * GeneratorOutput.multiplier(this), -1);
    }
}
