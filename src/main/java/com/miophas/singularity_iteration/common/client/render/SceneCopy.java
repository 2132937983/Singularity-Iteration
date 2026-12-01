// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * 0.1.11.242: a copy of the picture so far (the main target's colour, and its depth if asked for), for shaders that bend what
 * is behind them. From the nano suit's refraction (0.1.8.5), shared with the singularity blade's black hole. Not for use
 * while a shader pack is on: the main target is not the picture then.
 */
public final class SceneCopy {
    private final boolean depth;
    private TextureTarget target;

    public SceneCopy(boolean depth) { this.depth = depth; }

    /** Copies the main target and binds it again. Throws when the copy cannot be made. */
    public void update() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        try {
            if (target == null) {
                target = new TextureTarget(main.width, main.height, depth, Minecraft.ON_OSX);
                if (depth && main.isStencilEnabled()) target.enableStencil();   // the depth formats must be the same
                target.setFilterMode(GL11.GL_LINEAR);
            } else if (target.width != main.width || target.height != main.height) {
                target.resize(main.width, main.height, Minecraft.ON_OSX);
                target.setFilterMode(GL11.GL_LINEAR);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, target.width, target.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            if (depth) target.copyDepthFrom(main);
        } finally {
            main.bindWrite(false);
        }
    }

    /** The texture of the colour, 0 before the first copy. */
    public int colour() { return target == null ? 0 : target.getColorTextureId(); }

    /** The texture of the depth, 0 before the first copy. */
    public int depth() { return target == null ? 0 : target.getDepthTextureId(); }
}
