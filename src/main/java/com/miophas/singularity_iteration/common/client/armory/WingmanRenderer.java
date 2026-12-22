// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanBearing;
import com.miophas.singularity_iteration.common.armory.WingmanMoves;
import com.miophas.singularity_iteration.common.armory.WingmanPoise;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.suit.CoreAttachmentLayer;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.client.suit.SuitRippleLayer;
import net.minecraft.world.entity.HumanoidArm;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Wingman renderer (0.1.8.0). The Wingman is an empty suit: the body is not drawn, only the
 * armor layer (with the custom armor models of other mods and of this mod, the palette and the
 * glint) and the held items. In flight the suit leans into its travel direction (up to
 * {@link #MAX_LEAN} degrees) and the arms trail along the body, like the suit flight pose.
 *
 * <p>0.1.10.11:
 * <ul>
 *   <li>The lean and the flight pose follow the smoothed flight factor of the entity, read with the
 *       partial tick (no more jumps at every tick: the shaking suit and hands).</li>
 *   <li>Landed (idle landing) the suit stands upright with its legs straight.</li>
 *   <li>With a SlashBlade: Resharped blade the arms hold a still ready pose (the blade is drawn by
 *       SlashBlade's own layer from its motion, not from the arm, so a swaying arm looked like a
 *       twitching hand), and every slash of the Wingman plays a cut on the arm: a diagonal cut for a
 *       combo, a flat sweep for the dash, an overhead two-handed cut for a Slash Art.</li>
 * </ul>
 *
 * <p>0.1.10.13: the arms of every held item follow {@link WingmanPose} (see {@link Model}).
 */
@OnlyIn(Dist.CLIENT)
public class WingmanRenderer extends HumanoidMobRenderer<WingmanEntity, WingmanRenderer.Model> {
    private static final ResourceLocation ENDOSKELETON = ResourceLocation.fromNamespaceAndPath(
        Singularity_Iteration.MOD_ID, "textures/entity/wingman_endoskeleton.png");

    public WingmanRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.PLAYER)), 0.3F);
        // Emissive hard-light core, visor band, spine conduit, and joint nodes over the dark mechanical endoskeleton
        addLayer(new WingmanCoreLayer(this));
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
            new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        // 0.1.9.0: frame core attachments of the worn helmet and chestplate
        addLayer(new CoreAttachmentLayer<>(this));
        // 0.1.10.30: the light of a worn nano or quantum suit
        addLayer(new SuitGlowLayer<>(this));
        addLayer(new SuitRippleLayer<>(this));     // 0.1.10.32 hit ripple
    }

    @Override
    public ResourceLocation getTextureLocation(WingmanEntity entity) { return ENDOSKELETON; }

    @Override
    protected void setupRotations(WingmanEntity entity, PoseStack pose, float bob, float bodyYaw, float partialTick, float scale) {
        super.setupRotations(entity, pose, bob, bodyYaw, partialTick, scale);
        // 0.1.11.323 (escort B2): the ready hover floats, and a correction slides it aside and back
        float hover = WingmanPose.hoverBob(entity.tickCount + partialTick + WingmanPose.phase(entity.getId()), 1 - entity.anim.landBlend(partialTick), entity.anim.flight(partialTick));
        float drop = hover * (1 + entity.anim.ready(partialTick) * (WingmanPoise.BOB / 0.035F - 1));
        if (drop != 0) pose.translate(0, drop * scale, 0);
        float slide = entity.anim.jolt(partialTick)[1];
        if (slide != 0) pose.translate(-slide * scale, 0, 0);   // the model's x points to its left
        // 0.1.11.428: a strike draws the body out or presses it together, and has the lean of the flight mostly to itself
        WingmanMoves.Move move = entity.anim.move(partialTick);
        if (move != null) {
            float high = move.height(entity.anim.sinceAction(partialTick)), wide = Mth.invSqrt(high);
            if (high != 1) pose.scale(wide, high, wide);
        }
        float strike = WingmanMotion.weight(entity, partialTick);
        // 0.1.11.61 (Q0, decision two A): on the ground a blade combo moves the whole body as it moves a player
        if (entity.onGround() && SlashBladeResharpedBridge.isBlade(entity.getMainHandItem())) {
            float[] b = SlashBladeMotion.bodyTransform(SlashBladeMotion.update(entity), partialTick);
            if (b != null) {
                pose.translate(b[0], b[1] + 0.7F, b[2]);
                pose.mulPose(Axis.ZP.rotation(b[5]));
                pose.mulPose(Axis.YP.rotation(b[4]));
                pose.mulPose(Axis.XP.rotation(b[3]));
                pose.translate(0, -0.7F, 0);
            }
        }
        // 0.1.11.434: the tilt and the roll of how it carries itself, about the waist in the air, about the soles on its feet
        float[] body = entity.anim.bearing(partialTick), lean = entity.anim.lean(partialTick);
        float at = 0.9F * scale * (1 - Mth.clamp(body[WingmanBearing.GROUND], 0, 1)), own = 1 - 0.7F * strike, drawn = 1 + body[WingmanBearing.STRETCH];
        pose.translate(0, at, 0);
        // negative x rotation tips the head forward, negative z rotation tips it to the right
        pose.mulPose(Axis.XP.rotationDegrees(-lean[0] * own));
        pose.mulPose(Axis.ZP.rotationDegrees(-lean[1] * own));
        if (Math.abs(drawn - 1) > 0.002F) pose.scale(Mth.invSqrt(drawn), drawn, Mth.invSqrt(drawn));
        pose.translate(0, -at, 0);
    }

    /**
     * 0.1.11.428: the matrix from the model of {@code w} (blocks, y down) to the world as seen from {@code cam}, as {@link #render}
     * makes it, for light drawn on the weapon after the Wingman itself; null when something else draws it.
     */
    @Nullable
    static Matrix4f frame(WingmanEntity w, float partialTick, Vec3 cam) {
        if (!((Object) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(w) instanceof WingmanRenderer r)) return null;
        PoseStack pose = new PoseStack();
        Vec3 at = w.getPosition(partialTick).add(r.getRenderOffset(w, partialTick)).subtract(cam);
        pose.translate(at.x, at.y, at.z);
        float scale = w.getScale();
        pose.scale(scale, scale, scale);
        r.setupRotations(w, pose, r.getBob(w, partialTick), Mth.rotLerp(partialTick, w.yBodyRotO, w.yBodyRot), partialTick, scale);
        pose.scale(-1, -1, 1);
        r.scale(w, pose, partialTick);
        pose.translate(0, -1.501F, 0);
        return pose.last().pose();
    }

    /**
     * The humanoid model as {@link WingmanMotion} poses it (0.1.11.434: its strikes by {@link WingmanMoves}, everything else by
     * {@link WingmanBearing}; nothing of the vanilla walk and swing).
     */
    public static final class Model extends HumanoidModel<WingmanEntity> {
        private boolean weaponLeft;

        public Model(ModelPart root) { super(root); }

        @Override
        public void setupAnim(WingmanEntity entity, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
            weaponLeft = entity.getMainArm() == HumanoidArm.LEFT;
            WingmanMotion.apply(entity, this, Mth.clamp(age - entity.tickCount, 0, 1), age, netHeadYaw, headPitch);
        }

        /** 0.1.11.428: the turn of the wrist (radians) and the length of the blade in a strike. */
        float wrist, blade = 1;

        @Override
        public void translateToHand(HumanoidArm side, PoseStack pose) {
            ModelPart arm = getArm(side);
            if (wrist == 0 && blade == 1 && arm.yScale == 1 || side == HumanoidArm.LEFT != weaponLeft) super.translateToHand(side, pose);
            else WingmanMotion.toHand(arm, weaponLeft, wrist, blade, pose);
        }

    }
}
