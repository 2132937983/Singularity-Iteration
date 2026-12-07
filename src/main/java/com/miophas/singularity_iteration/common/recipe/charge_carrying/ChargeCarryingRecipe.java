package com.miophas.singularity_iteration.common.recipe.charge_carrying;

import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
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
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

import java.util.List;

/** Charge-carrying crafting recipe with vanilla matching, placement and display. */
public class ChargeCarryingRecipe extends NormalCraftingRecipe {

    private final ShapedRecipePattern pattern;
    private final ShapedRecipe vanilla;
    private final ItemStackTemplate result;
    private final boolean transferCharge;
    /** 0.1.11.170: the result takes the stored contents (custom data) of the input that has them (a toolbox made bigger). */
    private final boolean carryContents;

    public ChargeCarryingRecipe(String group, ShapedRecipePattern pattern, ItemStack result, boolean transferCharge) {
        this(group, pattern, result, transferCharge, false);
    }

    public ChargeCarryingRecipe(String group, ShapedRecipePattern pattern, ItemStack result, boolean transferCharge, boolean carryContents) {
        this(group, pattern, ItemStackTemplate.fromNonEmptyStack(result), transferCharge, carryContents);
    }

    public ChargeCarryingRecipe(String group, ShapedRecipePattern pattern, ItemStackTemplate result, boolean transferCharge, boolean carryContents) {
        super(new Recipe.CommonInfo(true), new CraftingBookInfo(CraftingBookCategory.MISC, group));
        this.vanilla = new ShapedRecipe(new Recipe.CommonInfo(true), new CraftingBookInfo(CraftingBookCategory.MISC, group),
            pattern, result);
        this.pattern = pattern;
        this.result = result;
        this.transferCharge = transferCharge;
        this.carryContents = carryContents;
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

    public int getWidth() {
        return vanilla.getWidth();
    }

    public int getHeight() {
        return vanilla.getHeight();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack ret = this.result.create();
        if (this.transferCharge) {
            long totalCharge = collectInputCharge(input);
            chargeResult(ret, totalCharge);
        }
        // 0.1.11.340: a nano piece rebuilt into a quantum piece keeps its shared units on the result itself
        if (com.miophas.singularity_iteration.common.suit.SuitModules.isQuantumPiece(ret)) {
            for (int i = 0; i < input.size(); i++) {
                ItemStack in = input.getItem(i);
                if (com.miophas.singularity_iteration.common.suit.SuitModules.isNanoPiece(in)) {
                    com.miophas.singularity_iteration.common.suit.nano.NanoRebuild.carry(in, ret);
                    break;
                }
            }
        }
        if (this.carryContents) {
            for (int i = 0; i < input.size(); i++) {
                net.minecraft.world.item.component.CustomData data = input.getItem(i).get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                if (data != null) {
                    ret.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, data);
                    break;
                }
            }
        }
        return ret;
    }

    public boolean shouldCarryContents() {
        return this.carryContents;
    }

    @Override
    public RecipeSerializer<ChargeCarryingRecipe> getSerializer() {
        return ChargeCarryingRecipes.CHARGE_CARRYING_SERIALIZER.get();
    }

    /** 供序列化器读写 pattern（{@code ShapedRecipePattern.MAP_CODEC} 需要）。 */
    public ShapedRecipePattern getPattern() {
        return this.pattern;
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

    /** Sum of the charge on every electric input; saturates instead of overflowing. */
    public static long collectInputCharge(CraftingInput input) {
        long totalCharge = 0L;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof IBatteryItem battery) {
                long charge = Math.max(0L, battery.getEnergy(stack));
                totalCharge = charge > Long.MAX_VALUE - totalCharge ? Long.MAX_VALUE : totalCharge + charge;
            }
        }
        return totalCharge;
    }

    /**
     * Gives the result exactly the carried charge, capped at its capacity.
     * {@link IBatteryItem#setEnergy} is optional (a no-op by default), so any
     * charge left on the result after it is drained explicitly. Excess charge
     * beyond the result's capacity is not preserved, as in IC2.
     */
    public static void chargeResult(ItemStack result, long charge) {
        if (result.isEmpty() || !(result.getItem() instanceof IBatteryItem battery)) return;
        battery.setEnergy(result, 0);
        long left = battery.getEnergy(result);
        if (left > 0) battery.extractEnergy(result, left);
        if (charge > 0) battery.addEnergy(result, charge);
    }
}
