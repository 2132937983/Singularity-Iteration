// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.armory.WingmanRig;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Pure-math full-body flight kinematics &amp; action choreography rules (Direction 2):
 * <ul>
 *   <li><b>Coordinated High-G Turning Dynamics</b>: helmet visor leads into the turn apex &amp; counter-levels toward
 *       the turn horizon, chest twists around the waist ({@link #waistCompensation}), inside arm deploys as a vectoring
 *       aerodynamic vane while outside arm tucks aft, and legs follow with lagged G-load knee-tuck &amp; whip.</li>
 *   <li><b>Cobra Reverse-Thrust Air-Brake &amp; Inertial Settle</b>: high-speed braking whips the flyer from forward
 *       cruise through vertical into a {@code -18.5 deg} Cobra lean-back sky-skid, aiming both open palms &amp; 3D
 *       shock domes dead-level into the oncoming airflow, then fires an underdamped inertial settle spring on stop.</li>
 *   <li><b>Graviton Collapse Slam 3-Phase Choreography</b>: mid-air coiled charge &rarr; steep {@code +152 deg}
 *       overhead-strike meteor dive &rarr; ground-planted deep superhero/mecha impact crouch &amp; hydraulic rise.</li>
 * </ul>
 *
 * <p>Kept free of client-only classes so headless GameTests can verify every kinematic invariant offline.
 */
public final class FlightPoseRules {
    private FlightPoseRules() {}

    /** Duration (seconds) of the mid-air coiled anticipation phase at the start of Graviton Collapse Slam. */
    public static final float SLAM_COIL_SECONDS = 0.16F;
    /** Duration (seconds) of the ground-planted heavy impact crouch &amp; hydraulic rise after Slam touchdown. */
    public static final float SLAM_LAND_SECONDS = 0.85F;
    /** Cobra reverse-thrust torso pitch angle (degrees, negative = leaning back with boots braced forward) at level look. */
    public static final float COBRA_BRAKE_PITCH_DEG = -18.5F;

    /** Whole-body maneuver transform target (degrees &amp; vertical shift in blocks) applied around body midpoint. */
    public record WholeBody(float pitchDeg, float rollDeg, float yShiftBlocks) {}

    /** Damped harmonic spring state {angleDeg, velocityDegPerSec} for stop-to-hover inertial overshoot &amp; settle. */
    public record SpringState(float angleDeg, float velDegPerSec) {}

    /** Full input snapshot for {@link #computeWholeBody} and {@link #computeRigPose}. */
    public record PoseInput(
        float cruise,
        float giantWing,
        float slipBlend,
        float gather,
        float brakeFlare,
        float settleAngleDeg,
        float hoverLeanDeg,
        float lookPitchDeg,
        float forwardStick,
        float sideStick,
        float climbBpt,
        float turnNorm,
        float turnLag,
        float timeSec,
        boolean slamming,
        float slamDiveSec,
        float slamLandTimerSec
    ) {}

    /**
     * Advances the underdamped stop-to-hover inertial settle spring by {@code dtSec} (frame-rate independent).
     *
     * <p>Natural frequency {@code omega = 13.5 rad/s}, damping ratio {@code zeta = 0.40} (~1.5 crisp inertial rocks
     * over 0.55 s before coming to rest).
     */
    public static SpringState stepSettleSpring(float angleDeg, float velDegPerSec, float dtSec) {
        if (!Float.isFinite(angleDeg) || !Float.isFinite(velDegPerSec)) return new SpringState(0F, 0F);
        if (!Float.isFinite(dtSec) || dtSec <= 0F) return new SpringState(angleDeg, velDegPerSec);
        float dt = Math.min(0.1F, dtSec);
        int steps = Math.max(1, (int) Math.ceil(dt / 0.008F));
        float h = dt / steps;
        float omega = 13.5F;
        float twoZetaOmega = 2.0F * 0.40F * omega;
        float omegaSq = omega * omega;
        float x = angleDeg;
        float v = velDegPerSec;
        for (int i = 0; i < steps; i++) {
            float a = -omegaSq * x - twoZetaOmega * v;
            v += a * h;
            x += v * h;
        }
        if (Math.abs(x) < 0.02F && Math.abs(v) < 0.08F) return new SpringState(0F, 0F);
        return new SpringState(clamp(x, -26F, 26F), clamp(v, -240F, 240F));
    }

    /** Forward inertial pitch velocity impulse (deg/s) injected when high-speed Cobra Air-Brake finishes into hover. */
    public static float brakeSettleImpulse(float peakFlare) {
        float f = clamp01(peakFlare);
        return f < 0.20F ? 0F : (85.0F + 195.0F * f);
    }

    /** Normalized 0..1 compression envelope of the Phase C ground-planted Slam impact crouch at {@code landTimerSec} remaining. */
    public static float slamCrouchEnvelope(float landTimerSec) {
        if (!Float.isFinite(landTimerSec) || landTimerSec <= 0F) return 0F;
        float elapsed = clamp(SLAM_LAND_SECONDS - landTimerSec, 0F, SLAM_LAND_SECONDS);
        // Fast 0.07s impact compression -> heavy shock hold until 0.28s -> smooth hydraulic S-curve rise to 0.85s
        float attack = FlightVfxRules.smoothstep(0.0F, 0.07F, elapsed);
        float release = 1.0F - FlightVfxRules.smoothstep(0.28F, SLAM_LAND_SECONDS, elapsed);
        return clamp01(attack * release);
    }

    /**
     * Computes whole-body target pitch (deg), roll (deg), and vertical hover heave (blocks) for {@code RenderPlayerEvent.Pre}.
     */
    public static WholeBody computeWholeBody(PoseInput in, float flightTransition) {
        float t = clamp01(flightTransition);
        float cruise = clamp01(in.cruise);
        float flare = clamp01(in.brakeFlare);
        float turn = clamp(in.turnNorm, -1F, 1F);

        // 1. Hover baseline + inertial stop-settle pitch rock
        float hoverPitch = in.hoverLeanDeg + in.settleAngleDeg * (1.0F - 0.65F * cruise);
        float hoverRoll = -clamp(in.sideStick, -1F, 1F) * 10.5F;

        // 2. Cruise: 78 deg athletic assault lean in Stage 2 -> full 90 deg supersonic spear past Phase Breach,
        //    pulling slightly into banked G-turns, whipping all the way to -18.5 deg Cobra lean-back on Air-Brake!
        float baseCruisePitch = lerp(clamp01(in.giantWing), 78.0F, 90.0F) + in.lookPitchDeg
            - 5.5F * Math.abs(turn) * (1.0F - flare)
            - 11.0F * clamp01(in.gather) * (1.0F - flare);
        float cobraPitch = COBRA_BRAKE_PITCH_DEG + 0.30F * in.lookPitchDeg + 0.45F * in.settleAngleDeg;
        float cruisePitch = lerp(flare, baseCruisePitch, cobraPitch);

        float rawBank = clamp(-turn * 64.0F, -64.0F, 64.0F);
        float cruiseRoll = rawBank * (1.0F - 0.80F * flare);

        float pitch = lerp(cruise, hoverPitch, cruisePitch) * t;
        float roll = lerp(cruise, hoverRoll, cruiseRoll) * t;

        // 3. Graviton Collapse Slam Phases A & B: coiled mid-air charge (-18 deg) -> +62 deg Heavy Meteor Drop-Punch Plunge!
        if (in.slamming) {
            float diveT = FlightVfxRules.smoothstep(0.05F, 0.16F, Math.max(0F, in.slamDiveSec));
            float coilT = FlightVfxRules.smoothstep(0.0F, 0.05F, Math.max(0F, in.slamDiveSec)) * (1.0F - diveT);
            float slamPitch = lerp(diveT, -18.0F * coilT, 62.0F);
            float slamRoll = lerp(diveT, -6.0F * coilT, 9.0F);
            float slamBlend = FlightVfxRules.smoothstep(0.0F, 0.04F, Math.max(0F, in.slamDiveSec));
            pitch = lerp(slamBlend, pitch, slamPitch);
            roll = lerp(slamBlend, roll, slamRoll);
        }

        // 4. Graviton Slam Phase C touchdown: snap whole-body rotation upright onto the ground plane so the crouched rig plants cleanly
        float crouch = slamCrouchEnvelope(in.slamLandTimerSec);
        if (crouch > 0.001F) {
            float uprightLock = clamp01(crouch * 1.35F);
            pitch *= (1.0F - uprightLock);
            roll *= (1.0F - uprightLock);
        }

        float h = (float) Math.sin(in.timeSec * 1.7);
        float heave = (h * h * h * 0.35F + h * 0.65F) * 0.055F * (1.0F - cruise) * (1.0F - crouch) * t;
        return new WholeBody(pitch, roll, heave);
    }

    /**
     * Exact neck-pivot translation offset (model pixels) that makes {@code BODY} rotate around the waist {@code (0, 12, 0)}
     * instead of detaching from the hip joint when pitching, twisting, or leaning.
     */
    public static Vector3f waistCompensation(float bodyXRot, float bodyYRot, float bodyZRot) {
        Matrix3f r = new Matrix3f().rotationZYX(bodyZRot, bodyYRot, bodyXRot);
        Vector3f rotatedWaist = r.transform(new Vector3f(0F, 12F, 0F));
        return new Vector3f(-rotatedWaist.x, 12F - rotatedWaist.y, -rotatedWaist.z);
    }

    /**
     * Computes the full 7-bone hierarchical rig pose ({@link WingmanRig#flatten}) in vanilla model coordinates.
     */
    public static WingmanRig.Part[] computeRigPose(PoseInput in, float vanillaHeadYawRad, float vanillaHeadPitchRad) {
        float[][] rot = new float[WingmanRig.BONES][3];
        float[][] pos = new float[WingmanRig.BONES][3];

        float cruise = clamp01(in.cruise);
        float flare = clamp01(in.brakeFlare);
        float wing = clamp01(in.giantWing);
        float slip = clamp01(in.slipBlend);
        float gather = clamp01(in.gather) * cruise * (1.0F - flare);
        float turn = clamp(in.turnNorm, -1F, 1F);
        float lag = clamp(in.turnLag, -1F, 1F);
        float turnR = Math.max(0F, turn), turnL = Math.max(0F, -turn);
        float lagR = Math.max(0F, lag), lagL = Math.max(0F, -lag);
        float f = clamp(in.forwardStick, -1F, 1F);
        float s = clamp(in.sideStick, -1F, 1F);
        float settleRad = (float) Math.toRadians(in.settleAngleDeg);

        float jx = (float) Math.sin(in.timeSec * 9.1) * 0.020F;
        float jz = (float) Math.sin(in.timeSec * 7.3 + 1.0) * 0.016F;

        // ---------------- 1. BODY (waist-pivoted twist lead, bank arch, & Cobra brace)
        float hoverBodyX = 0.04F + 0.25F * settleRad;
        float hoverBodyY = -s * 0.08F;
        float hoverBodyZ = -s * 0.05F;

        float cruiseBodyX = (-0.06F - 0.08F * Math.abs(turn) + 0.14F * gather) * (1.0F - flare) + (-0.08F + 0.22F * settleRad) * flare;
        float cruiseBodyY = turn * 0.28F * (1.0F - flare);
        float cruiseBodyZ = -turn * 0.11F * (1.0F - flare);

        float bx = lerp(cruise, hoverBodyX, cruiseBodyX);
        float by = lerp(cruise, hoverBodyY, cruiseBodyY);
        float bz = lerp(cruise, hoverBodyZ, cruiseBodyZ);

        // ---------------- 2. HEAD (turn-apex gaze lead + horizon counter-roll + Cobra level glare)
        float hoverHeadX = clamp(vanillaHeadPitchRad, -0.9F, 0.9F) - 0.20F * settleRad;
        float hoverHeadY = clamp(vanillaHeadYawRad, -1.1F, 1.1F) - hoverBodyY * 0.5F;
        float hoverHeadZ = s * 0.05F;

        float supineLook = lerp(wing, -1.06F, -1.25F) - 0.15F * Math.abs(turn);
        float cobraHeadX = 0.30F - 0.18F * settleRad; // compensates -18.5 deg Cobra lean-back so eyes lock straight ahead!
        float cruiseHeadX = lerp(flare, supineLook, cobraHeadX);
        float cruiseHeadY = turn * 0.36F * (1.0F - flare);
        float cruiseHeadZ = turn * 0.24F * (1.0F - flare);

        float hx = lerp(cruise, hoverHeadX, cruiseHeadX);
        float hy = lerp(cruise, hoverHeadY, cruiseHeadY);
        float hz = lerp(cruise, hoverHeadZ, cruiseHeadZ);

        // ---------------- 3. ARMS (poised hover -> swept V-cruise + turn control vanes -> Cobra forward shock-dome brace)
        float open = clamp(1.0F - in.climbBpt * 2.4F, 0.65F, 1.28F);
        float hoverRx = 0.06F + 0.50F * f - 0.42F * settleRad + jx;
        float hoverLx = 0.04F + 0.50F * f - 0.42F * settleRad - jx;
        float hoverRz = (0.30F + 0.44F * Math.max(s, 0F) - 0.14F * Math.max(-s, 0F)) * open + jz;
        float hoverLz = -(0.32F + 0.44F * Math.max(-s, 0F) - 0.14F * Math.max(s, 0F)) * open - jz;

        float baseSweepX = lerp(Math.max(wing, slip), 0.28F, 0.38F) - 0.48F * gather;
        float baseOutZ = lerp(Math.max(wing, slip), 0.22F, 0.16F) + 0.16F * gather;

        // Inside arm sweeps open & slightly forward as an active aerodynamic vane; outside arm tucks aft into slipstream
        float cruiseRx = baseSweepX - 0.32F * turnR + 0.22F * turnL + jx * 0.35F;
        float cruiseLx = baseSweepX - 0.32F * turnL + 0.22F * turnR - jx * 0.35F;
        float cruiseRy = 0.14F + 0.42F * turnR - 0.10F * turnL;
        float cruiseLy = -(0.14F + 0.42F * turnL - 0.10F * turnR);
        float cruiseRz = Math.max(0.07F, baseOutZ + 0.72F * turnR - 0.10F * turnL + 0.26F * Math.max(s, 0F));
        float cruiseLz = -Math.max(0.07F, baseOutZ + 0.72F * turnL - 0.10F * turnR + 0.26F * Math.max(-s, 0F));

        float rx = lerp(cruise, hoverRx, cruiseRx);
        float lx = lerp(cruise, hoverLx, cruiseLx);
        float ry = lerp(cruise, 0.10F, cruiseRy);
        float ly = lerp(cruise, -0.10F, cruiseLy);
        float rz = lerp(cruise, hoverRz, cruiseRz);
        float lz = lerp(cruise, hoverLz, cruiseLz);

        if (flare > 0.004F) {
            // -18.5 deg Cobra torso + (-0.08 rad torso brace) + (-1.18 rad arm pitch) = -90.7 deg -> forearms & palm shock domes aim DEAD AHEAD!
            rx = lerp(flare, rx, -1.18F - 0.25F * settleRad);
            lx = lerp(flare, lx, -1.18F - 0.25F * settleRad);
            ry = lerp(flare, ry, -0.20F);
            ly = lerp(flare, ly, 0.20F);
            rz = lerp(flare, rz, 0.40F);
            lz = lerp(flare, lz, -0.40F);
        }

        // ---------------- 4. LEGS (asymmetric weightless hover -> lagged high-G turn knee-tuck -> Cobra forward sky-skid)
        // Hover: subtle asymmetric raised-knee mecha float (right knee subtly tucked, left leg relaxed)
        float hoverRlegX = -0.15F + 0.24F * Math.max(f, 0F) + 0.18F * settleRad;
        float hoverLlegX = 0.12F + 0.20F * Math.max(f, 0F) + 0.14F * settleRad;
        float hoverRlegZ = 0.07F, hoverLlegZ = -0.06F;
        float hoverRlegPy = -1.05F, hoverRlegPz = -0.85F;
        float hoverLlegPy = 0.0F, hoverLlegPz = 0.15F;

        // Cruise: staggered aerodynamic trail + lagged G-load knee tuck on the inside of the turn & whip on the outside!
        float cruiseRlegX = 0.11F - 0.35F * gather - 0.36F * lagR + 0.20F * lagL;
        float cruiseLlegX = -0.04F - 0.30F * gather - 0.36F * lagL + 0.20F * lagR;
        float cruiseRlegY = 0.14F * lagR;
        float cruiseLlegY = -0.14F * lagL;
        float cruiseRlegZ = 0.04F + 0.18F * lagR + 0.05F * lagL;
        float cruiseLlegZ = -(0.04F + 0.18F * lagL + 0.05F * lagR);
        float cruiseRlegPy = -1.35F * lagR - 1.2F * gather;
        float cruiseRlegPz = -1.25F * lagR - 1.1F * gather;
        float cruiseLlegPy = -0.40F - 1.35F * lagL - 1.0F * gather;
        float cruiseLlegPz = -0.35F - 1.25F * lagL - 1.0F * gather;

        float rlx = lerp(cruise, hoverRlegX, cruiseRlegX);
        float llx = lerp(cruise, hoverLlegX, cruiseLlegX);
        float rly = lerp(cruise, 0.04F, cruiseRlegY);
        float lly = lerp(cruise, -0.03F, cruiseLlegY);
        float rlz = lerp(cruise, hoverRlegZ, cruiseRlegZ);
        float llz = lerp(cruise, hoverLlegZ, cruiseLlegZ);
        float rlPy = lerp(cruise, hoverRlegPy, cruiseRlegPy);
        float rlPz = lerp(cruise, hoverRlegPz, cruiseRlegPz);
        float llPy = lerp(cruise, hoverLlegPy, cruiseLlegPy);
        float llPz = lerp(cruise, hoverLlegPz, cruiseLlegPz);
        float rlPx = 0F, llPx = 0F;

        if (flare > 0.004F) {
            // Asymmetric forward sky-skid boots digging into the oncoming air!
            rlx = lerp(flare, rlx, -0.62F);
            llx = lerp(flare, llx, -0.36F);
            rly = lerp(flare, rly, 0.10F);
            lly = lerp(flare, lly, -0.08F);
            rlz = lerp(flare, rlz, 0.22F);
            llz = lerp(flare, llz, -0.20F);
            rlPy = lerp(flare, rlPy, -1.35F);
            rlPz = lerp(flare, rlPz, -1.85F);
            llPy = lerp(flare, llPy, -0.45F);
            llPz = lerp(flare, llPz, -0.75F);
        }

        // ---------------- 5. GRAVITON COLLAPSE SLAM 3-Phase Override (A: Coiled Charge -> B: Heavy Drop-Punch Plunge -> C: Impact Crouch)
        if (in.slamming) {
            float diveT = FlightVfxRules.smoothstep(0.05F, 0.16F, Math.max(0F, in.slamDiveSec));
            float slamBlend = FlightVfxRules.smoothstep(0.0F, 0.04F, Math.max(0F, in.slamDiveSec));

            // Phase A (Mid-Air Coil) -> Phase B (+62 deg Heavy Meteor Drop-Punch Plunge: right fist driving down, left knee tucked high!)
            bx = lerp(slamBlend, bx, lerp(diveT, -0.22F, 0.18F));
            by = lerp(slamBlend, by, lerp(diveT, 0.30F, -0.32F));
            bz = lerp(slamBlend, bz, lerp(diveT, -0.06F, 0.08F));

            hx = lerp(slamBlend, hx, lerp(diveT, 0.20F, -0.46F));
            hy = lerp(slamBlend, hy, lerp(diveT, -0.24F, 0.28F));
            hz = lerp(slamBlend, hz, 0F);

            // Right strike fist cocks high back (+0.78) then drives downward ahead (-1.42) into the plunge!
            rx = lerp(slamBlend, rx, lerp(diveT, 0.78F, -1.42F));
            ry = lerp(slamBlend, ry, lerp(diveT, 0.34F, -0.20F));
            rz = lerp(slamBlend, rz, lerp(diveT, 0.56F, 0.18F));

            // Left stabilizer arm guards forward (-0.92) then flares wide high-aft (+0.68, z=-0.72)!
            lx = lerp(slamBlend, lx, lerp(diveT, -0.92F, 0.68F));
            ly = lerp(slamBlend, ly, lerp(diveT, -0.20F, 0.20F));
            lz = lerp(slamBlend, lz, lerp(diveT, -0.36F, -0.72F));

            // Asymmetric mecha drop-knee silhouette: left knee tucked high (-0.72), right leg extended aft (+0.28)!
            rlx = lerp(slamBlend, rlx, lerp(diveT, -0.78F, 0.28F));
            llx = lerp(slamBlend, llx, lerp(diveT, -0.72F, -0.68F));
            rlz = lerp(slamBlend, rlz, lerp(diveT, 0.16F, 0.14F));
            llz = lerp(slamBlend, llz, lerp(diveT, -0.16F, -0.18F));
            rlPy = lerp(slamBlend, rlPy, lerp(diveT, -2.4F, -0.2F));
            rlPz = lerp(slamBlend, rlPz, lerp(diveT, -2.1F, 0.6F));
            llPy = lerp(slamBlend, llPy, lerp(diveT, -2.1F, -2.3F));
            llPz = lerp(slamBlend, llPz, lerp(diveT, -1.8F, -2.1F));
        }

        float crouch = slamCrouchEnvelope(in.slamLandTimerSec);
        if (crouch > 0.001F) {
            // Phase C: Deep Three-Point Mecha / Superhero Impact Crouch + Hydraulic Power-Rise!
            pos[WingmanRig.ROOT][1] = 4.6F * crouch; // lowers torso & head by 4.6 model pixels (~0.29 blocks)

            bx = lerp(crouch, bx, 0.52F);
            by = lerp(crouch, by, -0.36F);
            bz = lerp(crouch, bz, 0.08F);

            // Child of BODY (+0.52): local hx = -0.64 -> world -0.12 rad (-7 deg chin-up fierce forward glare!)
            hx = lerp(crouch, hx, -0.64F);
            hy = lerp(crouch, hy, 0.36F);
            hz = lerp(crouch, hz, -0.06F);

            // Child of BODY (+0.52): local rx = -0.46 -> world +0.06 rad (right fist punched STRAIGHT VERTICALLY DOWN toward crater!)
            rx = lerp(crouch, rx, -0.46F);
            ry = lerp(crouch, ry, -0.18F);
            rz = lerp(crouch, rz, 0.12F);

            // Left arm swept dramatically high & wide outward as an anime/mecha shock-brace wing!
            lx = lerp(crouch, lx, 0.58F);
            ly = lerp(crouch, ly, 0.24F);
            lz = lerp(crouch, lz, -0.96F);

            // Wide ground-planted knee-bent shock stance (pos[LEG][1] = -3.5 keeps soles flush on y=24 ground without sinking!)
            llx = lerp(crouch, llx, -0.38F);
            lly = lerp(crouch, lly, -0.14F);
            llz = lerp(crouch, llz, -0.24F);
            llPx = lerp(crouch, llPx, 0.65F);
            llPy = lerp(crouch, llPy, -3.55F);
            llPz = lerp(crouch, llPz, -2.75F);

            rlx = lerp(crouch, rlx, 0.44F);
            rly = lerp(crouch, rly, 0.16F);
            rlz = lerp(crouch, rlz, 0.26F);
            rlPx = lerp(crouch, rlPx, -0.65F);
            rlPy = lerp(crouch, rlPy, -3.35F);
            rlPz = lerp(crouch, rlPz, 2.05F);
        }

        rot[WingmanRig.BODY] = new float[]{bx, by, bz};
        Vector3f waistComp = waistCompensation(bx, by, bz);
        pos[WingmanRig.BODY] = new float[]{waistComp.x, waistComp.y, waistComp.z};

        rot[WingmanRig.HEAD] = new float[]{hx, hy, hz};
        rot[WingmanRig.RIGHT_ARM] = new float[]{rx, ry, rz};
        rot[WingmanRig.LEFT_ARM] = new float[]{lx, ly, lz};

        rot[WingmanRig.RIGHT_LEG] = new float[]{rlx, rly, rlz};
        pos[WingmanRig.RIGHT_LEG] = new float[]{rlPx, rlPy, rlPz};
        rot[WingmanRig.LEFT_LEG] = new float[]{llx, lly, llz};
        pos[WingmanRig.LEFT_LEG] = new float[]{llPx, llPy, llPz};

        return WingmanRig.flatten(rot, pos);
    }

    private static float lerp(float t, float a, float b) {
        return a + (b - a) * t;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float clamp01(float v) {
        return Math.max(0F, Math.min(1F, v));
    }
}
