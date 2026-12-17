package com.miophas.singularity_iteration.common.mixin.client;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.miophas.singularity_iteration.common.client.split.EntityShatters;
import com.miophas.singularity_iteration.common.client.split.EntitySplits;
import com.miophas.singularity_iteration.common.client.split.EntityTides;

/** 0.1.11.239: an entity whose split halves (0.1.11.241: or tiles; 0.1.11.242: or stretched model) are drawn is not drawn itself, whatever its renderer. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntitySplitHideMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, require = 0)
    private void si$hideSplit(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (EntitySplits.hides(entity)
            || EntityShatters.hides(entity)
            || EntityTides.hides(entity)) cir.setReturnValue(false);
    }
}
