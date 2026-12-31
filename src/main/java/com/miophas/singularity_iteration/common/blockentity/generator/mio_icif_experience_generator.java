package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.grid.*;
import com.miophas.singularity_iteration.core.runtime.energy.grid.*;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.area.WorkAreaProvider;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.core.api.util.BoundedUnits;
import com.miophas.singularity_iteration.core.runtime.energy.StoredFuelGeneration;
import com.miophas.singularity_iteration.core.runtime.energy.WorldFuelCollection;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

@SuppressWarnings("null")
public class mio_icif_experience_generator extends AbstractEnergyBlockEntity implements IComparatorSource, IGridDispatch, WorkAreaProvider, IGeneratorBlock {

    /**
     * 0.1.11.13: the numbers of a model. The basic and the advanced generator were two copies of the same class; the
     * advanced one now extends this one with its own profile.
     */
    protected record Profile(long capacity, long maxExtract, CableTier tier, long production, int scanRange, int valueScale) {}
    protected static final Profile BASIC = new Profile(1000000L, 512L, CableTier.HV, 200L, 5, 1);
    protected static final long MAX_ENERGY_RECEIVE = 0L;
    protected final Profile profile;

    protected int fuel = 0;
    private long scexFuelCredit;
    private final WorldFuelCollection scexCollector = new WorldFuelCollection();
    private boolean isWorking = false;

    public mio_icif_experience_generator(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.EXPERIENCE_GENERATOR_ENTITY_TYPE.get(), BASIC);
    }

    protected mio_icif_experience_generator(BlockPos pos, BlockState state, BlockEntityType<?> type, Profile profile) {
        super(pos, state, type, profile.capacity(), MAX_ENERGY_RECEIVE, profile.maxExtract(), profile.tier());
        this.profile = profile;
        setAsPowerSource(profile.production());
    }

    /** 0.1.11.19: the chart of the output for the screen (EU/t, marked when orbs were taken) and the last tick's EU. */
    private final Recorder chart = new Recorder();
    private long lastEu;
    public Recorder getChart() { return chart; }
    public long getLastEu() { return lastEu; }
    public int getScanRange() { return profile.scanRange(); }
    public long getProduction() { return profile.production(); }

    private void record(Level level, int fuelBefore, int fuelAfterCollect, long eu) {
        lastEu = eu;
        if (fuelAfterCollect > fuelBefore) chart.mark(1);
        chart.tick(level.getGameTime(), eu);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_experience_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        blockEntity.scexTickStoredFuel(level, pos);
    }

    /** 0.1.11.11: take no more fuel while the storage is full or {@value #FUEL_STOCK} is already stocked. */
    private static final int FUEL_STOCK = 1000;
    private int fuelLimit() {
        return energyStorage.getAmount() >= energyStorage.getCapacity() ? 0 : FUEL_STOCK;
    }

    private void scexTickStoredFuel(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return;
        int previousFuel = fuel;
        long previousCredit = scexFuelCredit;
        if (GeneratorOutput.multiplier(this) == 0) return;                      // 0.1.8.4: switched off in the config
        fuel = scexCollector.experience(server, pos, profile.scanRange(), fuel, fuelLimit());
        int collected = fuel;
        var step = StoredFuelGeneration.tick(energyStorage, fuel, scexFuelCredit,
            GeneratorOutput.rate(this, profile.production()));   // 0.1.8.4 output multiplier
        fuel = Math.toIntExact(step.fuelRemaining());
        scexFuelCredit = step.bufferedEnergy();
        boolean wasWorking = isWorking;
        isWorking = step.generated() > 0;
        record(level, previousFuel, collected, step.generated());
        if (wasWorking != isWorking) updateBlockState(isWorking);
        if (previousFuel != fuel || previousCredit != scexFuelCredit || wasWorking != isWorking || step.generated() > 0) setChanged();
    }


    private void updateBlockState(boolean working) {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState currentState = level.getBlockState(worldPosition);
        if (currentState.getBlock().getStateDefinition().getProperty("active") instanceof BooleanProperty active
                && currentState.getValue(active) != working) {
            level.setBlock(worldPosition, currentState.setValue(active, working), 3);
        }
    }

    @Override
    public double getOfferedEnergy() {
        return 0;   // 0.1.11.271: the independent network takes the energy, not the old IEnergySource calls
    }

    @Override
    public int getSourceTier() {
        return 0;
    }

    public long getEnergyStored() {
        return energyStorage.getAmount();
    }

    public long getEnergyCapacity() {
        return energyStorage.getCapacity();
    }

    public int getFuel() {
        return fuel;
    }

    public boolean isWorking() {
        return isWorking;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        fuel = s.io("Fuel", fuel, StateIO.SYNC);
        isWorking = s.io("IsWorking", isWorking, StateIO.SYNC);
        scexFuelCredit = s.io("scex_fuel_credit_eu", scexFuelCredit, StateIO.SYNC);
        if (s.loading()) {
            CompoundTag tag = s.tag();
            fuel = Math.max(0, fuel);
            scexFuelCredit = BoundedUnits.clamp(scexFuelCredit, profile.production() - 1);
            // The parent's lowercase energy + fraction is authoritative in the controlled format.
            if (tag.contains("Energy", Tag.TAG_LONG)
                    && !tag.contains("energy", Tag.TAG_ANY_NUMERIC)) {
                energyStorage.setEnergy(tag.getLong("Energy"));
                energyStorage.scexLoadFraction(tag.getLong("scex_energy_fraction"));
            }
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            tag.putLong("Energy", energyStorage.getAmount());
        }
    }

    @Override
    public ICableTier getCableTier() {
        return profile.tier();
    }

    @Override
    public boolean isBurning() {
        return isWorking;
    }

    @Override
    public int getBurnTime() {
        return fuel;
    }

    @Override
    public int getMaxBurnTime() {
        return fuel;
    }

    @Override
    public long getPowerOutput() {
        return profile.production();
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
        return fuel;
    }

    @Override
    public void setBurnTime(int ticks) {
        this.fuel = Math.max(0, ticks);
        this.setChanged();
    }

    @Override
    public List<WorkArea> workAreas() {
        return List.of(WorkArea.cube(worldPosition, profile.scanRange(), WorkArea.COLLECT));
    }

    /** 0.1.10.22 (G3): burns fuel only while the grid takes its energy, so the merit order uses it after the must-run sources. */
    @Override
    public DispatchClass dispatchClass() { return DispatchClass.DISPATCHABLE; }

    /** 0.1.11.13: comparator by the share of the energy storage filled. */
    @Override
    public int comparatorSignal() {
        return IComparatorSource.fill(energyStorage.getAmount(), energyStorage.getCapacity());
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", GeneratorOutput.rate(this, profile.production()), SpecSheet.Unit.EU_PER_TICK);
        out.words("spec.mio_icif.range", Component.translatable("spec.mio_icif.range.around", profile.scanRange()), false);
    }

    /** A source has no priority as a load. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** 0.1.11.446 */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        long stored = energyStorage.getAmount(), cap = energyStorage.getCapacity();
        if (stored >= cap) out.add(MachineProblem.of(Cause.STORE_FULL).amount(stored, cap, Unit.EU));
        else if (fuel <= 0 && !isWorking && GeneratorOutput.multiplier(this) > 0)
            out.add(MachineProblem.of(Cause.NO_FUEL).about(Explain.about("xp_around", profile.scanRange())));
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (getProduction() > 0) out.load((double) getLastEu() / getProduction());
    }
}
