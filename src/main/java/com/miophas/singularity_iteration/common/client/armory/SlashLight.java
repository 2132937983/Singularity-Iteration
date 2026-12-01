// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 0.1.11.240 (SlashBlade collab R2): the light a blade leaves: a crescent drawn as a fine grid whose brightness is worked
 * out at every corner, so it has threads, a hot edge and a tail that breaks up, without a texture or a shader of its own
 * (it goes through {@code SiFxBuffers}, also under a shader pack). The pattern is in {@link SlashPattern}.
 */
final class SlashLight {
    private SlashLight() {}

    private static final int ALONG = 44, ACROSS = 12;

    /**
     * Draws a crescent about {@code centre} in the plane of {@code forward} and {@code across}, from angle {@code from} to
     * {@code to} (0 is forward, positive toward {@code across}), {@code radius} to its outer edge and {@code width} deep.
     * {@code rgb} and {@code core} are the body's and the edge's colours.
     */
    static void crescent(VertexConsumer vc, Matrix4f m, Vec3 centre, Vec3 forward, Vec3 across, float from, float to,
                         float radius, float width, float head, float fade, float alpha, float[] rgb, float[] core, long seed) {
        if (alpha <= 0.01F || head <= 0 || fade >= 1) return;
        for (int i = 0; i < ALONG; i++) {
            float u0 = i / (float) ALONG, u1 = (i + 1) / (float) ALONG;
            if (u0 > head) return;
            u1 = Math.min(u1, head);
            for (int j = 0; j < ACROSS; j++) {
                // finer toward the edge
                float v0 = j * j / (float) (ACROSS * ACROSS), v1 = (j + 1) * (j + 1) / (float) (ACROSS * ACROSS);
                float a = SlashPattern.body(u0, v0, head, fade, seed), b = SlashPattern.body(u1, v0, head, fade, seed);
                float c = SlashPattern.body(u1, v1, head, fade, seed), d = SlashPattern.body(u0, v1, head, fade, seed);
                if (a + b + c + d <= 0.01F) continue;
                corner(vc, m, centre, forward, across, from, to, radius, width, u0, v0, a * alpha, rgb, core);
                corner(vc, m, centre, forward, across, from, to, radius, width, u1, v0, b * alpha, rgb, core);
                corner(vc, m, centre, forward, across, from, to, radius, width, u1, v1, c * alpha, rgb, core);
                corner(vc, m, centre, forward, across, from, to, radius, width, u0, v1, d * alpha, rgb, core);
            }
        }
    }

    private static void corner(VertexConsumer vc, Matrix4f m, Vec3 centre, Vec3 forward, Vec3 across, float from, float to,
                               float radius, float width, float u, float v, float alpha, float[] rgb, float[] core) {
        Vec3 p = point(centre, forward, across, Mth.lerp(u, from, to), radius - width * v);
        float k = (float) Math.exp(-v * v * 160);
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(Mth.lerp(k, rgb[0], core[0]), Mth.lerp(k, rgb[1], core[1]),
            Mth.lerp(k, rgb[2], core[2]), Mth.clamp(alpha, 0, 1));
    }

    /** A point of the sweep. */
    static Vec3 point(Vec3 centre, Vec3 forward, Vec3 across, float angle, float radius) {
        return centre.add(forward.scale(Mth.cos(angle) * radius)).add(across.scale(Mth.sin(angle) * radius));
    }
}
