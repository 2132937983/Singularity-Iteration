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
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.area.WorkAreaProvider;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.energy.IncineratorPhysics;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.core.api.util.BoundedUnits;
import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import com.miophas.singularity_iteration.core.runtime.energy.StoredFuelGeneration;
import com.miophas.singularity_iteration.core.runtime.energy.WorldFuelCollection;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.items.ItemStackHandler;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

@SuppressWarnings("null")
public class mio_icif_drop_generator extends AbstractEnergyBlockEntity implements IComparatorSource, IGridDispatch, WorkAreaProvider, IGeneratorBlock {

    /**
     * 0.1.11.13: the numbers of a model. The basic and the advanced generator were two copies of the same class; the
     * advanced one now extends this one with its own profile.
     */
    protected record Profile(long capacity, long maxExtract, CableTier tier, long production, int scanRange, int valueScale) {}
    protected static final Profile BASIC = new Profile(10000L, 128L, CableTier.MV, 20L, 3, 1);
    protected static final long MAX_ENERGY_RECEIVE = 0L;
    protected final Profile profile;

    protected int fuel = 0;
    private long scexFuelCredit;
    private final WorldFuelCollection scexCollector = new WorldFuelCollection();
    private boolean isWorking = false;
    /** 0.1.11.19: the furnace (IncineratorPhysics): chamber °C, the ash pit, and the chart of the chamber for the screen. */
    private double chamber = IncineratorPhysics.AMBIENT;
    private final Recorder chart = new Recorder();
    private long lastEu;
    public static final int MARK_BURNT = 1, MARK_INERT = 2;
    private final StoredItems ash = new StoredItems(1) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }   // taken out only
        @Override public int getSlotLimit(int slot) { return IncineratorPhysics.ASH_CAPACITY; }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    public double getChamber() { return chamber; }
    public Recorder getChart() { return chart; }
    public int getAsh() { return ash.getStackInSlot(0).getCount(); }
    public long getLastEu() { return lastEu; }
    public int getScanRange() { return profile.scanRange(); }
    public long getProduction() { return profile.production(); }
    public ItemStackHandler getAshHandler() { return ash; }
    /** Sets the chamber temperature (tests and the capture scene). */
    public void setChamber(double celsius) { chamber = celsius; }

    private boolean ashRoom(int n) {
        return getAsh() + n <= IncineratorPhysics.ASH_CAPACITY;
    }

    private void addAsh(int n) {
        var stack = ash.getStackInSlot(0);
        int count = Math.min(IncineratorPhysics.ASH_CAPACITY, (stack.isEmpty() ? 0 : stack.getCount()) + n);
        ash.setStackInSlot(0, new ItemStack(mio_icif_resources.ASH.get(), count));
    }

    /** An item went in: a burning one leaves an ash, one that does not burn two and cools the chamber. */
    private void eat(ItemStack stack) {
        inFire = stack.copyWithCount(1);
        heap = 0;
        if (getItemValue(stack) <= 0) {
            chamber = IncineratorPhysics.quench(chamber);
            addAsh(IncineratorPhysics.ASH_INERT);
            chart.mark(MARK_INERT);
        } else {
            addAsh(IncineratorPhysics.ASH_BURNT);
            chart.mark(MARK_BURNT);
        }
    }

    /** EU of a tick of fuel at the chamber's temperature (before the output multiplier). */
    public long euPerFuelTick() {
        return Math.round(profile.production() * IncineratorPhysics.efficiency(chamber));
    }

    private int collect(ServerLevel server, BlockPos pos) {
        return scexCollector.items(server, pos, profile.scanRange(), fuel, this::getItemValue, fuelLimit(),
            stack -> ashRoom(IncineratorPhysics.ASH_INERT), this::eat);
    }

    private void furnace(Level level, boolean burning) {
        chamber = IncineratorPhysics.step(chamber, burning);
        chart.tick(level.getGameTime(), chamber);
    }

    public mio_icif_drop_generator(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.DROP_GENERATOR_ENTITY_TYPE.get(), BASIC);
    }

    protected mio_icif_drop_generator(BlockPos pos, BlockState state, BlockEntityType<?> type, Profile profile) {
        super(pos, state, type, profile.capacity(), MAX_ENERGY_RECEIVE, profile.maxExtract(), profile.tier());
        this.profile = profile;
        setAsPowerSource(profile.production());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_drop_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        blockEntity.scexTickStoredFuel(level, pos);
    }

    /** 0.1.11.11: take no more fuel while the storage is full or {@value #FUEL_STOCK} is already stocked. */
    private static final int FUEL_STOCK = 10000;
    private int fuelLimit() {
        // 0.1.11.19: nor while the ash pit is full
        return energyStorage.getAmount() >= energyStorage.getCapacity() || !ashRoom(IncineratorPhysics.ASH_INERT) ? 0 : FUEL_STOCK;
    }

    private void scexTickStoredFuel(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return;
        int previousFuel = fuel;
        long previousCredit = scexFuelCredit;
        if (GeneratorOutput.multiplier(this) == 0) return;                      // 0.1.8.4: switched off in the config
        fuel = collect(server, pos);
        heap = Math.max(heap, fuel);
        // 0.1.11.19: EU per tick of fuel by the chamber's temperature; a cold chamber burns fuel to heat up
        long perTick = GeneratorOutput.rate(this, euPerFuelTick());   // 0.1.8.4 output multiplier
        boolean burning = false;
        lastEu = 0;
        long room = energyStorage.scexExactAmount().roomBelow(energyStorage.getCapacity()).whole();
        if (perTick <= 0) {
            if (fuel > 0 && room > 0) { fuel--; burning = true; }
        } else {
            scexFuelCredit = Math.min(scexFuelCredit, perTick - 1);
            var step = StoredFuelGeneration.tick(energyStorage, fuel, scexFuelCredit, perTick);
            burning = step.generated() > 0 || step.fuelRemaining() < fuel;
            fuel = Math.toIntExact(step.fuelRemaining());
            scexFuelCredit = step.bufferedEnergy();
            lastEu = step.generated();
        }
        furnace(level, burning);
        boolean wasWorking = isWorking;
        isWorking = burning;
        if (wasWorking != isWorking) updateBlockState(isWorking);
        if (previousFuel != fuel || previousCredit != scexFuelCredit || wasWorking != isWorking || lastEu > 0) setChanged();
    }

    /**
     * 0.1.11.12: fuel ticks of an item. Common items count by their furnace burn time (burn time / 8, so coal gives
     * 200 ticks); common items that do not burn give 2 ticks, a tenth of before (a cobblestone generator was free
     * power). Uncommon and above by rarity, as before.
     */
    protected int getItemValue(ItemStack stack) {
        Rarity rarity = stack.getRarity();
        if (rarity != Rarity.COMMON) return getItemValue(rarity);
        int burn = stack.getBurnTime(null);
        // 0.1.11.19: an item that does not burn gives nothing (it was 2): it is incinerated and cools the chamber
        return burn > 0 ? Math.max(2, burn / 8) * profile.valueScale() : 0;
    }

    /** Fuel ticks of an epic item in the basic generator before 0.1.11.455. */
    public static final int EPIC_TICKS = 10000;

    protected int getItemValue(Rarity rarity) {
        int k = profile.valueScale();
        if (rarity == Rarity.COMMON) return 20 * k;
        if (rarity == Rarity.UNCOMMON) return IncineratorPhysics.rarityTicks(400 * k);
        // 0.1.11.11: epic above rare (they were the other way round)
        if (rarity == Rarity.RARE) return IncineratorPhysics.rarityTicks(5000 * k);
        if (rarity == Rarity.EPIC) return IncineratorPhysics.rarityTicks(EPIC_TICKS * k);
        return 20 * k;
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
        return 0;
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
        chamber = s.io("scex_chamber", chamber);
        s.items("scex_ash", ash);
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
        return ash;   // 0.1.11.19: the ash pit (taken out only)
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

    /** A cold chamber makes less than the full output. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", GeneratorOutput.rate(this, profile.production()), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.words("spec.mio_icif.range", Component.translatable("spec.mio_icif.range.around", profile.scanRange()), false);
    }

    /** A source has no priority as a load. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** 0.1.11.446: a full store or ash pit, nothing to burn around it, or a chamber too cold to give energy. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        long stored = energyStorage.getAmount(), cap = energyStorage.getCapacity();
        if (stored >= cap) out.add(MachineProblem.of(Cause.STORE_FULL).amount(stored, cap, Unit.EU));
        if (isWorking) {
            if (chamber < IncineratorPhysics.IGNITION) out.add(MachineProblem.of(Cause.WARMING).amount(chamber, IncineratorPhysics.DESIGN, Unit.CELSIUS));   // full rate, the bonus still to come
        } else if (!ashRoom(IncineratorPhysics.ASH_INERT)) {
            out.add(Explain.outputFull(ash, 0));
        } else if (fuel <= 0 && fuelLimit() > 0 && GeneratorOutput.multiplier(this) > 0) {
            out.add(MachineProblem.of(Cause.NO_FUEL).about(Explain.about("items_around", profile.scanRange())));
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (getProduction() > 0) out.load((double) getLastEu() / getProduction());
        out.heat((getChamber() - 20) / 830);
        out.work(inFire, ItemStack.EMPTY, 1 - (double) fuel / Math.max(1, heap), heap, true);
    }

    /** 0.1.11.456: what fell in last and the fuel there was then, for the window; not saved: after a load the next drop shows again. */
    private ItemStack inFire = ItemStack.EMPTY;
    private int heap;

    @Override protected double reportedRating() { return Math.round(profile.production() * (1 + IncineratorPhysics.HOT_BONUS)); }
    @Override protected double fuelSeconds() { return fuel / 20.0; }
}
