package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorMenu;
import com.miophas.singularity_iteration.common.processing.Comminution;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.machine.ProcessCost;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.common.processing.SiMaterials;

/**
 * 进阶旋风打粉机 (advanced cyclone macerator). 0.1.11.109 (processing overhaul M2): a dry air-swept mill with a cyclone
 * classifier, in closed circuit.
 * <ul>
 *   <li><b>Closed circuit.</b> The cyclone takes the fines away and returns the coarse particles to the mill, so nothing
 *       is ground twice: the energy per operation is 80 % of the macerator's (Bond's law at 47.2 EU per unit of work
 *       index, {@link Comminution}). Iron ore 480 EU (was 750).</li>
 *   <li><b>Rotor.</b> At full speed it draws 12 EU/t (MV): iron ore in 40 ticks. The rotor and fan have inertia: they
 *       speed up 10 % a second while the mill has work and power, and coast down 5 % a second otherwise. Below full
 *       speed the mill runs that share of the ticks, so its mean power and its speed fall together and the energy per
 *       operation stays the same.</li>
 *   <li><b>Hold speed.</b> A switch on the machine (menu button {@link AdvancedMaceratorMenu#BUTTON_HOLD_SPEED}) keeps the
 *       rotor turning while the mill is idle for {@link #HOLD_EU_PER_TICK} EU/t, so the next item runs at full speed.</li>
 *   <li><b>Cyclone.</b> At full speed the cut size d50 is about 75 μm with a circulating load of about 250 %
 *       ({@link #cutSizeMicrons()}, {@link #circulatingLoadPercent()}; the screen shows them).</li>
 * </ul>
 * It used to be a {@code GenericMachineBlockEntity} (5 EU/t × 150 ticks for everything, 750 EU, registered through the
 * machine builder from its constructor). The slots keep their order (input, output, battery, four upgrades), so saves
 * load unchanged; the rotor starts at rest.
 */
@SuppressWarnings("null")
public class AdvancedMaceratorBlockEntity extends SingleInputMachineBlockEntity<ItemRecipe> implements ProcessCost.Source {
    public static final int INPUT_SLOT = 0, OUTPUT_SLOT = 1, BATTERY_SLOT = 2, UPGRADE_SLOT_START = 3, SLOT_COUNT = 7;
    private static final SlotLayout LAYOUT = SlotLayout.builder().input(1).output(1).battery().upgrade(4).build();

    /** Stock buffer (EU), as before; the hardest operation is added on top. */
    public static final long DEFAULT_CAPACITY = 750L;
    public static final long DEFAULT_MAX_RECEIVE = 128L;
    /** Power at full rotor speed (EU/t). */
    public static final long DEFAULT_ENERGY_PER_TICK = 12L;
    /** Closed-circuit energy factor: the cyclone returns the coarse part, nothing is overground. */
    public static final double EFFICIENCY = 0.8;
    /** Ticks per operation for iron ore at full speed (the reference; the material decides). */
    public static final int DEFAULT_WORK_TIME = 40;
    /** The hardest common operation (gravel, about 952 EU) sizes the buffer. */
    public static final long MAX_OPERATION_ENERGY = 960L;
    /** Rotor speed change per tick: +10 % a second spinning up, −5 % a second coasting. */
    public static final double SPIN_UP_PER_TICK = 0.10 / 20, COAST_PER_TICK = 0.05 / 20;
    /** Power to keep the rotor turning while idle (hold speed). */
    public static final long HOLD_EU_PER_TICK = 1L;
    /** Cyclone at full speed: cut size d50 (μm) and circulating load (%). */
    public static final double FULL_SPEED_D50 = 75, FULL_SPEED_CIRCULATING_LOAD = 250;

    private final SingleInputRecipe<ItemRecipe> recipeLogic = SingleInputRecipe.of(ItemRecipes.POWDER, INPUT_SLOT, OUTPUT_SLOT);

    @Override
    protected SingleInputRecipe<ItemRecipe> recipeLogic() {
        return recipeLogic;
    }

    /** Rotor speed, 0..1 (saved). */
    private double speed;
    /** Fraction of a run tick carried to the next tick (saved). */
    private double carry;
    /** Keep the rotor turning while idle (saved). */
    private boolean holdSpeed;
    /** The rotor is held this tick (for the screen). */
    private boolean holding;

    public AdvancedMaceratorBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.POWDER_ADVANCED_ELC_ENTITY_TYPE.get(), DEFAULT_CAPACITY, DEFAULT_MAX_RECEIVE, DEFAULT_WORK_TIME, LAYOUT,
            DEFAULT_ENERGY_PER_TICK, CableTier.MV);
    }

    // ---- cost --------------------------------------------------------------------------------------------------------

    /** The energy of one operation: 80 % of the macerator's for the material, at 12 EU/t. */
    @Override
    public ProcessCost processCost() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty() || level == null) return ProcessCost.fixed(DEFAULT_WORK_TIME, DEFAULT_ENERGY_PER_TICK);
        return Comminution.maceratorCost(input, currentRecipe(), DEFAULT_ENERGY_PER_TICK, EFFICIENCY);
    }

    /** The stock 750 EU plus the hardest operation at the current overclock; it does not change with the input. */
    @Override
    protected long getProcessingCapacity() {
        return capacityFor(MAX_OPERATION_ENERGY);
    }

    // ---- rotor -------------------------------------------------------------------------------------------------------

    /** 0.1.11.286: past one operation a tick, the operations follow the rotor speed too. */
    @Override
    protected double speedShare() {
        return speed;
    }

    /** Runs on the share of the ticks equal to the rotor speed (none at rest). */
    @Override
    protected boolean advanceThisTick() {
        carry += speed;
        if (carry >= 1) { carry -= 1; return true; }
        return false;
    }

    /** The rotor speeds up while the mill works, is held, or coasts down. */
    @Override
    protected void afterWork() {
        double before = speed;
        holding = false;
        if (isWorking) {
            speed = Math.min(1, speed + SPIN_UP_PER_TICK);
        } else if (holdSpeed && speed > 0 && canWorkRedstone() && apiUseEnergy(HOLD_EU_PER_TICK, true) >= HOLD_EU_PER_TICK
                && apiUseEnergy(HOLD_EU_PER_TICK, false) >= HOLD_EU_PER_TICK) {
            holding = true;
        } else {
            speed = Math.max(0, speed - COAST_PER_TICK);
            if (speed == 0) carry = 0;
        }
        if (speed != before) setChanged();
    }

    /** 0.1.11.110: the work index of the input ×10 (0 without input), for the screen. */
    public int workIndexTenths() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        return input.isEmpty() ? 0 : (int) Math.round(SiMaterials.workIndexOrDefault(input) * 10);
    }

    public double getRotorSpeed() { return speed; }
    public boolean isHoldingSpeed() { return holdSpeed; }
    public boolean isHolding() { return holding; }

    public void toggleHoldSpeed() { setHoldSpeed(!holdSpeed); }

    public void setHoldSpeed(boolean hold) {
        if (holdSpeed == hold) return;
        holdSpeed = hold;
        setChanged();
    }

    /** The material sets the time; the power is that of the full rotor speed. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.use", energyPerTick, SpecSheet.Unit.EU_PER_TICK);
        out.detail("spec.mio_icif.spin_up", 1 / SPIN_UP_PER_TICK, SpecSheet.Unit.TICKS);
        out.detail("spec.mio_icif.hold_use", HOLD_EU_PER_TICK, SpecSheet.Unit.EU_PER_TICK);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.flag("setting.mio_icif.hold_speed", holdSpeed, false, this::setHoldSpeed);
    }

    // ---- save --------------------------------------------------------------------------------------------------------

    @Override
    protected void state(StateIO s) {
        super.state(s);
        speed = s.io("cyclone_speed", speed);
        carry = s.io("cyclone_carry", carry);
        holdSpeed = s.io("cyclone_hold", holdSpeed);
        if (s.loading()) {
            speed = Math.max(0, Math.min(1, speed));
            carry = Math.max(0, Math.min(1, carry));
        }
    }

    /** 0.1.11.448: what it grinds, too. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.variant(GrindingMaterial.of(itemHandler.getStackInSlot(INPUT_SLOT)).ordinal());
    }
}
