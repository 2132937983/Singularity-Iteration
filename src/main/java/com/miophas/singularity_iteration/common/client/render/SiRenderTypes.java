package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Matrix4f;

/** Render types for the mod's world geometry, equipped effects and glow passes. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SiRenderTypes {
    private SiRenderTypes() {}

    public static final Identifier WHITE_TEXTURE = id("textures/effect/white.png");

    private static final DepthStencilState TEST_DEPTH_ONLY = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
    private static final String BEAM = "energy_beam";
    private static final String LINES = "xray_lines";
    private static final String FILL = "xray_fill";
    private static final String FLAT_QUADS = "flat";
    private static final String GLOW = "field_glow";
    private static final String VAPOR_QUADS = "vapor";
    private static final String BLADE = "blade_glow";
    private static final String HOLE = "blade_hole";
    private static final String EMISSIVE_GLOW = "shader_glow";
    private static final String EMISSIVE_VAPOR = "shader_translucent";

    private static final RenderPipeline BEAM_PIPELINE = lightning(BEAM);
    private static final RenderPipeline LINES_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
        .withLocation(id("pipeline/" + LINES))
        .withDepthStencilState(Optional.empty())
        .build();
    private static final RenderPipeline FILL_PIPELINE = colored(FILL).withDepthStencilState(Optional.empty()).build();
    private static final RenderPipeline FLAT_PIPELINE = colored(FLAT_QUADS).build();
    private static final RenderPipeline GLOW_PIPELINE = lightning(GLOW);
    private static final RenderPipeline VAPOR_PIPELINE = colored(VAPOR_QUADS).build();
    private static final RenderPipeline BLADE_PIPELINE = emissive(BLADE, VertexFormat.Mode.TRIANGLES, BlendFunction.ADDITIVE)
        .withShaderDefine("NO_OVERLAY")
        .withShaderDefine("NO_CARDINAL_LIGHTING")
        .build();
    private static final RenderPipeline HOLE_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
        .withLocation(id("pipeline/" + HOLE))
        .withVertexShader(id("core/blade_hole"))
        .withFragmentShader(id("core/blade_hole"))
        .withVertexFormat(DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS)
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
        .withDepthStencilState(TEST_DEPTH_ONLY)
        .withCull(false)
        .build();
    private static final RenderPipeline EMISSIVE_GLOW_PIPELINE =
        emissive(EMISSIVE_GLOW, VertexFormat.Mode.QUADS, BlendFunction.LIGHTNING)
            .withShaderDefine("NO_OVERLAY")
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .build();
    private static final RenderPipeline EMISSIVE_VAPOR_PIPELINE =
        emissive(EMISSIVE_VAPOR, VertexFormat.Mode.QUADS, BlendFunction.TRANSLUCENT)
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .withSampler("Sampler1")
            .build();

    private static final OutputTarget PARTICLES = new OutputTarget("siteration_particles",
        () -> Minecraft.getInstance().levelRenderer.getParticlesTarget());

    /** Additive beam drawn into the particles target so the translucent world pass can composite it. */
    public static final RenderType ENERGY_BEAM = type(BEAM, RenderSetup.builder(BEAM_PIPELINE)
        .bufferSize(4096).setOutputTarget(PARTICLES));
    public static final RenderType XRAY_LINES = type(LINES, RenderSetup.builder(LINES_PIPELINE)
        .bufferSize(16384).setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING));
    public static final RenderType XRAY_FILL = type(FILL, RenderSetup.builder(FILL_PIPELINE).bufferSize(16384).sortOnUpload());
    public static final RenderType FLAT = type(FLAT_QUADS, RenderSetup.builder(FLAT_PIPELINE).bufferSize(8192));
    public static final RenderType FIELD_GLOW = type(GLOW, RenderSetup.builder(GLOW_PIPELINE).bufferSize(16384));
    public static final RenderType VAPOR = type(VAPOR_QUADS,
        RenderSetup.builder(VAPOR_PIPELINE).bufferSize(16384).sortOnUpload());

    /** The vanilla armor glint with texture scale adjusted to the suits' 128 x 128 textures. */
    public static final RenderType SUIT_ARMOR_GLINT = type("suit_armor_glint", RenderSetup.builder(RenderPipelines.GLINT)
        .withTexture("Sampler0", ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR)
        .setTextureTransform(new TextureTransform("siteration_suit_glint", SiRenderTypes::suitGlintTexturing))
        .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING));

    private static final Set<RenderType> BLADE_GLOWS = ConcurrentHashMap.newKeySet();
    public static final Function<Identifier, RenderType> BLADE_GLOW = Util.memoize(texture -> {
        RenderType type = type(BLADE, RenderSetup.builder(BLADE_PIPELINE).withTexture("Sampler0", texture));
        BLADE_GLOWS.add(type);
        return type;
    });

    public static final RenderType BLADE_HOLE = type(HOLE, RenderSetup.builder(HOLE_PIPELINE).bufferSize(256));

    public static final RenderType SHADER_GLOW = type(EMISSIVE_GLOW, RenderSetup.builder(EMISSIVE_GLOW_PIPELINE)
        .withTexture("Sampler0", WHITE_TEXTURE).bufferSize(16384));
    public static final RenderType SHADER_TRANSLUCENT = type(EMISSIVE_VAPOR, RenderSetup.builder(EMISSIVE_VAPOR_PIPELINE)
        .withTexture("Sampler0", WHITE_TEXTURE).useOverlay().bufferSize(16384).sortOnUpload());

    @SubscribeEvent
    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        for (RenderPipeline pipeline : new RenderPipeline[]{
                BEAM_PIPELINE, LINES_PIPELINE, FILL_PIPELINE, FLAT_PIPELINE, GLOW_PIPELINE, VAPOR_PIPELINE,
                BLADE_PIPELINE, HOLE_PIPELINE, EMISSIVE_GLOW_PIPELINE, EMISSIVE_VAPOR_PIPELINE}) {
            event.registerPipeline(pipeline);
        }
    }

    public static boolean isBladeGlow(RenderType type) {
        return BLADE_GLOWS.contains(type);
    }

    public static VertexConsumer suitFoil(MultiBufferSource buffers, RenderType base, boolean foil) {
        return foil ? VertexMultiConsumer.create(buffers.getBuffer(SUIT_ARMOR_GLINT), buffers.getBuffer(base))
            : buffers.getBuffer(base);
    }

    private static Matrix4f suitGlintTexturing() {
        long time = (long) (Util.getMillis() * Minecraft.getInstance().options.glintSpeed().get() * 8.0);
        float u = (float) (time % 110000L) / 110000.0F;
        float v = (float) (time % 30000L) / 30000.0F;
        return new Matrix4f().translation(-u, v, 0F).rotateZ(0.17453292F).scale(0.32F, 0.64F, 1F);
    }

    private static RenderPipeline.Builder colored(String path) {
        return RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(id("pipeline/" + path)).withCull(false);
    }

    private static RenderPipeline lightning(String path) {
        return RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(id("pipeline/" + path))
            .withVertexShader("core/rendertype_lightning")
            .withFragmentShader("core/rendertype_lightning")
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(TEST_DEPTH_ONLY)
            .withCull(false)
            .build();
    }

    private static RenderPipeline.Builder emissive(String path, VertexFormat.Mode mode, BlendFunction blend) {
        return RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
            .withLocation(id("pipeline/" + path))
            .withVertexFormat(DefaultVertexFormat.ENTITY, mode)
            .withColorTargetState(new ColorTargetState(blend))
            .withDepthStencilState(TEST_DEPTH_ONLY)
            .withCull(false);
    }

    private static RenderType type(String name, RenderSetup.RenderSetupBuilder setup) {
        return RenderType.create("siteration_" + name, setup.createRenderSetup());
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path);
    }
}
