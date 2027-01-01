// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.armament.Actor;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.469 (FORGE): who paints for the game. What an {@link Actor} says is there becomes faces in the buffers of the game: metal in the light of the world; a lamp
 * as its own colour, half of it solid and half of it light on top, so that it looks the same by day and by night; light in the air as thin ribbons turned to the eye.
 *
 * <p>The components are kept until {@link #end}: the faces of one kind go out together.
 */
final class Brush implements Actor.Painter {
    /** What a lamp gives at a place of the thing (its own pixels at rest); 1: all of it. */
    interface Lamp { float at(float x, float y, float z); }

    /** How much of a lamp is its solid face, and how much is light on top of it. */
    static final float SOLID = .42F, LIGHT = .62F;

    private record Stroke(ArmsModel.Part part, Matrix4f at, float light, float grown) { }

    private record Ray(Vector3f from, Vector3f to, float width, int colour, float strength) { }

    private final Matrix4f into = new Matrix4f();
    private final MultiBufferSource buffers;
    private final int light, overlay;
    private final List<Stroke> strokes = new ArrayList<>();
    private final List<Ray> rays = new ArrayList<>();
    private final String name;
    /** A suit lies on the body and is drawn a hair nearer, as the game draws armour. */
    private final boolean worn, foil;
    /** The colour that the plates are dyed in, and that of the lamps; -1: their own. */
    int dye = -1, lampColour = -1;
    /** The colour of what has the colour of the item (a roller). */
    int tint = -1;
    Lamp lamp;

    /** pose: where the space of the body begins; into: from there on, {@link com.miophas.singularity_iteration.common.kinesis.Frame#TO_GAME} or something like it. */
    Brush(PoseStack.Pose pose, Matrix4f into, MultiBufferSource buffers, int light, int overlay, String name, boolean worn, boolean foil) {
        pose.pose().mul(into, this.into);
        this.buffers = buffers;
        this.light = light;
        this.overlay = overlay;
        this.name = name;
        this.worn = worn;
        this.foil = foil;
    }

    @Override public void part(ArmsModel model, ArmsModel.Part part, Matrix4f at, float light, float grown, float ghost) {
        if (ghost <= 0 && Math.abs(at.determinant3x3()) > 1e-6F) strokes.add(new Stroke(part, new Matrix4f(at), light, grown));
    }

    @Override public void ray(Vector3f from, Vector3f to, float width, int colour, float strength) {
        if (strength > .01F) rays.add(new Ray(new Vector3f(from), new Vector3f(to), width, colour, Math.min(1, strength)));
    }

    private final Matrix4f full = new Matrix4f();
    private final Matrix3f turn = new Matrix3f();
    private final Vector3f v = new Vector3f();

    /** Who looks; null: everything is painted. */
    private Eye eye;

    private boolean seen(float[] q) {
        if (eye == null) return true;
        turn.transform(v.set(q[20], q[21], q[22]));
        float nx = v.x, ny = v.y, nz = v.z;
        full.transformPosition(v.set(q[0], q[1], q[2]));
        return eye.sees(v.x, v.y, v.z, nx, ny, nz);
    }

    void end() {
        eye = Eye.now();
        boolean shadow = IrisCompat.isShadowPass(), other = lampColour != -1, lit = false;
        ResourceLocation skin = Arms.skin(name), grey = other ? Arms.grey(name) : skin;
        RenderType type = worn ? RenderType.armorCutoutNoCull(skin) : RenderType.entityCutoutNoCull(skin);
        VertexConsumer vc = worn ? SiRenderTypes.suitFoil(buffers, type, foil) : ItemRenderer.getFoilBufferDirect(buffers, type, false, foil);
        for (Stroke s : strokes) {
            enter(s);
            float[][] faces = ArmsModel.grown(s.part, s.grown);
            boolean whole = faces == s.part.faces;
            for (int i = 0; i < faces.length; i++) {
                if (whole && !seen(faces[i])) continue;
                boolean glows = whole && (s.part.flags[i] & ArmsModel.GLOW) != 0;
                lit |= glows;
                if (!glows) face(vc, faces[i], whole && (s.part.flags[i] & ArmsModel.DYED) != 0 ? tint : dye, light, true);
                else if (!other) lamp(vc, faces[i], s.light, true);
            }
        }
        if (lit && other) {
            vc = buffers.getBuffer(worn ? RenderType.armorCutoutNoCull(grey) : RenderType.entityCutoutNoCull(grey));
            for (Stroke s : strokes) lamps(vc, s, true);
        }
        if (lit && !shadow) {
            vc = buffers.getBuffer((worn ? SiRenderTypes.WORN_LIGHT : SiRenderTypes.HELD_LIGHT).apply(grey));
            for (Stroke s : strokes) lamps(vc, s, false);
        }
        if (!rays.isEmpty() && !shadow) {
            boolean dark = false, bright = false;
            for (Ray r : rays) { dark |= r.colour == 0; bright |= r.colour != 0; }
            if (bright) { vc = SiFxBuffers.glow(buffers); for (Ray r : rays) if (r.colour != 0) ribbon(vc, r); }
            if (dark) { vc = SiFxBuffers.translucent(buffers); for (Ray r : rays) if (r.colour == 0) ribbon(vc, r); }
        }
        strokes.clear();
        rays.clear();
    }

    private void enter(Stroke s) {
        into.mul(s.at, full);
        if (s.part.level == 0) {                                                 // the lining lies on the skin of the player: it has to be round it
            Vector3f m = s.part.middle, h = s.part.half;
            full.translate(m.x, m.y, m.z).scale(1 + LINING / Math.max(1, h.x), 1 + LINING / Math.max(1, h.y), 1 + LINING / Math.max(1, h.z)).translate(-m.x, -m.y, -m.z);
        }
        full.normal(turn);
    }

    private static final float LINING = .1F;

    private void lamps(VertexConsumer vc, Stroke s, boolean solid) {
        if (s.grown < 1) return;
        boolean in = false;
        for (int i = 0; i < s.part.faces.length; i++) {
            if ((s.part.flags[i] & ArmsModel.GLOW) == 0) continue;
            if (!in) { enter(s); in = true; }
            if (!seen(s.part.faces[i])) continue;
            lamp(vc, s.part.faces[i], s.light, solid);
        }
    }

    /** A face that gives light: what is out is only dull. */
    private void lamp(VertexConsumer vc, float[] q, float on, boolean solid) {
        float l = on * (lamp == null ? 1 : lamp.at((q[0] + q[10]) / 2, (q[1] + q[11]) / 2, (q[2] + q[12]) / 2));
        if (solid) { face(vc, q, scale(lampColour, SOLID), l > .05F ? LightTexture.pack(Math.max(LightTexture.block(light), Math.round(15 * Math.min(1, l))), LightTexture.sky(light)) : light, l <= .05F); return; }
        if (l <= .01F) return;
        int c = 0;
        float nx = 0, ny = 1, nz = 0;
        for (int i = 0; i < 20; i += 5) {
            float k = on * (lamp == null ? 1 : lamp.at(q[i], q[i + 1], q[i + 2]));
            c = scale(lampColour, Math.min(1, k * LIGHT));
            full.transformPosition(v.set(q[i], q[i + 1], q[i + 2]));
            vc.addVertex(v.x, v.y, v.z, c, q[i + 3], q[i + 4], OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, nx, ny, nz);
        }
    }

    static int scale(int colour, float k) { return 0xFF000000 | Math.round((colour >> 16 & 255) * k) << 16 | Math.round((colour >> 8 & 255) * k) << 8 | Math.round((colour & 255) * k); }

    /** One face under {@link #full}. What gives light itself has no side in the shade. */
    private void face(VertexConsumer vc, float[] q, int colour, int light, boolean shaded) {
        float nx = 0, ny = 1, nz = 0;
        if (shaded) {
            turn.transform(v.set(q[20], q[21], q[22])).normalize();
            nx = v.x; ny = v.y; nz = v.z;
        }
        for (int i = 0; i < 20; i += 5) {
            full.transformPosition(v.set(q[i], q[i + 1], q[i + 2]));
            vc.addVertex(v.x, v.y, v.z, colour, q[i + 3], q[i + 4], overlay, light, nx, ny, nz);
        }
    }

    /** Brightest along its middle, nothing at its rims. */
    private void ribbon(VertexConsumer vc, Ray r) {
        Vector3f a = into.transformPosition(new Vector3f(r.from)), b = into.transformPosition(new Vector3f(r.to)), way = new Vector3f(b).sub(a), side = new Vector3f(a).add(b).cross(way);
        if (way.lengthSquared() < 1e-12F || side.lengthSquared() < 1e-12F) return;
        side.normalize(r.width * .8F * (float) Math.cbrt(Math.abs(into.determinant3x3())));
        int cr = r.colour >> 16 & 255, cg = r.colour >> 8 & 255, cb = r.colour & 255, s = Math.round(255 * Math.min(1, r.strength * (r.colour == 0 ? 1.4F : 1)));
        for (int k = -1; k <= 1; k += 2) {
            vc.addVertex(a.x, a.y, a.z).setColor(cr, cg, cb, s);
            vc.addVertex(b.x, b.y, b.z).setColor(cr, cg, cb, s);
            vc.addVertex(b.x + k * side.x, b.y + k * side.y, b.z + k * side.z).setColor(cr, cg, cb, 0);
            vc.addVertex(a.x + k * side.x, a.y + k * side.y, a.z + k * side.z).setColor(cr, cg, cb, 0);
        }
    }
}
