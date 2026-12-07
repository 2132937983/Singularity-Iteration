// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.ARGB;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Collects colored GUI quads for submission after screen state extraction. */
public final class GuiQuadBatch implements VertexConsumer {
    private final GuiGraphicsExtractor graphics;
    private final @Nullable ScreenRectangle scissor;
    private final FloatArrayList positions = new FloatArrayList();
    private final IntArrayList colors = new IntArrayList();
    private float left = Float.POSITIVE_INFINITY;
    private float top = Float.POSITIVE_INFINITY;
    private float right = Float.NEGATIVE_INFINITY;
    private float bottom = Float.NEGATIVE_INFINITY;

    public GuiQuadBatch(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
        this.scissor = graphics.peekScissorStack();
    }

    /** The GUI's planar transform expressed in the matrix used by the geometry builders. */
    public Matrix4f pose() {
        Matrix3x2fc pose = graphics.pose();
        return new Matrix4f()
            .m00(pose.m00()).m01(pose.m01())
            .m10(pose.m10()).m11(pose.m11())
            .m30(pose.m20()).m31(pose.m21());
    }

    public void submit() {
        if (colors.isEmpty()) return;
        int x = (int) Math.floor(left);
        int y = (int) Math.floor(top);
        ScreenRectangle bounds = new ScreenRectangle(x, y, (int) Math.ceil(right) - x, (int) Math.ceil(bottom) - y);
        if (scissor != null) bounds = scissor.intersection(bounds);
        if (bounds != null) {
            graphics.submitGuiElementRenderState(new ColoredQuads(positions, colors, scissor, bounds));
        }
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        positions.add(x);
        positions.add(y);
        colors.add(-1);
        left = Math.min(left, x);
        top = Math.min(top, y);
        right = Math.max(right, x);
        bottom = Math.max(bottom, y);
        return this;
    }

    @Override
    public VertexConsumer setColor(int argb) {
        colors.set(colors.size() - 1, argb);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        return setColor(ARGB.color(a, r, g, b));
    }

    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    @Override public VertexConsumer setLineWidth(float width) { return this; }

    private record ColoredQuads(FloatArrayList positions, IntArrayList colors,
                                @Nullable ScreenRectangle scissorArea,
                                ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer target) {
            for (int i = 0; i < colors.size(); i++) {
                target.addVertex(positions.getFloat(i * 2), positions.getFloat(i * 2 + 1), 0F).setColor(colors.getInt(i));
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }
    }
}
