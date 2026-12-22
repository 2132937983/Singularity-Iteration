// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanMoves;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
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
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.client.suit.CoreAttachmentLayer;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.client.suit.SuitRippleLayer;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShieldItem;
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
    /** Forward lean at full speed, degrees. */
    static final float MAX_LEAN = WingmanPose.MAX_LEAN;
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
        // 0.1.11.44 (motion audit M-4): the tilt follows the flight direction (pitch forward or back, roll to the side)
        // 0.1.11.47 (M4): the hover float and the dip of a touchdown
        float air = 1 - entity.anim.landBlend(partialTick);
        // 0.1.11.225 (A0): the keyframe landing has its own dip
        float dip = WingmanKeyframes.active(entity, partialTick) ? 0 : 0.12F * WingmanPose.landingCrouch(entity.anim.sinceLanding(partialTick));
        // 0.1.11.323 (escort B2): the ready hover floats a little more, and a correction slides it aside and back
        float ready = entity.anim.ready(partialTick);
        float hover = WingmanPose.hoverBob(entity.tickCount + partialTick + WingmanPose.phase(entity.getId()), air, flightFactor(entity, partialTick));
        float drop = hover * (1 + ready * (WingmanPoise.BOB / 0.035F - 1)) - dip;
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
        if (entity.ground() && entity.onGround()) {   // 0.1.11.226 (G3): on foot no flight tilt
            // 0.1.11.324 (escort C2): the weight of a start and a stop: over the feet into a start, back out of a stop
            float lean = WingmanPoise.footPitch(entity.anim.footAccel()) * (1 - strike);
            if (Math.abs(lean) > 0.05F) pose.mulPose(Axis.XP.rotationDegrees(-lean));
            return;
        }
        float[] lean = entity.anim.lean(partialTick);
        // 0.1.11.58 (P6): a badly damaged suit flies unsteadily
        float[] shake = entity.anim.damageShake(partialTick);
        lean = new float[]{(lean[0] + shake[0]) * (1 - 0.7F * strike), (lean[1] + shake[1]) * (1 - 0.7F * strike)};
        if (Math.abs(lean[0]) + Math.abs(lean[1]) <= 0.01F) return;
        // pivot at the waist; negative x rotation tips the head forward, negative z rotation tips it to the right
        pose.translate(0, 0.9F * scale, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-lean[0]));
        pose.mulPose(Axis.ZP.rotationDegrees(-lean[1]));
        pose.translate(0, -0.9F * scale, 0);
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

    /** 0 (hover or landed) .. 1 (full speed), smoothed by the entity and interpolated. */
    static float flightFactor(WingmanEntity entity, float partialTick) {
        return entity.anim.flight(partialTick) * (1 - entity.anim.landBlend(partialTick));
    }

    /**
     * Humanoid model with the flight pose, the landed pose, the weapon poses and the blade pose.
     *
     * <p>0.1.10.13: the arms come from {@link WingmanPose} for every held item (the jitter of the
     * nanosaber, the quantum sword, guns and tools): no walking swing (the suit flies), no switch to
     * the vanilla pose during a swing, a fail-safe smoothing of the pose per Wingman, and the cut, the
     * recoil and the blade slash added on top (all zero at their start and end).
     */
    public static final class Model extends HumanoidModel<WingmanEntity> {
        /** 0.1.11.323 (escort B2): the ready hover's arms (x forward, z out) and legs (one forward, one back), and the brake kick, radians. */
        static final float READY_ARM_X = -0.25F, READY_ARM_Z = 0.18F, READY_LEG_FRONT = -0.30F, READY_LEG_BACK = 0.12F, BRAKE_KICK = 0.5F;
        /** Smoothed arm pose per Wingman (6 angles and the time), see {@link WingmanPose#smooth}. */
        private static final EntityState<float[]> poses = EntityState.perLife();
        /** Client-side melee combo tracker per Wingman: [0] = last attackTime, [1] = combo step (0..2). */
        private static final EntityState<float[]> COMBOS = EntityState.perLife();

        /** Returns the active melee combo step (0 = forehand, 1 = backhand, 2 = heavy cleave) for {@code entity}. */
        public static int comboOf(WingmanEntity entity) {
            float[] c = COMBOS.get(entity);
            return c == null ? 0 : ((int) c[1]) % 3;
        }

        private static int updateCombo(WingmanEntity entity, float attack) {
            float[] c = COMBOS.getOrCreate(entity, () -> new float[]{-1F, 0F});
            if (attack > 0.01F && (c[0] <= 0.01F || attack < c[0] - 0.35F)) {
                c[1] = (c[1] + 1F) % 3F;
            }
            c[0] = attack;
            return ((int) c[1]) % 3;
        }

        private boolean weaponLeft;

        public Model(ModelPart root) { super(root); }

        @Override
        public void setupAnim(WingmanEntity entity, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
            // no walking swing and no vanilla attack pose: both are replaced below
            float attack = attackTime;
            attackTime = 0;
            // 0.1.11.226 (G3): on foot the legs keep the vanilla walking swing (the keyframe walk replaces it with GeckoLib)
            boolean foot = entity.ground() && entity.onGround();
            super.setupAnim(entity, foot ? limbSwing : 0, foot ? limbSwingAmount : 0, age, netHeadYaw, headPitch);
            attackTime = attack;
            float partial = Mth.clamp(age - entity.tickCount, 0, 1);
            float f = entity.ground() ? 0 : flightFactor(entity, partial);
            float landed = entity.ground() ? 1 : entity.anim.landBlend(partial);
            float air = 1 - landed;
            float sway = Mth.sin((age + WingmanPose.phase(entity.getId())) * 0.08F) * 0.05F * air;   // 0.1.11.317 (T8)
            boolean leftHanded = weaponLeft = entity.getMainArm() == HumanoidArm.LEFT;
            boolean blade = SlashBladeResharpedBridge.isBlade(entity.getMainHandItem());
            WingmanPose.Hold hold = WingmanPose.holdOf(entity.getMainHandItem(), blade);
            float pitch = headPitch * Mth.DEG_TO_RAD, yaw = netHeadYaw * Mth.DEG_TO_RAD;
            float leanPitch = entity.anim.lean(partial)[0];
            float combat = entity.anim.combat(partial);
            // 0.1.11.46 (motion audit M2): the melee wind-up grows as the target comes within 5.5 blocks; a shield in the
            // off hand is raised when called back
            float windup = hold == WingmanPose.Hold.HELD ? Mth.clamp((5.5F - entity.anim.targetDistance()) / 3.0F, 0, 1) : 0;
            float shield = entity.getOffhandItem().getItem() instanceof ShieldItem
                && entity.mode() == WingmanMode.CLOSE ? 1 : 0;
            float[] pose = WingmanPose.base(hold, leftHanded, f, air, combat, sway, pitch, yaw,
                Math.max(0, leanPitch) * Mth.DEG_TO_RAD, windup, shield);
            // 0.1.11.323 (escort B2): the ready hover: empty arms a little forward and out (they hung straight down)
            float ready = entity.anim.ready(partial);
            if (ready > 0 && hold == WingmanPose.Hold.EMPTY) {
                pose[WingmanPose.RX] = Mth.lerp(ready, pose[WingmanPose.RX], READY_ARM_X);
                pose[WingmanPose.LX] = Mth.lerp(ready, pose[WingmanPose.LX], READY_ARM_X * 0.8F);
                pose[WingmanPose.RZ] = Mth.lerp(ready, pose[WingmanPose.RZ], READY_ARM_Z);
                pose[WingmanPose.LZ] = Mth.lerp(ready, pose[WingmanPose.LZ], -READY_ARM_Z);
            }
            // 0.1.11.324 (escort C3): on foot or landed out of a fight a weapon is carried at the low ready
            boolean low = WingmanPose.lowReady(hold) && (foot || entity.landed());
            if (low) WingmanPose.lowReady(pose, hold, leftHanded, 1 - combat);
            WingmanPose.smooth(poses.getOrCreate(entity, () -> new float[7]), pose, age);
            WingmanPose.proneArms(pose, entity.anim.proneBlend(partial), combat);   // 0.1.11.51 (F2): arms along the body at speed
            float twist = 0;
            float shotAge = entity.anim.shotAge(partial);
            int cooldown = entity.anim.shotCooldown();
            int combo = updateCombo(entity, attack);
            boolean heavy = entity.getMainHandItem().getItem() instanceof AxeItem
                || entity.getMainHandItem().getItem() instanceof MaceItem;
            switch (hold) {
                case BLADE -> WingmanPose.slash(pose, entity.anim.slashKind(), entity.anim.slashProgress(partial));
                case RANGED -> {
                    WingmanPose.recoil(pose, leftHanded, entity.anim.recoil(partial));
                    WingmanPose.shotKick(pose, leftHanded, shotAge);
                    twist = WingmanPose.swing(pose, leftHanded, attack, pitch);
                }
                case BOW -> {   // the release at the shot, then the draw over the cooldown
                    WingmanPose.draw(pose, leftHanded, Mth.clamp((shotAge - 2) / Math.max(1, cooldown - 4), 0, 1), combat);
                    WingmanPose.recoil(pose, leftHanded, entity.anim.recoil(partial) * 0.4F);
                    WingmanPose.shotKick(pose, leftHanded, shotAge);
                }
                case CROSSBOW -> {
                    WingmanPose.reload(pose, leftHanded, shotAge / cooldown, combat);
                    WingmanPose.recoil(pose, leftHanded, entity.anim.recoil(partial));
                    WingmanPose.shotKick(pose, leftHanded, shotAge);
                }
                case SPEAR -> WingmanPose.spearThrow(pose, leftHanded, shotAge, combat);
                case HELD -> twist = WingmanPose.cutCombo(pose, leftHanded, attack, windup, combo, heavy);
                default -> twist = WingmanPose.swing(pose, leftHanded, attack, pitch);
            }
            rightArm.xRot = pose[WingmanPose.RX]; rightArm.yRot = pose[WingmanPose.RY]; rightArm.zRot = pose[WingmanPose.RZ];
            leftArm.xRot = pose[WingmanPose.LX]; leftArm.yRot = pose[WingmanPose.LY]; leftArm.zRot = pose[WingmanPose.LZ];
            if (hold != WingmanPose.Hold.BLADE) {
                // the small idle bob of the arms (continuous in time), as vanilla
                AnimationUtils.bobModelPart(rightArm, age + WingmanPose.phase(entity.getId()), 1.0F);
                AnimationUtils.bobModelPart(leftArm, age + WingmanPose.phase(entity.getId()), -1.0F);
            }
            // the body turns with a cut, and the shoulders with it (as vanilla)
            body.yRot = twist;
            rightArm.z = Mth.sin(twist) * 5.0F;
            rightArm.x = -Mth.cos(twist) * 5.0F;
            leftArm.z = -Mth.sin(twist) * 5.0F;
            leftArm.x = Mth.cos(twist) * 5.0F;
            // 0.1.11.45 (M1): the legs trail with speed, spread in a slide or bank, tuck in a boost; straight when landed
            float[] vanillaLegs = {rightLeg.xRot, rightLeg.zRot, leftLeg.xRot, leftLeg.zRot};
            float[] legs = WingmanPose.proneLegs(WingmanPose.legs(f, air, sway, entity.anim.lean(partial)[1], entity.anim.boostAge(partial)),
                entity.anim.proneBlend(partial));
            rightLeg.xRot = legs[WingmanPose.LEG_RX];
            leftLeg.xRot = legs[WingmanPose.LEG_LX];
            rightLeg.yRot = 0;
            leftLeg.yRot = 0;
            rightLeg.zRot = legs[WingmanPose.LEG_RZ];
            leftLeg.zRot = legs[WingmanPose.LEG_LZ];
            // 0.1.11.323 (escort B1, B2): the ready hover bends one leg forward, the other back; a hard brake kicks both forward
            float kick = Mth.clamp(-WingmanPoise.accelPitch(entity.anim.accelF()) / WingmanPoise.FLARE_MAX, 0, 1) * air;
            rightLeg.xRot += READY_LEG_FRONT * ready - BRAKE_KICK * kick;
            leftLeg.xRot += READY_LEG_BACK * ready - BRAKE_KICK * 0.7F * kick;
            if (foot) {   // 0.1.11.226 (G3): the walking swing, not the flight legs
                rightLeg.xRot = vanillaLegs[0]; rightLeg.zRot = vanillaLegs[1];
                leftLeg.xRot = vanillaLegs[2]; leftLeg.zRot = vanillaLegs[3];
            }
            // 0.1.11.48 (M3): with a SlashBlade blade, the arms and legs follow SlashBlade's own player motion of the combo
            // (the blade layer draws the blade from the same combo); without the bridge the key frames above stay
            if (hold == WingmanPose.Hold.BLADE) {
                // 0.1.11.61 (Q0, decision two A): the torso bends with the blade; the legs follow it on the ground only
                Object motion = SlashBladeMotion.update(entity);
                if (motion != null) SlashBladeMotion.apply(motion, partial, rightArm, leftArm, rightLeg, leftLeg, body, entity.onGround());
            }
            // the head looks forward in fast flight
            head.xRot -= leanPitch * Mth.DEG_TO_RAD * 0.6F;   // 0.1.11.44: the head keeps looking ahead (forward and back)
            // 0.1.11.47 (M4): a crouch on touchdown, a push-off at take-off, a slow look around when idle
            // 0.1.11.323 (escort B4): the brace before a lift is a crouch too
            float crouch = Math.max(WingmanPose.landingCrouch(entity.anim.sinceLanding(partial)), entity.anim.brace(partial));
            float push = WingmanPose.takeoffPush(entity.anim.sinceTakeoff(partial));
            if (crouch > 0 || push > 0) {
                body.xRot += 0.35F * crouch - 0.08F * push;
                rightArm.xRot += 0.25F * crouch - 0.35F * push;
                leftArm.xRot += 0.25F * crouch - 0.35F * push;
                rightLeg.xRot += -0.25F * crouch + 0.45F * push;
                leftLeg.xRot += -0.20F * crouch + 0.40F * push;
            }
            // 0.1.11.225 (A0): with GeckoLib, a Wingman on the ground plays the AN1 keyframes (stand, look round, landing, hits);
            // they replace the six parts, and the head still looks where the Wingman looks
            // 0.1.11.226 (G3): on foot in a fight (a target, a swing, a recent shot) the arms keep their weapon poses: the legs only;
            // 0.1.11.229 (AN1 part 2): an action animation (a strike, a shot, the aim) poses the arms over the gait, or in flight
            // the upper body over the flight pose
            // 0.1.11.324 (escort C3): a weapon at the low ready keeps its arms (the legs walk or stand)
            boolean act = WingmanKeyframes.actionActive(entity, partial);
            boolean armed = (combat > 0.3F || attack > 0 || shotAge < 20 || low) && !act;
            WingmanKeyframes.Mask mask = entity.ground() && !entity.landed()
                ? armed ? WingmanKeyframes.Mask.LEGS : WingmanKeyframes.Mask.FULL
                : entity.landed() ? low && !act ? WingmanKeyframes.Mask.LEGS : WingmanKeyframes.Mask.FULL : WingmanKeyframes.Mask.UPPER;
            boolean upper = mask != WingmanKeyframes.Mask.LEGS;
            ModelPart[] parts = {head, body, rightArm, leftArm, rightLeg, leftLeg};
            float[] code = read(parts);
            boolean posed = WingmanKeyframes.pose(entity, this, partial, mask);
            if (posed && upper) {
                head.yRot += netHeadYaw * Mth.DEG_TO_RAD;
                head.xRot += headPitch * Mth.DEG_TO_RAD;
            }
            // 0.1.11.324 (escort C4): each part fades between its keyframe pose and its code pose over a few ticks (it popped)
            fade(entity, parts, code, posed && upper, posed && mask != WingmanKeyframes.Mask.UPPER, age);
            // 0.1.11.52 (P0): idle glances, each Wingman on its own (they replaced the age-driven waves, which a squad shared)
            float[] look = entity.anim.glance(partial);
            head.yRot += look[0];
            head.xRot += look[1];
            WingmanMotion.apply(entity, this, partial, age, netHeadYaw, headPitch);   // 0.1.11.428: the strikes
        }

        /** 0.1.11.428: the turn of the wrist (radians) and the length of the blade in a strike. */
        float wrist, blade = 1;

        @Override
        public void translateToHand(HumanoidArm side, PoseStack pose) {
            ModelPart arm = getArm(side);
            if (wrist == 0 && blade == 1 && arm.yScale == 1 || side == HumanoidArm.LEFT != weaponLeft) super.translateToHand(side, pose);
            else WingmanMotion.toHand(arm, weaponLeft, wrist, blade, pose);
        }

        /** Per Wingman: the last keyframe pose of the six parts (6 values each), their fade weights, the age of the last frame. */
        private static final EntityState<float[]> fades = EntityState.perLife();
        private static final int PARTS = 6, LAST = PARTS * 6, MIX = LAST, AGE = MIX + PARTS;

        private static float[] read(ModelPart[] parts) {
            float[] v = new float[PARTS * 6];
            for (int i = 0; i < PARTS; i++) {
                ModelPart p = parts[i];
                v[i * 6] = p.x; v[i * 6 + 1] = p.y; v[i * 6 + 2] = p.z;
                v[i * 6 + 3] = p.xRot; v[i * 6 + 4] = p.yRot; v[i * 6 + 5] = p.zRot;
            }
            return v;
        }

        /** 0.1.11.324 (C4): blends each part between {@code code} and its keyframe pose (this frame's, or the last one). */
        private void fade(WingmanEntity entity, ModelPart[] parts, float[] code, boolean upper, boolean legs, float age) {
            float[] f = fades.getOrCreate(entity, () -> { float[] n = new float[AGE + 1]; n[AGE] = Float.NaN; return n; });
            float dt = Float.isNaN(f[AGE]) ? 0 : age - f[AGE];
            f[AGE] = age;
            for (int i = 0; i < PARTS; i++) {
                boolean on = i < 4 ? upper : legs;
                ModelPart p = parts[i];
                int o = i * 6;
                if (on) {   // this frame's keyframe pose, kept for the fade out
                    f[o] = p.x; f[o + 1] = p.y; f[o + 2] = p.z; f[o + 3] = p.xRot; f[o + 4] = p.yRot; f[o + 5] = p.zRot;
                }
                float m = f[MIX + i] = WingmanPoise.fade(f[MIX + i], on, dt);
                if (on && m >= 1 || !on && m <= 0) continue;
                p.x = Mth.lerp(m, code[o], f[o]);
                p.y = Mth.lerp(m, code[o + 1], f[o + 1]);
                p.z = Mth.lerp(m, code[o + 2], f[o + 2]);
                p.xRot = Mth.lerp(m, code[o + 3], f[o + 3]);
                p.yRot = Mth.lerp(m, code[o + 4], f[o + 4]);
                p.zRot = Mth.lerp(m, code[o + 5], f[o + 5]);
            }
        }
    }
}
