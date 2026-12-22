// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.suit.PhaseRules;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Two shapes of light of the units and the Wingmen: {@link #blob}, a round glow that faces the camera, and {@link #ring}, a thin
 * ring in a plane. World passes draw with camera-relative coordinates, so a shape that faces the camera faces the origin.
 */
public final class PhaseFx {
    private PhaseFx() {}

    private static final int SEG = 10;
    private static final float[] COS = new float[SEG + 1], SIN = new float[SEG + 1];

    static {
        for (int i = 0; i <= SEG; i++) { COS[i] = (float) Math.cos(i * Math.PI * 2 / SEG); SIN[i] = (float) Math.sin(i * Math.PI * 2 / SEG); }
    }

    /** A ring across +y at {@code y} in the frame {@code m}. */
    private static void ringAt(VertexConsumer vc, Matrix4f m, float y, float radius, float width, float[] rgb, float alpha) {
        if (radius <= 0 || alpha <= 0.01F) return;
        float r0 = Math.max(0, radius - width / 2), r1 = radius + width / 2;
        float[] core = PhaseRules.mix(rgb, PhaseRules.WHITE, 0.45F);
        for (int s = 0; s < SEG * 2; s++) {
            float a0 = (float) (s * Math.PI / SEG), a1 = (float) ((s + 1) * Math.PI / SEG);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            put(vc, m, c0 * r0, y, s0 * r0, core, alpha);
            put(vc, m, c0 * r1, y, s0 * r1, core, alpha);
            put(vc, m, c1 * r1, y, s1 * r1, core, alpha);
            put(vc, m, c1 * r0, y, s1 * r0, core, alpha);
        }
    }

    /** A glowing ring about {@code centre} (camera-relative) in the plane normal to {@code normal}. */
    public static void ring(VertexConsumer vc, Vec3 centre, Vec3 normal, float radius, float width, float[] rgb, float alpha) {
        if (radius <= 0 || alpha <= 0.01F) return;
        Vec3 n = normal.lengthSqr() < 1.0E-8 ? new Vec3(0, 1, 0) : normal.normalize();
        Vec3 u = FxDraw.perp(n).normalize(), v = n.cross(u).normalize();
        Matrix4f m = new Matrix4f().translate((float) centre.x, (float) centre.y, (float) centre.z)
            .mul(new Matrix4f().set(new float[]{(float) u.x, (float) u.y, (float) u.z, 0, (float) n.x, (float) n.y, (float) n.z, 0,
                (float) v.x, (float) v.y, (float) v.z, 0, 0, 0, 0, 1}));
        // a soft halo and the bright ring
        ringAt(vc, m, 0, radius, width * 3, rgb, alpha * 0.25F);
        ringAt(vc, m, 0, radius, width, rgb, alpha);
    }

    /** A round glow at {@code centre} (camera-relative), facing the camera: white in the middle, {@code rgb} out to nothing. */
    public static void blob(VertexConsumer vc, Vec3 centre, float radius, float[] rgb, float alpha) {
        if (radius <= 0 || alpha <= 0.01F) return;
        Vec3 view = centre.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : centre.normalize();
        Vec3 u = FxDraw.perp(view).normalize().scale(radius), v = view.cross(u).normalize().scale(radius);
        Matrix4f id = new Matrix4f();
        float[] core = PhaseRules.WHITE;
        for (int s = 0; s < SEG; s++) {
            Vec3 d0 = u.scale(COS[s]).add(v.scale(SIN[s])), d1 = u.scale(COS[s + 1]).add(v.scale(SIN[s + 1]));
            // the white heart to a quarter, then the colour out to the rim
            Vec3 i0 = centre.add(d0.scale(0.25)), i1 = centre.add(d1.scale(0.25));
            FxDraw.vertex(vc, id, centre, core[0], core[1], core[2], alpha);
            FxDraw.vertex(vc, id, i0, rgb[0], rgb[1], rgb[2], alpha * 0.8F);
            FxDraw.vertex(vc, id, i1, rgb[0], rgb[1], rgb[2], alpha * 0.8F);
            FxDraw.vertex(vc, id, centre, core[0], core[1], core[2], alpha);
            FxDraw.vertex(vc, id, i0, rgb[0], rgb[1], rgb[2], alpha * 0.8F);
            FxDraw.vertex(vc, id, centre.add(d0), rgb[0], rgb[1], rgb[2], 0F);
            FxDraw.vertex(vc, id, centre.add(d1), rgb[0], rgb[1], rgb[2], 0F);
            FxDraw.vertex(vc, id, i1, rgb[0], rgb[1], rgb[2], alpha * 0.8F);
        }
    }

    private static void put(VertexConsumer vc, Matrix4f m, float x, float y, float z, float[] c, float alpha) {
        vc.addVertex(m, x, y, z).setColor(c[0], c[1], c[2], Math.max(0F, Math.min(1F, (c.length > 3 ? c[3] : 1F) * alpha)));
    }
}
