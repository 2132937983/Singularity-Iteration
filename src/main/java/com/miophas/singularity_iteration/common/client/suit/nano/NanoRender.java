// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Supplier;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Light on surfaces that are drawn outside the level or by vanilla render types (0.1.8.5): the hologram grid of the armory, and
 * the patterns of the suits on the arms in first person. In the level the field draws them ({@code client.field}).
 */
@SuppressWarnings("null")
public final class NanoRender extends RenderType {
    private NanoRender(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
                       Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    private static final ResourceLocation HOLOGRID_TEXTURE = texture("nano_hologrid");
    /** Hologram grid scroll (texture units), advanced each frame by {@link #setScroll}. */
    private static float scrollU, scrollV;

    /**
     * 0.1.10.30: the hologram grid, scrolling, for gear with 128 x 128 textures (the holo projector).
     */
    public static final RenderType HOLOGRID_FINE = pattern("mio_icif_nano_hologrid_fine", HOLOGRID_TEXTURE, false,
        () -> new Matrix4f().translation(scrollU, scrollV * 0.5F, 0.0F).scale(4.0F, 4.0F, 1.0F));

    /** 0.1.8.6: the cells of a nano suit. */
    public static final RenderType HEXMESH = pattern("mio_icif_nano_hexmesh", texture("nano_hexmesh"), false,
        () -> new Matrix4f().translation(scrollU * 0.25F, -scrollV * 0.15F, 0.0F));

    /** 0.1.11.444: the waves of a quantum suit (tools/gen_interference_111444.py). */
    public static final RenderType WAVES = pattern("mio_icif_quantum_waves", texture("interference"), true,
        () -> new Matrix4f().translation(scrollU * 0.2F, scrollV * 0.12F, 0.0F));

    /** The pattern of the technology of a baked armour model ("nano_chestplate"). */
    public static RenderType of(String model) { return model.startsWith("nano") ? HEXMESH : WAVES; }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/effect/" + name + ".png");
    }

    /** Additive, on entity models: the vanilla energy-swirl shader. */
    private static RenderType pattern(String name, ResourceLocation texture, boolean smooth, Supplier<Matrix4f> scroll) {
        return create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder()
            .setShaderState(RENDERTYPE_ENERGY_SWIRL_SHADER)
            .setTextureState(new TextureStateShard(texture, smooth, false))
            .setTexturingState(new TexturingStateShard(name + "_scroll", () -> RenderSystem.setTextureMatrix(scroll.get()), RenderSystem::resetTextureMatrix))
            .setTransparencyState(ADDITIVE_TRANSPARENCY)
            .setCullState(NO_CULL)
            .setLightmapState(LIGHTMAP)
            .setOverlayState(OVERLAY)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false));
    }

    static void setScroll(float u, float v) {
        scrollU = u;
        scrollV = v;
    }
}
