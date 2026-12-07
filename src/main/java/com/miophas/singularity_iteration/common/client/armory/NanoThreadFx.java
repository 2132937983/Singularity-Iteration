// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.miophas.singularity_iteration.common.armory.blade.NanoThread;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * 0.1.11.246: draws the nano blade's thread ({@link NanoThread}) in the space of the blade's model, so it stays on the tip
 * whoever holds the blade: two crossed ribbons, white-hot at the spinneret and fading to its end, over a translucent orange
 * that shows them against a bright sky.
 */
public final class NanoThreadFx {
    private NanoThreadFx() {}

    private static final int PARTS = 24;
    private static final float WIDE = 0.55F;

    public static void render(PoseStack pose, MultiBufferSource buffers, float ticks) {
        float length = NanoThread.length(ticks);
        if (length < 0.5F || com.miophas.singularity_iteration.common.client.split.EntitySplits.records(buffers)) return;
        VertexConsumer under = SiFxBuffers.translucent(buffers);
        for (int i = 0; i < PARTS; i++)
            for (int side = 0; side < 2; side++)
                for (int k = 0; k < 4; k++) {
                    float s = (i + (k >> 1)) / (float) PARTS;
                    float[] p = point(ticks, length, s, side, k == 0 || k == 3 ? 1 : -1);
                    under.addVertex(pose.last().pose(), p[0], p[1], p[2]).setColor(1F, 0.5F, 0.12F, 0.85F * (1 - s));
                }
        VertexConsumer vc = buffers.getBuffer(SiRenderTypes.BLADE_GLOW.apply(SiRenderTypes.WHITE_TEXTURE));
        for (int i = 0; i < PARTS; i++)
            for (int side = 0; side < 2; side++) {
                float a = i / (float) PARTS, b = (i + 1) / (float) PARTS;
                corner(vc, pose, ticks, length, a, side, 1);
                corner(vc, pose, ticks, length, a, side, -1);
                corner(vc, pose, ticks, length, b, side, -1);
                corner(vc, pose, ticks, length, a, side, 1);
                corner(vc, pose, ticks, length, b, side, -1);
                corner(vc, pose, ticks, length, b, side, 1);
            }
    }

    /** One edge of a ribbon; {@code s}: how far along the thread (0 to 1). */
    private static float[] point(float ticks, float length, float s, int side, int sign) {
        float sway = s * s * 5, wide = WIDE * (1 - 0.7F * s) * sign;
        return new float[]{NanoThread.TIP_X - length * s,
            NanoThread.TIP_Y - length * s * NanoThread.FALL + Mth.sin(s * 7 - ticks * 0.9F) * sway + (side == 0 ? wide : 0),
            Mth.cos(s * 5 - ticks * 0.7F) * sway + (side == 0 ? 0 : wide)};
    }

    private static void corner(VertexConsumer vc, PoseStack pose, float ticks, float length, float s, int side, int sign) {
        float light = (1 - s) * (1 - 0.3F * s), hot = Math.max(0, 1 - s * 3);
        float[] p = point(ticks, length, s, side, sign);
        vc.addVertex(pose.last(), p[0], p[1], p[2])
            .setColor(light, light * Mth.lerp(hot, 0.58F, 0.9F), light * Mth.lerp(hot, 0.2F, 0.7F), 1F).setUv(0.5F, 0.5F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
    }
}
