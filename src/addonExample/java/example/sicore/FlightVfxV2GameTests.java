// SPDX-License-Identifier: Apache-2.0
package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The special flight's camera and body rules (0.1.11.364; the light of the flight is drawn by {@code client.field} since
 * 0.1.11.444 and tested without the game, see {@code CoherentFieldTest}).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class FlightVfxV2GameTests {
    private FlightVfxV2GameTests() {}

    private static final Class<?> VFX_RULES = Round33GameTests.common("suit.FlightVfxRules");

    private static Object call(String name, Object... args) {
        return Round33GameTests.call(VFX_RULES, name, args);
    }

    private static float f(Object o) {
        return ((Number) o).floatValue();
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void chaseCameraAndWingRules(GameTestHelper h) {
        h.assertTrue(f(call("giantWingTarget", false, 0.0F)) == 0F && f(call("giantWingTarget", true, 0.0F)) == 1.0F, "the wing opens past the barrier only");

        float camGather = f(call("chaseCamTargetDistance", 0.78, 1.0F, 0.0F, 0.0F, 1.0F));
        float camHover = f(call("chaseCamTargetDistance", 0.0, 0.0F, 0.0F, 0.0F, 1.0F));
        float camBreach = f(call("chaseCamTargetDistance", 1.50, 0.0F, 0.0F, 0.0F, 1.0F));
        float camSlip = f(call("chaseCamTargetDistance", 2.60, 0.0F, 1.0F, 0.0F, 1.0F));
        float camBrake = f(call("chaseCamTargetDistance", 1.20, 0.0F, 0.0F, 1.0F, 1.0F));
        h.assertTrue(camGather < camHover && camHover == 4.0F && camBreach > 5.4F && camSlip > camBreach && camBrake < 3.6F,
            "chase cam framing envelope: gather=" + camGather + " breach=" + camBreach + " slip=" + camSlip + " brake=" + camBrake);

        // it trembles against resistance only: before the barrier and near the ground, never in the slipstream
        float free = f(call("buffetDegrees", 0F, 0F, 0F, 1F)), gathering = f(call("buffetDegrees", 1F, 0F, 0F, 1F));
        float low = f(call("buffetDegrees", 0F, 1F, 0F, 1F)), slip = f(call("buffetDegrees", 1F, 1F, 1F, 1F));
        h.assertTrue(free == 0F && gathering > low && low > 0F && slip == 0F && f(call("buffetDegrees", 1F, 1F, 0F, 0F)) == 0F,
            "camera tremble: free=" + free + " gathering=" + gathering + " low=" + low + " slipstream=" + slip);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void fullBodyPoseCoordinationCobraBrakeAndSlamRules(GameTestHelper h) {
        Class<?> poseRules = Round33GameTests.common("suit.FlightPoseRules");
        Class<?> poseInCls = Round33GameTests.common("suit.FlightPoseRules$PoseInput");

        try {
            var ctor = poseInCls.getDeclaredConstructors()[0];
            ctor.setAccessible(true);

            // 1. Waist-pivot compensation keeps (0, 12, 0) locked to the hip joint under arbitrary 3-axis torso bends/twists
            org.joml.Vector3f comp = (org.joml.Vector3f) Round33GameTests.call(poseRules, "waistCompensation", 0.55F, -0.34F, 0.12F);
            org.joml.Vector3f hip = new org.joml.Matrix3f().rotationZYX(0.12F, -0.34F, 0.55F)
                .transform(new org.joml.Vector3f(0F, 12F, 0F)).add(comp);
            h.assertTrue(hip.distance(0F, 12F, 0F) < 1.0E-3F,
                "waistCompensation must keep torso waist bolted to (0,12,0), got " + hip);

            // 2. High-G Right Turn: chest twists right, helmet leads further right into apex, inside arm deploys, inside knee tucks
            Object turnIn = ctor.newInstance(1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                7.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.90F, 0.75F, 1.0F, false, 0.0F, 0.0F);
            Object[] turnParts = (Object[]) Round33GameTests.call(poseRules, "computeRigPose", turnIn, 0.0F, 0.0F);
            float bodyYaw = f(Round33GameTests.call(turnParts[1], "yRot"));
            float headYaw = f(Round33GameTests.call(turnParts[2], "yRot"));
            float rArmZ = f(Round33GameTests.call(turnParts[3], "zRot"));
            float lArmZ = f(Round33GameTests.call(turnParts[4], "zRot"));
            float rLegY = f(Round33GameTests.call(turnParts[5], "y"));
            float lLegY = f(Round33GameTests.call(turnParts[6], "y"));
            h.assertTrue(bodyYaw > 0.18F && headYaw > bodyYaw + 0.15F,
                "helmet must lead chest twist into turn apex: bodyYaw=" + bodyYaw + " headYaw=" + headYaw);
            h.assertTrue(rArmZ > Math.abs(lArmZ) + 0.30F && rLegY < lLegY,
                "inside right arm flares as vane and inside knee tucks up: rArmZ=" + rArmZ + " lArmZ=" + lArmZ);

            // 3. Cobra Reverse-Thrust Air-Brake (-18.5 deg lean-back + forward shock-dome arms & sky-skid legs) + Inertial Settle Spring
            Object brakeIn = ctor.newInstance(1.0F, 0.4F, 0.0F, 0.0F, 1.0F, 0.0F,
                7.0F, 0.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, false, 0.0F, 0.0F);
            Object brakeWb = Round33GameTests.call(poseRules, "computeWholeBody", brakeIn, 1.0F);
            float cobraPitch = f(Round33GameTests.call(brakeWb, "pitchDeg"));
            Object[] brakeParts = (Object[]) Round33GameTests.call(poseRules, "computeRigPose", brakeIn, 0.0F, 0.0F);
            float brakeArmX = f(Round33GameTests.call(brakeParts[3], "xRot"));
            float brakeLegX = f(Round33GameTests.call(brakeParts[5], "xRot"));
            h.assertTrue(cobraPitch < -14.0F && brakeArmX < -1.0F && brakeLegX < -0.45F,
                "Cobra Air-Brake leans back while thrusting palms & boots forward: pitch=" + cobraPitch + " armX=" + brakeArmX);

            float impulse = f(Round33GameTests.call(poseRules, "brakeSettleImpulse", 1.0F));
            Object spPeak = Round33GameTests.call(poseRules, "stepSettleSpring", 0.0F, impulse, 0.08F);
            float peakRock = f(Round33GameTests.call(spPeak, "angleDeg"));
            Object spRest = spPeak;
            for (int i = 0; i < 15; i++) {
                spRest = Round33GameTests.call(poseRules, "stepSettleSpring",
                    f(Round33GameTests.call(spRest, "angleDeg")), f(Round33GameTests.call(spRest, "velDegPerSec")), 0.08F);
            }
            h.assertTrue(peakRock > 9.5F && Math.abs(f(Round33GameTests.call(spRest, "angleDeg"))) < 0.30F,
                "inertial settle spring rocks forward (~11.5 deg) then damps cleanly: peak=" + peakRock);

            // 4. Graviton Collapse Slam 3-Phase Choreography (Coil -> +62 deg Heavy Drop-Punch Plunge -> Ground-Planted Impact Crouch)
            Object diveIn = ctor.newInstance(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                7.0F, 0.0F, 0.0F, 0.0F, -2.8F, 0.0F, 0.0F, 1.0F, true, 0.30F, 0.0F);
            Object diveWb = Round33GameTests.call(poseRules, "computeWholeBody", diveIn, 1.0F);
            Object[] diveParts = (Object[]) Round33GameTests.call(poseRules, "computeRigPose", diveIn, 0.0F, 0.0F);
            h.assertTrue(f(Round33GameTests.call(diveWb, "pitchDeg")) > 52.0F
                    && f(Round33GameTests.call(diveParts[3], "xRot")) < -1.1F,
                "Slam Phase B whips into heavy drop-punch meteor plunge");

            Object landIn = ctor.newInstance(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                7.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, false, 0.0F, 0.70F);
            Object landWb = Round33GameTests.call(poseRules, "computeWholeBody", landIn, 0.5F);
            Object[] landParts = (Object[]) Round33GameTests.call(poseRules, "computeRigPose", landIn, 0.0F, 0.0F);
            float crouchBodyY = f(Round33GameTests.call(landParts[1], "y"));
            float crouchBodyXRot = f(Round33GameTests.call(landParts[1], "xRot"));
            h.assertTrue(Math.abs(f(Round33GameTests.call(landWb, "pitchDeg"))) < 1.0F
                    && crouchBodyY > 4.2F && crouchBodyXRot > 0.45F,
                "Slam Phase C locks upright onto ground and compresses into deep impact crouch: bodyY=" + crouchBodyY);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        h.succeed();
    }
}
