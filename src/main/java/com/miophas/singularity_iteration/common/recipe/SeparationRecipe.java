// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.recipe;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

/**
 * 0.1.11.413: the ore washer's and the thermal centrifuge's recipe (two classes until then): one item in, up to three
 * results, and what the machine needs for it, the {@linkplain #need water or heat}.
 */
public final class SeparationRecipe extends ItemRecipe {
    private final ItemStack second, third;
    private final int need;

    /** The first result is the one in {@code written}; the stacks have their counts, an empty one is not given. */
    private SeparationRecipe(ItemRecipeKind<SeparationRecipe> kind, Written written, ItemStack second, ItemStack third, int need) {
        super(kind, written);
        this.second = second;
        this.third = third;
        this.need = need;
    }

    /** A recipe made in code (the recipe API); {@code time} and {@code power} below 0 are the kind's defaults. */
    public static SeparationRecipe of(ItemRecipeKind<SeparationRecipe> kind, Ingredient input, ItemStack first, ItemStack second, ItemStack third,
                                      int time, int power, int need) {
        return new SeparationRecipe(kind, new Written("", input, first, time, power, 1, 0F), second, third, need);
    }

    /** The washer: mB of water one washing moves. The centrifuge: the heat (HU) it must reach first. */
    public int need() { return need; }

    /** The three results, each in its place; an empty stack for one the recipe does not have. */
    public List<ItemStack> places() { return List.of(result, second, third); }

    /** The results there are, as copies. */
    public List<ItemStack> getAllResults() {
        return places().stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
    }

    /** A result and its count are two fields in the recipe files; the count decides, also over one inside the stack. */
    private static MapCodec<ItemStack> place(String name, MapCodec<ItemStack> stack, int missingCount) {
        return Codec.mapPair(stack, Codec.INT.optionalFieldOf(name + "Count", missingCount)).xmap(
            read -> read.getSecond() > 0 ? read.getFirst().copyWithCount(read.getSecond()) : ItemStack.EMPTY, value -> Pair.of(value, value.getCount()));
    }

    private static MapCodec<ItemStack> optionalPlace(String name) {
        return place(name, ItemStack.CODEC.optionalFieldOf(name + "Result", ItemStack.EMPTY), 0);
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, More> MORE = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, More::second,
        ItemStack.OPTIONAL_STREAM_CODEC, More::third, ByteBufCodecs.VAR_INT, More::need, More::new);

    private record More(ItemStack second, ItemStack third, int need) {}

    static ItemRecipeKind<SeparationRecipe> newKind(String path, int time, int power, ItemLike icon, String needField, int missingNeed) {
        return new ItemRecipeKind<>(path, time, power, icon,
            kind -> RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(SeparationRecipe::getGroup),
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(SeparationRecipe::getIngredient),
                place("primary", ItemStack.CODEC.fieldOf("primaryResult"), 1).forGetter(SeparationRecipe::getResult),
                optionalPlace("secondary").forGetter(r -> r.second),
                optionalPlace("tertiary").forGetter(r -> r.third),
                Codec.INT.optionalFieldOf("processingtime", -1).forGetter(r -> r.processingTime),
                EnergyPerTickField.lower(-1).forGetter(r -> r.energyPerTick),
                Codec.INT.optionalFieldOf(needField, missingNeed).forGetter(SeparationRecipe::need)
            ).apply(i, (group, input, first, second, third, t, p, need) ->
                new SeparationRecipe(kind, new Written(group, input, first, t, p, 1, 0F), second, third, need))),
            kind -> ItemRecipeKind.stream(MORE, (written, more) -> new SeparationRecipe(kind, written, more.second, more.third, more.need),
                r -> new More(r.second, r.third, r.need)));
    }
}
