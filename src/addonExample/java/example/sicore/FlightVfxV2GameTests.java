// SPDX-License-Identifier: Apache-2.0
package example.sicore;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Verifies the 0.1.11.364 Volumetric &amp; Shader-Native Flight VFX Overhaul:
 * zero-border-alpha procedural FBM textures, 2.1 s volumetric plasma wake &amp; 3D bow-shock math,
 * low-altitude water/ground skimming Kelvin V-wake rules, and native {@code mio_icif:plasma_mist} registration.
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
    public static void proceduralFlightVfxTexturesHaveZeroBorderAlpha(GameTestHelper h) {
        checkTexture(h, "assets/mio_icif/textures/effect/plasma_plume.png", 256, 128, false);
        checkTexture(h, "assets/mio_icif/textures/effect/plasma_stream.png", 256, 64, true);
        checkTexture(h, "assets/mio_icif/textures/effect/bow_shock_veil.png", 256, 128, true);
        checkTexture(h, "assets/mio_icif/textures/effect/shock_halo.png", 128, 128, false);
        checkTexture(h, "assets/mio_icif/textures/effect/mach_jet.png", 256, 64, false);
        checkTexture(h, "assets/mio_icif/textures/effect/star_flare.png", 128, 128, false);
        checkTexture(h, "assets/mio_icif/textures/effect/singularity_rift.png", 256, 64, true);
        for (int i = 0; i < 4; i++) {
            checkTexture(h, "assets/mio_icif/textures/particle/plasma_mist_" + i + ".png", 64, 64, false);
        }
        h.succeed();
    }

    private static void checkTexture(GameTestHelper h, String resourcePath, int expectedW, int expectedH, boolean periodicU) {
        Path file = ModList.get().getModFileById("mio_icif").getFile().findResource(resourcePath.split("/"));
        h.assertTrue(Files.exists(file), "missing VFX texture: " + resourcePath);
        try (InputStream in = Files.newInputStream(file)) {
            BufferedImage img = ImageIO.read(in);
            h.assertTrue(img != null && img.getWidth() == expectedW && img.getHeight() == expectedH,
                "unexpected dimensions for " + resourcePath);
            int maxInteriorAlpha = 0;
            for (int x = 0; x < expectedW; x++) {
                int topA = (img.getRGB(x, 0) >>> 24) & 0xFF;
                int botA = (img.getRGB(x, expectedH - 1) >>> 24) & 0xFF;
                h.assertTrue(topA == 0 && botA == 0,
                    "non-zero Y border alpha in " + resourcePath + " at x=" + x + ": " + topA + "/" + botA);
            }
            if (!periodicU) {
                for (int y = 0; y < expectedH; y++) {
                    int leftA = (img.getRGB(0, y) >>> 24) & 0xFF;
                    int rightA = (img.getRGB(expectedW - 1, y) >>> 24) & 0xFF;
                    h.assertTrue(leftA == 0 && rightA == 0,
                        "non-zero X border alpha in " + resourcePath + " at y=" + y + ": " + leftA + "/" + rightA);
                }
            }
            for (int y = 2; y < expectedH - 2; y += 2) {
                for (int x = 2; x < expectedW - 2; x += 2) {
                    int a = (img.getRGB(x, y) >>> 24) & 0xFF;
                    if (a > maxInteriorAlpha) maxInteriorAlpha = a;
                }
            }
            h.assertTrue(maxInteriorAlpha >= 140,
                "texture interior too faint in " + resourcePath + ": maxA=" + maxInteriorAlpha);
        } catch (Exception e) {
            throw new AssertionError("failed verifying " + resourcePath, e);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void volumetricWakeBowShockAndVortexRules(GameTestHelper h) {
        float nozzleMistW = f(call("wakeMistHalfWidth", 0.0F, 1.4));
        float billowMistW = f(call("wakeMistHalfWidth", 0.55F, 1.4));
        float nozzleCoreW = f(call("wakeCoreHalfWidth", 0.0F, 1.4));
        float tailCoreA = f(call("wakeCoreAlpha", 0.80F));
        float tailMistA = f(call("wakeMistAlpha", 0.80F));

        h.assertTrue(billowMistW > nozzleMistW * 2.5F,
            "plasma wake mist should billow wider downstream: " + nozzleMistW + " -> " + billowMistW);
        h.assertTrue(nozzleCoreW < nozzleMistW * 0.65F && tailCoreA == 0F && tailMistA > 0.05F,
            "hot core stays narrow and cools before mist tail so shader HDR bloom never white-clips");

        // Wingtip vortices stay dormant in gentle subsonic flight and ignite on high-G banking or slipstream
        h.assertTrue(f(call("vortexLevel", 0.30, 90.0F, 0.0F)) == 0F, "no vortex at hover/slow speed");
        h.assertTrue(f(call("vortexLevel", 0.70, 5.0F, 0.0F)) == 0F, "no vortex flying straight subsonic");
        h.assertTrue(f(call("vortexLevel", 0.85, 110.0F, 0.0F)) > 0.75F, "strong vortex on high-G turn");
        h.assertTrue(f(call("vortexLevel", 2.20, 0.0F, 1.0F)) > 0.90F, "sustained vortex in Metric Slipstream");

        // 3D Parabolic bow-shock & Fresnel softness
        float bowIdle = f(call("bowShockAlpha", 0.0F, 200.0F, 0.5, 0.0F));
        float bowBreach = f(call("bowShockAlpha", 0.0F, 3.0F, 1.2, 0.0F));
        float bowSlip = f(call("bowShockAlpha", 0.0F, 200.0F, 2.5, 1.0F));
        h.assertTrue(bowIdle == 0F && bowBreach > 0.65F && bowSlip > 0.45F,
            "bow-shock envelope lifecycle: idle=" + bowIdle + " breach=" + bowBreach + " slip=" + bowSlip);

        float rNose = f(call("bowShockRadius", 0.05F, 1.3, 0.5F));
        float rSkirt = f(call("bowShockRadius", 0.95F, 1.3, 0.5F));
        float fresEdge = f(call("fresnelSoftness", 0.15));
        float fresFace = f(call("fresnelSoftness", 0.98));
        h.assertTrue(rSkirt > rNose * 2.5F && fresEdge > fresFace && fresFace > 0.20F,
            "paraboloid expands aft and Fresnel limb-brightens smoothly without vanishing face-on");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void skimmingWakeRulesAndPlasmaMistParticleRegistered(GameTestHelper h) {
        h.assertTrue(f(call("skimIntensity", 0.8, 2.0)) == 0F, "no skim wake at low speed");
        h.assertTrue(f(call("skimIntensity", 5.0, 14.0)) == 0F, "no skim wake at high altitude");
        float midSkim = f(call("skimIntensity", 3.4, 5.5));
        float lowFastSkim = f(call("skimIntensity", 7.8, 1.8));
        h.assertTrue(midSkim > 0.15F && lowFastSkim > midSkim + 0.35F,
            "skim wake intensifies near water/ground and at high speed: " + midSkim + " -> " + lowFastSkim);

        float subAngle = f(call("skimWakeHalfAngleRad", 0.65));
        float slipAngle = f(call("skimWakeHalfAngleRad", 2.45));
        h.assertTrue(slipAngle < subAngle * 0.60F,
            "Kelvin/Mach V-wake sweeps into sharper wedge at high Mach: " + subAngle + " -> " + slipAngle);

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mio_icif", "plasma_mist");
        h.assertTrue(BuiltInRegistries.PARTICLE_TYPE.containsKey(id),
            "native particle type mio_icif:plasma_mist must be registered");

        // 4-Stage Escalating Fusion Invariants: Giant Wings gated past Phase Breach, Chase Cam elastic framing, Singularity Rift
        h.assertTrue(f(call("giantWingTarget", false, 0.0F)) == 0F,
            "10-block Giant Wings of Light stay folded below Phase Breach (<= 230 km/h)");
        h.assertTrue(f(call("giantWingTarget", true, 0.0F)) == 1.0F,
            "10-block Giant Wings of Light snap open on Phase Breach (> 230 km/h)");

        float camGather = f(call("chaseCamTargetDistance", 0.78, 1.0F, 0.0F, 0.0F, 1.0F));
        float camHover = f(call("chaseCamTargetDistance", 0.0, 0.0F, 0.0F, 0.0F, 1.0F));
        float camBreach = f(call("chaseCamTargetDistance", 1.50, 0.0F, 0.0F, 0.0F, 1.0F));
        float camSlip = f(call("chaseCamTargetDistance", 2.60, 0.0F, 1.0F, 0.0F, 1.0F));
        float camBrake = f(call("chaseCamTargetDistance", 1.20, 0.0F, 0.0F, 1.0F, 1.0F));
        h.assertTrue(camGather < camHover && camHover == 4.0F && camBreach > 5.4F && camSlip > camBreach && camBrake < 3.6F,
            "chase cam framing envelope: gather=" + camGather + " breach=" + camBreach + " slip=" + camSlip + " brake=" + camBrake);

        float lanceIdle = f(call("machLanceLength", 0.0F, 0.0, 0.0F, 0.0F));
        float lanceBurn = f(call("machLanceLength", 1.0F, 1.4, 0.8F, 0.0F));
        h.assertTrue(lanceIdle == 0F && lanceBurn > 4.5F,
            "AC6 Mach-diamond thruster lances roar past 4.5m at full burn: " + lanceBurn);
        h.assertTrue(f(call("singularityVoidStrength", 0.0F)) == 0F && f(call("singularityVoidStrength", 0.9F)) > 0.95F,
            "Singularity Event Horizon dark-core inversion activates exclusively in Metric Slipstream");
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
