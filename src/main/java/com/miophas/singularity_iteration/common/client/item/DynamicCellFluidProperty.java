package com.miophas.singularity_iteration.common.client.item;

import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_dynamic_cell;

import net.minecraft.world.item.ItemStack;

@SuppressWarnings({"null", "deprecation"})
public final class DynamicCellFluidProperty {
    private DynamicCellFluidProperty() {}

    public static float value(ItemStack stack) {
        if (stack.getItem() instanceof mio_icif_dynamic_cell dynamicCell) {
            var fluid = dynamicCell.getFluid(stack);
            if (fluid.isEmpty()) return 0.0F;
            return (float) mio_icif_cells.getCellTypeForFluid(fluid.getFluid());
        }
        return 0.0F;
    }
}