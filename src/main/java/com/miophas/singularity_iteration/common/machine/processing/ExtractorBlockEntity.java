package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.machine.ProcessCost;

/**
 * 提取机方块实体类
 * 使用电力从原材料中提取更多资
 * 槽位结构
输入 + 1输出 + 1电池 + 4物品
= 7
 */
@SuppressWarnings("null")
public class ExtractorBlockEntity extends SingleInputMachineBlockEntity<ItemRecipe> {
    private final SingleInputRecipe<ItemRecipe> recipeLogic = SingleInputRecipe.of(ItemRecipes.EXTRACTOR, INPUT_SLOT, OUTPUT_SLOT);

    @Override
    protected SingleInputRecipe<ItemRecipe> recipeLogic() {
        return recipeLogic;
    }

    public static final int INPUT_SLOT = 0, OUTPUT_SLOT = 1, BATTERY_SLOT = 2, UPGRADE_SLOT_START = 3, SLOT_COUNT = 7;
    private static final SlotLayout LAYOUT = SlotLayout.builder().input(1).output(1).battery().upgrade(4).build();
    /** The output before the battery: this machine's own order for hoppers. */
    private static final int[] SIDE_SLOTS = {INPUT_SLOT, OUTPUT_SLOT, BATTERY_SLOT};

    /** The stock operation: 200 ticks at 2 EU/t (300 before 0.1.11.455). */
    public static final int DEFAULT_WORK_TIME = 200;
    public static final long DEFAULT_ENERGY_PER_TICK = 2L;
    public static final long DEFAULT_CAPACITY = 600L, DEFAULT_MAX_RECEIVE = 32L;

    public ExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.EXTRACTOR_ELC_ENTITY_TYPE.get(), DEFAULT_CAPACITY, DEFAULT_MAX_RECEIVE, DEFAULT_WORK_TIME, LAYOUT,
            DEFAULT_ENERGY_PER_TICK, CableTier.LV);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return SIDE_SLOTS;
    }

    // ---- 0.1.11.116 (processing overhaul M9): the recipe's own time and power ----

    /**
     * One extraction runs as the recipe writes it (most 60 t × 10 EU/t; gravel, gunpowder and the sulfur ones
     * 90 t × 12 EU/t; tin cans 30 t × 5 EU/t); what it leaves out, the stock 200 t at 2 EU/t.
     */
    public static ProcessCost costOf(@Nullable ItemRecipe recipe) {
        if (recipe == null) return ProcessCost.fixed(DEFAULT_WORK_TIME, DEFAULT_ENERGY_PER_TICK);
        int ticks = recipe.processingTimeOverride().orElse(DEFAULT_WORK_TIME);
        long power = recipe.energyPerTickOverride().isPresent() ? recipe.energyPerTickOverride().getAsInt() : DEFAULT_ENERGY_PER_TICK;
        return ProcessCost.fixed(ticks, power);
    }

    /** The cost of a recipe without its own ({@link #costOf}). */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.use", energyPerTick, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.BY_RECIPE);
        out.main("spec.mio_icif.time", baseMaxProgress, SpecSheet.Unit.TICKS, SpecSheet.Sense.BY_RECIPE);
        out.detail("spec.mio_icif.per_operation", (double) energyPerTick * baseMaxProgress, SpecSheet.Unit.EU, SpecSheet.Sense.BY_RECIPE);
    }

    @Override
    public ProcessCost processCost() {
        return costOf(currentRecipe());
    }

    /** 0.1.10.8: canWork depends only on the inventory, the saved state and the stored energy. */
    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }
}
