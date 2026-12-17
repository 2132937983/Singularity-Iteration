// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SceneCopy;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.Comparator;

/**
 * 0.1.11.242 (SlashBlade collab R4): draws the singularity blade's black holes with their light bending (shader {@code
 * mio_icif:event_horizon}). A hole is a thing in the world, a square that faces the camera and is hidden by what is in
 * front of it, and bends a copy of the picture behind it ({@link SceneCopy}): the wielder in front of it keeps their shape
 * (up to 0.1.11.241 the whole screen was bent, the wielder with it). Off with the warp screen effect option, while a shader
 * pack is in use, and for the session when it fails; {@link SingularityBladeFx} then draws it as plain geometry.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class EventHorizonRenderer {
    private EventHorizonRenderer() {}

    /** A hole: its middle, horizon radius, how much of its disk shows, its colour and how much it is in it, its glow. */
    record Hole(Vec3 middle, float radius, float disk, float[] hot, float heat, float glow, float time) {}

    /** The axis the disk turns about. */
    static final Vec3 AXIS = new Vec3(0.22, 1, 0.3).normalize();
    /** The square's half width, in horizon radii. */
    private static final float REACH = 9;

    private static ShaderInstance shader;
    private static final SceneCopy COPY = new SceneCopy(true);
    private static boolean failed;

    /** True when holes are drawn here. */
    static boolean active() {
        return shader != null && !failed && FcsClientConfig.warpPost() && !IrisCompat.shaderPackInUse();
    }

    // before the screen effects, which change the picture
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !active()) return;
        List<Hole> holes = SingularityBladeFx.holes(BladeFxRenderer.ticks() + event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (holes.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
        // the farthest first: a nearer one bends it too
        List<Hole> order = new ArrayList<>(holes);
        order.sort(Comparator.comparingDouble((Hole h) -> -h.middle.distanceToSqr(cam)));
        try {
            for (Hole h : order) draw(event, h, cam, left, up);
        } catch (RuntimeException e) {
            failed = true;
            Singularity_Iteration.LOGGER.warn("Black hole light bending off for this session", e);
        }
    }

    private static void draw(RenderLevelStageEvent event, Hole h, Vec3 cam, Vector3f left, Vector3f up) {
        Vec3 c = h.middle.subtract(cam);
        float size = Math.max(0.05F, h.radius * REACH);
        if (c.length() < 0.2) return;
        COPY.update();
        shader.setSampler("Scene", COPY.colour());
        shader.setSampler("SceneDepth", COPY.depth());
        shader.safeGetUniform("View").set(event.getModelViewMatrix());
        shader.safeGetUniform("Proj").set(event.getProjectionMatrix());
        shader.safeGetUniform("Centre").set((float) c.x, (float) c.y, (float) c.z);
        shader.safeGetUniform("Axis").set((float) AXIS.x, (float) AXIS.y, (float) AXIS.z);
        shader.safeGetUniform("Hot").set(h.hot[0], h.hot[1], h.hot[2]);
        shader.safeGetUniform("Radius").set(h.radius);
        shader.safeGetUniform("Size").set(size);
        shader.safeGetUniform("Time").set(h.time);
        shader.safeGetUniform("Disk").set(h.disk);
        shader.safeGetUniform("Heat").set(h.heat);
        shader.safeGetUniform("Glow").set(h.glow);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> shader);
        try {
            BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int[] k : new int[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}})
                b.addVertex((float) c.x + (left.x * k[0] + up.x * k[1]) * size, (float) c.y + (left.y * k[0] + up.y * k[1]) * size,
                    (float) c.z + (left.z * k[0] + up.z * k[1]) * size).setUv(k[0], k[1]);
            BufferUploader.drawWithShader(b.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {}

        @SubscribeEvent
        static void shaders(RegisterShadersEvent event) {
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "event_horizon"), DefaultVertexFormat.POSITION_TEX), s -> shader = s);
                failed = false;
            } catch (IOException | RuntimeException e) {
                shader = null;
                Singularity_Iteration.LOGGER.warn("The black hole shader did not load; it is drawn without bending the light", e);
            }
        }
    }
}
