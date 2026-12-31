// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;

/**
 * 0.1.11.455: where the flat coloured quads of every window go: four vertices with a colour each, then {@code flush}. In the game
 * this is the interface buffer; a surface that is not the game's (the offline GUI lab) says itself where they go, so the same
 * drawing code paints a picture without a window or OpenGL.
 */
public interface FlatInk {
    VertexConsumer flat();

    static VertexConsumer of(GuiGraphics g) {
        return g instanceof FlatInk own ? own.flat() : Game.buffer(g);
    }

    /** A class of its own: the render types load only when the game draws. */
    final class Game {
        private Game() { }
        private static VertexConsumer buffer(GuiGraphics g) { return g.bufferSource().getBuffer(RenderType.gui()); }
    }
}
