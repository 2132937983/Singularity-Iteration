// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.item;

import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import com.miophas.singularity_iteration.common.client.suit.FirstPersonArm;

/**
 * Two-handed gun handling for every heavy gun (mining laser, rifles, plasma guns, tachyon
 * disruptor, rocket launcher).
 * <p>Third person: a low-ready carry (both hands on the gun, muzzle forward-down) that snaps up to a
 * shouldered aim along the line of sight when firing, stays raised briefly, then eases back down.
 * Each shot kicks the arms up. First person: a steady gun hold with a short backward/upward recoil
 * instead of the melee swing.
 */
public final class LaserGunPose implements IClientItemExtensions {
    /** Enum extension parameters for {@code HumanoidModel.ArmPose.MIO_ICIF_LASER_AIM} (see enumextensions.json). */
    public static final EnumProxy<HumanoidModel.ArmPose> ARM_POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
        true, (IArmPoseTransformer) LaserGunPose::transform);

    private static final int HOLD_AIM = 30, LOWER = 10;
    private static final EntityState<Long> LAST_SHOT = EntityState.perLife();

    public static final LaserGunPose INSTANCE = new LaserGunPose();

    private LaserGunPose() {}

    private static float partial() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
    }

    /** 0.1.11.325 (G-01): ticks the arm kick of another shooter's shot takes to settle. */
    public static final int KICK_TICKS = 5;

    /**
     * 1 right after a shot, falling to 0. The own player reads its cooldown (set on its own client at the click). 0.1.11.325
     * (gun audit G-01): the others read the time of their last shot effect ({@link #fired}); cooldowns reach only their own
     * player, so other players fired from the low carry without a kick.
     */
    static float recoil(LivingEntity entity, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (entity == Minecraft.getInstance().player) {
            float c = ((Player) entity).getCooldowns().getCooldownPercent(stack.getItem(), partial());
            if (c > 0) LAST_SHOT.put(entity, entity.level().getGameTime());
            return c * c;
        }
        Long last = LAST_SHOT.get(entity);
        if (last == null) return 0;
        return kick(entity.level().getGameTime() - last + partial());
    }

    /** The arm kick of another shooter {@code since} ticks after its shot: 1 falling to 0 over {@link #KICK_TICKS}. */
    public static float kick(float since) {
        if (!(since >= 0) || since >= KICK_TICKS) return 0;
        float k = 1 - since / KICK_TICKS;
        return k * k;
    }

    /** 0.1.11.325 (G-01): a shot effect of {@code entity} arrived (its own or another's): it shoulders and kicks. */
    public static void fired(LivingEntity entity) {
        LAST_SHOT.put(entity, entity.level().getGameTime());
        SHOTS.put(entity, shots(entity) + 1);
    }

    private static final EntityState<Integer> SHOTS = EntityState.perLife();

    /** 0.1.11.464: shots of {@code entity} that arrived since it is here. */
    public static int shots(LivingEntity entity) {
        Integer n = SHOTS.get(entity);
        return n == null ? 0 : n;
    }

    /** Ticks since the last one. */
    public static float sinceShot(LivingEntity entity, float partial) {
        Long last = LAST_SHOT.get(entity);
        return last == null ? 1000 : entity.level().getGameTime() - last + partial;
    }

    /** 0.1.11.327: first-person recoil per tier (light, medium, heavy): how far back, how many degrees up, rise and settle in s. */
    static final float[] BACK = {0.05F, 0.08F, 0.16F}, TIP = {3F, 5F, 10F}, RISE = {0.025F, 0.025F, 0.05F}, SETTLE = {0.05F, 0.08F, 0.22F};
    private static long ownShotNanos = -1_000_000_000_000L;
    private static int ownTier;

    /** 0.1.11.327: the own player fired a shot of {@code tier} ({@code GunImpact.LIGHT}..{@code HEAVY}). */
    public static void ownShot(int tier) {
        ownShotNanos = System.nanoTime();
        ownTier = Math.max(0, Math.min(2, tier));
    }

    /** 1 = shouldered aim, 0 = low ready. */
    public static float aim(LivingEntity entity) {
        Long last = LAST_SHOT.get(entity);
        if (entity.isUsingItem()) return 1;
        if (last == null) return 0;
        float since = entity.level().getGameTime() - last + partial();
        if (since <= HOLD_AIM) return 1;
        float t = Mth.clamp((since - HOLD_AIM) / LOWER, 0, 1);
        return 1 - t * t * (3 - 2 * t);
    }

    private static void transform(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        // 0.1.8.3: the first-person arm (empty main hand, gun in the other hand) keeps the plain
        // hand pose; the carry/aim pose is for the third-person body and twisted that arm.
        if (FirstPersonArm.active()) return;
        boolean right = arm == HumanoidArm.RIGHT;
        ItemStack stack = right == (entity.getMainArm() == HumanoidArm.RIGHT) ? entity.getMainHandItem() : entity.getOffhandItem();
        float kick = recoil(entity, stack);
        float aim = aim(entity);
        ModelPart main = right ? model.rightArm : model.leftArm;
        ModelPart off = right ? model.leftArm : model.rightArm;
        // shouldered aim (crossbow-style, both arms along the line of sight)
        AnimationUtils.animateCrossbowHold(model.rightArm, model.leftArm, model.head, right);
        float aimMainX = main.xRot, aimOffX = off.xRot, aimMainY = main.yRot, aimOffY = off.yRot;
        // low ready: muzzle forward and down, support hand under the body
        float lowMainX = -0.95F + model.head.xRot * 0.25F, lowOffX = -1.05F + model.head.xRot * 0.25F;
        float lowMainY = (right ? -0.12F : 0.12F), lowOffY = (right ? 0.55F : -0.55F);
        main.xRot = Mth.lerp(aim, lowMainX, aimMainX) - kick * 0.42F;
        off.xRot = Mth.lerp(aim, lowOffX, aimOffX) - kick * 0.30F;
        main.yRot = Mth.lerp(aim, lowMainY, aimMainY);
        off.yRot = Mth.lerp(aim, lowOffY, aimOffY);
        main.zRot = 0;
        off.zRot = 0;
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return ARM_POSE.getValue();
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equipProcess, float swingProcess) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * 0.50F, -0.50F + equipProcess * -0.6F, -0.70F);
        // recoil: the gun jumps back toward the shoulder and the muzzle climbs, then settles. 0.1.11.327 (the user's choice
        // "restrained at the hand"): by the time of the shot and its tier, so a heavy gun kicks further, tips more and settles
        // slowly while the view barely moves; it read the cooldown, which kicked once per press (none for the second bolt)
        float t = (System.nanoTime() - ownShotNanos) / 1.0E9F;
        float rise = RISE[ownTier];
        float kick = t < 0 || t > 1.5F ? 0 : t < rise ? t / rise : (float) Math.exp(-(t - rise) / SETTLE[ownTier]);
        pose.translate(side * 0.01F * kick, 0.03F * kick, BACK[ownTier] * kick);
        pose.mulPose(Axis.XP.rotationDegrees(TIP[ownTier] * kick));
        pose.mulPose(Axis.ZP.rotationDegrees(side * -1.5F * kick));
        return true;
    }
}
