// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * Light of the units of a suit and of the Wingmen, written as {@code addVertex(m, x, y, z).setColor(r, g, b, a)} quads (0.1.11.444).
 * In the level it goes into the {@linkplain FieldFrame field}: one light, one bloom and one way of drawing with and without a shader
 * pack. At low quality, where the light has half the size and a thin line would flicker, and wherever the field is not open, it goes
 * into the buffers of {@link SiFxBuffers#glow} as before.
 *
 * <p>For what stands in the world, in {@link com.miophas.singularity_iteration.common.client.render.WorldFxEvent}. Not for a layer on
 * a model: a shader pack may draw the hand in the level with a view of its own.
 */
public final class FieldGlow implements VertexConsumer {
    private static final FieldGlow INTO = new FieldGlow();

    private FieldFrame.Quads quads;

    private FieldGlow() {}

    private static boolean here() {
        FieldFrame frame = FieldPipeline.open();
        if (frame == null || frame.detail == 0) return false;
        INTO.quads = frame.quads;
        return true;
    }

    public static VertexConsumer of(MultiBufferSource buffers) { return here() ? INTO : SiFxBuffers.glow(buffers); }

    /** For what else stands in the particle layer ({@link SiFxBuffers#beam}). */
    public static VertexConsumer beam(MultiBufferSource buffers) { return here() ? INTO : SiFxBuffers.beam(buffers); }

    public static void end(MultiBufferSource.BufferSource buffers) {
        if (!here()) SiFxBuffers.endGlow(buffers);
    }

    public static void endBeam(MultiBufferSource.BufferSource buffers) {
        if (!here()) SiFxBuffers.endBeam(buffers);
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        quads.place(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        quads.color(r / 255F, g / 255F, b / 255F, a / 255F);
        return this;
    }

    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
}
