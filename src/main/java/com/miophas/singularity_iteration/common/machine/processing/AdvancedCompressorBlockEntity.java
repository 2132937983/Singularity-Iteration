package com.miophas.singularity_iteration.common.machine.processing;

import java.util.List;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.processing.Pressing;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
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
 *       recipe's time, drawn from the accumulator at four times the recipe's power. A stroke starts only when the
 *       accumulator holds the whole stroke (the pressure of the operation, e.g. a dense plate 12.8 MPa, the industrial
 *       diamond 28.8 MPa); until then the press waits and the screen says it is charging.</li>
 *   <li><b>Rate.</b> With a strong supply the pump keeps up and the press runs every stroke back to back: four times the
 *       compressor's speed. With a weak one it runs as fast as the pump refills the accumulator.</li>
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
    /** Stock stroke (a recipe without its own time): 300 / 4 = 75 ticks at 8 EU/t. */
    public static final int DEFAULT_WORK_TIME = Pressing.STOCK_TICKS / STROKE_SPEED;
    public static final long DEFAULT_ENERGY_PER_TICK = Pressing.STOCK_POWER * STROKE_SPEED;

    private final SingleInputRecipe<ItemRecipe> recipeLogic = SingleInputRecipe.of(ItemRecipes.COMPRESSOR, INPUT_SLOT, OUTPUT_SLOT);

    @Override
    protected SingleInputRecipe<ItemRecipe> recipeLogic() {
        return recipeLogic;
    }

    /** The press is waiting for the accumulator this tick (for the screen). */
    private boolean charging;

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

    /** 0.1.11.286: in parallel mode each stroke pays for itself; the accumulator does not wait for a whole one. */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        charging = false;
        return super.runParallelOperations(operations, energyPerOperation);
    }

    /** The accumulator pays for a whole stroke at once, thus "not enough power" is the wait for its pressure. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (!charging) return;
        out.removeIf(p -> p.cause() == MachineProblem.Cause.NO_POWER);
        out.add(MachineProblem.of(MachineProblem.Cause.CHARGING).amount(apiGetStoredEnergy(), strokeEnergy(), MachineProblem.Unit.EU));
    }

    /** Waiting for the accumulator to hold one stroke. */
    @Override
    protected int readyStatus() {
        return charging ? ProcessStatus.CHARGING : super.readyStatus();
    }

    @Override
    protected boolean beforeParallelOperation() {
        charging = false;
        return true;
    }

    /** A stroke starts only when the accumulator holds all of it; once started it runs to the end. */
    @Override
    protected boolean advanceThisTick() {
        if (progress > 0) { charging = false; return true; }
        charging = apiGetStoredEnergy() < strokeEnergy();
        return !charging;
    }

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

    @Override
    protected void afterWork() {
        if (!isWorking()) charging = false;
    }

}
