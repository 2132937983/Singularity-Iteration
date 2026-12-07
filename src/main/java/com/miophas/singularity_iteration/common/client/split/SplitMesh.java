// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.split;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 0.1.11.239 (SlashBlade collab R1): what an entity's renderer drew once, kept as polygons: a buffer source that records
 * instead of drawing. Whatever model system the renderer uses, its boxes arrive here as quads. Only entity geometry is kept
 * (the {@code NEW_ENTITY} format, in quads or triangles); text, lines and enchantment glint are dropped.
 */
final class SplitMesh implements MultiBufferSource {
    /** More vertices than this are not recorded: the model is too heavy to cut every frame. */
    static final int MAX_VERTICES = 16_000;

    /** A face with its render type, overlay and light. */
    record Face(RenderType type, float[] poly, int overlay, int light) {}

    final List<Face> faces = new ArrayList<>();
    private final List<Recorder> open = new ArrayList<>();
    private int vertices;

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        int size = type.format() != DefaultVertexFormat.ENTITY ? 0
            : type.mode() == VertexFormat.Mode.QUADS ? 4 : type.mode() == VertexFormat.Mode.TRIANGLES ? 3 : 0;
        Recorder r = new Recorder(type, size);
        if (size > 0) open.add(r);
        return r;
    }

    /** Ends the recording. False when there is nothing to cut or too much. */
    boolean finish() {
        for (Recorder r : open) r.next();
        open.clear();
        return !faces.isEmpty() && vertices <= MAX_VERTICES;
    }

    private final class Recorder implements VertexConsumer {
        private final RenderType type;
        private final int size;
        private float[] poly;
        private int count = -1;
        private int overlay, light;

        Recorder(RenderType type, int size) {
            this.type = type;
            this.size = size;
        }

        /** Moves to the next vertex; a full polygon is kept. */
        void next() {
            if (size == 0) return;
            if (count + 1 == size) {
                if (vertices <= MAX_VERTICES && visible()) faces.add(new Face(type, poly, overlay, light));
                count = -1;
            }
        }

        private boolean visible() {
            for (int i = 0; i < size; i++) if (poly[i * SplitClip.STRIDE + 11] > 0.02F) return true;
            return false;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (size == 0) return this;
            next();
            if (count < 0) poly = new float[size * SplitClip.STRIDE];
            count++;
            vertices++;
            int o = count * SplitClip.STRIDE;
            poly[o] = x;
            poly[o + 1] = y;
            poly[o + 2] = z;
            poly[o + 8] = poly[o + 9] = poly[o + 10] = poly[o + 11] = 1;
            return this;
        }

        private void set(int at, float... values) {
            if (size > 0 && count >= 0) System.arraycopy(values, 0, poly, count * SplitClip.STRIDE + at, values.length);
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            set(8, r / 255F, g / 255F, b / 255F, a / 255F);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            set(3, u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            overlay = u & 0xFFFF | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            light = u & 0xFFFF | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            set(5, x, y, z);
            return this;
        }

        @Override public VertexConsumer setLineWidth(float width) { return this; }
        @Override public VertexConsumer setColor(int argb) {
            return setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
        }
    }
}
