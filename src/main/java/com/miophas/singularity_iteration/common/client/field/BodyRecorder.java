// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * Takes a whole body (skin, armour, what it holds) as its renderer draws it and gives it to the field, face by face: for a body
 * that is out of phase, of which only the light that goes through it is left. The place of a point on the body comes from where it
 * is around the soles, turned back by the yaw of the body.
 */
public final class BodyRecorder implements MultiBufferSource, VertexConsumer {
    private final FieldFrame frame;
    private final List<FieldFrame.Skin> skins;
    private final List<float[]> colours;
    private final float x, y, z, cos, sin;
    private final float[] quad = new float[36];
    private int corner;

    /** @param x the soles relative to the eye; @param yaw of the body, in degrees; @param skins every face is drawn with each of them, in the colour (r, g, b, light) with the same index */
    public BodyRecorder(FieldFrame frame, double x, double y, double z, float yaw, List<FieldFrame.Skin> skins, List<float[]> colours) {
        this.frame = frame;
        this.skins = skins;
        this.colours = colours;
        this.x = (float) x;
        this.y = (float) y;
        this.z = (float) z;
        double a = Math.toRadians(yaw);
        cos = (float) Math.cos(a);
        sin = (float) Math.sin(a);
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        corner = 0;
        return type.format() == DefaultVertexFormat.NEW_ENTITY && type.mode() == VertexFormat.Mode.QUADS && !additive(type) ? this : Nothing.HERE;
    }

    /** A second time over the same faces: the light of the eyes and of the lamps, the glint. Only the name tells; a texture may have any of these in its path. */
    private static boolean additive(RenderType type) {
        String text = type.toString();
        int end = text.indexOf(':');
        String name = end < 0 ? text : text.substring(0, end);
        return name.contains("eyes") || name.contains("swirl") || name.contains("glint") || name.contains("mio_icif");
    }

    @Override
    public VertexConsumer addVertex(float px, float py, float pz) {
        int k = corner * 9;
        quad[k] = px;
        quad[k + 1] = py;
        quad[k + 2] = pz;
        FieldFrame.onBody(px - x, py - y, pz - z, cos, sin, quad, k + 3);
        return this;
    }

    /** The last thing vanilla says of a vertex. */
    @Override
    public VertexConsumer setNormal(float nx, float ny, float nz) {
        int k = corner * 9;
        quad[k + 6] = nx;
        quad[k + 7] = ny;
        quad[k + 8] = nz;
        if (++corner == 4) {
            corner = 0;
            for (int i = 0; i < skins.size(); i++) {
                float[] c = colours.get(i);
                frame.tint(c[0], c[1], c[2], c[3]).skin(skins.get(i), quad);
            }
        }
        return this;
    }

    @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }

    private enum Nothing implements VertexConsumer {
        HERE;

        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
