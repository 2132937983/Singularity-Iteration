// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.recipe;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.recipe.ItemRecipe.Written;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;

/**
 * 0.1.11.413: a kind of {@link ItemRecipe}: its registry id, the time and power of a recipe that gives none, its toast icon
 * and the fields it reads. It is the kind's serializer too, and holds its recipe type; {@link ItemRecipes} registers both.
 */
public final class ItemRecipeKind<R extends ItemRecipe> implements RecipeSerializer<R> {
    private final ResourceLocation id;
    private final int defaultTime, defaultPower;
    private final ItemLike icon;
    private final RecipeType<R> type;
    private final MapCodec<R> codec;
    private final StreamCodec<RegistryFriendlyByteBuf, R> streamCodec;

    /** A kind with fields of its own; {@code codec} and {@code streamCodec} get the kind their recipes belong to. */
    public ItemRecipeKind(String path, int defaultTime, int defaultPower, ItemLike icon, Function<ItemRecipeKind<R>, MapCodec<R>> codec,
                          Function<ItemRecipeKind<R>, StreamCodec<RegistryFriendlyByteBuf, R>> streamCodec) {
        this.id = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path);
        this.defaultTime = defaultTime;
        this.defaultPower = defaultPower;
        this.icon = icon;
        this.type = RecipeType.simple(id);
        this.codec = codec.apply(this);
        this.streamCodec = streamCodec.apply(this);
    }

    private static ItemRecipeKind<ItemRecipe> plain(String path, int time, int power, ItemLike icon, MapCodec<Written> fields) {
        return new ItemRecipeKind<>(path, time, power, icon,
            kind -> fields.xmap(written -> new ItemRecipe(kind, written), ItemRecipe::written),
            kind -> STREAM.map(written -> new ItemRecipe(kind, written), ItemRecipe::written));
    }

    /** One operation takes one item. */
    static ItemRecipeKind<ItemRecipe> single(String path, int time, int power, ItemLike icon) {
        return plain(path, time, power, icon, SINGLE);
    }

    /** The recipe says how many items one operation takes ({@code "count"}, 1 when it does not). */
    static ItemRecipeKind<ItemRecipe> counted(String path, int time, int power, ItemLike icon) {
        return plain(path, time, power, icon, COUNTED);
    }

    /** One item, and one number of the kind's own ({@link ItemRecipe#extra}). */
    static ItemRecipeKind<ItemRecipe> withExtra(String path, int time, int power, ItemLike icon, String field, float missing) {
        return plain(path, time, power, icon, fields(ONE, Codec.FLOAT.optionalFieldOf(field, missing)));
    }

    private static final MapCodec<Integer> ONE = MapCodec.unit(1);
    /** The shared fields, without and with {@code "count"}. */
    public static final MapCodec<Written> SINGLE = fields(ONE, MapCodec.unit(0F)),
        COUNTED = fields(Codec.INT.optionalFieldOf("count", 1), MapCodec.unit(0F));

    /** The fields every kind has; a kind that does not read a count or an extra number gets a constant for it. */
    private static MapCodec<Written> fields(MapCodec<Integer> count, MapCodec<Float> extra) {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(Written::group),
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Written::ingredient),
            ItemStack.CODEC.fieldOf("result").forGetter(Written::result),
            Codec.INT.optionalFieldOf("processingtime", -1).forGetter(Written::time),
            EnergyPerTickField.lower(-1).forGetter(Written::power),
            count.forGetter(Written::count),
            extra.forGetter(Written::extra)
        ).apply(i, Written::new));
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Written> STREAM = StreamCodec.of((buf, w) -> {
        buf.writeUtf(w.group());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, w.ingredient());
        ItemStack.STREAM_CODEC.encode(buf, w.result());
        buf.writeVarInt(w.time() + 1);   // -1 (none) travels as 0
        buf.writeVarInt(w.power() + 1);
        buf.writeVarInt(w.count());
        buf.writeFloat(w.extra());
    }, buf -> new Written(buf.readUtf(), Ingredient.CONTENTS_STREAM_CODEC.decode(buf), ItemStack.STREAM_CODEC.decode(buf),
        buf.readVarInt() - 1, buf.readVarInt() - 1, buf.readVarInt(), buf.readFloat()));

    /** A stream codec for a recipe class with more fields: the shared ones, then {@code more}. */
    public static <R extends ItemRecipe, M> StreamCodec<RegistryFriendlyByteBuf, R> stream(
            StreamCodec<? super RegistryFriendlyByteBuf, M> more, BiFunction<Written, M, R> create, Function<R, M> moreOf) {
        return StreamCodec.composite(STREAM, ItemRecipe::written, more, moreOf, create);
    }

    /** A recipe made in code (the recipe API); {@code time} and {@code power} below 0 are the kind's defaults. */
    public static ItemRecipe recipe(ItemRecipeKind<ItemRecipe> kind, Ingredient input, ItemStack result, int time, int power, float extra) {
        return new ItemRecipe(kind, new Written("", input, result, time, power, 1, extra));
    }

    public ResourceLocation id() { return id; }

    public RecipeType<R> type() { return type; }

    public int defaultTime() { return defaultTime; }

    public int defaultPower() { return defaultPower; }

    ItemLike icon() { return icon; }

    @Override
    public MapCodec<R> codec() { return codec; }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, R> streamCodec() { return streamCodec; }

    @Override
    public String toString() { return id.toString(); }
}
