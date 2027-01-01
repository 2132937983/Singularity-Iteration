// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.armament.Worn;
import com.miophas.singularity_iteration.common.client.armament.Shells;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import com.miophas.singularity_iteration.common.client.suit.nano.PhaseArm;

/**
 * First-person arm of the three suits, and the sleeve of a coat.
 *
 * <p>Vanilla does not draw armor on the arm the player sees in first person. This handler draws the whole arm itself: the skin arm, the sleeve layer and then the arm of the worn
 * chestplate, with the hand cover when {@link FcsClientConfig#handArmorFirstPerson()} is on.
 *
 * <p>0.1.8.3: the arm pose is set up here from a neutral state. Up to 0.1.8.2 the armor was
 * drawn before vanilla posed the shared player model, so it took the arm pose of whatever player
 * was rendered last (a bow, a crossbow, a gun pose, the Special Maneuver flight pose) while the
 * skin arm used the right pose: the gauntlet swung and twisted against the arm. Now both use one
 * pose: empty-hand arm poses, zero motion, {@code xRot = 0} (the pose of vanilla
 * {@code PlayerRenderer.renderHand}), with the flight and gun pose transforms skipped through
 * {@link FirstPersonArm}. The swing and the equip motion come from the pose stack that
 * {@code ItemInHandRenderer} has already set up, as for vanilla.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SuitHandRenderer {
    private SuitHandRenderer() { }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderArm(RenderArmEvent event) {
        if (event.isCanceled()) return;
        AbstractClientPlayer player = event.getPlayer();
        ItemStack chest = Worn.shown(player.getItemBySlot(EquipmentSlot.CHEST));
        if (chest.isEmpty()) return;
        Arms.Suit suit = Worn.suit(player, EquipmentSlot.CHEST);
        Wear wear = suit == null ? Worn.wear(player, EquipmentSlot.CHEST) : null;
        if (suit == null && (wear == null || !wear.closed)) return;
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        if (suit == null) { sleeve(event, player, renderer, wear, chest); return; }
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        if (Fittings.closing(player, EquipmentSlot.CHEST, partial)) {      // as long as nothing of this arm is home, it is the arm of the game
            var home = Fittings.worn(player, EquipmentSlot.CHEST, Shells.rest(suit, EquipmentSlot.CHEST), partial).get(right ? "right_arm" : "left_arm");
            if (home == null || home.length == 0) return;
        }
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ModelPart arm = right ? model.rightArm : model.leftArm;
        poseFirstPersonArm(model, player, right);

        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        // 0.1.11.334: phase-shifted, the arm flickers out like the body (only the pattern of its waves on those frames)
        boolean solid = PhaseArm.solid(player, partial);
        if (solid) {
            arm.render(pose, buffers.getBuffer(RenderType.entitySolid(player.getSkin().texture())), light, OverlayTexture.NO_OVERLAY);
            Shells.drawArm(suit, arm, right, FcsClientConfig.handArmorFirstPerson(), player, chest, partial, pose.last(), buffers, light);
        }
        PhaseArm.draw(pose, buffers, player, suit == Arms.Suit.NANO, arm, Shells.arm(suit, right), partial);
        if (solid) SelfRepairClient.drawArm(pose, buffers, player, suit, arm, right);
        event.setCanceled(true);
    }

    /** 0.1.11.469: the sleeve of a coat or the bracer of plain armour; the arm in it stays that of the skin. */
    private static void sleeve(RenderArmEvent event, AbstractClientPlayer player, PlayerRenderer renderer, Wear wear, ItemStack chest) {
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ModelPart arm = right ? model.rightArm : model.leftArm;
        poseFirstPersonArm(model, player, right);
        PoseStack pose = event.getPoseStack();
        arm.render(pose, event.getMultiBufferSource().getBuffer(RenderType.entitySolid(player.getSkin().texture())), event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        Shells.drawArm(wear, arm, right, chest, pose.last(), event.getMultiBufferSource(), event.getPackedLight());
        event.setCanceled(true);
    }

    /**
     * Neutral first-person pose of one arm on the shared player model: only that arm (and its
     * sleeve when the skin shows it) visible, empty-hand poses, zero motion, {@code xRot = 0}.
     */
    static void poseFirstPersonArm(PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer player, boolean right) {
        model.setAllVisible(false);
        ModelPart arm = right ? model.rightArm : model.leftArm;
        ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;
        // The previous user of this shared player model may have moved a pivot during a maneuver.
        arm.resetPose();
        arm.visible = true;
        sleeve.visible = player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
        model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        model.attackTime = 0.0F;
        model.crouching = false;
        model.swimAmount = 0.0F;
        FirstPersonArm.run(() -> model.setupAnim(player, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        arm.xRot = 0.0F;
        sleeve.copyFrom(arm);
    }
}
