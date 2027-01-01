// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import static com.miophas.singularity_iteration.common.armory.WingmanMoves.BODY;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.LEFT_ARM;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.LEFT_LEG;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.RIGHT_ARM;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.RIGHT_LEG;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.ROLL;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.TILT;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.UP;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.WRIST;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.clamp;
import static com.miophas.singularity_iteration.common.armory.WingmanMoves.ease;

import java.util.Arrays;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.434: how a Wingman carries itself whenever it does not strike: in the air, on its feet, with each kind of weapon. Pure
 * math, for the client and the tests; it needs no other mod.
 *
 * <p>A few whole-body poses in the numbers of {@link WingmanMoves} (a hover, a cruise, a dash, a brake, a climb, a crouch, ...) are
 * mixed by what the Wingman does now ({@link #target}). Nothing is played: every number hangs on a spring ({@link Body#step}), the
 * body stiff, the arms and the legs looser, so a start whips the limbs back, a stop throws them forward, and a pose settles past
 * its place and back. A shot, a boost and a blow are pushes on those springs ({@link Body#push}). What repeats fast (steps, breath)
 * and what must point somewhere (the eyes, an aimed weapon) is laid on after the springs ({@link #parts}).
 *
 * <p>0.1.11.445: what drives it shows in how it moves ({@link #flavour}). Thrust has to point somewhere: a suit with the propulsion core
 * throws its whole body into every change and rolls out of the way. A gravity core lets the suit fall to where it goes: it hardly
 * leans, does not brace against a stop, and its limbs hang as in free fall. On light alone it glides: broad, banked, arms out.
 */
public final class WingmanBearing {
    private WingmanBearing() {}

    /**
     * What a pose here has beyond {@link WingmanMoves}: how much both arms aim and where to (each as the turns of an arm against the
     * line of sight), how much it stands on its feet, the swing of its steps, how far the body is drawn out, how far the eyes go down.
     */
    public static final int AIM = WingmanMoves.SIZE, AIM_RIGHT = AIM + 1, AIM_LEFT = AIM + 4, GROUND = AIM + 7, GAIT = AIM + 8, STRETCH = AIM + 9, LOOK = AIM + 10,
        /** 0.1.11.450: how much nobody holds the head up. */
        LIMP = AIM + 11;
    public static final int SIZE = AIM + 12;

    /** What a Wingman does now. Speeds are blocks per tick in its own frame, angles degrees, times ticks. */
    public static final class Sense {
        public float time, ahead, right, up, push, turn, combat, brace;
        /** 0 in the air, 1 set down; on foot it also walks. */
        public float landed;
        public boolean foot, onFloor, heavy, check;
        public float pace, touched = 99, boosted = 99, shot = 99, cooldown = 20;
        public WingmanHold hold = WingmanHold.EMPTY;
        /** On foot with a gun: 0 in the open, else in cover, and the side it leans out to (1 left, 2 right). */
        public int cover;
        /** The off hand holds up a shield; the weapon is in the left hand. */
        public boolean shield, left;
        /** 0.1.11.450: what it does for another, or what is done for it: {@link #FREE} or one of the words after it. */
        public int plight;
        /** 0.1.11.450: how worn its parts are, 0 to 1 ({@code mind.Frame}): the thrusters of both sides, the core, the weapon arm, the eyes. */
        public float wornLeft, wornRight, wornCore, wornArms, wornEyes;
        /** What drives it: {@link #PLAIN}, {@link #SOLAR}, {@link #THRUST} or {@link #GRAVITY}. */
        public int core;
    }

    private static float[] pose(float tilt, float[] body, float[] right, float[] left, float[] rightLeg, float[] leftLeg, float up, float wrist) {
        return Arrays.copyOf(WingmanMoves.pose(tilt, body, right, left, rightLeg, leftLeg, 0, up, wrist, 0), SIZE);
    }

    private static float[] v(float x, float y, float z) { return new float[]{x, y, z}; }

    // ---- the poses: tilt, body, weapon arm, other arm, the leg on the weapon's side, the other leg, up, wrist

    private static final float[]
        HOVER = pose(3, v(-4, 14, 0), v(12, 0, 18), v(6, 0, -22), v(12, 0, 4), v(-28, 0, -5), 0, 34),
        CRUISE = pose(36, v(-5, 10, 0), v(34, 0, 16), v(22, 0, -24), v(22, 0, 3), v(-18, 0, -4), 0, 46),
        DASH = pose(66, v(-8, 10, 0), v(56, 0, 14), v(46, 0, -20), v(22, 0, 2), v(0, 0, -3), 0, 72),
        PRONE = pose(82, v(-8, 0, 0), v(12, 0, 9), v(12, 0, -9), v(6, 0, 2), v(-2, 0, -2), 0, 88),
        COIL = pose(16, v(30, -12, 0), v(-26, 0, 22), v(-44, 0, -26), v(-78, 0, 6), v(-46, 0, -6), 0, 16),
        BRAKE = pose(-32, v(-8, -16, 0), v(-34, 0, 48), v(-58, 0, -50), v(-62, 0, 9), v(-28, 0, -9), 0, 6),
        BACK = pose(-24, v(18, 0, 0), v(-22, 0, 16), v(-30, 0, -20), v(-32, 0, 4), v(-6, 0, -5), 0, 10),
        CLIMB = pose(-7, v(-12, 6, 0), v(24, 0, 8), v(24, 0, -9), v(14, 0, 1), v(4, 0, -2), 0, 76),
        SINK = pose(-4, v(6, 10, 0), v(-10, 0, 40), v(-14, 0, -44), v(-8, 0, 8), v(-34, 0, -9), 0, 22),
        STAND = pose(0, v(0, 12, 0), v(-6, 0, 9), v(3, 0, -8), v(7, 0, 5), v(-9, 0, -5), 0, 38),
        SHIFTED = pose(0, v(-2, -10, 0), v(4, 0, 10), v(-4, 0, -7), v(-9, 0, 6), v(7, 0, -4), 0, 44),
        TOUCH = pose(6, v(28, -8, 0), v(28, 0, 28), v(-18, 0, -36), v(-54, 0, 8), v(36, 0, -8), -0.08F, 30),
        KNEEL = pose(10, v(38, -10, 0), v(38, 0, 36), v(-34, 10, -14), v(-78, 0, 10), v(54, 0, -8), -0.12F, 40),
        BRACED = pose(12, v(28, 0, 0), v(46, 0, 14), v(42, 0, -16), v(-44, 0, 6), v(26, 0, -6), -0.06F, 56),
        WALK = pose(4, v(2, 6, 0), v(-8, 0, 10), v(2, 0, -8), v(0, 0, 3), v(0, 0, -3), 0, 36),
        RUN = pose(20, v(4, 10, 0), v(48, 0, 16), v(16, 0, -14), v(0, 0, 2), v(0, 0, -2), 0, 64),
        SKATE = pose(26, v(10, 12, 0), v(52, 0, 18), v(30, 0, -36), v(-40, 0, 8), v(36, 0, -6), -0.02F, 66),
        CHECK = pose(4, v(10, -10, 0), v(-10, 0, 10), v(-84, 46, 0), v(7, 0, 5), v(-9, 0, -5), 0, 38),
        CROUCH = pose(12, v(24, 12, 0), v(-58, -20, 0), v(-52, 36, 0), v(-72, 0, 8), v(48, 0, -8), -0.1F, 0),
        READY = Arrays.copyOf(WingmanMoves.GUARD, SIZE);

    /**
     * 0.1.11.450: what is told by the body alone. It falls and nothing drives it; it hangs on the line of another; it has another on its
     * line; it dives after somebody who falls; it holds its owner in its arms; it gives charge to somebody beside it; it sits
     * where it was set down, until its core runs.
     */
    public static final int FREE = 0, FALLS = 1, HANGS = 2, HAULS = 3, DIVES = 4, CRADLES = 5, GIVES = 6, SITS = 7;
    private static final float[]
        WINDBLOWN = pose(62, v(-16, 0, 0), v(98, 0, 38), v(76, 0, -52), v(44, 0, 13), v(66, 0, -9), 0, 20),
        HANGING = pose(34, v(20, 6, 0), v(-46, 0, 5), v(-54, 0, -9), v(-24, 0, 4), v(-40, 0, -7), 0, 30),
        HAULING = pose(-6, v(-6, 12, 0), v(10, 0, 6), v(-24, 0, -58), v(-46, 0, 7), v(-14, 0, -8), 0, 30),
        REACHING = pose(0, v(-10, 0, 0), v(-164, 0, 13), v(-158, 0, -15), v(10, 0, 3), v(-6, 0, -3), 0, 20),
        CRADLING = pose(4, v(-6, 0, 0), v(-140, 14, 0), v(-140, -14, 0), v(-42, 0, 7), v(-12, 0, -6), 0, 10),
        SITTING = pose(16, v(34, 0, 0), v(-34, 0, 6), v(-22, 0, -8), v(-80, 0, 7), v(56, 0, -7), -0.14F, 0),
        GIVING = pose(2, v(0, -16, 0), v(4, 0, 14), v(-82, 16, 0), v(2, 0, 4), v(-26, 0, -5), 0, 34);

    public static final int PLAIN = 0, SOLAR = 1, THRUST = 2, GRAVITY = 3;
    private static final float[] FALLING = pose(6, v(3, 8, 0), v(-16, 0, 36), v(-12, 0, -40), v(-16, 0, 8), v(-38, 0, -9), 0, 20),
        GLIDING = pose(34, v(-9, 8, 0), v(18, 0, 38), v(12, 0, -44), v(16, 0, 4), v(-6, 0, -5), 0, 40);

    /** The speeds at which it cruises, dashes and lies in its flight, and those at which it walks, runs and skates on its thrusters. */
    static final float CRUISES = 0.34F, DASHES = 0.9F, LIES_FROM = 1.5F, LIES = 2.5F, WALKS = 0.12F, RUNS = 0.32F, SKATES = 0.5F;
    /** Degrees it turns on the spot in one cycle of small steps. */
    private static final float TURN_CYCLE = 70;

    private static void mix(float[] a, float[] b, float k) {
        if (k > 0) for (int i = 0; i < SIZE; i++) a[i] += (b[i] - a[i]) * Math.min(1, k);
    }

    private static void turn(float[] p, int at, float x, float y, float z, float k) {
        p[at] += (x - p[at]) * k;
        p[at + 1] += (y - p[at + 1]) * k;
        p[at + 2] += (z - p[at + 2]) * k;
    }

    /** The pose for what it does now, before the springs. */
    public static float[] target(Sense s) {
        if (s.plight == SITS) { float[] p = SITTING.clone(); p[GROUND] = p[LIMP] = 1; return p; }
        if (s.plight == FALLS || s.plight == HANGS) return limp(s);
        float[] p = air(s);
        float down = s.foot ? s.onFloor ? 1 : 0 : clamp(s.landed);
        if (down > 0) mix(p, ground(s), down);
        p[GROUND] = down;
        hands(p, s);
        if (s.plight != FREE) helps(p, s);
        worn(p, s, 1 - down);
        return p;
    }

    /** Nobody is at home in it: the wind of its fall, or what pulls it, moves it. */
    private static float[] limp(Sense s) {
        float[] p = (s.plight == HANGS ? HANGING : WINDBLOWN).clone();
        if (s.plight == HANGS) {   // a weight on a line: it stays behind every change of what it hangs on
            p[TILT] += Mth.clamp(s.push * 190, -26, 26) + 5 * Mth.sin(s.time * 0.11F);
            p[ROLL] += Mth.clamp(s.turn * 1.6F, -18, 18) + 6 * Mth.sin(s.time * 0.083F + 1);
        } else {
            p[TILT] += 38 * Mth.sin(s.time * 0.17F);
            p[ROLL] += 34 * Mth.sin(s.time * 0.12F + 0.7F);
            // the faster it falls, the more the limbs stream up behind it
            float still = 1 - clamp(-s.up / 0.7F);
            turn(p, RIGHT_ARM, -20, 0, 26, 0.8F * still);
            turn(p, LEFT_ARM, -14, 0, -30, 0.8F * still);
            turn(p, RIGHT_LEG, -12, 0, 6, 0.8F * still);
            turn(p, LEFT_LEG, 4, 0, -6, 0.8F * still);
        }
        p[LIMP] = 1;
        return p;
    }

    /** What it does for another, over how it flies. */
    private static void helps(float[] p, Sense s) {
        float tilt = p[TILT], roll = p[ROLL];
        switch (s.plight) {
            case HAULS -> {        // the load is on one arm: it leans back against it, and over to that side
                mix(p, HAULING, 0.9F);
                p[TILT] = 0.45F * tilt + HAULING[TILT];
                p[ROLL] = 0.5F * roll + (s.left ? -9 : 9);
                p[STRETCH] = 0.03F;
            }
            case DIVES -> {        // head first the way it goes, both arms out for them
                float fast = Mth.sqrt(s.ahead * s.ahead + s.up * s.up), k = clamp((fast - 0.15F) / 0.5F);
                mix(p, REACHING, 0.4F + 0.6F * k);
                p[TILT] = Mth.lerp(k, tilt, Mth.clamp((float) Math.toDegrees(Math.atan2(Math.max(0, s.ahead), s.up)), 24, 158));
                p[ROLL] = roll * 0.4F;
            }
            case CRADLES -> {      // under them, the arms up round them, the legs ahead for the push
                mix(p, CRADLING, 1);
                p[ROLL] = 0.3F * roll;
            }
            case GIVES -> {        // turned to them, a hand on them
                mix(p, GIVING, 0.8F);
                p[TILT] = 0.6F * tilt;
                p[ROLL] = 0.6F * roll;
            }
            default -> { }
        }
        p[AIM] = 0;
    }

    /**
     * What is broken shows in how it flies, without a word: it hangs to the side whose thruster is weak and jerks when that one cuts
     * out; a weak core lets it sag between two pushes; a broken arm hangs and shakes; eyes that fail look for their picture.
     */
    private static void worn(float[] p, Sense s, float air) {
        float side = s.wornRight - s.wornLeft, weak = Math.max(s.wornLeft, s.wornRight);
        if (weak > 0.15F) {
            float cut = cough(s.time, weak);
            p[ROLL] += air * (18 * side + Math.signum(side) * 13 * cut);
            p[TILT] -= air * 5 * weak * cut;
            p[UP] -= air * 0.05F * weak * cut;
            // the leg of the weak side drags
            boolean right = side > 0;
            int leg = right != s.left ? RIGHT_LEG : LEFT_LEG;
            turn(p, leg, -34, 0, leg == RIGHT_LEG ? 9 : -9, 0.55F * Math.min(1, Math.abs(side)));
        }
        if (s.wornCore > 0.15F) {
            float dip = clamp(Mth.sin(s.time * 0.16F) * 2.4F - 1.3F);
            p[BODY] += 13 * s.wornCore;
            p[UP] -= 0.09F * s.wornCore * dip * air;
            p[TILT] += 6 * s.wornCore * dip * air;
        }
        if (s.wornArms > 0.3F) {
            float k = (s.wornArms - 0.3F) / 0.7F;
            turn(p, RIGHT_ARM, 6, 0, 5, 0.6F * k * (1 - clamp(p[AIM])));
            p[RIGHT_ARM] += 3.5F * k * Mth.sin(s.time * 1.9F);
            p[AIM_RIGHT] += 5 * k * Mth.sin(s.time * 1.3F);
            p[AIM_RIGHT + 1] += 4 * k * Mth.sin(s.time * 1.7F + 1);
        }
        if (s.wornEyes > 0.45F && Mth.sin(s.time * 0.07F) > 0.86F) p[LOOK] += 14 * Mth.sin(s.time * 1.1F);
    }

    /** 0 to 1: a thruster worn by {@code worn} cuts out now; the worse it is, the longer and the more often. */
    public static float cough(float time, float worn) {
        if (!(worn > 0.15F)) return 0;
        float beat = Mth.sin(time * 0.23F) + Mth.sin(time * 0.071F + 2) + 0.6F * Mth.sin(time * 0.61F + 1);
        return clamp((beat - 2.1F + 2.3F * Math.min(1, worn)) * 1.6F);
    }

    private static float[] air(Sense s) {
        float f = Math.max(0, s.ahead), u = s.up, fight = clamp(s.combat);
        float[] p = HOVER.clone();
        // a melee fighter waits in the guard its strikes start from; on its way in it trails the blade
        if (s.hold == WingmanHold.HELD || s.hold == WingmanHold.EMPTY) mix(p, READY, fight);
        mix(p, CRUISE, f / CRUISES);
        mix(p, DASH, (f - CRUISES) / (DASHES - CRUISES));
        mix(p, PRONE, (f - LIES_FROM) / (LIES - LIES_FROM));
        // the body lies along its way: less in a climb, head first in a dive
        float way = (float) Math.toDegrees(Math.atan2(f, Mth.clamp(u, -1.2F * f, 9))) / 90;
        if (f > 0.02F) p[TILT] *= Mth.clamp(way, 0.3F, 1.6F);
        float upright = Math.abs(u) / (Math.abs(u) + f + 0.02F);
        mix(p, u > 0 ? CLIMB : SINK, clamp((Math.abs(u) - 0.05F) / 0.3F) * upright);
        mix(p, BACK, -s.ahead / 0.45F);
        // a start: coiled, then it is out of it; under way it digs in; a stop: thrown back, the legs ahead
        mix(p, COIL, clamp((s.push - 0.03F) / 0.07F) * clamp(1 - f / 0.42F) * (1 - upright));
        p[TILT] += Mth.clamp(s.push * 110, 0, 16) * clamp(f / 0.42F);
        mix(p, BRAKE, clamp((-s.push - 0.025F) / 0.065F) * clamp((s.ahead + 0.25F) / 0.25F));
        // aside: over to that side, the far arm and leg out against it; a turn: into the curve
        float r = Mth.clamp(s.right / 0.6F, -1, 1), wide = Math.abs(r);
        p[ROLL] += 34 * r + Mth.clamp(s.turn / 11, -1, 1) * 36 * clamp(f / 0.4F);
        boolean weapon = r > 0 != s.left;   // towards the weapon's side
        int far = weapon ? LEFT_LEG : RIGHT_LEG, near = weapon ? RIGHT_LEG : LEFT_LEG;
        float out = weapon ? -1 : 1;
        turn(p, far, 16, 0, 20 * out, wide * 0.8F);
        turn(p, near, -40, 0, -6 * out, wide * 0.8F);
        p[(weapon ? LEFT_ARM : RIGHT_ARM) + 2] += 26 * out * wide * (1 - 0.6F * fight);
        if (s.boosted < 7) p[STRETCH] = 0.10F * (1 - s.boosted / 7);
        flavour(p, s, f, fight);
        return p;
    }

    /** What drives it, in the pose. */
    private static void flavour(float[] p, Sense s, float f, float fight) {
        float under = 1 - clamp((-s.push - 0.02F) / 0.05F);   // not while it brakes: then the whole body does that
        switch (s.core) {
            case SOLAR -> {
                float out = clamp(f / CRUISES) * (1 - clamp((f - DASHES) / 0.6F)) * (1 - 0.8F * fight) * under;
                p[TILT] += (GLIDING[TILT] - p[TILT]) * 0.25F * out;
                turn(p, RIGHT_ARM, GLIDING[RIGHT_ARM], 0, GLIDING[RIGHT_ARM + 2], 0.7F * out);
                turn(p, LEFT_ARM, GLIDING[LEFT_ARM], 0, GLIDING[LEFT_ARM + 2], 0.7F * out);
                p[ROLL] *= 1 + 0.25F * clamp(f / CRUISES);
            }
            case THRUST -> {
                float on = clamp(f / DASHES);
                p[TILT] += Mth.clamp(s.push * 90, -12, 12) + 5 * on;
                // the boots push: the legs close behind them
                turn(p, RIGHT_LEG, 8, 0, 1.5F, 0.55F * on * under * (1 - 0.6F * fight));
                turn(p, LEFT_LEG, 2, 0, -1.5F, 0.55F * on * under * (1 - 0.6F * fight));
                p[ROLL] *= 1.12F;
            }
            case GRAVITY -> {
                float loose = 0.6F * (1 - 0.7F * fight);
                p[TILT] *= 0.42F;
                p[ROLL] *= 0.45F;
                p[STRETCH] *= 0.4F;
                for (int at : new int[]{RIGHT_ARM, LEFT_ARM}) turn(p, at, FALLING[at], 0, FALLING[at + 2], loose);
                // the legs trail behind the fall, both to one side of it
                for (int at : new int[]{RIGHT_LEG, LEFT_LEG}) turn(p, at, FALLING[at] + 26 * clamp(f / DASHES), 0, FALLING[at + 2], Math.max(loose, 0.4F));
            }
            default -> { }
        }
    }

    /** Ticks of a roll out of the way, and the speed aside (blocks per tick) from which a kick of the thrusters is one. */
    public static final float TUMBLE = 10, TUMBLES = 0.4F;

    /** Which way a kick of the thrusters that carries it {@code ahead} and {@code right} rolls it: 1 right, -1 left, 0 not at all. */
    public static int tumbles(int core, float ahead, float right) {
        return core == GRAVITY || Math.abs(right) < TUMBLES || Math.abs(right) < Math.abs(ahead) * 1.2F ? 0 : right > 0 ? 1 : -1;
    }

    /** Degrees it has rolled {@code since} ticks after such a kick: once round, fast at first; 0 before and after. */
    public static float tumble(float since, int way) {
        if (!(since > 0) || since >= TUMBLE) return 0;
        float x = since / TUMBLE;
        return way * 360 * (1 - (1 - x) * (1 - x) * (1 + x));
    }

    private static float[] ground(Sense s) {
        float fight = clamp(s.combat);
        float[] p = STAND.clone();
        // now and then the weight goes to the other leg
        mix(p, SHIFTED, ease(clamp(0.5F + 2.5F * Mth.sin(s.time * 0.021F))));
        boolean melee = s.hold == WingmanHold.HELD || s.hold == WingmanHold.EMPTY;
        if (melee) mix(p, READY, fight);
        else if (fight > 0) { turn(p, RIGHT_LEG, 22, 0, 7, fight); turn(p, LEFT_LEG, -26, 0, -6, fight); }
        if (s.check) { mix(p, CHECK, 1); p[LOOK] = 40; }   // now and then a look over its suit
        if (s.pace < 0.02F) p[GAIT] = 16 * clamp((Math.abs(s.turn) - 1.5F) / 3);   // it does not turn on fixed feet
        if (s.foot) {
            mix(p, WALK, s.pace / WALKS);
            mix(p, RUN, (s.pace - WALKS) / (RUNS - WALKS));
            if (s.pace >= 0.02F) p[GAIT] = 24 * clamp(s.pace / 0.06F) + 28 * clamp((s.pace - 0.06F) / (RUNS - 0.06F));
            mix(p, SKATE, (s.pace - RUNS - 0.08F) / (SKATES - RUNS - 0.08F));
            p[TILT] += Mth.clamp(s.push * 150, -14, 12);
            p[ROLL] += Mth.clamp(s.turn / 12, -1, 1) * 14 * clamp(s.pace / 0.25F);
        }
        if (s.cover != 0) {   // it crouches between its shots and leans out a moment before and after each
            boolean out = s.shot < 4 || s.cooldown - s.shot <= 8;
            mix(p, CROUCH, out ? 0.35F : 1);
            if (out) p[ROLL] += s.cover == 1 ? -20 : 20;
        }
        mix(p, BRACED, s.brace);
        if (s.heavy) mix(p, KNEEL, s.touched < 7 ? 1 : 0);
        else mix(p, TOUCH, s.touched < 3.5F ? 1 : 0);
        return p;
    }

    /** What the arms do with the weapon, over the body's pose. */
    private static void hands(float[] p, Sense s) {
        float aim = clamp(s.combat), slow = 1 - clamp((Math.max(s.ahead, s.pace) - 0.6F) / 1.2F), carry = (1 - aim) * slow;
        float since = s.shot, all = Math.max(2, s.cooldown);
        switch (s.hold) {
            case RANGED -> {   // the stock at the shoulder; carried in both hands across the chest
                turn(p, RIGHT_ARM, -48, -24, 4, carry);
                turn(p, LEFT_ARM, -56, 44, 0, carry);
                sight(p, aim, 30, v(-89, -4, 0), v(-84, 42, 0));
            }
            case CROSSBOW -> {
                turn(p, RIGHT_ARM, -48, -24, 4, carry);
                turn(p, LEFT_ARM, -56, 44, 0, carry);
                float pull = since >= all ? 0 : ease(clamp((since - 2) / 4)) * (1 - ease(clamp((since - all + 5) / 4)));   // down, the string back, up again
                sight(p, aim, 26 - 10 * pull, v(-89 + 46 * pull, -8 - 12 * pull, 0), v(-84 + (since > all * 0.45F ? 70 : 30) * pull, 38 - 10 * pull, 0));
                p[BODY] += 16 * pull * aim;
            }
            case BOW -> {      // side on, the bow straight out; the other arm draws from the string until the chest is open
                float draw = draws(since, all);
                sight(p, aim, -34 - 16 * draw, v(-90, 0, 0), v(-88 - 4 * draw, 34 - 78 * draw, 0));
                p[BODY] -= 6 * draw * aim;
            }
            case SPEAR -> {    // back over the shoulder, the other arm out at the target; then through
                turn(p, RIGHT_ARM, -10, 0, 12, carry);
                p[WRIST] += (-78 - p[WRIST]) * carry;
                float through = since < 3.5F ? 1 : 0;
                sight(p, aim, Mth.lerp(through, 46, -38), v(Mth.lerp(through, -156, -48), Mth.lerp(through, 6, -14), 0), v(Mth.lerp(through, -82, 30), Mth.lerp(through, -8, 0), Mth.lerp(through, 0, -26)));
                p[BODY] += (Mth.lerp(through, -10, 20) - p[BODY]) * aim;
                p[WRIST] += (Mth.lerp(through, 152, 40) - p[WRIST]) * aim;
            }
            case BLADE -> {    // the blade is drawn by SlashBlade, not by the hand: the arms keep still
                turn(p, RIGHT_ARM, -24, 18, 2, 1);
                turn(p, LEFT_ARM, -7, 0, 6, 1);
            }
            default -> { }
        }
        if (s.hold == WingmanHold.RANGED || s.hold == WingmanHold.CROSSBOW || s.hold == WingmanHold.BOW) p[WRIST] = 0;
        if (s.shield) turn(p, LEFT_ARM, -62, 34, 0, aim);
    }

    /** How far the string of a bow is back, {@code since} ticks after the last shot. */
    static float draws(float since, float cooldown) { return ease(clamp((since - 3) / Math.max(4, Math.max(2, cooldown) - 6))); }

    private static void sight(float[] p, float aim, float body, float[] right, float[] left) {
        p[AIM] = aim;
        System.arraycopy(right, 0, p, AIM_RIGHT, 3);
        System.arraycopy(left, 0, p, AIM_LEFT, 3);
        p[BODY + 1] += (body - p[BODY + 1]) * aim;
        p[TILT] *= 1 - 0.3F * aim;   // a steadier platform
    }

    // ---- the springs

    /** Stiffness (radians per tick) and damping (1: no swing past the place) of each number. */
    private static final float[] STIFF = new float[SIZE], DAMP = new float[SIZE];

    private static void spring(int from, int to, float stiff, float damp) {
        Arrays.fill(STIFF, from, to, stiff);
        Arrays.fill(DAMP, from, to, damp);
    }

    static {
        spring(0, SIZE, 1, 1);
        spring(TILT, BODY, 0.95F, 0.68F);
        spring(ROLL, ROLL + 1, 0.8F, 0.66F);
        spring(BODY, BODY + 3, 1.1F, 0.66F);
        spring(RIGHT_ARM, LEFT_ARM + 3, 0.78F, 0.55F);
        spring(WRIST, WRIST + 1, 0.7F, 0.5F);
        spring(RIGHT_LEG, LEFT_LEG + 3, 0.72F, 0.52F);
        spring(UP, UP + 1, 1.2F, 0.55F);
        spring(AIM, AIM + 7, 1.2F, 0.72F);
        spring(STRETCH, STRETCH + 1, 1.5F, 0.4F);
    }

    /** The body of one Wingman: the numbers of its pose and how fast each moves. */
    public static final class Body {
        /** The pose as it is now, with the turn of the last steps taken (radians). */
        public final float[] pose = new float[SIZE];
        private final float[] speed = new float[SIZE];
        private float last = Float.NaN;
        public float stride;

        /** It has a pose. */
        public boolean known() { return !Float.isNaN(last); }

        /** The springs up to the time of {@code s}; the first time, after a gap or a broken number it takes the pose at once. */
        public void step(Sense s) {
            float dt = s.time - last;
            if (dt <= 0) return;
            float[] to = target(s);
            last = s.time;
            // thrust snaps from one pose to the next, a fall flows
            float haste = s.plight == FALLS || s.plight == HANGS ? 0.3F : s.core == THRUST ? 1.18F : s.core == GRAVITY ? 0.72F : 1;
            // the feet carry it as far as it goes: a cycle is four times the reach of a leg (0.75 blocks)
            float cycles = s.pace >= 0.02F ? s.pace / (3 * Mth.sin(Math.max(20, pose[GAIT]) * Mth.DEG_TO_RAD)) : pose[GAIT] > 1 ? Math.abs(s.turn) / TURN_CYCLE : 0;
            if (dt < 10) stride = Float.isFinite(cycles) ? (stride + dt * Math.min(1.1F, Mth.TWO_PI * cycles)) % Mth.TWO_PI : 0;
            for (int i = 0; i < SIZE; i++) {
                float w = STIFF[i] * (i >= AIM && i < GROUND ? 1 : haste), z = DAMP[i], off = pose[i] - to[i], v = speed[i];
                if (!(dt < 10) || !Float.isFinite(off + v)) { pose[i] = Float.isFinite(to[i]) ? to[i] : 0; speed[i] = 0; continue; }
                float fall = (float) Math.exp(-z * w * dt);
                if (z >= 1) {
                    float b = v + w * off;
                    pose[i] = to[i] + (off + b * dt) * fall;
                    speed[i] = (b - w * (off + b * dt)) * fall;
                } else {
                    float d = w * Mth.sqrt(1 - z * z), b = (v + z * w * off) / d, cos = Mth.cos(d * dt), sin = Mth.sin(d * dt);
                    pose[i] = to[i] + (off * cos + b * sin) * fall;
                    speed[i] = (v * cos - (off * d + z * w * b) * sin) * fall;
                }
            }
        }

        /** A knock on three turns or one number, degrees per tick. */
        void push(int at, float... by) { for (int i = 0; i < by.length; i++) speed[at + i] += by[i]; }

        /** A shot: the weapon kicks up, the shoulder goes back; the slower the weapon, the harder. */
        public void shot(WingmanHold hold, float cooldown, boolean heavy) {
            float k = (heavy ? 1.7F : 1) * Mth.clamp(cooldown / 14, 0.3F, 1);
            if (hold == WingmanHold.BOW) {   // the string is off: the drawing hand flies back, the bow arm forward
                push(AIM_LEFT, -10, -34, 0);
                push(AIM_RIGHT, 7, 0, 0);
                push(BODY, 0, -10, 0);
            } else if (hold == WingmanHold.SPEAR) push(BODY, 14, -20, 0);
            else {
                push(AIM_RIGHT, -26 * k, 0, 0);
                push(AIM_LEFT, -18 * k, 0, 0);
                push(BODY, -9 * k, 16 * k, 0);
                push(TILT, -9 * k);
                push(RIGHT_LEG, -10 * k);
                push(LEFT_LEG, 8 * k);
            }
        }

        /** The thrusters fire: the limbs stay behind. */
        public void boost(int core) {
            float k = core == THRUST ? 1.25F : core == GRAVITY ? 0.35F : 1;
            push(TILT, 22 * k);
            push(RIGHT_ARM, 30 * k, 0, 6 * k);
            push(LEFT_ARM, 30 * k, 0, -6 * k);
            push(RIGHT_LEG, 20 * k);
            push(LEFT_LEG, 26 * k);
        }

        /** It pushes off the floor, the thrusters help it or not. */
        public void hop(boolean thrust) {
            float k = thrust ? 1 : 0.7F;
            push(RIGHT_LEG, -34 * k);
            push(LEFT_LEG, 30 * k);
            push(BODY, 14 * k, 0, 0);
            push(RIGHT_ARM, 22 * k, 0, 8);
            push(LEFT_ARM, 22 * k, 0, -8);
        }

        /** Up a step: the leg in front goes up, the body over it. */
        public void climb() {
            push(Mth.cos(stride) < 0 ? RIGHT_LEG : LEFT_LEG, -44);
            push(BODY, 16, 0, 0);
            push(UP, -0.06F);
        }

        /** A new target: the shoulders square up to it. */
        public void lock() {
            push(BODY, 12, 0, 0);
            push(TILT, 9);
            push(RIGHT_ARM, 0, 0, 16);
            push(LEFT_ARM, 0, 0, -16);
        }

        /** A blow from the side {@code from} (degrees, 0 ahead, 90 its right): away from it, the head and the arms after. */
        public void hurt(float from) {
            float a = from * Mth.DEG_TO_RAD, ahead = Mth.cos(a), aside = Mth.sin(a);
            push(BODY, -26 * ahead, 14 * aside, 0);
            push(TILT, -13 * ahead);
            push(ROLL, -15 * aside);
            push(RIGHT_ARM, -20 * ahead, 0, 18);
            push(LEFT_ARM, -20 * ahead, 0, -18);
        }
    }

    // ---- the pose on the model

    /** How far the head turns against the body, degrees. */
    private static final float NECK = 66;

    /**
     * The seven parts of the pose {@code p}, in the order of {@link WingmanRig}. The whole body's tilt and roll are not in them: the
     * renderer turns the model by them (with the light of the thrusters and a SlashBlade on it). The eyes and an aimed weapon look
     * along {@code yaw} and {@code pitch} (degrees, against the body) whatever the body does.
     */
    public static WingmanRig.Part[] parts(float[] p, float stride, float time, float yaw, float pitch, boolean left) {
        pitch += p[LOOK];
        float[] q = p.clone();
        q[TILT] = q[ROLL] = 0;
        float stand = clamp(p[GROUND]), swing = p[GAIT] * Mth.cos(stride), breath = Mth.sin(time * 0.085F), free = 1 - clamp(p[AIM]);
        q[RIGHT_LEG] += swing;
        q[LEFT_LEG] -= swing;
        q[BODY] += breath * 1.1F;
        q[BODY + 1] += 0.16F * swing;
        q[RIGHT_ARM] += (breath * 1.6F - 0.22F * swing) * free;
        q[LEFT_ARM] += (0.6F * swing - breath * 1.6F) * free;
        q[RIGHT_ARM + 2] += breath * 1.2F;
        q[LEFT_ARM + 2] -= breath * 1.2F;
        // on its feet the lower foot is on the floor; a run leaves it for a moment at each stride
        float lift = Math.min(1 - Mth.cos(q[RIGHT_LEG] * Mth.DEG_TO_RAD), 1 - Mth.cos(q[LEFT_LEG] * Mth.DEG_TO_RAD)) * 0.75F;
        q[UP] -= lift * stand * (1 - 0.4F * clamp((p[GAIT] - 28) / 20));
        WingmanRig.Part[] parts = WingmanMoves.flatten(q, left);
        float m = left ? -1 : 1;
        Quaternionf lean = new Quaternionf().rotationX(p[TILT] * Mth.DEG_TO_RAD).rotateZ(-p[ROLL] * Mth.DEG_TO_RAD).conjugate();
        float aim = clamp(p[AIM]);
        if (aim > 0)
            for (int side = 0; side < 2; side++) {
                int at = side == 0 ? AIM_RIGHT : AIM_LEFT, part = side == 0 != left ? WingmanRig.RIGHT_ARM : WingmanRig.LEFT_ARM;
                Quaternionf to = new Quaternionf(lean).rotateY(yaw * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD)
                    .rotateZ(p[at + 2] * m * Mth.DEG_TO_RAD).rotateY(p[at + 1] * m * Mth.DEG_TO_RAD).rotateX(p[at] * Mth.DEG_TO_RAD);
                parts[part] = turned(parts[part], turn(parts[part]).slerp(to, aim));
            }
        Quaternionf body = turn(parts[WingmanRig.BODY]);
        Quaternionf eyes = lean.rotateY(yaw * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD);
        float bend = (float) Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(body.dot(eyes)))));
        Quaternionf to = bend <= NECK ? eyes : new Quaternionf(body).slerp(eyes, NECK / bend);
        // 0.1.11.450: nobody holds it up: on the chest
        if (p[LIMP] > 0) to.slerp(new Quaternionf(body).rotateX(38 * Mth.DEG_TO_RAD), clamp(p[LIMP]));
        parts[WingmanRig.HEAD] = turned(parts[WingmanRig.HEAD], to);
        return parts;
    }

    private static Quaternionf turn(WingmanRig.Part p) { return new Quaternionf().rotationZYX(p.zRot(), p.yRot(), p.xRot()); }

    private static WingmanRig.Part turned(WingmanRig.Part p, Quaternionf to) {
        Vector3f e = WingmanRig.eulerZYX(new Matrix3f().rotation(to));
        return new WingmanRig.Part(p.x(), p.y(), p.z(), e.x, e.y, e.z);
    }
}
