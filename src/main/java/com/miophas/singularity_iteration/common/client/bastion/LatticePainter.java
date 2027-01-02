// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.bastion.view.Nib;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): who paints for the game what the lattice shows ({@link Ink}), in the shape that {@link Nib} gives it. No shader of its own, no pass over the picture: with a
 * shader pack everything goes the way of the other effects ({@link SiFxBuffers}) and looks the same.
 */
public final class LatticePainter {
    private LatticePainter() { }

    /** Words beside a thing. at: the point they belong to, counted from the origin of the ink; side: 1 to the right, -1 to the left; open 0..1; stop: something is in the way. */
    public record Tag(Vector3f at, Component title, Component sub, List<Component> rows, float open, int side, boolean stop) { }

    public static void paint(Ink ink, List<Tag> tags, PoseStack poses, MultiBufferSource buffers, Camera camera) { paint(ink, tags, poses, buffers, camera, false); }

    /** over: in front of everything. With a shader pack there is no such thing: its own picture is not finished yet. */
    public static void paint(Ink ink, List<Tag> tags, PoseStack poses, MultiBufferSource buffers, Camera camera, boolean over) {
        if (ink.empty() && tags.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = camera.getPosition();
        Vector3f from = new Vector3f((float) (ink.ox - eye.x), (float) (ink.oy - eye.y), (float) (ink.oz - eye.z));
        float point = 2 / RenderSystem.getProjectionMatrix().m11() / 720;
        Nib nib = new Nib(from, camera.getLookVector(), point, 720F / Math.max(1, mc.getWindow().getHeight()));
        if (ink.units() > 0) nib.units(ink, new Cubes(buffers.getBuffer(RenderType.entitySolid(SiRenderTypes.WHITE_TEXTURE)), poses.last(), eye, mc.level));
        if (ink.strokes() > 0) {
            Matrix4f m = poses.last().pose();
            VertexConsumer vc = flat(buffers, over);
            nib.strokes(ink, (x, y, z, colour, alpha) -> vc.addVertex(m, x, y, z).setColor(colour >> 16 & 255, colour >> 8 & 255, colour & 255, alpha));
        }
        for (Tag t : tags) tag(t, from, poses, buffers, camera, mc, point, over);
        if (buffers instanceof MultiBufferSource.BufferSource b) b.endLastBatch();
    }

    private static VertexConsumer flat(MultiBufferSource buffers, boolean over) {
        return over && !IrisCompat.shaderPackInUse() ? buffers.getBuffer(SiRenderTypes.FLAT_OVER) : SiFxBuffers.flat(buffers);
    }

    /** Units in the light of the place they are at. */
    private static final class Cubes implements Nib.Cubes {
        private final VertexConsumer vc;
        private final PoseStack.Pose pose;
        private final Vec3 eye;
        private final ClientLevel level;
        private final boolean pack = IrisCompat.shaderPackInUse();      // it shades by the normals; without one the shade is in the colour
        private final float[] tint = {1, 1, 1};
        private Gleam.Probe probe;
        private final BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        private long last = Long.MIN_VALUE;
        private int light = LightTexture.FULL_BRIGHT;

        Cubes(VertexConsumer vc, PoseStack.Pose pose, Vec3 eye, ClientLevel level) { this.vc = vc; this.pose = pose; this.eye = eye; this.level = level; }

        @Override public void at(float x, float y, float z) {
            cell.set(eye.x + x, eye.y + y, eye.z + z);
            if (cell.asLong() == last || level == null) return;
            last = cell.asLong();
            probe = ThingLight.at(level, cell);
            light = LightTexture.pack(probe.level, probe.sky);
        }

        @Override public void corner(float x, float y, float z, float nx, float ny, float nz, int colour, boolean lit) {
            if (probe != null && !lit) probe.at(0, nx, ny, nz, tint);
            float r = (lit ? 1 : tint[0]) / 255, g = (lit ? 1 : tint[1]) / 255, b = (lit ? 1 : tint[2]) / 255;
            vc.addVertex(pose, x, y, z).setColor((colour >> 16 & 255) * r, (colour >> 8 & 255) * g, (colour & 255) * b, 1).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit ? LightTexture.FULL_BRIGHT : light);
            if (pack) vc.setNormal(pose, nx, ny, nz); else vc.setNormal(pose, 0, 1, 0);
        }
    }

    // ------------------------------------------------------------------ words
    private static final int PAD = 4, LINE = 10, REACH = 14;

    /** As large as the words of a window, whatever the distance. */
    private static void tag(Tag t, Vector3f from, PoseStack poses, MultiBufferSource buffers, Camera camera, Minecraft mc, float point, boolean over) {
        Vector3f at = new Vector3f(t.at).add(from);
        float depth = at.dot(camera.getLookVector()), alpha = t.open * Nib.near(at.length());
        if (depth < .2F || alpha < .05F) return;
        Font font = mc.font;
        float size = depth * point * 720 / mc.getWindow().getGuiScaledHeight();
        int wide = Math.max(font.width(t.title), font.width(t.sub));
        for (Component r : t.rows) wide = Math.max(wide, font.width(r));
        int high = LINE * (2 + t.rows.size()), a = Math.round(alpha * 255), x = t.side > 0 ? REACH + PAD : -REACH - PAD - wide, y = -high;
        poses.pushPose();
        poses.translate(at.x, at.y, at.z);
        poses.mulPose(camera.rotation());
        poses.scale(size, -size, size);
        Matrix4f m = poses.last().pose();
        VertexConsumer vc = flat(buffers, over);
        int edge = t.stop ? Ink.STOP : Ink.WHITE;
        quad(vc, m, x - PAD, y - PAD, x + wide + PAD, y + high, 0, 0x0A0E12, a * 5 / 8);
        float near = t.side > 0 ? x - PAD : x + wide + PAD;
        quad(vc, m, near - .5F, y - PAD, near + .5F, y + high, .02F, edge, a);
        quad(vc, m, Math.min(0, near), -.5F, Math.max(0, near), .5F, .02F, edge, a);      // from the thing to its words
        if (buffers instanceof MultiBufferSource.BufferSource b) b.endLastBatch();
        m.translate(0, 0, .04F);
        write(font, t.title, x, y, 0xFFFFFF, a, m, buffers, over);
        write(font, t.sub, x, y + LINE, t.stop ? Ink.STOP : 0x9AA6AE, a, m, buffers, over);
        for (int i = 0; i < t.rows.size(); i++) write(font, t.rows.get(i), x, y + LINE * (2 + i), 0xD5DCE0, a, m, buffers, over);
        poses.popPose();
    }

    private static void write(Font font, Component text, float x, float y, int colour, int alpha, Matrix4f m, MultiBufferSource buffers, boolean over) {
        font.drawInBatch(text, x, y, Math.max(8, alpha) << 24 | colour, false, m, buffers, over ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int colour, int alpha) {
        int r = colour >> 16 & 255, g = colour >> 8 & 255, b = colour & 255;
        vc.addVertex(m, x0, y1, z).setColor(r, g, b, alpha);
        vc.addVertex(m, x1, y1, z).setColor(r, g, b, alpha);
        vc.addVertex(m, x1, y0, z).setColor(r, g, b, alpha);
        vc.addVertex(m, x0, y0, z).setColor(r, g, b, alpha);
    }
}
