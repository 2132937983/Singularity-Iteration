package com.miophas.singularity_iteration.common.network;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.LinkedHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

/** Shares crafting and SI machine recipes with the client menus and recipe viewers. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class CraftingRecipeSync {
    private static volatile RecipeMap clientRecipes = RecipeMap.EMPTY;

    private CraftingRecipeSync() {
    }

    @SubscribeEvent
    public static void onSync(OnDatapackSyncEvent event) {
        event.sendRecipes(RecipeType.CRAFTING);
        event.sendRecipes(BuiltInRegistries.RECIPE_TYPE.stream().filter(type ->
            Singularity_Iteration.MOD_ID.equals(BuiltInRegistries.RECIPE_TYPE.getKey(type).getNamespace())).toList());
    }

    public static RecipeMap map(Level level) {
        return level != null && level.recipeAccess() instanceof RecipeManager manager ? manager.recipeMap() : clientRecipes;
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class ClientEvents {
        @SubscribeEvent
        public static void onRecipes(RecipesReceivedEvent event) {
            var updatedTypes = event.getRecipeTypes();
            var merged = new LinkedHashMap<ResourceKey<Recipe<?>>, RecipeHolder<?>>();
            for (var previous : clientRecipes.values()) {
                if (!updatedTypes.contains(previous.value().getType())) merged.put(previous.id(), previous);
            }
            for (var holder : event.getRecipeMap().values()) merged.put(holder.id(), holder);
            clientRecipes = RecipeMap.create(merged.values());
        }

        @SubscribeEvent
        public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
            clientRecipes = RecipeMap.EMPTY;
        }
    }
}
