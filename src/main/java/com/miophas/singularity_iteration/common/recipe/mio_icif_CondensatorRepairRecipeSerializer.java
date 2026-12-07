package com.miophas.singularity_iteration.common.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 冷凝模块修复配方序列化器
 */
@SuppressWarnings("null")
public class mio_icif_CondensatorRepairRecipeSerializer {

    // 单例实例

    // JSON编解码器（不需要额外数据）
    private static final MapCodec<mio_icif_CondensatorRepairRecipe> CODEC = MapCodec.unit(mio_icif_CondensatorRepairRecipe::new);

    // Network stream codec.
private static final StreamCodec<RegistryFriendlyByteBuf, mio_icif_CondensatorRepairRecipe> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public mio_icif_CondensatorRepairRecipe decode(RegistryFriendlyByteBuf buf) {
                    return new mio_icif_CondensatorRepairRecipe();
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, mio_icif_CondensatorRepairRecipe recipe) {
                    // 不需要写入任何数据
            }
            };

    public static RecipeSerializer<mio_icif_CondensatorRepairRecipe> create() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }
}


