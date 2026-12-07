package com.miophas.singularity_iteration.common.client.integration.jei;

import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingRecipe;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingShapelessRecipe;
import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.ItemLike;

/** Keeps charged stacks distinct in the ingredient list and preserves custom crafting layouts. */
public final class ChargedInputs {
    private static final Set<Item> ITEMS = new HashSet<>();
    public static final String CHARGED = "charged";
    static final String NONE = "";

    private ChargedInputs() {}

    @FunctionalInterface
    interface TextSubtype {
        String apply(ItemStack stack, UidContext context);
    }

    static ISubtypeInterpreter<ItemStack> interpreter(TextSubtype text) {
        return (stack, context) -> {
            String key = text.apply(stack, context);
            return key == null || key.isEmpty() ? null : key;
        };
    }

    static void register(ISubtypeRegistration registration, ItemLike item, ISubtypeInterpreter<ItemStack> interpreter) {
        registration.registerSubtypeInterpreter(item.asItem(), interpreter);
        ITEMS.add(item.asItem());
    }

    static boolean isRegistered(Item item) {
        return ITEMS.contains(item);
    }

    public static boolean isCharged(ItemStack stack) {
        if (stack.getItem() instanceof IBatteryItem battery) return battery.getEnergy(stack) > 0;
        var data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        return data != null && data.copyTagWithoutId().getLongOr("energy", 0) > 0;
    }

    static String subtype(ItemStack stack, UidContext context) {
        return context != UidContext.Recipe && isCharged(stack) ? CHARGED : NONE;
    }

    static void registerExtensions(IVanillaCategoryExtensionRegistration registration) {
        var crafting = registration.getCraftingCategory();
        crafting.addExtension(ChargeCarryingRecipe.class, new ICraftingCategoryExtension<ChargeCarryingRecipe>() {
            @Override
            public List<SlotDisplay> getIngredients(RecipeHolder<ChargeCarryingRecipe> holder) {
                return holder.value().getPattern().ingredients().stream()
                    .map(value -> value.map(Ingredient::display).orElse(SlotDisplay.Empty.INSTANCE)).toList();
            }

            @Override
            public int getWidth(RecipeHolder<ChargeCarryingRecipe> holder) {
                return holder.value().getWidth();
            }

            @Override
            public int getHeight(RecipeHolder<ChargeCarryingRecipe> holder) {
                return holder.value().getHeight();
            }
        });
        crafting.addExtension(ChargeCarryingShapelessRecipe.class, holder -> holder.value().getIngredientList().stream()
            .map(Ingredient::display).toList());
    }

    /** Keeps a charged display variant from becoming the batch crafter's template. */
    public static ItemStack recipeStack(IRecipeSlotView view, ItemStack displayed) {
        if (!ITEMS.contains(displayed.getItem()) || !isCharged(displayed)) return displayed;
        return view.getItemStacks().filter(stack -> !isCharged(stack)).findFirst().orElse(displayed);
    }
}
