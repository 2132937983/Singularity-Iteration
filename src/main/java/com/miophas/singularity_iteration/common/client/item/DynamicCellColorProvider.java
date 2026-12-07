package com.miophas.singularity_iteration.common.client.item;

import com.miophas.singularity_iteration.common.client.render.ClientFluidModels;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_dynamic_cell;
import com.mojang.serialization.MapCodec;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import org.jspecify.annotations.Nullable;

public final class DynamicCellColorProvider implements ItemTintSource {
    private static final DynamicCellColorProvider INSTANCE = new DynamicCellColorProvider();
    public static final MapCodec<DynamicCellColorProvider> CODEC = MapCodec.unit(INSTANCE);
    private static final int SAMPLE_X = 6;
    private static final int SAMPLE_Y = 8;

    private final Map<Fluid, Integer> colorCache = new IdentityHashMap<>();

    private DynamicCellColorProvider() {}

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        if (!(stack.getItem() instanceof mio_icif_dynamic_cell cell)) return -1;
        var fluid = cell.getFluid(stack);
        if (fluid.isEmpty() || mio_icif_cells.getCellTypeForFluid(fluid.getFluid()) != mio_icif_cells.CELL_TYPE_GENERIC) return -1;

        var model = ClientFluidModels.get(fluid.getFluid());
        int tint = ClientFluidModels.tint(model, fluid);
        if (tint != -1) return tint;
        return colorCache.computeIfAbsent(fluid.getFluid(), key -> {
            var image = model.stillMaterial().sprite().contents().getOriginalImage();
            if (image.getWidth() <= SAMPLE_X || image.getHeight() <= SAMPLE_Y) return -1;
            int pixel = image.getPixel(SAMPLE_X, SAMPLE_Y);
            return ARGB.alpha(pixel) == 0 ? -1 : ARGB.opaque(pixel);
        });
    }

    @Override
    public MapCodec<DynamicCellColorProvider> type() {
        return CODEC;
    }

    public static void invalidateCache() {
        INSTANCE.colorCache.clear();
    }
}
