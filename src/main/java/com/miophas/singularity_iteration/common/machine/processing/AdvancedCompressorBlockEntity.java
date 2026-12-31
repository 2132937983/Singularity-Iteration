package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.processing.Pressing;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.machine.ProcessCost;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;

/**
 * 进阶高压压缩机 (advanced compressor). 0.1.11.112 (processing overhaul M5): a hydraulic press with an accumulator.
 * <ul>
 *   <li><b>Accumulator.</b> The pump charges a gas-loaded accumulator from the grid (MV, up to 128 EU/t); the machine's
 *       energy buffer is that accumulator, 20,000 EU at a full 32 MPa (more with overclockers and storage upgrades). The
 *       oil pressure shown is the stored share of it.</li>
 *   <li><b>Stroke.</b> A pressing does the recipe's work (its time × EU/t, as the compressor does) in a quarter of the
 *       recipe's time at four times the recipe's power.</li>
 *   <li><b>Pressure.</b> 0.1.11.455: the pressure drives the ram: with a full accumulator the same power does
 *       {@link #PRESSURE_BONUS} more work, and a weak supply slows the stroke down. A stroke used to wait until the
 *       accumulator held all of it.</li>
 * </ul>
 * It used to be a {@code GenericMachineBlockEntity} (25 EU/t × 70 ticks for everything, registered through the machine
 * builder from its constructor). The slots keep their order (input, output, battery, four upgrades) and the stored energy
 * carries over as accumulator charge.
 */
@SuppressWarnings("null")
public class AdvancedCompressorBlockEntity extends SingleInputMachineBlockEntity<ItemRecipe> implements ProcessCost.Source {
    public static final int INPUT_SLOT = 0, OUTPUT_SLOT = 1, BATTERY_SLOT = 2, UPGRADE_SLOT_START = 3, SLOT_COUNT = 7;
    private static final SlotLayout LAYOUT = SlotLayout.builder().input(1).output(1).battery().upgrade(4).build();

    public static final long DEFAULT_MAX_RECEIVE = 128L;
    /** The stroke takes this share of the recipe's time (and four times its power). */
    public static final int STROKE_SPEED = 4;
    /** Stock stroke (a recipe without its own time): 200 / 4 = 50 ticks at 8 EU/t. */
    public static final int DEFAULT_WORK_TIME = Pressing.STOCK_TICKS / STROKE_SPEED;
    public static final long DEFAULT_ENERGY_PER_TICK = Pressing.STOCK_POWER * STROKE_SPEED;

    private final SingleInputRecipe<ItemRecipe> recipeLogic = SingleInputRecipe.of(ItemRecipes.COMPRESSOR, INPUT_SLOT, OUTPUT_SLOT);

    @Override
    protected SingleInputRecipe<ItemRecipe> recipeLogic() {
        return recipeLogic;
    }

    /** 0.1.11.455: a full accumulator drives the ram this much faster at the same power; an empty one at the rated speed. */
    public static final double PRESSURE_BONUS = 0.5;

    public AdvancedCompressorBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.COMPRESSOR_ADVANCED_ELC_ENTITY_TYPE.get(), Pressing.ACCUMULATOR_ENERGY, DEFAULT_MAX_RECEIVE, DEFAULT_WORK_TIME, LAYOUT,
            DEFAULT_ENERGY_PER_TICK, CableTier.MV);
    }

    // ---- cost and accumulator ----------------------------------------------------------------------------------------

    /** The recipe's work in a quarter of its time: the same energy at four times the power. */
    @Override
    public ProcessCost processCost() {
        ProcessCost press = Pressing.cost(currentRecipe());
        int ticks = Math.max(1, (press.ticks() + STROKE_SPEED - 1) / STROKE_SPEED);
        long power = Math.max(1L, (press.energy() + ticks - 1) / ticks);
        return new ProcessCost(power * ticks, power);
    }

    /** The accumulator: 20,000 EU at the current overclock (it holds the hardest stroke), plus storage upgrades. */
    @Override
    protected long getProcessingCapacity() {
        double scale = Math.max(1.0, frozenOperationEnergy(upgradeStats.getEnergyUsageMultiplier() * upgradeStats.getProcessTimeMultiplier()));   // 0.1.11.294
        return Math.max((long) Math.ceil(Pressing.ACCUMULATOR_ENERGY * scale), parallelBufferExtra())   // 0.1.11.286
            + upgradeStats.getEnergyStorageCount() * MachineUpgradeStats.ENERGY_STORAGE_BONUS;
    }

    /** The energy of the stroke at the current overclock (EU). */
    public long strokeEnergy() {
        if (runsParallel()) return parallelEnergyPerOperation();   // 0.1.11.286: several strokes a tick, each paid alone
        return getEffectiveEnergyPerTick() * Math.max(1, getMaxProgress());
    }

    /**
     * 0.1.11.455: the pressure of the accumulator drives the ram. A stroke no longer waits for the whole energy of itself: from
     * empty it starts at once and goes on as the supply allows.
     */
    @Override
    protected double momentumBonus() { return PRESSURE_BONUS; }

    @Override
    protected double momentumLevel() { return (double) apiGetStoredEnergy() / Math.max(1, getEffectiveCapacity()); }

    /** Oil pressure now (MPa): the stored share of the accumulator. */
    public double pressureMpa() {
        long cap = Math.max(1, getEffectiveCapacity());
        return Pressing.FULL_PRESSURE_MPA * Math.min(1.0, (double) apiGetStoredEnergy() / cap);
    }

    /** Pressure the next stroke needs (MPa). */
    public double requiredPressureMpa() {
        long cap = Math.max(1, getEffectiveCapacity());
        return Pressing.FULL_PRESSURE_MPA * Math.min(1.0, (double) strokeEnergy() / cap);
    }

    /** 0.1.11.455: the accumulator pressure, for the sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.flow(getMomentum());
    }

}
