package com.miophas.singularity_iteration.common.mixin;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractArrow.class)
public interface ArrowDamageAccessor {
    @Accessor("baseDamage")
    double siteration$baseDamage();
}
