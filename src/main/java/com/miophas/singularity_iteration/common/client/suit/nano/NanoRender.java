// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SceneCopy;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Matrix4f;

/** Hologram, camouflage refraction, and heat haze render types for the nano suit. */
public final class NanoRender {
    public static final Identifier HOLOGRID_TEXTURE = id("textures/effect/nano_hologrid.png");
    public static final Identifier HEXMESH_TEXTURE = id("textures/effect/nano_hexmesh.png");
    public static final Identifier SCENE_TEXTURE = id("nano_scene_copy");

    private static final SceneCopy COPY = new SceneCopy(false);
    private static final DepthStencilState TEST_DEPTH_ONLY = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
    private static final RenderPipeline GRID_PIPELINE = RenderPipelines.ENERGY_SWIRL.toBuilder()
        .withLocation(id("pipeline/nano_grid"))
        .withDepthStencilState(TEST_DEPTH_ONLY)
        .build();
    private static final RenderPipeline REFRACT_PIPELINE = distortion("nano_refract", DefaultVertexFormat.ENTITY, true);
    private static final RenderPipeline HAZE_PIPELINE = distortion("nano_haze", DefaultVertexFormat.POSITION_COLOR, false);

    /** Hologram grid scroll in texture units. */
    private static float scrollU, scrollV;
    private static boolean textureRegistered;
    private static boolean failed;

    public static final RenderType HOLOGRID = grid("nano_hologrid", HOLOGRID_TEXTURE,
        new TextureTransform("nano_hologrid_scroll", () -> new Matrix4f().translation(scrollU, scrollV, 0)));
    public static final RenderType HOLOGRID_FINE = grid("nano_hologrid_fine", HOLOGRID_TEXTURE,
        new TextureTransform("nano_hologrid_fine_scroll", () -> new Matrix4f().translation(scrollU, scrollV * 0.5F, 0).scale(4, 4, 1)));
    public static final RenderType HEXMESH = grid("nano_hexmesh", HEXMESH_TEXTURE,
        new TextureTransform("nano_hexmesh_scroll", () -> new Matrix4f().translation(scrollU * 0.25F, -scrollV * 0.15F, 0)));

    public static final RenderType REFRACT = sceneType("nano_refract", REFRACT_PIPELINE, 1536);
    public static final RenderType HAZE = sceneType("nano_haze", HAZE_PIPELINE, 4096);

    private NanoRender() {}

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path);
    }

    private static RenderPipeline distortion(String name, VertexFormat format, boolean cull) {
        Identifier shader = id("core/" + name);
        return RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(id("pipeline/" + name))
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withSampler("Sampler0")
            .withVertexFormat(format, VertexFormat.Mode.QUADS)
            .withDepthStencilState(TEST_DEPTH_ONLY)
            .withCull(cull)
            .build();
    }

    private static RenderType grid(String name, Identifier texture, TextureTransform transform) {
        return RenderType.create(name, RenderSetup.builder(GRID_PIPELINE)
            .withTexture("Sampler0", texture)
            .setTextureTransform(transform)
            .bufferSize(1536)
            .sortOnUpload()
            .createRenderSetup());
    }

    private static RenderType sceneType(String name, RenderPipeline pipeline, int bufferSize) {
        return RenderType.create(name, RenderSetup.builder(pipeline)
            .withTexture("Sampler0", SCENE_TEXTURE, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
            .bufferSize(bufferSize)
            .createRenderSetup());
    }

    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(GRID_PIPELINE);
    }

    /** The optional refraction shaders are compiled on demand so a shader reload can fall back to the grid. */
    public static boolean refraction() {
        if (failed || !FcsClientConfig.nanoRefraction() || IrisCompat.shaderPackInUse()) return false;
        var device = RenderSystem.getDevice();
        var shaders = Minecraft.getInstance().getShaderManager();
        return device.precompilePipeline(REFRACT_PIPELINE, shaders::getShader).isValid()
            && device.precompilePipeline(HAZE_PIPELINE, shaders::getShader).isValid();
    }

    static void setScroll(float u, float v) {
        scrollU = u;
        scrollV = v;
    }

    /** Updates the scene sampler once before the refraction passes. */
    static boolean copyScene() {
        try {
            if (!refraction()) return false;
            COPY.update();
            if (!textureRegistered) {
                Minecraft.getInstance().getTextureManager().register(SCENE_TEXTURE, new SceneTexture());
                textureRegistered = true;
            }
            return true;
        } catch (RuntimeException e) {
            failed = true;
            Singularity_Iteration.LOGGER.warn("Nano suit scene copy failed; refraction is off for this session", e);
            return false;
        }
    }

    /** The scene copy owns the texture and may recreate it after a resize. */
    private static final class SceneTexture extends AbstractTexture {
        @Override
        public GpuTextureView getTextureView() {
            return Objects.requireNonNull(COPY.colour());
        }
    }
}
