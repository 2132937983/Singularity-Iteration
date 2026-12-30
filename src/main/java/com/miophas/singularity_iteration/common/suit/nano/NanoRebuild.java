// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.nano;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.recipe.charge_carrying.ChargeCarryingRecipe;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Nano to quantum rebuild (0.1.8.6). A quantum piece crafted from a nano piece keeps the shared
 * units of the nano piece (at their tier) when they fit; nano-only units, units that do not fit and
 * the lattice densifiers come back as items. Nothing is lost.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class NanoRebuild {
    private NanoRebuild() {}

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack result = event.getCrafting();
        if (event.getEntity().level().isClientSide || !SuitModules.isQuantumPiece(result)) return;
        Container grid = event.getInventory();
        if (paidByRecipe(event.getEntity().level(), grid)) return;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack in = grid.getItem(i);
            if (!SuitModules.isNanoPiece(in)) continue;
            if (SuitModules.installed(in).ids().isEmpty() && SuitModules.latticeLevel(in) == 0) continue;
            Player player = event.getEntity();
            transfer(in, result, stack -> {
                if (!player.getInventory().add(stack)) player.drop(stack, false);
            });
            break;
        }
    }

    /**
     * 0.1.11.447: the recipe of the mod hands back what found no place itself ({@link #left}), for a hand and for a machine alike.
     * Only a recipe of another kind (a data pack) is still served by the craft event. A grid this cannot read counts as paid.
     */
    private static boolean paidByRecipe(Level level, Container grid) {
        CraftingInput input;
        if (grid instanceof CraftingContainer c) input = c.asCraftInput();
        else if (grid.getContainerSize() == 9) {
            List<ItemStack> items = new ArrayList<>(9);
            for (int i = 0; i < 9; i++) items.add(grid.getItem(i));
            input = CraftingInput.of(3, 3, items);
        } else return true;
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
            .map(r -> r.value() instanceof ChargeCarryingRecipe).orElse(false);
    }

    /**
     * 0.1.11.340: the recipe result already carries the units that fit a quantum piece (shift-click and auto crafters hand
     * out a different stack than the craft event sees, so the units put on in the event were lost there).
     */
    public static void carry(ItemStack nano, ItemStack quantum) {
        if (!SuitModules.isNanoPiece(nano) || !SuitModules.isQuantumPiece(quantum)) return;
        for (UnitRef unit : SuitModules.installed(nano).units()) {
            SuitModules.install(quantum, unit, Math.max(1, SuitModules.tier(nano, unit.key())));
        }
    }

    /** What a rebuild of {@code nano} into {@code quantum} leaves over: units without a place there, and the densifiers. */
    public static List<ItemStack> left(ItemStack nano, ItemStack quantum) {
        List<ItemStack> back = new ArrayList<>();
        transfer(nano, quantum.copy(), back::add);
        return back;
    }

    /**
     * Moves the units of {@code nano} onto {@code quantum} or hands them back.
     *
     * @return the items handed back (also passed to {@code giveBack})
     */
    public static List<ItemStack> transfer(ItemStack nano, ItemStack quantum, Consumer<ItemStack> giveBack) {
        nano = nano.copy();
        List<ItemStack> back = new ArrayList<>(SuitModules.migrate(nano));            // 0.1.11.447: two old units that are one now
        for (UnitRef unit : SuitModules.installed(nano).units()) {
            int tier = Math.max(1, SuitModules.tier(nano, unit.key()));
            if (SuitModules.tier(quantum, unit.key()) >= tier) continue;          // 0.1.11.340: already carried by the recipe
            if (SuitModules.install(quantum, unit, tier)) continue;
            ItemStack item = unit.unitStack(tier);
            if (!item.isEmpty()) back.add(item);
        }
        int densifiers = SuitModules.latticeLevel(nano);
        if (densifiers > 0) back.add(new ItemStack(SuitRegistry.LATTICE_DENSIFIER.get(), densifiers));
        for (ItemStack stack : back) giveBack.accept(stack.copy());
        return back;
    }
}
