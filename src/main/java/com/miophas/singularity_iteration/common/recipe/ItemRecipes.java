// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.recipe;

import static com.miophas.singularity_iteration.common.recipe.ItemRecipeKind.counted;
import static com.miophas.singularity_iteration.common.recipe.ItemRecipeKind.single;
import static com.miophas.singularity_iteration.common.recipe.ItemRecipeKind.withExtra;

import com.miophas.singularity_iteration.common.recipe.block_cutter.BlockCutterRecipe;
import com.miophas.singularity_iteration.common.recipe.generic.NeutronPolymerizerRecipe;
import java.util.List;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * 0.1.11.413: every recipe kind with one item in: id, the time (ticks) and power (EU/t) of a recipe that gives none, icon.
 * A new kind is one line here; {@link mio_icif_ModRecipes} registers its type and serializer.
 */
public final class ItemRecipes {
    private ItemRecipes() {}

    /** The macerators. */
    public static final ItemRecipeKind<ItemRecipe> POWDER = counted("powder", 200, 2, Blocks.PISTON);
    public static final ItemRecipeKind<ItemRecipe> COMPRESSOR = counted("compressor", 200, 2, Blocks.PISTON);
    public static final ItemRecipeKind<ItemRecipe> EXTRACTOR = single("extractor", 200, 2, Blocks.PISTON);
    // the time and the energy of a kind count only for a recipe that names none (an old data pack): never slower than before 0.1.11.455
    /** The three modes of the metal formers. */
    public static final ItemRecipeKind<ItemRecipe> ROLLING = counted("metal_former_rolling", 100, 10, Blocks.IRON_BLOCK);
    public static final ItemRecipeKind<ItemRecipe> CUTTING = counted("metal_former_cutting", 100, 10, Items.IRON_SWORD);
    public static final ItemRecipeKind<ItemRecipe> EXTRUDING = counted("metal_former_extruding", 100, 10, Blocks.HOPPER);
    public static final ItemRecipeKind<BlockCutterRecipe> BLOCK_CUTTER = BlockCutterRecipe.newKind();
    public static final ItemRecipeKind<NeutronPolymerizerRecipe> NEUTRON_POLYMERIZER = NeutronPolymerizerRecipe.newKind();
    /** The ore washer (mB of water) and the thermal centrifuge (HU it must be heated to), up to three results. */
    public static final ItemRecipeKind<SeparationRecipe> WASHER = SeparationRecipe.newKind("washer", 200, 10, Items.WATER_BUCKET, "wateramount", 200);
    public static final ItemRecipeKind<SeparationRecipe> CENTRIFUGE = SeparationRecipe.newKind("centrifuge", 300, 48, Blocks.FURNACE, "minheat", 5000);

    // the kinds without recipes in the mod: add-ons (the recipe API) and data packs use them
    /** The extra number is the experience. */
    public static final ItemRecipeKind<ItemRecipe> ELECTRIC_FURNACE = withExtra("electric_furnace", 200, 10, Blocks.FURNACE, "experience", 0F);
    /** The extra number is the chance of the result (0 to 1); below 0 it is the recycler's own 1/8. */
    public static final ItemRecipeKind<ItemRecipe> RECYCLER = withExtra("recycler", 200, 10, Blocks.GREEN_WOOL, "chance", -1F);
    public static final ItemRecipeKind<ItemRecipe> ELECTROLYZER = single("electrolyzer", 200, 10, Blocks.LIGHTNING_ROD);
    public static final ItemRecipeKind<ItemRecipe> BLENDER = single("blender", 200, 10, Blocks.PISTON);
    public static final ItemRecipeKind<ItemRecipe> LATHE = single("lathe", 200, 10, Blocks.GRINDSTONE);
    public static final ItemRecipeKind<ItemRecipe> WELDER = single("welder", 200, 10, Blocks.CAMPFIRE);
    public static final ItemRecipeKind<ItemRecipe> LASER_ENGRAVER = single("laser_engraver", 200, 10, Blocks.REDSTONE_LAMP);
    public static final ItemRecipeKind<ItemRecipe> PRECISION_ASSEMBLER = single("precision_assembler", 200, 10, Blocks.CRAFTING_TABLE);
    public static final ItemRecipeKind<ItemRecipe> VACUUM_FREEZER = single("vacuum_freezer", 200, 10, Blocks.PACKED_ICE);
    public static final ItemRecipeKind<ItemRecipe> PLASMA_FURNACE = single("plasma_furnace", 200, 10, Blocks.FURNACE);
    public static final ItemRecipeKind<ItemRecipe> REPLICATOR = single("replicator", 200, 10, Blocks.DIAMOND_BLOCK);
    public static final ItemRecipeKind<ItemRecipe> SCANNER = single("scanner", 200, 10, Blocks.EMERALD_BLOCK);

    /** Every kind. */
    public static final List<ItemRecipeKind<?>> ALL = List.of(POWDER, COMPRESSOR, EXTRACTOR, ROLLING, CUTTING, EXTRUDING, BLOCK_CUTTER,
        NEUTRON_POLYMERIZER, WASHER, CENTRIFUGE, ELECTRIC_FURNACE, RECYCLER, ELECTROLYZER, BLENDER, LATHE, WELDER, LASER_ENGRAVER,
        PRECISION_ASSEMBLER, VACUUM_FREEZER, PLASMA_FURNACE, REPLICATOR, SCANNER);
}
