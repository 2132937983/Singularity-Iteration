package com.miophas.singularity_iteration.common.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Worn nano and quantum armor glints at the scale of its 128x128 texture. */
@Mixin(EquipmentLayerRenderer.class)
public abstract class HumanoidArmorLayerGlintMixin {
    @WrapOperation(method = "renderLayers", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorEntityGlint()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType si$suitGlint(Operation<RenderType> original, @Local(argsOnly = true) Model<?> model) {
        return model instanceof BakedArmorModel ? SiRenderTypes.SUIT_ARMOR_GLINT : original.call();
    }
}
