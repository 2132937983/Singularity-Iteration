// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.client.armament.Worn;
import com.miophas.singularity_iteration.common.client.armament.Shells;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.suit.nano.PhaseArm;
import com.miophas.singularity_iteration.common.suit.SuitPalette;

/**
 * First-person arm of the Blockbench chestplates (nano, quantum, advanced quantum, heavy quantum).
 *
 * <p>Vanilla does not draw armor on the arm the player sees in first person. This handler draws
 * the whole arm itself: the skin arm, the sleeve layer and then the baked arm geometry of the worn
 * chestplate (the gauntlet), plus the hand cover when {@link FcsClientConfig#handArmorFirstPerson()}
 * is on.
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

    /** Chestplate item id -> baked model name (for example "quantum_chestplate"). */
    private static final Map<ResourceLocation, String> BAKED_CHESTS = Map.of(
        id("armor/item_armor_nano_chestplate"), "nano_chestplate",
        id("armor/item_armor_quantum_chestplate"), "quantum_chestplate",
        id("armor/item_armor_advanced_quantum_chestplate"), "advanced_quantum_chestplate",
        id("armor/item_armor_heavy_quantum_chestplate"), "heavy_quantum_chestplate");
    private static final Map<String, BakedArmorModel> MODELS = ClientState.perReload(new HashMap<>());

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderArm(RenderArmEvent event) {
        if (event.isCanceled()) return;
        AbstractClientPlayer player = event.getPlayer();
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.isEmpty()) return;
        String name = BAKED_CHESTS.get(BuiltInRegistries.ITEM.getKey(chest.getItem()));
        Wear wear = name == null ? Worn.wear(player, EquipmentSlot.CHEST) : null;
        if (name == null && (wear == null || !wear.closed)) return;
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        if (wear != null) { sleeve(event, player, renderer, wear, chest); return; }
        BakedArmorModel baked = MODELS.computeIfAbsent(name, n -> new BakedArmorModel(id("armor_models/" + n + ".json")));
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        var geometry = baked.wornGeometry(player, partial);
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        var plates = geometry.get(right ? "right_arm" : "left_arm");
        if (plates == null || plates.length == 0) return;   // a partial pack must not eat the vanilla hand
        boolean hand = FcsClientConfig.handArmorFirstPerson();
        var glove = hand ? geometry.get(right ? "right_hand" : "left_hand") : null;

        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ModelPart arm = right ? model.rightArm : model.leftArm;
        ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;
        poseFirstPersonArm(model, player, right);

        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        ResourceLocation skin = player.getSkin().texture();
        // 0.1.11.334: phase-shifted, the arm flickers out like the body (only the pattern of its waves on those frames)
        boolean solid = PhaseArm.solid(player, partial);
        if (solid) {
            arm.render(pose, buffers.getBuffer(RenderType.entitySolid(skin)), light, OverlayTexture.NO_OVERLAY);
            if (sleeve.visible && Worn.suit(player, EquipmentSlot.CHEST) == null) sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(skin)), light, OverlayTexture.NO_OVERLAY);
        }

        Arms.Suit forged = Worn.suit(player, EquipmentSlot.CHEST);
        if (forged != null) {      // 0.1.12
            if (solid) Shells.drawArm(forged, arm, right, hand, player, chest, partial, pose.last(), buffers, light);
            PhaseArm.draw(pose, buffers, player, name, arm, Shells.arm(forged, right), null, partial);
            if (solid) SelfRepairClient.drawArm(pose, buffers, player, arm, right, false);
            event.setCanceled(true);
            return;
        }

        String base = "textures/models/armor/" + name;
        // Layer 0 (plates, or the original texture) and, with a palette, layer 1 (light strips).
        for (int layer = 0; layer < (solid ? 2 : 0); layer++) {
            int tint = SuitPalette.tint(chest, layer);
            if (tint == 0) continue;
            ResourceLocation texture = SuitPalette.texture(chest, base, layer == 1);
            var buffer = SiRenderTypes.suitFoil(buffers,
                RenderType.armorCutoutNoCull(texture), layer == 0 && chest.hasFoil());
            BakedArmorModel.draw(pose, buffer, arm, plates, light, OverlayTexture.NO_OVERLAY, tint);
            if (glove != null) BakedArmorModel.draw(pose, buffer, arm, glove, light, OverlayTexture.NO_OVERLAY, tint);
        }
        PhaseArm.draw(pose, buffers, player, name, arm, plates, glove, partial);
        if (solid) {
            SuitGlowLayer.drawArm(pose, buffers, player, arm, right, hand);
            QuantumWornMounts.drawArm(model, pose, buffers, light, player, partial, right);
            SelfRepairClient.drawArm(pose, buffers, player, arm, right, hand);
        }
        event.setCanceled(true);
    }

    /** 0.1.12: the sleeve of a coat or the bracer of plain armour; the arm in it stays that of the skin. */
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
