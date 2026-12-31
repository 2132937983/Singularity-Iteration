package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.common.processing.Comminution;
import com.miophas.singularity_iteration.common.processing.SiMaterials;
import com.miophas.singularity_iteration.core.api.machine.ProcessCost;

/**
 * 打粉机方块实体类
 * 使用电力将物品粉碎成粉末
 */
@SuppressWarnings("null")
public class MaceratorBlockEntity extends SingleInputMachineBlockEntity<ItemRecipe> implements ProcessCost.Source {
    private final SingleInputRecipe<ItemRecipe> recipeLogic = SingleInputRecipe.of(ItemRecipes.POWDER, INPUT_SLOT, OUTPUT_SLOT);

    @Override
    protected SingleInputRecipe<ItemRecipe> recipeLogic() {
        return recipeLogic;
    }

    public static final int INPUT_SLOT = 0, BATTERY_SLOT = 1, OUTPUT_SLOT = 2, UPGRADE_SLOT_START = 3, SLOT_COUNT = 7;
    private static final SlotLayout LAYOUT = SlotLayout.builder().input(1).battery().output(1).upgrade(4).build();

    /** The stock operation: 200 ticks at 2 EU/t (300 before 0.1.11.455). */
    public static final int DEFAULT_WORK_TIME = 200;
    public static final long DEFAULT_ENERGY_PER_TICK = 2L;
    public static final long DEFAULT_CAPACITY = 600L, DEFAULT_MAX_RECEIVE = 32L;

    public MaceratorBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.POWDER_ELC_ENTITY_TYPE.get(), DEFAULT_CAPACITY, DEFAULT_MAX_RECEIVE, DEFAULT_WORK_TIME, LAYOUT,
            DEFAULT_ENERGY_PER_TICK, CableTier.LV);
    }

    /** The material sets the time; the power is always the same. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.use", energyPerTick, SpecSheet.Unit.EU_PER_TICK);
    }

    /**
     * 0.1.11.108 (processing overhaul M1): the cost of one operation follows the material's Bond work index at a fixed
     * 2 EU/t: 31.5 EU per unit of work index (iron ore 400 EU, 200 ticks; glass 97 EU; gravel 794 EU). A
     * recipe that sets its own time keeps it. Without input it is the 400 EU of iron ore.
     */
    @Override
    public ProcessCost processCost() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty() || level == null)
            return ProcessCost.fixed(DEFAULT_WORK_TIME, DEFAULT_ENERGY_PER_TICK);
        return Comminution.maceratorCost(input, currentRecipe(), DEFAULT_ENERGY_PER_TICK, 1.0);
    }

    /** 0.1.11.110: the work index of the input ×10 (0 without input), for the screen. */
    public int workIndexTenths() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        return input.isEmpty() ? 0 : (int) Math.round(SiMaterials.workIndexOrDefault(input) * 10);
    }

    /** 0.1.11.108: the energy of the hardest common operation (gravel, about 794 EU) fits the buffer, which did not shrink with it. */
    public static final long MAX_OPERATION_ENERGY = 1200L;

    /**
     * 0.1.11.108: the buffer holds the stock 600 EU plus the hardest operation at the current overclock, so it does not
     * change (and lose stored energy) when the input changes.
     */
    @Override
    protected long getProcessingCapacity() {
        return capacityFor(MAX_OPERATION_ENERGY);
    }

    /** 0.1.10.8: canWork depends only on the inventory, the saved state and the stored energy. */
    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }

    /** 0.1.11.448: what it grinds, too. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.variant(GrindingMaterial.of(itemHandler.getStackInSlot(INPUT_SLOT)).ordinal());
    }
}
