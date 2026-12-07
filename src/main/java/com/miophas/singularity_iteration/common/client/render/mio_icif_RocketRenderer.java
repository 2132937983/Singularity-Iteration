package com.miophas.singularity_iteration.common.client.render;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_entity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

@SuppressWarnings("null")
public class mio_icif_RocketRenderer extends MeshEntityRenderer<mio_icif_rocket_entity> {

    public static final Identifier ROCKET_TEXTURE = Identifier.fromNamespaceAndPath(
        "siteration", "textures/entity/rocket.png"
    );

    public mio_icif_RocketRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(mio_icif_rocket_entity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();

        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, entity.yRotO, entity.getYRot()) - 90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, entity.xRotO, entity.getXRot())));
        poseStack.scale(0.1F, 0.1F, 0.1F);
        poseStack.translate(-4.0D, 0.0D, 0.0D);

        VertexConsumer vertexConsumer = buffer.getBuffer(RenderTypes.entityCutout(this.getTextureLocation(entity)));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix4f = pose.pose();

        vertex(matrix4f, vertexConsumer, -7, -2, -2, 0.0F, 0.15625F, -1, 0, 0, packedLight);
        vertex(matrix4f, vertexConsumer, -7, -2, 2, 0.15625F, 0.15625F, -1, 0, 0, packedLight);
        vertex(matrix4f, vertexConsumer, -7, 2, 2, 0.15625F, 0.3125F, -1, 0, 0, packedLight);
        vertex(matrix4f, vertexConsumer, -7, 2, -2, 0.0F, 0.3125F, -1, 0, 0, packedLight);
        vertex(matrix4f, vertexConsumer, -7, 2, -2, 0.0F, 0.15625F, 1, 0, 0, packedLight);
        vertex(matrix4f, vertexConsumer, -7, 2, 2, 0.15625F, 0.15625F, 1, 0, 0, packedLight);
        vertex(matrix4f, vertexConsumer, -7, -2, 2, 0.15625F, 0.3125F, 1, 0, 0, packedLight);
        vertex(matrix4f, vertexConsumer, -7, -2, -2, 0.0F, 0.3125F, 1, 0, 0, packedLight);

        for (int u = 0; u < 4; u++) {
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            PoseStack.Pose currentPose = poseStack.last();
            Matrix4f currentMatrix = currentPose.pose();
            vertex(currentMatrix, vertexConsumer, -8, -2, 0, 0.0F, 0.0F, 0, 0, 1, packedLight);
            vertex(currentMatrix, vertexConsumer, 8, -2, 0, 0.5F, 0.0F, 0, 0, 1, packedLight);
            vertex(currentMatrix, vertexConsumer, 8, 2, 0, 0.5F, 0.15625F, 0, 0, 1, packedLight);
            vertex(currentMatrix, vertexConsumer, -8, 2, 0, 0.0F, 0.15625F, 0, 0, 1, packedLight);
        }

        poseStack.popPose();

    }

    private void vertex(Matrix4f positionMatrix, VertexConsumer vertexConsumer,
                        int x, int y, int z, float u, float v, int normalX, int normalY, int normalZ, int light) {
        vertexConsumer.addVertex(positionMatrix, x, y, z)
            .setColor(255, 255, 255, 255)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(normalX, normalY, normalZ);
    }

    @Override
    public Identifier getTextureLocation(mio_icif_rocket_entity entity) {
        return ROCKET_TEXTURE;
    }
}