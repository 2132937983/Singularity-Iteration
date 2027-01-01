// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.hud.HudGlyphs;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.platform.GlStateManager;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

/**
 * Puts the marks of a {@link HudInk} on the target that is bound (0.1.11.444). It uses the programs and buffers of the
 * {@linkplain FieldPipeline field}, but no target, no texture and no copy of the picture: a few meshes over the finished screen.
 */
public final class VisorCanvas {
    private VisorCanvas() {}

    /** How the visor stands in its wearer's eyes. */
    public static final class Look {
        /** Coherence of the wearer's core: 1 sharp, 0 lost. */
        public float clarity = 1;
        /** How often a second the grains of a lost phase change; slow for a wearer who wants no flicker. */
        public float grain = 18;
        /** While it comes on: the middle, and the radius and width of the front, in pixels; a radius below 0: all is there. */
        public float frontX, frontY, front = -1, frontWidth;
        /** In what way it comes on: {@link HudInk#RELAY}, {@link HudInk#CELL}, {@link HudInk#WAVE} or {@link HudInk#UMBRA}. */
        public int wake;
        /** Pixels that a red and a blue copy stand apart, and how strong they are. */
        public float slip, ghost;

        public Look calm() {
            clarity = 1;
            front = -1;
            slip = ghost = 0;
            return this;
        }

        /** Whether the front has passed a place. */
        public boolean shows(float x, float y) {
            double r = Math.hypot(x - frontX, y - frontY);
            return front < 0 || (wake == HudInk.UMBRA ? Math.abs(r - 0.88F * frontY) : r) < front - frontWidth * 0.5F;
        }
    }

    private static boolean broken;
    /** The program that knows the strokes of the digits. */
    private static @Nullable FieldProgram taught;

    static {
        ClientState.onReload(() -> {
            broken = false;
            taught = null;
        });
    }

    /** False when it cannot be done here; the caller then draws in the plain way. */
    public static boolean draw(HudInk ink, Look look) {
        if (broken) return false;
        FieldProgram hud = FieldPipeline.program("hud", "hud");
        if (hud == null) return false;
        try {
            FieldPipeline.prepare();
            GlStateManager._disableCull();
            GlStateManager._enableBlend();
            GlStateManager._blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            if (!ink.rim.isEmpty()) {
                FieldProgram rim = FieldPipeline.program("hud", "rim");
                if (rim != null) {
                    use(rim, ink);
                    rim.set("Slip", 0, 0);
                    mesh(ink.rim);
                }
            }
            use(hud, ink);
            if (taught != hud) {
                hud.set("Strokes", HudGlyphs.uniform());
                taught = hud;
            }
            hud.set("Clarity", look.clarity);
            hud.set("Grain", look.grain);
            hud.set("Wake", look.wake);
            hud.set("Front", look.frontX, look.frontY, look.front, Math.max(1, look.frontWidth));
            if (look.ghost > 0.01F && look.slip != 0) {   // the picture is in two places at once
                copy(hud, ink, look.slip, 1, 0.22F, 0.14F, look.ghost);
                copy(hud, ink, -look.slip, 0.12F, 0.55F, 1, look.ghost);
            }
            hud.set("Slip", 0, 0);
            hud.set("Tint", 0, 0, 0, 0);
            for (int i = 0; i < ink.layers(); i++) {
                HudInk.Layer l = ink.layer(i);
                if (l.clipW > 0) {
                    GlStateManager._enableScissorTest();
                    GlStateManager._scissorBox(l.clipX, ink.view.pxH() - l.clipY - l.clipH, l.clipW, l.clipH);
                }
                mesh(l.under);
                mesh(l.light);
                if (l.clipW > 0) GlStateManager._disableScissorTest();
            }
            return true;
        } catch (RuntimeException e) {
            broken = true;
            Singularity_Iteration.LOGGER.error("Visor: drawn in the plain way until the resource packs load again", e);
            return false;
        } finally {
            FieldPipeline.giveBack();
        }
    }

    private static void copy(FieldProgram hud, HudInk ink, float slip, float r, float g, float b, float strength) {
        hud.set("Slip", slip, slip * 0.18F);
        hud.set("Tint", r, g, b, strength);
        for (int i = 0; i < ink.layers(); i++) mesh(ink.layer(i).light);
    }

    private static void use(FieldProgram p, HudInk ink) {
        p.use();
        p.set("TargetSize", ink.view.pxW(), ink.view.pxH());
        p.set("Time", ink.time);
        p.set("PixelScale", ink.view.unit());
    }

    private static void mesh(FieldMesh mesh) {
        if (mesh.isEmpty()) return;
        FieldPipeline.fill(mesh);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, mesh.vertices());
    }
}
