// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.split.EntitySplits;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.247: the disk of the small black hole the singularity blade carries in the crescent of its guard (the ball is part
 * of the model). Shader {@code mio_icif:blade_hole} on a square that faces the eye, in the space of the blade's model, so it
 * goes wherever the blade goes; it needs no copy of the picture. With a shader pack, or if the shader does not load, a plain
 * disk is drawn instead.
 */
public final class BladeHoleFx {
    private BladeHoleFx() {}

    /** The hole in the model ({@code tools/models/collab_blades.py}): its place, the radius of the ball, the disk's reach in radii. */
    private static final float X = -36.4F, Y = -13.5F, RADIUS = 2.55F, REACH = 2.5F;
    private static final Vector3f AXIS = new Vector3f(0.2F, 1, 0.35F).normalize();
    private static final int SIDES = 24;

    private static ShaderInstance shader;

    /** The shader, for {@link SiRenderTypes#BLADE_HOLE}. */
    public static ShaderInstance shader() { return shader; }

    /** {@code hot}: the disk's colour; {@code brightness}: up to 2; {@code time}: in ticks, times how fast it turns. */
    public static void render(PoseStack pose, MultiBufferSource buffers, float[] hot, float brightness, float time) {
        if (EntitySplits.records(buffers)) return;
        if (shader == null || IrisCompat.shaderPackInUse()) plain(pose, buffers, hot, brightness, time);
        else bent(pose, buffers, hot, brightness, time);
    }

    private static void bent(PoseStack pose, MultiBufferSource buffers, float[] hot, float brightness, float time) {
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()), all = new Matrix4f(view).mul(pose.last().pose()), back = new Matrix4f(view).invert();
        Vector3f middle = all.transformPosition(new Vector3f(X, Y, 0));
        // the way the eye looks at it: straight ahead in a picture without perspective (the inventory)
        Vector3f ahead = RenderSystem.getProjectionMatrix().m33() == 1 ? new Vector3f(0, 0, -1) : new Vector3f(middle).normalize();
        Vector3f right = ahead.cross(0, 1, 0, new Vector3f()).normalize(), up = right.cross(ahead, new Vector3f());
        float size = all.transformDirection(new Vector3f(1, 0, 0)).length() * RADIUS * REACH;
        Vector3f axis = all.transformDirection(new Vector3f(AXIS)).normalize();
        int hundredths = (int) (time * 100) & 0xFFFFFFF;
        VertexConsumer vc = buffers.getBuffer(SiRenderTypes.BLADE_HOLE);
        for (int k = 0; k < 4; k++) {
            float u = k == 0 || k == 3 ? -1 : 1, v = k < 2 ? -1 : 1;
            Vector3f at = new Vector3f(middle).add(new Vector3f(right).mul(u * size)).add(new Vector3f(up).mul(v * size));
            back.transformPosition(at);
            vc.addVertex(at.x, at.y, at.z).setColor(hot[0], hot[1], hot[2], brightness / 2).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setUv2(hundredths & 16383, hundredths >> 14 & 16383).setNormal(axis.dot(right), axis.dot(up), -axis.dot(ahead));
        }
    }

    private static void plain(PoseStack pose, MultiBufferSource buffers, float[] hot, float brightness, float time) {
        Vector3f a = AXIS.cross(0, 0, 1, new Vector3f()).normalize(), b = AXIS.cross(a, new Vector3f());
        float[] rings = {1.3F, 1.6F, REACH};
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer vc = pass == 0 ? SiFxBuffers.translucent(buffers) : buffers.getBuffer(SiRenderTypes.BLADE_GLOW.apply(SiRenderTypes.WHITE_TEXTURE));
            for (int r = 0; r < 2; r++)
                for (int i = 0; i < SIDES; i++) {
                    int[][] corners = {{r, i}, {r, i + 1}, {r + 1, i + 1}, {r + 1, i}};
                    for (int k : pass == 0 ? new int[]{0, 1, 2, 3} : new int[]{0, 1, 2, 0, 2, 3}) {
                        int ring = corners[k][0];
                        float angle = Mth.TWO_PI * corners[k][1] / SIDES, reach = rings[ring] * RADIUS, cos = Mth.cos(angle) * reach, sin = Mth.sin(angle) * reach;
                        float x = X + a.x * cos + b.x * sin, y = Y + a.y * cos + b.y * sin, z = a.z * cos + b.z * sin;
                        float light = (ring == 0 ? 0.8F : ring == 1 ? 1 : 0) * Math.min(1, brightness) * (0.75F + 0.25F * Mth.sin(angle * 3 - time * 0.2F));
                        float white = ring == 0 ? 0.6F : 0.1F;
                        float red = Mth.lerp(white, hot[0], 1), green = Mth.lerp(white, hot[1], 0.93F), blue = Mth.lerp(white, hot[2], 0.82F);
                        if (pass == 0) vc.addVertex(pose.last().pose(), x, y, z).setColor(red, green, blue, light * 0.8F);
                        else vc.addVertex(pose.last(), x, y, z).setColor(red * light * 0.6F, green * light * 0.6F, blue * light * 0.6F, 1).setUv(0.5F, 0.5F)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
                    }
                }
        }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {}

        @SubscribeEvent
        static void shaders(RegisterShadersEvent event) {
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "blade_hole"), DefaultVertexFormat.NEW_ENTITY), s -> shader = s);
            } catch (IOException | RuntimeException e) {
                shader = null;
                Singularity_Iteration.LOGGER.warn("The shader of the singularity blade's hole did not load; a plain disk is drawn", e);
            }
        }
    }
}
