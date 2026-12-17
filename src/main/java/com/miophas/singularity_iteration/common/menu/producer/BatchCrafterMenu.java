package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_batch_crafter;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The batch crafter: the pattern in the grid, a slot for each of its ingredients. */
public class BatchCrafterMenu extends ElectricMenu<mio_icif_batch_crafter> {

    public static final int GRID = 9, GUI_HEIGHT = 206;
    /** The first slot of the pattern in this menu, and of the ingredients in the machine. */
    public static final int FIRST_MARK = 5, FIRST_INGREDIENT = 5;

    public final Value progress = progress(), maxProgress = maxProgress();
    /** The recipe at work, its place in {@link #recipes} + 1: the client asks it which ingredient goes where. */
    private final Value recipe = value(this::recipeNumber);
    private final Level level;
    private Collection<RecipeHolder<?>> sorted;
    private List<RecipeHolder<CraftingRecipe>> recipes = List.of();
    private final Map<ResourceLocation, Integer> numbers = new HashMap<>();

    public BatchCrafterMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (mio_icif_batch_crafter) null);
        blockPos = opened.readBlockPos();
    }

    public BatchCrafterMenu(int id, Inventory inventory, @Nullable mio_icif_batch_crafter machine) {
        super(mio_icif_menus.BATCH_CRAFTER_MENU_TYPE.get(), id, inventory, machine, 24);
        level = inventory.player.level();
        battery(0, 8, 62);
        upgrades(1, 4);
        for (int i = 0; i < GRID; i++) {
            int cell = i;
            mark(30 + i % 3 * 18, 17 + i / 3 * 18, m -> m.getCraftingGridStack(cell), (m, stack) -> m.setCraftingGridStack(cell, stack));
        }
        output(14, 124, 35);
        for (int i = 0; i < GRID; i++) {
            int cell = i;
            slot(FIRST_INGREDIENT + i, 8 + i * 18, 84, stack -> accepts(cell, stack));
        }
        for (int i = 0; i < GRID; i++) output(15 + i, 8 + i * 18, 102);
        player(inventory, 124, 182);
    }

    private void sortRecipes() {
        Collection<RecipeHolder<?>> now = level.getRecipeManager().getRecipes();
        if (now == sorted) return;
        sorted = now;
        recipes = level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream().sorted(Comparator.comparing(recipe -> recipe.id().toString())).toList();
        numbers.clear();
        for (int i = 0; i < recipes.size(); i++) numbers.put(recipes.get(i).id(), i + 1);
    }

    private int recipeNumber(mio_icif_batch_crafter machine) {
        sortRecipes();
        RecipeHolder<CraftingRecipe> selected = machine.selectedRecipeForMenu();
        return selected == null ? 0 : numbers.getOrDefault(selected.id(), 0);
    }

    private ItemStack made = ItemStack.EMPTY;
    private int madeOf;

    /** What the recipe at work makes of the pattern (the screen shows it), or empty; worked out again when either changes. */
    public ItemStack patternResult() {
        int now = 31 + recipe.get();
        List<ItemStack> pattern = new ArrayList<>();
        for (int i = 0; i < GRID; i++) {
            pattern.add(slots.get(FIRST_MARK + i).getItem());
            now = 31 * now + ItemStack.hashItemAndComponents(pattern.get(i));
        }
        if (now == madeOf) return made;
        madeOf = now;
        sortRecipes();
        return made = recipe.get() <= 0 || recipe.get() > recipes.size() ? ItemStack.EMPTY
            : recipes.get(recipe.get() - 1).value().assemble(CraftingInput.of(3, 3, pattern), level.registryAccess());
    }

    /** Whether {@code stack} goes where the pattern has {@code cell}. */
    private boolean accepts(int cell, ItemStack stack) {
        if (blockEntity != null) return blockEntity.acceptsIngredient(cell, stack);
        if (recipe.get() <= 0) return false;
        sortRecipes();
        if (recipe.get() > recipes.size()) return false;
        ItemStack[] pattern = new ItemStack[GRID];
        for (int i = 0; i < GRID; i++) pattern[i] = slots.get(FIRST_MARK + i).getItem().copy();
        return mio_icif_batch_crafter.acceptsIngredient(level, pattern, recipes.get(recipe.get() - 1), cell, stack);
    }

    /** IC2: a shift-click spreads the stack evenly over the cells that take it, one round at a time. */
    private boolean spread(ItemStack stack) {
        List<Integer> targets = new ArrayList<>();
        for (int i = 0; i < GRID; i++) if (accepts(i, stack)) targets.add(FIRST_INGREDIENT + i);
        int before = stack.getCount();
        for (int round = -1; round != stack.getCount() && !stack.isEmpty(); ) {
            round = stack.getCount();
            targets.sort(Comparator.comparingInt(slot -> items.getStackInSlot(slot).getCount()));
            for (int slot : targets) if (!stack.isEmpty() && items.insertItem(slot, stack.copyWithCount(1), false).isEmpty()) stack.shrink(1);
        }
        return stack.getCount() < before;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= 0 && index < slots.size() && !isMachineSlot(index)) {
            Slot slot = slots.get(index);
            ItemStack stack = slot.getItem(), before = stack.copy();
            if (!stack.isEmpty() && !isUpgrade(stack) && spread(stack)) {
                slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
                return before;
            }
        }
        return super.quickMoveStack(player, index);
    }
}
