// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Draws the fitted armor mesh in item slots, hands and item displays. */
public class BakedArmorItemRenderer implements SpecialModelRenderer<SuitPalette> {
    private static final float[][] PIVOT = {
        {0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}};
    /** The icon always shows the hand cover (0.1.8.0): it is part of the piece. */
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_hand", "left_hand", "right_leg", "left_leg"};

    private final Identifier geometry;
    private final Identifier texture;
    private final BakedArmorModel model;
    /** Fit of the piece into the item cube: centre (model units) and scale; recomputed after a reload. */
    private Map<String, float[][]> fittedFor;
    private float cx, cy, cz, scale;

    public BakedArmorItemRenderer(Identifier geometry, Identifier texture) {
        this.geometry = geometry;
        this.texture = texture;
        this.model = new BakedArmorModel(geometry);
    }

    private void fit(Map<String, float[][]> geo) {
        if (geo == fittedFor) return;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (int p = 0; p < PARTS.length; p++) {
            float[][] quads = geo.get(PARTS[p]);
            if (quads == null) continue;
            for (float[] q : quads) {
                for (int i = 0; i < 4; i++) {
                    float x = q[i * 5] + PIVOT[p][0], y = q[i * 5 + 1] + PIVOT[p][1], z = q[i * 5 + 2] + PIVOT[p][2];
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                    minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
                }
            }
        }
        if (minX > maxX) { cx = cy = cz = 0; scale = 1F / 16F; fittedFor = geo; return; }
        cx = (minX + maxX) / 2; cy = (minY + maxY) / 2; cz = (minZ + maxZ) / 2;
        float extent = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
        scale = 0.92F / Math.max(1F, extent);
        fittedFor = geo;
    }

    @Override
    public @Nullable SuitPalette extractArgument(ItemStack stack) {
        return SuitPalette.of(stack);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        for (float x : new float[] {-0.46F, 0.46F}) {
            for (float y : new float[] {-0.46F, 0.46F}) {
                for (float z : new float[] {-0.46F, 0.46F}) {
                    output.accept(new Vector3f(x, y, z));
                }
            }
        }
    }

    @Override
    public void submit(@Nullable SuitPalette palette, PoseStack pose, SubmitNodeCollector collector, int light, int overlay,
            boolean hasFoil, int outlineColor) {
        Map<String, float[][]> geo = model.geometry();
        if (geo.isEmpty()) return;
        fit(geo);
        pose.pushPose();
        RenderGeometry buffers = new RenderGeometry();
        PoseStack pieces = new PoseStack();
        // model space is y down with the front at -z: turn it 180 deg about x so the front faces the viewer
        pieces.scale(scale, -scale, -scale);
        pieces.translate(-cx, -cy, -cz);
        // 0.1.8.0 suit palette: plates with the primary colour, then light strips with the accent colour.
        if (palette == null) {
            drawAll(pieces, SiRenderTypes.suitFoil(buffers, RenderTypes.armorCutoutNoCull(texture), hasFoil), geo, light, overlay, -1);
        } else {
            drawAll(pieces, SiRenderTypes.suitFoil(buffers, RenderTypes.armorCutoutNoCull(variant("_plating")), hasFoil),
                geo, light, overlay, 0xFF000000 | palette.primary());
            drawAll(pieces, buffers.getBuffer(RenderTypes.armorCutoutNoCull(variant("_accent"))), geo, light, overlay, 0xFF000000 | palette.accent());
        }
        buffers.submit(pose, collector);
        pose.popPose();
    }

    private Identifier variant(String suffix) {
        return texture.withPath(path -> path.replace(".png", suffix + ".png"));
    }

    private static void drawAll(PoseStack pose, VertexConsumer vc, Map<String, float[][]> geo, int light, int overlay, int color) {
        PoseStack.Pose last = pose.last();
        for (int p = 0; p < PARTS.length; p++) {
            float[][] quads = geo.get(PARTS[p]);
            if (quads == null) continue;
            float px = PIVOT[p][0], py = PIVOT[p][1], pz = PIVOT[p][2];
            for (float[] q : quads) {
                for (int i = 0; i < 4; i++) {
                    int k = i * 5;
                    vc.addVertex(last, q[k] + px, q[k + 1] + py, q[k + 2] + pz)
                        .setColor(color)
                        .setUv(q[k + 3], q[k + 4])
                        .setOverlay(overlay)
                        .setLight(light)
                        .setNormal(last, q[20], q[21], q[22]);
                }
            }
        }
    }

    public Identifier geometryId() { return geometry; }

    public record Unbaked(String piece) implements SpecialModelRenderer.Unbaked<SuitPalette> {
        public static final MapCodec<Unbaked> CODEC = Codec.STRING.fieldOf("piece").xmap(Unbaked::new, Unbaked::piece);

        @Override
        public SpecialModelRenderer<SuitPalette> bake(SpecialModelRenderer.BakingContext context) {
            Identifier geometry = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "armor_models/" + piece + ".json");
            Identifier texture = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/models/armor/" + piece + ".png");
            return new BakedArmorItemRenderer(geometry, texture);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }
    }
}
