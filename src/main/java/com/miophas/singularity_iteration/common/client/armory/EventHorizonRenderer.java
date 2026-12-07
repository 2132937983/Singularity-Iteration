// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SceneCopy;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

/**
 * 0.1.11.242 (SlashBlade collab R4): draws the singularity blade's black holes with their light bending (shader {@code
 * siteration:event_horizon}). A hole is a thing in the world, a square that faces the camera and is hidden by what is in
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

    private static final Identifier SHADER = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "core/event_horizon");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "pipeline/event_horizon"))
        .withVertexShader(SHADER)
        .withFragmentShader(SHADER)
        .withUniform("Horizon", UniformType.UNIFORM_BUFFER)
        .withSampler("Scene")
        .withSampler("SceneDepth")
        .withVertexFormat(DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS)
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
        .withCull(false)
        .build();
    private static final int UNIFORM_BYTES = (2 * 16 + 4 * 4) * Float.BYTES;
    private static final SceneCopy COPY = new SceneCopy(true);
    private static boolean failed;

    /** True when holes are drawn here. */
    static boolean active() {
        if (failed || !FcsClientConfig.warpPost() || IrisCompat.shaderPackInUse()) return false;
        var shaders = Minecraft.getInstance().getShaderManager();
        return RenderSystem.getDevice().precompilePipeline(PIPELINE, shaders::getShader).isValid();
    }

    // before the screen effects, which change the picture
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void renderAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        render(event);
    }

    static void render(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterLevel) || !active()) return;
        List<Hole> holes = SingularityBladeFx.holes(BladeFxRenderer.ticks() + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (holes.isEmpty()) return;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f left = new Vector3f(camera.leftVector());
        Vector3f up = new Vector3f(camera.upVector());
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
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int[] corner : new int[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) {
            int x = corner[0], y = corner[1];
            builder.addVertex((float) c.x + (left.x * x + up.x * y) * size,
                (float) c.y + (left.y * x + up.y * y) * size,
                (float) c.z + (left.z * x + up.z * y) * size).setUv(x, y);
        }

        var main = Minecraft.getInstance().getMainRenderTarget();
        var device = RenderSystem.getDevice();
        try (var mesh = builder.buildOrThrow(); var stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, UNIFORM_BYTES)
                .putMat4f(event.getModelViewMatrix())
                .putMat4f(event.getLevelRenderState().cameraRenderState.projectionMatrix)
                .putVec4((float) c.x, (float) c.y, (float) c.z, h.radius)
                .putVec4((float) AXIS.x, (float) AXIS.y, (float) AXIS.z, size)
                .putVec4(h.hot[0], h.hot[1], h.hot[2], h.time)
                .putVec4(h.disk, h.heat, h.glow, 0)
                .get();
            int indexCount = mesh.drawState().indexCount();
            var vertices = DefaultVertexFormat.POSITION_TEX.uploadImmediateVertexBuffer(mesh.vertexBuffer());
            var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            var indexBuffer = indices.getBuffer(indexCount);
            try (var uniform = device.createBuffer(() -> "Singularity event horizon parameters", GpuBuffer.USAGE_UNIFORM, data);
                 var pass = device.createCommandEncoder().createRenderPass(() -> "Singularity event horizon",
                    main.getColorTextureView(), OptionalInt.empty(), main.getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(PIPELINE);
                pass.setUniform("Horizon", uniform);
                var samplers = RenderSystem.getSamplerCache();
                pass.bindTexture("Scene", COPY.colour(), samplers.getClampToEdge(FilterMode.LINEAR));
                pass.bindTexture("SceneDepth", COPY.depth(), samplers.getClampToEdge(FilterMode.NEAREST));
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indexBuffer, indices.type());
                pass.drawIndexed(0, 0, indexCount, 1);
            }
        }
    }
}
