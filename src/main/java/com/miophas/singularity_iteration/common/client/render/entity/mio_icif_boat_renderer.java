package com.miophas.singularity_iteration.common.client.render.entity;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.boat.BoatModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

public class mio_icif_boat_renderer extends AbstractBoatRenderer {
    public static final ModelLayerLocation CARBON_BOAT_LAYER = layer("carbon");
    public static final ModelLayerLocation RUBBER_BOAT_LAYER = layer("rubber");
    public static final ModelLayerLocation ELECTRIC_BOAT_LAYER = layer("electric");

    private final EntityModel<BoatRenderState> boat;
    private final Model.Simple waterPatch;

    public mio_icif_boat_renderer(EntityRendererProvider.Context context, ModelLayerLocation layer) {
        super(context, layer.model().withPath(path -> "textures/boats/entity_boat_" + path.substring("boat/".length()) + ".png"));
        boat = new BoatModel(context.bakeLayer(layer));
        waterPatch = new Model.Simple(context.bakeLayer(ModelLayers.BOAT_WATER_PATCH), texture -> RenderTypes.waterMask());
    }

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "boat/" + name), "main");
    }

    @Override
    protected EntityModel<BoatRenderState> model() {
        return boat;
    }

    @Override
    protected void submitTypeAdditions(BoatRenderState state, PoseStack pose, SubmitNodeCollector collector, int light) {
        if (!state.isUnderWater) {
            collector.submitModel(waterPatch, Unit.INSTANCE, pose, texture, light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        }
    }
}
