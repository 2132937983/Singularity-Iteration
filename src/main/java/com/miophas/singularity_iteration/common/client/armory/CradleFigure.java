// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.Bay;
import com.miophas.singularity_iteration.common.client.bastion.RoomLight;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmorStandModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Rotations;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 0.1.11.470 (BASTION): the suit that hangs in a bay ({@link Bay}): as large as it is worn, upright, nobody in it, in the light of the room. It is exactly where its parts are when
 * {@link com.miophas.singularity_iteration.common.client.advent.FittingRenderer} takes over, so nothing jumps when it is let go or comes back.
 */
final class CradleFigure {
    private static final Map<ArmorShowcaseBlockEntity, ArmorStand> STANDS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    private static final Rotations STRAIGHT = new Rotations(0, 0, 0);

    private final Hanger hanger;

    CradleFigure(EntityRendererProvider.Context context) { hanger = new Hanger(context); }

    void draw(ArmorShowcaseBlockEntity store, Bay bay, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (!(store.getLevel() instanceof ClientLevel level) || !ArmoryRenderer.suitsShown(store.getBlockPos())) return;
        ArmorStand stand = STANDS.computeIfAbsent(store, s -> stand(level));
        boolean any = false;
        for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
            ItemStack want = coming(level, bay, piece) ? ItemStack.EMPTY : store.display().get(piece.column());
            any |= !want.isEmpty();
            if (!ItemStack.matches(want, stand.getItemBySlot(piece.slot))) stand.setItemSlot(piece.slot, want.copy());
        }
        if (!any) return;
        Vec3 feet = bay.feet();
        stand.setPos(feet);
        stand.setYRot(bay.yaw());
        stand.yRotO = stand.yBodyRot = stand.yBodyRotO = stand.yHeadRot = stand.yHeadRotO = bay.yaw();
        stand.tickCount = (int) (level.getGameTime() & 0x3FFFFFFF);      // what glows on it breathes
        pose.pushPose();
        pose.translate(feet.x - store.getBlockPos().getX(), feet.y - store.getBlockPos().getY(), feet.z - store.getBlockPos().getZ());
        pose.scale(Body.SCALE, Body.SCALE, Body.SCALE);
        hanger.render(stand, bay.yaw(), partial, pose, RoomLight.in(level, feet, 1, buffers), LevelRenderer.getLightColor(level, store.getBlockPos().above()));
        pose.popPose();
    }

    /** It is on its way back into the bay: its parts are drawn, and not yet what hangs here. */
    private static boolean coming(ClientLevel level, Bay bay, ArmoryPiece piece) {
        for (ArmoryPieceEntity e : ArmoryRenderer.pieces(level))
            if (e.bay() != null && e.isReturn() && e.piece() == piece && !e.isRemoved() && e.age(0) < e.duration() && e.bay().feet().distanceToSqr(bay.feet()) < .01) return true;
        return false;
    }

    private static ArmorStand stand(ClientLevel level) {
        ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, level);
        stand.setNoBasePlate(true);
        stand.setShowArms(true);
        stand.setInvisible(true);      // only what it wears is seen
        stand.setHeadPose(STRAIGHT);
        stand.setBodyPose(STRAIGHT);
        stand.setLeftArmPose(STRAIGHT);
        stand.setRightArmPose(STRAIGHT);
        stand.setLeftLegPose(STRAIGHT);
        stand.setRightLegPose(STRAIGHT);
        return stand;
    }

    /** An armour stand has its head and legs a pixel elsewhere than a player: here it has the joints of who will wear it. */
    private static final class Hanger extends ArmorShowcaseRenderer.MannequinRenderer {
        Hanger(EntityRendererProvider.Context context) {
            super(context);
            model = new ArmorStandModel(context.bakeLayer(ModelLayers.ARMOR_STAND)) {
                @Override
                public void setupAnim(ArmorStand stand, float swing, float much, float age, float yaw, float pitch) {
                    super.setupAnim(stand, swing, much, age, yaw, pitch);
                    head.y = hat.y = 0;
                    leftLeg.y = rightLeg.y = 12;
                }
            };
        }
    }
}
