// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.SceneCopy;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.lattice.view.Names;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * 0.1.11.482: the one pass of the lattice over the finished picture (shader {@code lattice}): the world turns into a drawing of itself, and the blocks that have a name ({@link Names}) keep
 * their colours. It is made when the view opens for the first time, so a game in which nobody opens it pays nothing. When it cannot be made the view works without it.
 */
final class LatticeWorld {
    private LatticeWorld() { }

    private static final SceneCopy COPY = new SceneCopy(true);
    static final Names NAMES = new Names();
    private static ShaderInstance shader;
    private static DynamicTexture names;
    private static boolean failed;

    static { ClientState.onReload(LatticeWorld::reset); }

    private static void reset() {
        if (shader != null) shader.close();
        if (names != null) names.close();
        shader = null;
        names = null;
        failed = false;
        NAMES.forget();
    }

    static boolean works() { return !failed; }

    private static boolean ready(Minecraft mc) {
        if (failed || shader != null) return !failed;
        try {
            shader = new ShaderInstance(mc.getResourceManager(), ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "lattice"), DefaultVertexFormat.POSITION);
            names = new DynamicTexture(Names.PICTURE, Names.PICTURE, true);
            return true;
        } catch (Exception e) {
            failed = true;
            Singularity_Iteration.LOGGER.warn("The lattice leaves the world as it is: its shader did not load", e);
            return false;
        }
    }

    /** {@link #NAMES} has changed. */
    static void named() {
        NativeImage to = names == null ? null : names.getPixels();
        if (to == null) return;
        for (int y = 0; y < Names.PICTURE; y++) for (int x = 0; x < Names.PICTURE; x++) to.setPixelRGBA(x, y, NAMES.point(x, y));
        names.upload();
    }

    /**
     * The last places of a coordinate for the shader, whose numbers are too coarse for a whole one: whole thousands are left out but for one, so that a neighbour on the other side of a
     * thousand still comes out right.
     */
    private static float places(int v) { int a = Math.abs(v); return Math.signum(v) * (a < 1000 ? a : a % 1000 + 1000); }

    /** view: how the camera is turned; the rest as the shader calls it. Leaves the main target bound. */
    static void run(Camera camera, Matrix4f projection, Matrix4f view, float strength, float front, float speak, float nodes) {
        Minecraft mc = Minecraft.getInstance();
        if (strength <= .002F || front <= 0) return;
        boolean first = shader == null;
        if (!ready(mc)) return;
        if (first) named();
        var main = mc.getMainRenderTarget();
        try {
            COPY.update();
        } catch (RuntimeException e) {
            failed = true;
            Singularity_Iteration.LOGGER.warn("The lattice leaves the world as it is: the picture cannot be copied", e);
            return;
        }
        Vec3 eye = camera.getPosition();
        int x = Mth.floor(eye.x), y = Mth.floor(eye.y), z = Mth.floor(eye.z);
        float ex = (float) (eye.x - x), ey = (float) (eye.y - y), ez = (float) (eye.z - z);
        shader.setSampler("Scene", COPY.colour());
        shader.setSampler("SceneDepth", COPY.depth());
        shader.setSampler("Named", names);
        shader.safeGetUniform("Back").set(new Matrix4f().translate(ex, ey, ez).mul(new Matrix4f(projection).mul(view).invert()));
        shader.safeGetUniform("Size").set((float) main.width, (float) main.height);
        shader.safeGetUniform("Eye").set(ex, ey, ez);
        shader.safeGetUniform("Cell").set(places(x), places(y), places(z));
        shader.safeGetUniform("Corner").set((float) (x - NAMES.x0()), (float) (y - NAMES.y0()), (float) (z - NAMES.z0()));
        shader.safeGetUniform("Depth").set(projection.m22(), projection.m32());
        shader.safeGetUniform("Foot").set(2 / projection.m11() / main.height);
        shader.safeGetUniform("Strength").set(strength);
        shader.safeGetUniform("Front").set(front);
        shader.safeGetUniform("Speak").set(speak);
        shader.safeGetUniform("Nodes").set(nodes);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        var quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        quad.addVertex(-1, -1, 0);
        quad.addVertex(1, -1, 0);
        quad.addVertex(1, 1, 0);
        quad.addVertex(-1, 1, 0);
        shader.apply();
        BufferUploader.draw(quad.buildOrThrow());
        shader.clear();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /**
     * With a shader pack nobody promises that the main target still has the depth of the picture when the level is finished. So it is asked: the depth in the middle of the picture against the
     * distance of what the eye meets there. 1: they agree; -1: they do not; 0: there is nothing to compare, ask again.
     */
    static int fits(Minecraft mc, Camera camera, Matrix4f projection) {
        if (mc.player == null) return 0;
        HitResult hit = mc.player.pick(48, 1, false);
        if (hit.getType() != HitResult.Type.BLOCK) return 0;
        Vec3 to = hit.getLocation().subtract(camera.getPosition());
        Vector3f look = camera.getLookVector();
        double real = to.x * look.x + to.y * look.y + to.z * look.z;
        var main = mc.getMainRenderTarget();
        float[] depth = new float[1];
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GL11.glReadPixels(main.width / 2, main.height / 2, 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, depth);
        main.bindWrite(false);
        float near = (depth[0] * 2 - 1 + projection.m22()) / projection.m32();
        return near > 0 && Math.abs(1 / near - real) < .3 + .05 * real ? 1 : -1;
    }
}
