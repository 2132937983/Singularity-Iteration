// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

/** A picture to draw into, without depth: the shaders read the depth of the world themselves. */
final class FieldTarget {
    final int width, height, texture, buffer;
    /** False: the texture belongs to somebody else. */
    private final boolean owned;

    /** @param light half floats (light may be brighter than white); else 8 bits a channel */
    FieldTarget(int width, int height, boolean light) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        owned = true;
        texture = GlStateManager._genTexture();
        GlStateManager._bindTexture(texture);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, light ? GL30.GL_RGBA16F : GL11.GL_RGBA8, this.width, this.height, 0, GL11.GL_RGBA,
            light ? GL11.GL_FLOAT : GL11.GL_UNSIGNED_BYTE, null);
        buffer = attach();
    }

    /** Draws into a texture that exists. */
    FieldTarget(int width, int height, int texture) {
        this.width = width;
        this.height = height;
        this.texture = texture;
        owned = false;
        buffer = attach();
    }

    private int attach() {
        int b = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, b);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        int status = GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            GlStateManager._glDeleteFramebuffers(b);
            if (owned) GlStateManager._deleteTexture(texture);
            throw new IllegalStateException("Frame buffer of " + width + " x " + height + " is not complete: " + status);
        }
        return b;
    }

    /**
     * The texture may have been made anew under its old number (the game does that when the scale of the screen elements changes);
     * the buffer would go on drawing into the one that is gone.
     */
    void attachAgain() {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, buffer);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
    }

    void bind() {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, buffer);
        GlStateManager._viewport(0, 0, width, height);
    }

    void delete() {
        GlStateManager._glDeleteFramebuffers(buffer);
        if (owned) GlStateManager._deleteTexture(texture);
    }
}
