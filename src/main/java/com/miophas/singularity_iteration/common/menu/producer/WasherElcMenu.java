package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/** The ore washing plant. */
public class WasherElcMenu extends ProcessingMenu<mio_icif_washer_elc> {
    public static final int WATER_BUCKET_SLOT = 5, EMPTY_BUCKET_SLOT = 6;

    public final Value fluidAmount = value(mio_icif_washer_elc::getFluidAmount), fluidCapacity = value(mio_icif_washer_elc::getFluidCapacity);
    /** The water through the drum for a washing, and what is lost of it, mB. */
    public final Value grossWater = value(mio_icif_washer_elc::grossWaterPerOperation), netWater = value(mio_icif_washer_elc::netWaterPerOperation);

    public WasherElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public WasherElcMenu(int id, Inventory inventory, @Nullable mio_icif_washer_elc machine) {
        super(mio_icif_menus.WASHER_ELC_MENU_TYPE.get(), id, inventory, machine, 11, mio_icif_washer_elc::processStatus);
        input(0, MergedSlots.Washer.IN_X, MergedSlots.Washer.IN_Y);
        for (int i = 0; i < 3; i++) output(1 + i, MergedSlots.Washer.OUT_X, MergedSlots.Washer.OUT_TOP_Y + i * MergedSlots.Washer.OUT_STEP);
        battery(4);
        slot(WATER_BUCKET_SLOT, MergedSlots.LEFT_X, MergedSlots.LEFT_TOP_Y, stack -> holdsWater(stack)
            && (blockEntity != null ? blockEntity.getFluidAmount() < blockEntity.getFluidCapacity() : fluidAmount.get() < fluidCapacity.get()));
        output(EMPTY_BUCKET_SLOT, MergedSlots.LEFT_X, MergedSlots.LEFT_SECOND_Y);
        upgrades(7, 4);
        addCustomMoveRule(WasherElcMenu::holdsWater, WATER_BUCKET_SLOT, WATER_BUCKET_SLOT + 1);
        player(inventory);
    }

    private static boolean holdsWater(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET) || mio_icif_cells.isCellContainingFluid(stack, Fluids.WATER);
    }
}
