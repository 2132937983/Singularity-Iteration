// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): the world behind the lattice view: a dark drawing of itself (post chain {@code lattice_sight}, from the picture and its depth). Runs over the finished level, before
 * anything is drawn that is to stand out. Not with a shader pack: the main target is not the picture then. When the chain does not load, the view works without it.
 */
final class SightWorld {
    private SightWorld() { }

    private static PostChain chain;
    private static boolean failed;
    private static int width, height;

    static { ClientState.onReload(SightWorld::reset); }

    /** strength 0..1; front: blocks from the eye to which the world has stepped back. */
    static void run(Camera camera, Matrix4f projection, float partial, float strength, float front) {
        if (failed || strength <= .002F || front <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        var target = mc.getMainRenderTarget();
        if (chain == null) {
            try {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), target, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "shaders/post/lattice_sight.json"));
                width = height = -1;
            } catch (Exception e) {
                failed = true;
                Singularity_Iteration.LOGGER.warn("The lattice view leaves the world as it is: its post chain did not load", e);
                return;
            }
        }
        if (target.width != width || target.height != height) chain.resize(width = target.width, height = target.height);
        Vector3f look = camera.getLookVector(), up = camera.getUpVector();
        Vec3 eye = camera.getPosition();
        chain.setUniform("Strength", strength);
        chain.setUniform("Front", front);
        chain.setUniform("DepthA", projection.m22());
        chain.setUniform("DepthB", projection.m32());
        chain.setUniform("TanX", 1 / projection.m00());
        chain.setUniform("TanY", 1 / projection.m11());
        chain.setUniform("LookX", look.x);
        chain.setUniform("LookY", look.y);
        chain.setUniform("LookZ", look.z);
        chain.setUniform("UpX", up.x);
        chain.setUniform("UpY", up.y);
        chain.setUniform("UpZ", up.z);
        chain.setUniform("EyeX", (float) Mth.frac(eye.x));
        chain.setUniform("EyeY", (float) Mth.frac(eye.y));
        chain.setUniform("EyeZ", (float) Mth.frac(eye.z));
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.resetTextureMatrix();
        chain.process(partial);
        target.bindWrite(false);
        RenderSystem.enableDepthTest();
    }

    private static void reset() {
        if (chain != null) chain.close();
        chain = null;
        failed = false;
    }
}
