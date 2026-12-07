// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/** Copies the main framebuffer for the nano camouflage and the singularity blade. */
public final class SceneCopy {
    private final boolean depth;
    private TextureTarget target;

    public SceneCopy(boolean depth) {
        this.depth = depth;
    }

    public void update() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        boolean stencil = depth && main.useStencil;
        if (target == null || target.useStencil != stencil) {
            if (target != null) target.destroyBuffers();
            target = new TextureTarget("Singularity Iteration scene copy", main.width, main.height, depth, stencil);
        } else if (target.width != main.width || target.height != main.height) {
            target.resize(main.width, main.height);
        }

        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            main.getColorTexture(), target.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
        if (depth) target.copyDepthFrom(main);
    }

    public @Nullable GpuTextureView colour() {
        return target == null ? null : target.getColorTextureView();
    }

    public @Nullable GpuTextureView depth() {
        return target == null ? null : target.getDepthTextureView();
    }
}
