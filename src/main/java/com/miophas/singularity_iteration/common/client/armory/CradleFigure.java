// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.Bay;
import com.miophas.singularity_iteration.common.armory.BayBlock;
import com.miophas.singularity_iteration.common.armory.CradleBlock;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.view.Dock;
import com.miophas.singularity_iteration.common.bastion.view.Drum;
import com.miophas.singularity_iteration.common.client.bastion.BerthView;
import com.miophas.singularity_iteration.common.client.bastion.LiveModule;
import com.miophas.singularity_iteration.common.client.bastion.RoomLight;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.ArmorStandModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * 0.1.11.470 (BASTION): the suit that hangs in a bay ({@link Bay}): as large as it is worn, upright, nobody in it, in the light of the room. It is exactly where its parts are when
 * {@link com.miophas.singularity_iteration.common.client.advent.FittingRenderer} takes over, so nothing jumps when it is let go or comes back. In a magazine it is one of six on a
 * drum, and the drum turns here too.
 */
final class CradleFigure {
    private static final Map<ArmorShowcaseBlockEntity, ArmorStand[]> STANDS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    private static final Rotations STRAIGHT = new Rotations(0, 0, 0);

    private final Hanger hanger;

    CradleFigure(EntityRendererProvider.Context context) { hanger = new Hanger(context); }

    void draw(ArmorShowcaseBlockEntity store, Bay bay, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (!(store.getLevel() instanceof ClientLevel level)) return;
        boolean suits = ArmoryRenderer.suitsShown(store.getBlockPos());
        boolean cube = store.getBlockState().getBlock() instanceof BayBlock;
        if (store.isDock() && !cube) dock(store, level, bay, partial, pose, buffers);
        if (cube) {      // 0.1.11.488: what holds it are units
            boolean there = false, comes = false;
            for (ArmoryPiece p : ArmoryPiece.COLUMNS) {
                boolean way = coming(level, bay, p);
                comes |= way;
                there |= !way && !store.display().get(p.column()).isEmpty();
            }
            BerthView.step(store, level, bay, there, comes);
        }
        if (!store.isDrum()) {
            if (suits) hang(store, level, 0, p -> coming(level, bay, p) ? ItemStack.EMPTY : store.display().get(p.column()), bay.feet(), bay.yaw(), partial, pose, buffers);
            return;
        }
        float at = store.drumAt(level.getGameTime(), partial);
        Vec3 axis = bay.feet().subtract(bay.x() * Kit.DRUM, Kit.HANGS, bay.z() * Kit.DRUM);
        drum(store, level, axis, bay, at, pose, buffers);
        if (!suits) return;
        mio_icif_armory armory = store.link() != null && store.link().dimension().equals(level.dimension()) && level.getBlockEntity(store.link().pos()) instanceof mio_icif_armory a ? a : null;
        boolean turns = store.drumTurns(level.getGameTime());
        for (int i = 0; i < Kit.PLACES; i++) {
            int set = i;
            float yaw = bay.yaw() - Drum.yaw(i, at);
            double a = Math.toRadians(-yaw);
            Vec3 feet = axis.add(Math.sin(a) * Kit.DRUM, Kit.HANGS, Math.cos(a) * Kit.DRUM);
            if (i == store.linkedSuit()) hang(store, level, i, p -> !turns && coming(level, bay, p) ? ItemStack.EMPTY : store.display().get(p.column()), feet, yaw, partial, pose, buffers);
            // a suit is in one place: one that hangs in the hangar, in another bay, or is out as a Wingman is not here
            else if (armory != null && armory.podOf(i) == null && !armory.onRack(i) && (armory.shownDeployed() >> i & 1) == 0 && FxBudget.allowStand(store.getBlockPos().hashCode() * 31 + i, feet))
                hang(store, level, i, p -> armory.shownPiece(set, p.column()), feet, yaw, partial, pose, buffers);
        }
    }

    private static final String[] JAWS = {"move_r", "move_l"};

    /** 0.1.11.483: what holds a Wingman in his dock. */
    private static void dock(ArmorShowcaseBlockEntity store, ClientLevel level, Bay bay, float partial, PoseStack pose, MultiBufferSource buffers) {
        LiveModule live = LiveModule.of(((CradleBlock) store.getBlockState().getBlock()).kind());
        Vec3 foot = bay.feet().subtract(0, Kit.HANGS, 0), front = bay.mouth();
        VertexConsumer vc = live.begin(RoomLight.in(level, front, 1, buffers));
        int game = LevelRenderer.getLightColor(level, BlockPos.containing(front));
        Dock at = store.dock(level.getGameTime(), partial);
        pose.pushPose();
        pose.translate(foot.x - store.getBlockPos().getX(), foot.y - store.getBlockPos().getY(), foot.z - store.getBlockPos().getZ());
        Matrix4f turn = new Matrix4f().rotateY((float) Math.toRadians(-bay.yaw()));
        live.draw("move_y", pose.last(), turn, 0, 0, -(1 - at.yoke()) * Dock.REACHES, vc, game);
        for (int s = 0; s < 2; s++) live.draw(JAWS[s], pose.last(), turn, (s * 2 - 1) * at.jaws() * Dock.PARTS, 0, 0, vc, game);
        pose.popPose();
    }

    /** The drum itself and its six places. */
    private static void drum(ArmorShowcaseBlockEntity store, ClientLevel level, Vec3 axis, Bay bay, float at, PoseStack pose, MultiBufferSource buffers) {
        LiveModule live = LiveModule.of(((CradleBlock) store.getBlockState().getBlock()).kind());
        Vec3 front = axis.add(bay.x() * 2.6, 0, bay.z() * 2.6);
        VertexConsumer vc = live.begin(RoomLight.in(level, front, 1, buffers));
        int game = LevelRenderer.getLightColor(level, BlockPos.containing(front.x, front.y + 1.5, front.z));
        pose.pushPose();
        pose.translate(axis.x - store.getBlockPos().getX(), axis.y - store.getBlockPos().getY(), axis.z - store.getBlockPos().getZ());
        for (int i = -1; i < Kit.PLACES; i++)
            live.draw(i < 0 ? "move_d" : "move_s", pose.last(), new Matrix4f().rotateY((float) Math.toRadians(-bay.yaw() + Drum.yaw(Math.max(0, i), at))), 0, 0, 0, vc, game);
        pose.popPose();
    }

    private void hang(ArmorShowcaseBlockEntity store, ClientLevel level, int place, Function<ArmoryPiece, ItemStack> wears, Vec3 feet, float yaw, float partial, PoseStack pose, MultiBufferSource buffers) {
        ArmorStand[] all = STANDS.computeIfAbsent(store, s -> new ArmorStand[Kit.PLACES]);
        ArmorStand stand = all[place] == null ? all[place] = stand(level) : all[place];
        boolean any = false;
        for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
            ItemStack want = wears.apply(piece);
            any |= !want.isEmpty();
            if (!ItemStack.matches(want, stand.getItemBySlot(piece.slot))) stand.setItemSlot(piece.slot, want.copy());
        }
        if (!any) return;
        stand.setPos(feet);
        stand.setYRot(yaw);
        stand.yRotO = stand.yBodyRot = stand.yBodyRotO = stand.yHeadRot = stand.yHeadRotO = yaw;
        stand.tickCount = (int) (level.getGameTime() & 0x3FFFFFFF);      // what glows on it breathes
        pose.pushPose();
        pose.translate(feet.x - store.getBlockPos().getX(), feet.y - store.getBlockPos().getY(), feet.z - store.getBlockPos().getZ());
        pose.scale(Body.SCALE, Body.SCALE, Body.SCALE);
        hanger.render(stand, yaw, partial, pose, RoomLight.in(level, feet, 1, buffers), LevelRenderer.getLightColor(level, store.getBlockPos().above()));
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
