package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.menu.producer.MatronElcMenu;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.fluids.FluidStack;

/** The crop matron: weed-ex, fertilizer, water, and the two tanks. */
@OnlyIn(Dist.CLIENT)
public class CropMatronScreen extends CalmScreen<MatronElcMenu> {

    private static final int WEED_EX_CAPACITY = 2000;

    public CropMatronScreen(MatronElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 192);
        energy(156, 82, menu.energy, menu.maxEnergy);
        tank(50, 71, 76, 16, menu.water::fluid, menu.water::capacity, Fluids.WATER.getFluidType().getDescription());
        tank(50, 89, 76, 16, () -> new FluidStack(mio_icif_fluids.WEED_EX.get(), menu.weedExAmount.get()), () -> WEED_EX_CAPACITY,
            mio_icif_fluids.WEED_EX_TYPE.get().getDescription());
        ItemStack cell = SlotSilhouettes.forType(SlotType.FLUID_INPUT);
        wants(1, 1, cell, () -> Fluids.WATER.getFluidType().getDescription());
        wants(3, 7, cell, () -> mio_icif_fluids.WEED_EX_TYPE.get().getDescription());
        ItemStack fertilizer = ProcessInstrumentScreen.itemOf("mio_icif:resource/item_fertilizer");
        wants(10, 7, fertilizer, fertilizer::getHoverName);
    }
}
