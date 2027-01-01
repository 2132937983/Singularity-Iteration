// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Shells;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.SuitFxRules;
import com.miophas.singularity_iteration.common.client.suit.SuitShell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * One piece of the three suits as the model of an armour, for whoever asks the game for that: the field and the repair light that run over the surface, the pieces that fly in, a mod that
 * draws armour in its own way. 0.1.11.469: its faces come from {@link Shells}; on a body it is not this that is drawn, but the suit itself ({@code client.armament.Worn}).
 *
 * <p>The model keeps the usual humanoid parts, so the armor layer can pose it and switch parts on and off as for vanilla armor; each part then draws its faces instead of cubes.
 */
public final class BakedArmorModel extends HumanoidModel<LivingEntity> {
    private static final Map<BakedArmorModel, LivingEntity> WEARERS = ClientState.perLevel(new IdentityHashMap<>());
    /** 0.1.11.463: the part of the assembly a face belongs to. */
    private static final Map<float[], Integer> PARTS = ClientState.perReload(new WeakHashMap<>());

    /** As in {@code SuitGlowLayer#modelOf}: quantum_chestplate. */
    private final String name;
    private final EquipmentSlot slot;

    public BakedArmorModel(String name) {
        super(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0F), 64, 32).bakeRoot());
        this.name = name;
        slot = name.endsWith("_helmet") ? EquipmentSlot.HEAD : name.endsWith("_chestplate") ? EquipmentSlot.CHEST : name.endsWith("_leggings") ? EquipmentSlot.LEGS : EquipmentSlot.FEET;
    }

    /** 0.1.10.32 (S-8): the entity the next {@link #renderToBuffer} draws for; null for item icons and other renders. */
    public BakedArmorModel wearer(@Nullable LivingEntity entity) {
        if (entity == null) WEARERS.remove(this);
        else WEARERS.put(this, entity);
        return this;
    }

    /** The suit that it belongs to, in the one shell or the other; null: its file cannot be read. */
    @Nullable
    public Arms.Suit suit(boolean eclipse) { return Arms.suit(name, eclipse); }

    /** The same for a piece that nobody wears: a chestplate carries the frame that decides; the others follow that of {@code target}. */
    @Nullable
    public Arms.Suit suit(ItemStack stack, @Nullable LivingEntity target) { return suit(slot == EquipmentSlot.CHEST ? SuitShell.apexChest(stack) : SuitShell.apex(target)); }

    /** As it is on {@code entity} in this picture: by the names of the humanoid parts ("head", "right_arm", ...), faces of float[23]: 4 x (x y z u v) + normal. */
    public Map<String, float[][]> wornGeometry(LivingEntity entity, float partial) {
        Arms.Suit suit = suit(Fittings.eclipse(entity, slot, SuitShell.apex(entity)));
        if (suit == null) return Map.of();
        var now = Fittings.closing(entity, slot, partial) ? null : Shells.live(suit, slot, entity);
        return now != null ? now : Fittings.worn(entity, slot, Shells.rest(suit, slot), partial);      // 0.1.11.463: what is still on its way is not worn yet
    }

    /** As it was built. */
    public Map<String, float[][]> stowedGeometry(ItemStack stack, @Nullable LivingEntity target) { return rest(suit(stack, target)); }

    /** 0.1.11.463: the same in a shell that the caller knows. */
    public Map<String, float[][]> stowedGeometry(boolean eclipse) { return rest(suit(eclipse)); }

    private Map<String, float[][]> rest(@Nullable Arms.Suit suit) { return suit == null ? Map.of() : Shells.rest(suit, slot); }

    /** 0.1.11.463: what this piece is built from, in the one shell or the other. */
    @Nullable
    public Assembly assembly(boolean eclipse) {
        Arms.Suit suit = suit(eclipse);
        return suit == null ? null : Shells.assembly(suit.file, slot);
    }

    // ---------------------------------------------------------------- which part a face belongs to
    /** The number of the part a face belongs to, -1: none. */
    public static int part(float[] face) { return PARTS.getOrDefault(face, -1); }

    /** Gives {@code face} to the part that {@code of} belongs to. */
    public static void join(float[] face, float[] of) {
        Integer part = PARTS.get(of);
        if (part != null) PARTS.put(face, part);
    }

    /** Every face of {@code meshes} is told which part of {@code a} it belongs to. */
    public static void own(Assembly a, Map<String, float[][]> meshes) {
        for (Assembly.Part p : a.parts) {
            float[][] quads = meshes.get(p.mesh);
            for (int i = 0; quads != null && i < quads.length; i++) if (p.has(i)) PARTS.put(quads[i], p.index);
        }
    }

    public static float[] copyFace(float[] q) {
        float[] copy = q.clone();
        join(copy, q);
        return copy;
    }

    // ---------------------------------------------------------------- drawing
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        LivingEntity wearer = WEARERS.get(this);
        Map<String, float[][]> geo = wearer == null ? stowedGeometry(false) : wornGeometry(wearer, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        draw(pose, vc, head, geo.get("head"), light, overlay, color, 0);
        draw(pose, vc, body, geo.get("body"), light, overlay, color, 0);
        draw(pose, vc, rightArm, geo.get("right_arm"), light, overlay, color, 0);
        draw(pose, vc, leftArm, geo.get("left_arm"), light, overlay, color, 0);
        draw(pose, vc, rightLeg, geo.get("right_leg"), light, overlay, color, 0);
        draw(pose, vc, leftLeg, geo.get("left_leg"), light, overlay, color, 0);
    }

    /** Project the field in standing-model space so that the hand and arm keep one scale across UV islands. */
    public static void drawPattern(PoseStack pose, VertexConsumer vc, ModelPart part, float[][] quads, int color, boolean nano) {
        draw(pose, vc, part, quads, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color, nano ? SuitFxRules.CELL_UV : SuitFxRules.WAVE_UV);
    }

    private static void draw(PoseStack pose, VertexConsumer vc, ModelPart part, float @Nullable [][] quads, int light, int overlay, int color, float pattern) {
        if (quads == null || quads.length == 0 || !part.visible || part.skipDraw) return;
        pose.pushPose();
        part.translateAndRotate(pose);
        PoseStack.Pose last = pose.last();
        var pivot = part.getInitialPose();
        // PlayerModel declares slim shoulders at y=2.5. HumanoidModel.setupAnim and the field use y=2 on both skins.
        float standingY = Math.abs(pivot.x) == 5 && pivot.y == 2.5F ? 2 : pivot.y;
        for (float[] q : quads) {
            int plane = pattern == 0 ? -1 : SuitFxRules.plane(q[20], q[21], q[22]);
            for (int i = 0; i < 4; i++) {
                int k = i * 5;
                float u = q[k + 3], v = q[k + 4];
                if (plane != -1) {
                    u = (plane == 0 ? q[k + 2] + pivot.z : q[k] + pivot.x) * pattern;
                    v = (plane == 1 ? q[k + 2] + pivot.z : 24 - q[k + 1] - standingY) * pattern;
                }
                vc.addVertex(last, q[k] / 16F, q[k + 1] / 16F, q[k + 2] / 16F)
                    .setColor(color)
                    .setUv(u, v)
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(last, q[20], q[21], q[22]);
            }
        }
        pose.popPose();
    }
}
