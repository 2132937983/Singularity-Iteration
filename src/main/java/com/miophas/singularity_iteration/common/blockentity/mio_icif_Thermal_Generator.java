package com.miophas.singularity_iteration.common.blockentity;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;

import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * Thermal generator block entity (LV tier).
 * It burns coal and other fuels to make energy.
 * It uses the EU (Energy Unit) energy system.
 * LV tier settings: 32 EU/tick output, 6000 EU capacity, generation rate 16 EU/tick.
 * 
 * This generator sends energy through the power grid (PowerGrid). It does not send energy directly to adjacent blocks.
 * The grid uses extractPowerForConsumer to take energy from the energyStorage of the generator.
 */
@SuppressWarnings("null")
public class mio_icif_Thermal_Generator extends AbstractGeneratorBlockEntity {
    /** EU/t from the first tick of a fire on. */
    public static final long RATED_OUTPUT = 16;
    /**
     * 0.1.11.455: what a furnace at full temperature gives on top, for the same fuel: up to 20 EU/t, a lump of coal 6,400 EU cold
     * and 8,000 EU hot (4,000 before). A cold furnace made next to nothing for its first seconds before.
     */
    public static final double HEAT_BONUS = 0.25;
    
    // LV tier: matches original IC2. Capacity is 6000 EU. Generation rate is 16 EU/tick (10 before 0.1.11.455). Maximum output is 32 EU/tick.
    public mio_icif_Thermal_Generator(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.THERMAL_GENERATOR_ENTITY_TYPE.get(),
            SlotLayout.builder().input(1).battery().build(), RATED_OUTPUT, 6000L, 0L, 32L, CableTier.LV);
    }

    public mio_icif_Thermal_Generator(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            SlotLayout.builder().input(1).battery().build(), RATED_OUTPUT, 6000L, 0L, 32L, CableTier.LV);
    }
    

    /**
     * Gets the burn time of the fuel.
 * Like the vanilla furnace, it burns the item to make energy if the item is a fuel.
     * @param fuel the fuel item
     * @return the burn time in ticks. 0 means that the item is not a fuel.
     */
    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        return fuelBurnTime(fuel);
    }

    /** A fuel burns this many times shorter than in a furnace. */
    private static final int FURNACE_SHARE = 4;

    /** Shared fuel rule for the machine and its client menu prediction (0.1.11.272: the old grid's rule is gone). */
    public static int fuelBurnTime(ItemStack fuel) {
        if (fuel.isEmpty() || fuel.is(Items.LAVA_BUCKET)) {
            return 0;
        }
        // R12 public game observations: coal/charcoal 400, stick 25, planks 75,
        // carpet 16 and slab 37 ticks. New-platform/addon fuels remain extensions.
        int burnTime = fuel.getBurnTime(null) / FURNACE_SHARE;
        return burnTime > 0 ? burnTime : 0;
    }
    
    
    // ---- 0.1.11.10: furnace temperature, the damper, the chart recorder, the comparator ----------------------------

    /** Ticks from cold to full temperature while firing, and from full to cold without fuel. */
    public static final int WARM_UP = 200, COOL_DOWN = 600;
    /** A banked fire (damper closed, fuel left) cools down to this and holds. */
    public static final double BANKED_HEAT = 0.35;
    /** The damper opens again when the storage falls below this share. */
    public static final double REOPEN = 0.85;
    /** Chart: one revolution is one game day; a point every 300 ticks (15 s), 80 points. */
    public static final int REVOLUTION = 24000, SAMPLE = 300, SAMPLES = REVOLUTION / SAMPLE;


    /** Furnace temperature 0..1 (0 cold; 1 gives all of {@link #HEAT_BONUS}). */
    private double heat;
    /** Burn time left of the current lump, in ticks. */
    private double burnLeft;
    private boolean banked;
    private double lastOutput;
    private final byte[] chartHeat = new byte[SAMPLES], chartOutput = new byte[SAMPLES];
    private long chartIndex = Long.MIN_VALUE;   // no point yet
    private double sumHeat, sumOutput;
    private int sumCount;

    public double getHeat() { return heat; }
    public boolean isBanked() { return banked; }
    public boolean isFiring() { return burnLeft > 0 && !banked && lastOutput > 0; }
    /** Heat and output for the screen, see {@link com.miophas.singularity_iteration.common.energy.Recorder#pack}. */
    public int[] record() { return Recorder.pack(chartHeat, chartOutput); }
    public double getBurnLeft() { return burnLeft; }
    public double getLastOutput() { return lastOutput; }

    /** The output at full temperature in EU/t (the configured output multiplier included). */
    public double maxOutput() { return ratedOutputNow(1); }

    /** 0.1.11.455: a hot furnace is its full output, so a load reads at most 100 %. */
    @Override protected double reportedRating() { return maxOutput(); }

    @Override public double availableOutput() { return burnLeft > 0 || fuelTicksLeft() > 0 ? ratedOutputNow(heat) : super.availableOutput(); }

    /** The output at {@code heat} as a share of the hot output. */
    public static double share(double heat) { return (1 + HEAT_BONUS * heat) / (1 + HEAT_BONUS); }

    private double ratedOutputNow(double heat) { return energyGenerationRate * (1 + HEAT_BONUS * heat) * outputScale(); }

    /** 300 + 1000 x heat kelvin: a cold furnace at room temperature, a full one at 1300 K (a coal bed burns at 1200..1500 K). */
    public static int kelvin(double heat) { return (int) Math.round(300 + 1000 * heat); }

    @Override protected double fuelSeconds() { return fuelTicksLeft() / 20; }

    /** Fuel ticks left: the current lump plus the fuel slot. */
    public double fuelTicksLeft() {
        ItemStack fuel = itemHandler != null ? itemHandler.getStackInSlot(FUEL_SLOT) : ItemStack.EMPTY;
        int per = getFuelBurnTime(fuel);
        return Math.max(0, burnLeft) + (per > 0 ? (double) per * fuel.getCount() : 0);
    }

    /** 0 without fuel; 1..15 with the fuel left (a full stack of coal gives 15). */
    @Override
    public int comparatorSignal() {
        double t = fuelTicksLeft();
        if (t <= 0) return 0;
        // a full stack of coal gives 15
        double full = 64.0 * Math.max(1, fuelBurnTime(new ItemStack(Items.COAL)));
        return 1 + (int) Math.min(14, Math.floor(14 * t / full));
    }

    /** Ticker of the block (replaces the shared generator tick). */
    public static void tickThermal(Level level, BlockPos pos, BlockState state, mio_icif_Thermal_Generator be) {
        if (level.isClientSide()) return;
        be.tickFurnace(level, pos);
        be.record(level.getGameTime());
        TickMarks.saved(be);   // also tells comparators when the signal changes
    }

    /**
     * One tick of the furnace. The independent network keeps its fuel rule (a quarter of the furnace burn time) and does
     * all wire transfers itself.
     */
    private void tickFurnace(Level level, BlockPos pos) {
        chargeItems();
        long stored = energyStorage.getAmount(), cap = energyStorage.getCapacity();
        long room = energyStorage.scexExactAmount().roomBelow(cap).whole();
        // the damper: shut when the storage is full (the fuel waits instead of burning for nothing), open again below 85 %
        if (room <= 0) banked = true;
        else if (banked && stored < cap * REOPEN) banked = false;
        if (!banked && burnLeft <= 0) {
            burnTime = 0;
            ItemStack lump = itemHandler.getStackInSlot(FUEL_SLOT).copyWithCount(1);
            consumeFuel();
            burnLeft = burnTime;
            if (burnTime > 0) inFire = lump;
        }
        boolean firing = burnLeft > 0 && !banked;
        if (firing) {
            heat = Math.min(1, heat + 1.0 / WARM_UP);
            lastOutput = ratedOutputNow(heat);
            produce(lastOutput);   // 0.1.11.13: the framework's sink for both energy modes
            burnLeft = Math.max(0, burnLeft - 1);
        } else {
            lastOutput = 0;
            double floor = burnLeft > 0 ? BANKED_HEAT : 0;
            if (heat > floor) heat = Math.max(floor, heat - 1.0 / COOL_DOWN);
        }
        burnTime = (int) Math.ceil(burnLeft);
        updateActiveState(level, pos, firing);
    }

    /** One point of the chart every {@link #SAMPLE} ticks: the mean temperature and output; a gap (unloaded) is blank. */
    private void record(long gameTime) {
        sumHeat += heat;
        double max = maxOutput();
        sumOutput += max > 0 ? lastOutput / max : 0;
        sumCount++;
        long index = Math.floorDiv(gameTime, (long) SAMPLE);
        if (index == chartIndex) return;
        if (chartIndex != Long.MIN_VALUE && index > chartIndex) {
            int i = (int) Math.floorMod(chartIndex, (long) SAMPLES);
            chartHeat[i] = ink(sumHeat / sumCount);
            chartOutput[i] = ink(sumOutput / sumCount);
            for (long k = chartIndex + 1; k < index && k <= chartIndex + SAMPLES; k++) {
                int j = (int) Math.floorMod(k, (long) SAMPLES);
                chartHeat[j] = 0;
                chartOutput[j] = 0;
            }
        }
        chartIndex = index;
        sumHeat = sumOutput = 0;
        sumCount = 0;
    }

    /** 0 is blank paper; 1..255 is ink at 0..1. */
    private static byte ink(double v) {
        return (byte) (1 + (int) Math.round(Math.max(0, Math.min(1, v)) * 254));
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        if (s.loading() && !s.has("Heat")) heat = burnTime > 0 ? 1 : 0;   // a save from before the fire had a temperature
        if (s.loading() && !s.has("BurnLeft")) burnLeft = burnTime;
        heat = s.io("Heat", heat);
        burnLeft = s.io("BurnLeft", burnLeft);
        banked = s.io("Banked", banked);
        s.bytes("ChartHeat", chartHeat, StateIO.READING);
        s.bytes("ChartOutput", chartOutput, StateIO.READING);
        chartIndex = s.io("ChartIndex", chartIndex, StateIO.READING);
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.detail("spec.mio_icif.burn_time", 1.0 / FURNACE_SHARE, SpecSheet.Unit.PERCENT);
        out.detail("spec.mio_icif.warm_up", WARM_UP, SpecSheet.Unit.TICKS);
    }

    /** 0.1.11.446: no fuel (the base), a closed damper, or a fire that is still cold. */
    @Override
    protected void explainSource(List<MachineProblem> out) {
        super.explainSource(out);
        long stored = energyStorage.getAmount(), cap = energyStorage.getCapacity();
        if (banked && stored < cap) out.add(MachineProblem.of(Cause.STORE_FULL)
            .about(Explain.about("restarts_below", Math.round(REOPEN * 100) + "%")).amount(stored, cap, Unit.EU));
        if (isFiring() && heat < 0.5) out.add(MachineProblem.of(Cause.WARMING).amount(heat, 1, Unit.PERCENT));
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (maxOutput() > 0) out.load(getLastOutput() / maxOutput());
        out.heat(getHeat());
        out.work(inFire, ItemStack.EMPTY, 1 - burnLeft / Math.max(1, burnDuration), burnDuration, itemHandler.getStackInSlot(FUEL_SLOT).isEmpty());
    }

    /** 0.1.11.456: what burns now, for the window; not saved: after a load the next lump shows again. */
    private ItemStack inFire = ItemStack.EMPTY;
}
