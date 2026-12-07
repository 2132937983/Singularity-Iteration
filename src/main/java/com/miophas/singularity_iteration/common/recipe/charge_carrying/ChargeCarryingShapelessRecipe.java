package com.miophas.singularity_iteration.common.recipe.charge_carrying;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import java.util.List;

/** Charge-carrying crafting recipe with vanilla matching, placement and display. */
public class ChargeCarryingShapelessRecipe extends NormalCraftingRecipe {

    private final List<Ingredient> ingredientList;
    private final ShapelessRecipe vanilla;
    private final ItemStackTemplate result;
    private final boolean transferCharge;

    public ChargeCarryingShapelessRecipe(String group, List<Ingredient> ingredients, ItemStack result, boolean transferCharge) {
        this(group, ingredients, ItemStackTemplate.fromNonEmptyStack(result), transferCharge);
    }

    public ChargeCarryingShapelessRecipe(String group, List<Ingredient> ingredients, ItemStackTemplate result, boolean transferCharge) {
        super(new Recipe.CommonInfo(true), new CraftingBookInfo(CraftingBookCategory.MISC, group));
        this.ingredientList = List.copyOf(ingredients);
        this.vanilla = new ShapelessRecipe(new Recipe.CommonInfo(true), new CraftingBookInfo(CraftingBookCategory.MISC, group),
            result, this.ingredientList);
        this.result = result;
        this.transferCharge = transferCharge;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return vanilla.matches(input, level);
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return vanilla.placementInfo();
    }

    @Override
    public List<RecipeDisplay> display() {
        return vanilla.display();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack ret = this.result.create();
        if (this.transferCharge) {
            ChargeCarryingRecipe.chargeResult(ret, ChargeCarryingRecipe.collectInputCharge(input));
        }
        return ret;
    }

    @Override
    public RecipeSerializer<ChargeCarryingShapelessRecipe> getSerializer() {
        return ChargeCarryingRecipes.CHARGE_CARRYING_SHAPELESS_SERIALIZER.get();
    }

    public List<Ingredient> getIngredientList() {
        return this.ingredientList;
    }

    public ItemStack getResult() {
        return this.result.create();
    }

    ItemStackTemplate resultTemplate() {
        return this.result;
    }

    public boolean shouldTransferCharge() {
        return this.transferCharge;
    }
}
