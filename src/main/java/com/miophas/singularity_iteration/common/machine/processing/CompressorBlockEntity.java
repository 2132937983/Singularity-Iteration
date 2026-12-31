package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.common.processing.Pressing;
import com.miophas.singularity_iteration.core.api.machine.ProcessCost;

/**
 * 电力压缩机方块实体类
 * 使用电力进行压缩加工，将物品压缩成其他形
 * 拥有4个物品槽：输入槽、电池槽、输出槽、额外槽
 */
@SuppressWarnings("null")
public class CompressorBlockEntity extends SingleInputMachineBlockEntity<ItemRecipe> implements ProcessCost.Source {
    private final SingleInputRecipe<ItemRecipe> recipeLogic = SingleInputRecipe.of(ItemRecipes.COMPRESSOR, INPUT_SLOT, OUTPUT_SLOT);

    @Override
    protected SingleInputRecipe<ItemRecipe> recipeLogic() {
        return recipeLogic;
    }

    /** Slot 3 is unused; it stays so that the upgrades of saved machines keep their places. */
    public static final int INPUT_SLOT = 0, BATTERY_SLOT = 1, OUTPUT_SLOT = 2, EXTRA_SLOT = 3, UPGRADE_SLOT_START = 4, SLOT_COUNT = 8;
    private static final SlotLayout LAYOUT = SlotLayout.builder().input(1).battery().output(1).extra(1).upgrade(4).build();

    /** The stock operation: 200 ticks at 2 EU/t (300 before 0.1.11.455). */
    public static final int DEFAULT_WORK_TIME = Pressing.STOCK_TICKS;
    public static final long DEFAULT_ENERGY_PER_TICK = 2L;
    public static final long DEFAULT_CAPACITY = 600L, DEFAULT_MAX_RECEIVE = 32L;

    public CompressorBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.COMPRESSOR_ELC_ENTITY_TYPE.get(), DEFAULT_CAPACITY, DEFAULT_MAX_RECEIVE, DEFAULT_WORK_TIME, LAYOUT,
            DEFAULT_ENERGY_PER_TICK, CableTier.LV);
    }

    /**
     * 0.1.11.112 (processing overhaul M5): one pressing runs as the recipe writes it (time and EU/t: soft blocks
     * 65 t × 5 EU/t, dense plates 240 t × 20 EU/t, industrial diamond 360 t × 30 EU/t); a recipe without them, or no
     * input, the stock 200 t at 2 EU/t.
     */
    @Override
    public ProcessCost processCost() {
        return Pressing.cost(currentRecipe());
    }

    /**
     * 0.1.11.112: the buffer holds the stock 600 EU plus 18,000 EU at the current overclock, so it
     * does not change (and lose stored energy) with the input.
     */
    @Override
    protected long getProcessingCapacity() {
        return capacityFor(Pressing.MAX_OPERATION_ENERGY);
    }

    /** 0.1.10.8: canWork depends only on the inventory, the saved state and the stored energy. */
    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }
}
