package com.miophas.singularity_iteration.core.runtime.processing;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * 0.1.11.300: whether an item may go into a machine's input slot, shared by every machine of a kind.
 *
 * <p>Pipes, hoppers and ME interfaces ask {@code isItemValid} for many kinds of item in a row, every tick. The slot checks
 * used a {@link RecipeLookupCache} of their machine, which holds one key (with the count): every other item pushed the last one
 * out, so each question scanned the recipes again. The answer depends only on the item and the recipes, so it is kept here
 * once per recipe generation and kind of check:
 * <ul>
 *   <li>The key is the item when it has no component patch (almost every ore, dust and block), else the item and its patch.
 *       The count is not part of it: the check asks with {@link #COUNT} items, so a recipe that takes several accepts fewer
 *       while they are put in.</li>
 *   <li>A generation is a {@link RecipeManager} and its recipe collection: {@code /reload} makes a new manager and
 *       {@code replaceRecipes} a new collection, so both start afresh. {@link #clear} is called for dynamic recipe
 *       registration.</li>
 *   <li>At most {@link #LIMIT} answers per kind; then that kind starts again.</li>
 * </ul>
 * Thread-safe (the client and the server thread each ask with their own manager).
 */
public final class RecipeProbe {
    private RecipeProbe() {}

    public static final int LIMIT = 4096;
    /** Items the check asks with. */
    public static final int COUNT = 64;

    private record Key(Item item, DataComponentPatch patch) {}

    private record Generation(Collection<RecipeHolder<?>> recipes, Map<Object, Map<Object, Boolean>> kinds) {}

    private static final Map<RecipeManager, Generation> GENERATIONS = Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * Whether {@code stack} passes the check {@code kind} (any object with identity, usually the recipe type); {@code scan}
     * answers it the first time, given the level and a copy of the stack with {@link #COUNT} items.
     */
    public static boolean test(@Nullable Level level, Object kind, ItemStack stack, BiPredicate<Level, ItemStack> scan) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel) || stack.isEmpty()) return false;
        Map<Object, Boolean> memo = memo(serverLevel.getServer().getRecipeManager(), kind);
        DataComponentPatch patch = stack.getComponentsPatch();
        Object key = patch.isEmpty() ? stack.getItem() : new Key(stack.getItem(), patch);
        Boolean known = memo.get(key);
        if (known == null) {
            known = scan.test(level, stack.copyWithCount(COUNT));
            if (memo.size() >= LIMIT) memo.clear();
            memo.put(key, known);
        }
        return known;
    }

    /** Whether a recipe of {@code type} takes {@code stack}, with the machine's input built by {@code input}. */
    public static <I extends RecipeInput, R extends Recipe<I>> boolean has(@Nullable Level level, RecipeType<R> type, ItemStack stack,
                                                                         Function<ItemStack, I> input) {
        return test(level, type, stack, (l, s) -> l.getServer().getRecipeManager().getRecipeFor(type, input.apply(s), l).isPresent());
    }

    /** Forget every answer (dynamic recipe registration). */
    public static void clear() {
        GENERATIONS.clear();
    }

    private static Map<Object, Boolean> memo(RecipeManager manager, Object kind) {
        Collection<RecipeHolder<?>> recipes = manager.getRecipes();
        Generation now = GENERATIONS.get(manager);
        if (now == null || now.recipes() != recipes) {
            synchronized (GENERATIONS) {
                now = GENERATIONS.get(manager);
                if (now == null || now.recipes() != recipes) {
                    now = new Generation(recipes, new ConcurrentHashMap<>());
                    GENERATIONS.put(manager, now);
                }
            }
        }
        return now.kinds().computeIfAbsent(kind, k -> new ConcurrentHashMap<>());
    }
}
