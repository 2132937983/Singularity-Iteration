package com.miophas.singularity_iteration.common.mixin;

import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FoodData.class)
public interface FoodDataAccessor {
    @Accessor("exhaustionLevel")
    float siteration$getExhaustion();

    @Accessor("exhaustionLevel")
    void siteration$setExhaustion(float level);
}
