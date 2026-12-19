// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.AfterimageFx;
import com.miophas.singularity_iteration.common.suit.FlightPoseRules;
import com.miophas.singularity_iteration.common.suit.FlightVfxRules;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;

/**
 * The body of a flyer (0.1.11.421). The angles come from {@link FlightPoseRules}; this class smooths its inputs once a frame (by
 * wall-clock time, so every frame rate looks the same), turns the whole body, and sets the limbs when {@code
 * PlayerManeuverPoseMixin} asks, after vanilla {@code setupAnim}.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("null")
public final class FlightPose {
    private FlightPose() {}

    /** Players whose pose stack was pushed in this frame, and whose model pivots were moved in the last one. */
    private static final IntOpenHashSet PUSHED = ClientState.perLevel(new IntOpenHashSet());
    private static final IntOpenHashSet MOVED = ClientState.perLevel(new IntOpenHashSet());

    // ------------------------------------------------------------------ the whole body

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player p = event.getEntity();
        boolean flying = Flyers.inManeuver(p), slamming = Flyers.isSlammingOf(p);
        FlyerState s = flying || slamming ? Flyers.track(p.getId()) : Flyers.find(p);
        if (s == null) return;
        float partial = event.getPartialTick();
        long now = System.currentTimeMillis();
        float dt = s.frameAt == 0 ? 0.05F : Math.min(0.1F, (now - s.frameAt) / 1000F);
        s.frameAt = now;

        slam(p, s, slamming, dt);
        s.transition = Mth.clamp(s.transition + (flying ? dt : -dt) * 2.4F, 0, 1);
        boolean crouching = FlightPoseRules.slamCrouchEnvelope(s.slamLandTimer) > 0.02F;
        if (s.transition <= 0.001F && !slamming && FlightPoseRules.slamCrouchEnvelope(s.slamLandTimer) <= 0.001F) return;

        float throttle = Flyers.throttleOf(p, partial), yaw = Mth.lerp(partial, p.yRotO, p.getYRot());
        float turn = dt > 0 ? Mth.wrapDegrees(yaw - s.lastYaw) / dt : 0;
        s.lastYaw = yaw;
        s.turnSpeed += (turn - s.turnSpeed) * Math.min(1F, dt * 10.0F);
        s.turnLag += (turnNorm(s) - s.turnLag) * Math.min(1F, dt * 3.8F);   // the legs follow a turn late
        s.lean += (7.0F + 9.5F * Flyers.stickOf(p)[0] - s.lean) * Math.min(1F, dt * 5.5F);
        brake(p, s, Flyers.cruiseOf(throttle), dt);
        float wing = FlightVfxRules.giantWingTarget(s.wasShock, Flyers.slipBlendOf(p)) * (1.0F - 0.62F * s.brakeFlare);
        s.giantWing += (wing - s.giantWing) * Math.min(1F, dt * (wing > s.giantWing ? 13.5F : 4.8F));

        var body = FlightPoseRules.computeWholeBody(input(p, s, throttle, Mth.lerp(partial, p.xRotO, p.getXRot()), partial, slamming), s.transition);
        float k = 1.0F - (float) Math.exp(-(slamming || crouching ? 26.0F : s.brakeFlare > 0.15F ? 14.0F : 6.2F) * dt);
        s.pitch += (body.pitchDeg() - s.pitch) * k;
        s.roll += (body.rollDeg() - s.roll) * k;
        s.heave += dt;

        // around a point at 0.55 of the height: roll about the body's long axis, then pitch, both in the frame of the body yaw
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        float mid = p.getBbHeight() * 0.55F, bodyYaw = (float) Math.toRadians(-Mth.lerp(partial, p.yBodyRotO, p.yBodyRot));
        pose.translate(0, body.yShiftBlocks() + mid, 0);
        pose.mulPose(new Quaternionf().rotateY(bodyYaw).rotateX((float) Math.toRadians(s.pitch)).rotateZ((float) Math.toRadians(s.roll)).rotateY(-bodyYaw));
        pose.translate(0, -mid, 0);
        PUSHED.add(p.getId());
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (PUSHED.remove(event.getEntity().getId())) event.getPoseStack().popPose();
    }

    /** Times the dive, and the crouch after the touchdown. */
    private static void slam(Player p, FlyerState s, boolean slamming, float dt) {
        if (slamming) {
            s.slamDiveSec = s.wasSlamming ? s.slamDiveSec + dt : 0.001F;
            s.slamLandTimer = 0F;
        } else {
            if (s.wasSlamming && (p.onGround() || p.verticalCollision || s.slamDiveSec > 0.08F))
                s.slamLandTimer = Math.max(s.slamLandTimer, FlightPoseRules.SLAM_LAND_SECONDS);
            s.slamDiveSec = 0F;
            s.slamLandTimer = Math.max(0F, s.slamLandTimer - dt);
        }
        s.wasSlamming = slamming;
    }

    /** The flare of a brake, and the rock back when a strong one ends. */
    private static void brake(Player p, FlyerState s, float cruise, float dt) {
        float target = Flyers.airBraking(p) ? 1.0F : Mth.clamp((s.brake - 0.18F) / 0.62F, 0F, 1F) * cruise;
        s.brakeFlare += (target - s.brakeFlare) * Math.min(1F, dt * (target > s.brakeFlare ? 13.5F : 7.0F));
        if (s.brakeFlare > s.peakBrakeFlare) {
            s.peakBrakeFlare = s.brakeFlare;
        } else if (s.peakBrakeFlare >= 0.28F && s.brakeFlare < 0.22F) {
            s.settleVel += FlightPoseRules.brakeSettleImpulse(s.peakBrakeFlare);
            s.peakBrakeFlare = 0F;
        } else if (s.brakeFlare < 0.05F) {
            s.peakBrakeFlare = 0F;
        }
        var spring = FlightPoseRules.stepSettleSpring(s.settleAngle, s.settleVel, dt);
        s.settleAngle = spring.angleDeg();
        s.settleVel = spring.velDegPerSec();
    }

    private static float turnNorm(FlyerState s) { return Mth.clamp(s.turnSpeed / 115.0F, -1.0F, 1.0F); }

    private static FlightPoseRules.PoseInput input(Player p, FlyerState s, float throttle, float lookPitch, float partial, boolean slamming) {
        float[] stick = Flyers.stickOf(p);
        return new FlightPoseRules.PoseInput(Flyers.cruiseOf(throttle), s.giantWing, Flyers.slipBlendOf(p), Flyers.warpGather(p, partial),
            s.brakeFlare, s.settleAngle, s.lean, lookPitch, stick[0], stick[1], (float) (p.getY() - p.yo),
            turnNorm(s), s.turnLag, s.heave, slamming, s.slamDiveSec, s.slamLandTimer);
    }

    // ------------------------------------------------------------------ the limbs

    /** Before vanilla {@code setupAnim}: it does not set every pivot, so those moved in the last frame go back first. */
    public static void prepareModelForSetup(HumanoidModel<?> model, Player p) {
        if (!MOVED.remove(p.getId())) return;
        for (ModelPart part : List.of(model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg)) {
            var rest = part.getInitialPose();
            part.setPos(rest.x, rest.y, rest.z);
            part.yRot = rest.yRot;
            part.zRot = rest.zRot;
        }
    }

    /** Something else moved the pivots ({@code SuitKeyframes}). */
    public static void markRigTouched(Player p) { MOVED.add(p.getId()); }

    /** Blends the limbs from the vanilla pose to the flight pose. */
    public static void applyLimbPose(HumanoidModel<?> model, Player p) {
        FlyerState s = Flyers.find(p);
        if (s == null) return;
        boolean slamming = Flyers.isSlammingOf(p);
        float w = Math.max(s.transition, slamming ? FlightVfxRules.smoothstep(0.0F, 0.06F, Math.max(0.01F, s.slamDiveSec))
            : FlightPoseRules.slamCrouchEnvelope(s.slamLandTimer));
        if (w <= 0.001F) return;
        markRigTouched(p);
        var parts = FlightPoseRules.computeRigPose(input(p, s, Flyers.throttleOf(p, 1.0F), p.getXRot(), 1.0F, slamming), model.head.yRot, model.head.xRot);
        mix(model.body, parts[WingmanRig.BODY], 0F, 0F, w);
        mix(model.head, parts[WingmanRig.HEAD], 0F, 0F, w);
        mix(model.rightArm, parts[WingmanRig.RIGHT_ARM], -5F, 2F, w);
        mix(model.leftArm, parts[WingmanRig.LEFT_ARM], 5F, 2F, w);
        mix(model.rightLeg, parts[WingmanRig.RIGHT_LEG], -1.9F, 12F, w);
        mix(model.leftLeg, parts[WingmanRig.LEFT_LEG], 1.9F, 12F, w);
    }

    /** The rig's pivots count from its own rest pose ({@code restX}, {@code restY}); the model keeps its offset to that. */
    private static void mix(ModelPart part, WingmanRig.Part target, float restX, float restY, float w) {
        var rest = part.getInitialPose();
        part.x = Mth.lerp(w, part.x, rest.x + target.x() - restX);
        part.y = Mth.lerp(w, part.y, rest.y + target.y() - restY);
        part.z = Mth.lerp(w, part.z, rest.z + target.z());
        part.xRot = Mth.lerp(w, part.xRot, target.xRot());
        part.yRot = Mth.lerp(w, part.yRot, target.yRot());
        part.zRot = Mth.lerp(w, part.zRot, target.zRot());
    }

    /** The outer skin layers follow; the finished pose goes to the afterimages. */
    public static void finishPoseAndCaptureAfterimage(HumanoidModel<?> model, Player p) {
        model.hat.copyFrom(model.head);
        if (model instanceof PlayerModel<?> skin) {
            skin.jacket.copyFrom(skin.body);
            skin.rightSleeve.copyFrom(skin.rightArm);
            skin.leftSleeve.copyFrom(skin.leftArm);
            skin.rightPants.copyFrom(skin.rightLeg);
            skin.leftPants.copyFrom(skin.leftLeg);
        }
        FlyerState s = Flyers.find(p);
        if (s != null && (s.transition > 0.05F || Flyers.isSlammingOf(p)))
            AfterimageFx.captureFromPose(p, s.pitch, s.roll, s.giantWing, Flyers.slipBlendOf(p), s.turnSpeed, model);
    }
}
