package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_molecular_transformer;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The molecular transformer. */
public class MolecularTransformerMenu extends ElectricMenu<mio_icif_molecular_transformer> {

    public static final int INPUT_SLOT = 0, INPUT_X = 12, INPUT_Y = 17, OUTPUT_X = 148, OUTPUT_Y = 17;
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 204;

    /** The EU paid in percent of the recipe's, the recipe's EU and what went in in the last tick. */
    public final Value progress = value(mio_icif_molecular_transformer::getRecipePercent), recipeEU = value(mio_icif_molecular_transformer::getRecipeEU),
        powerNow = value(mio_icif_molecular_transformer::getLastEnergyPerTick);

    public MolecularTransformerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public MolecularTransformerMenu(int id, Inventory inventory, @Nullable mio_icif_molecular_transformer machine) {
        super(mio_icif_menus.MOLECULAR_TRANSFORMER_MENU_TYPE.get(), id, inventory, machine, 2);
        input(INPUT_SLOT, INPUT_X, INPUT_Y);
        output(1, OUTPUT_X, OUTPUT_Y);
        player(inventory, 122, 180);
    }
}
