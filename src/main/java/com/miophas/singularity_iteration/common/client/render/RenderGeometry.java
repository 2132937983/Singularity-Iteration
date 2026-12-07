// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;

/** Records procedural mesh vertices for submission through Minecraft's feature renderer. */
public final class RenderGeometry implements MultiBufferSource {
    private final List<Draw> draws = new ArrayList<>();

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        if (type.canConsolidateConsecutiveGeometry() && !draws.isEmpty()
                && draws.getLast() instanceof Batch last && last.type == type) {
            return last;
        }
        Batch batch = new Batch(type);
        draws.add(batch);
        return batch;
    }

    public void defer(PoseStack pose, BiConsumer<PoseStack, SubmitNodeCollector> callback) {
        draws.add(new Deferred(pose.last().copy(), callback));
    }

    public void submit(PoseStack pose, SubmitNodeCollector collector) {
        for (Draw draw : draws) draw.submit(pose, collector);
    }

    private interface Draw {
        void submit(PoseStack pose, SubmitNodeCollector collector);
    }

    private record Deferred(PoseStack.Pose local, BiConsumer<PoseStack, SubmitNodeCollector> callback) implements Draw {
        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector) {
            pose.pushPose();
            try {
                pose.mulPose(local.pose());
                callback.accept(pose, collector);
            } finally {
                pose.popPose();
            }
        }
    }

    private static final class Batch implements Draw, VertexConsumer {
        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector) {
            if (!colors.isEmpty()) collector.submitCustomGeometry(pose, type, this::draw);
        }

        private static final int FLOATS_PER_VERTEX = 9;
        private final RenderType type;
        private final FloatArrayList vertices = new FloatArrayList();
        private final IntArrayList colors = new IntArrayList();
        private final IntArrayList overlays = new IntArrayList();
        private final IntArrayList lights = new IntArrayList();

        private Batch(RenderType type) {
            this.type = type;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            vertices.add(x);
            vertices.add(y);
            vertices.add(z);
            vertices.add(0F);
            vertices.add(0F);
            vertices.add(0F);
            vertices.add(1F);
            vertices.add(0F);
            vertices.add(1F);
            colors.add(-1);
            overlays.add(OverlayTexture.NO_OVERLAY);
            lights.add(0);
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            colors.set(colors.size() - 1, argb);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return setColor(ARGB.color(alpha, red, green, blue));
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            int base = vertices.size() - FLOATS_PER_VERTEX;
            vertices.set(base + 3, u);
            vertices.set(base + 4, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            overlays.set(overlays.size() - 1, u & 65535 | (v & 65535) << 16);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            lights.set(lights.size() - 1, u & 65535 | (v & 65535) << 16);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            int base = vertices.size() - FLOATS_PER_VERTEX;
            vertices.set(base + 5, x);
            vertices.set(base + 6, y);
            vertices.set(base + 7, z);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            vertices.set(vertices.size() - 1, width);
            return this;
        }

        private void draw(PoseStack.Pose pose, VertexConsumer target) {
            VertexFormat format = type.format();
            boolean color = format.contains(VertexFormatElement.COLOR);
            boolean uv = format.contains(VertexFormatElement.UV0);
            boolean overlay = format.contains(VertexFormatElement.UV1);
            boolean light = format.contains(VertexFormatElement.UV2);
            boolean normal = format.contains(VertexFormatElement.NORMAL);
            boolean width = format.contains(VertexFormatElement.LINE_WIDTH);
            Vector3f position = new Vector3f();
            Vector3f direction = new Vector3f();
            for (int i = 0; i < colors.size(); i++) {
                int base = i * FLOATS_PER_VERTEX;
                pose.pose().transformPosition(vertices.getFloat(base), vertices.getFloat(base + 1), vertices.getFloat(base + 2), position);
                target.addVertex(position.x, position.y, position.z);
                if (color) target.setColor(colors.getInt(i));
                if (uv) target.setUv(vertices.getFloat(base + 3), vertices.getFloat(base + 4));
                if (overlay) target.setOverlay(overlays.getInt(i));
                if (light) target.setLight(lights.getInt(i));
                if (normal) {
                    pose.transformNormal(vertices.getFloat(base + 5), vertices.getFloat(base + 6), vertices.getFloat(base + 7), direction);
                    target.setNormal(direction.x, direction.y, direction.z);
                }
                if (width) target.setLineWidth(vertices.getFloat(base + 8));
            }
        }
    }
}
