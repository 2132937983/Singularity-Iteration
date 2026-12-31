// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.rule.FlightGuard;
import java.util.function.Consumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.421: the motion of one flyer in Special Maneuver Mode, tick by tick, and nothing else: no world, sound, packet or
 * screen. The client gives it the keys and what it knows of the surroundings, and shows the {@link Cue}s it reports. So the
 * flight can be tested without a client ({@code FlightControllerGameTests}).
 *
 * <ul>
 *   <li><b>Throttle.</b> The boost key opens it (0..1), its release closes it two times as fast. The target speed is throttle x
 *       top speed of the core. Each tick the velocity moves towards the view axis by the grip, so the momentum goes on through a
 *       turn and the flyer drifts wide at high speed.</li>
 *   <li><b>Sneak.</b> A tap locks the speed, a double tap starts the autopilot (heading and altitude held, terrain cleared); any
 *       stick or jump takes over. With the graviton core, a double tap in a hover collapses to the ground (the slam).</li>
 *   <li><b>Boost, double tap and hold.</b> The slipstream of the propulsion core, while the coherence lasts.</li>
 *   <li><b>Back stick in cruise.</b> The air brake, down to a stop; then the stick waits a moment before it flies backwards.</li>
 *   <li><b>Guard</b> (0.1.11.450). Before a wall the palms brake by themselves, over a low edge it climbs ({@link FlightGuard});
 *       as soon as the way is free the flight goes on.</li>
 *   <li><b>Hover</b> (throttle 0). Starts and stops smoothly; vanilla creative flight stops at once.</li>
 * </ul>
 *
 * <p>Units: blocks per tick; angles in degrees.
 */
public final class FlightController {
    /**
     * Hover, per tick: the velocity the stick adds, the drag, and the horizontal speed limit. With full stick the speed settles at
     * {@code HOVER_ACCEL / (1 - HOVER_DRAG)} = 0.54, so the limit is only for a flyer that comes in faster.
     */
    private static final double HOVER_ACCEL = 0.075, HOVER_DRAG = 0.86, HOVER_MAX = 0.62;
    /** Sideways velocity the strafe keys add in cruise; the steady sideways speed is about this / grip. */
    private static final double LATERAL = 0.035;
    /** Ticks after leaving the ground in which a flight start is a take-off; the ticks of the launch. */
    private static final int TAKEOFF_WINDOW = 4, LAUNCH_TICKS = 4;

    /** What happened in a tick, reported at once: the state is already the new one. */
    public enum Cue { START, TAKEOFF, STOP, SLIPSTREAM, SLAM, AIR_BRAKE, AUTOPILOT_ON, AUTOPILOT_OFF, LOCK_ON, LOCK_OFF, GUARD }

    /** The keys: stick -1..1 (forward, left), jump, sneak, boost. */
    public record Controls(float forward, float strafe, boolean up, boolean down, boolean boost) { }

    /**
     * The flyer at the start of the tick.
     *
     * @param blocked   ran into a wall in the last move
     * @param vectoring how much the core sharpens the grip (1: not)
     * @param coherence the phase coherence 0..100; 100 when nothing limits it
     */
    public record Flyer(Vec3 pos, float yaw, Vec3 look, boolean onGround, boolean inWater, boolean blocked,
                        boolean graviton, boolean propulsion, double vectoring, float coherence, boolean decoherent) { }

    /** What the flight asks about the world, only when it needs it. */
    public interface Surroundings {
        /** Blocks to the ground, at most 128. */
        double altitude();
        /** Loaded chunks in this direction, 0..3. */
        int clearChunks(Vec3 direction);
        /** The highest surface ahead of a level flight at {@code altitude}, NaN for none. */
        double groundAhead(Vec3 direction, double altitude);
        /** The way of the body, for the guard; null when the wearer does not want one (0.1.11.450). */
        default FlightGuard.Way guarded() { return null; }
    }

    private boolean flying, locked, slipstream, airBraking, autopilot, slamming, chunkBuffered, guarding;
    private boolean sneakWasDown, boostWasDown, ignoreForward;
    private int ticks, launchTicks, groundTicks, pauseTicks, lastBoostPress = -100, lastSneakPress = -100, lastGuard = -100;
    /** The flight keeps its own velocity: vanilla applies its friction to the delta movement after each move. */
    private Vec3 velocity = Vec3.ZERO, lastMove = Vec3.ZERO;
    private float throttle, prevThrottle, slipBlend, stickForward, stickSideways, heading, gLoad = 1;
    private double speed, prevSpeed, lockedSpeed, cruiseAltitude, groundAhead = Double.NaN, slamSpeed;

    // ------------------------------------------------------------------ one tick: ready, steer, (the move), moved

    /** Starts or ends the flight. @return true while flying; then call {@link #steer} */
    public boolean ready(boolean able, boolean onGround, Vec3 motion, Consumer<Cue> cue) {
        ticks++;
        if (able && !flying) {
            velocity = motion;
            closeThrottle();
            cue.accept(Cue.START);
            if (groundTicks > 0) {
                launchTicks = LAUNCH_TICKS;
                cue.accept(Cue.TAKEOFF);
            }
        } else if (!able && flying) {
            closeThrottle();
            cue.accept(Cue.STOP);
        }
        flying = able;
        if (onGround) groundTicks = TAKEOFF_WINDOW; else if (groundTicks > 0) groundTicks--;
        return flying;
    }

    private void closeThrottle() {
        throttle = prevThrottle = 0;
        locked = false;
        clearModes();
    }

    private void clearModes() {
        slipstream = airBraking = autopilot = slamming = chunkBuffered = guarding = false;
        slipBlend = 0;
        pauseTicks = 0;
        slamSpeed = 0;
        gLoad = 1;
        lastMove = Vec3.ZERO;
    }

    /** The velocity of the next move. */
    public Vec3 steer(Flyer f, Controls c, Surroundings world, Consumer<Cue> cue) {
        stickForward = Math.signum(c.forward());
        stickSideways = Math.signum(c.strafe());
        slipstreamGesture(f, c, cue);
        if (c.down() && !sneakWasDown) sneakGesture(f, c, world, cue);
        sneakWasDown = c.down();
        overrideAutopilot(f, c);
        airBrake(c, cue);
        throttle(f, c);
        return velocity = guard(f, motion(f, c, world), world, cue);
    }

    /** What the flight steers to in this tick, for the guard; null while it does not cruise. */
    private Vec3 wish;
    private double wishGrip;

    /** The last word on the velocity: the guard may take speed away and lift it over an edge, nothing else. */
    private Vec3 guard(Flyer f, Vec3 next, Surroundings world, Consumer<Cue> cue) {
        FlightGuard.Way way = wish == null || f.blocked() ? null : world.guarded();
        FlightGuard.Advice a = way == null ? FlightGuard.NONE : FlightGuard.look(f.pos().x, f.pos().y, f.pos().z, next.x, next.y, next.z,
            wish.x, wish.y, wish.z, wishGrip, ManeuverRules.AIR_BRAKE_DECAY, ManeuverRules.AIR_BRAKE_LINEAR, guarding, way);
        wish = null;
        if (!a.brake()) {
            guarding = false;
            return Double.isNaN(a.lift()) || next.y >= a.lift() ? next : new Vec3(next.x, a.lift(), next.z);
        }
        if (!guarding && ticks - lastGuard > 60) cue.accept(Cue.GUARD);
        guarding = true;
        lastGuard = ticks;
        next = ManeuverRules.applyAirBrake(velocity);
        // the throttle comes down with it; a locked speed is kept for when the way is free
        if (!locked) throttle = Math.min(throttle, (float) (next.length() / ManeuverRules.topSpeed(f.graviton(), f.propulsion(), false)) + ManeuverMode.THROTTLE_UP);
        return next;
    }

    private void slipstreamGesture(Flyer f, Controls c, Consumer<Cue> cue) {
        if (c.boost() && !boostWasDown) {
            if (!slipstream && ticks - lastBoostPress <= ManeuverRules.DOUBLE_TAP_TICKS
                && ManeuverRules.canIgniteSlipstream(f.propulsion(), f.graviton(), pace(), f.coherence(), f.decoherent())) {
                slipstream = true;
                airBraking = slamming = locked = autopilot = false;
                throttle = Math.max(throttle, 0.85F);
                cue.accept(Cue.SLIPSTREAM);
            }
            lastBoostPress = ticks;
        }
        boostWasDown = c.boost();
        if (!c.boost() || !f.propulsion() || f.graviton() || f.decoherent() || f.blocked() || f.coherence() <= 0.2F) slipstream = false;
    }

    private void sneakGesture(Flyer f, Controls c, Surroundings world, Consumer<Cue> cue) {
        boolean doubleTap = ticks - lastSneakPress <= ManeuverRules.DOUBLE_TAP_TICKS;
        lastSneakPress = ticks;
        if (f.graviton() && !slamming && throttle < 0.20F && pace() < 1.1 && doubleTap) {
            if (world.altitude() < ManeuverRules.SLAM_MIN_ALTITUDE) return;
            slamming = true;
            slamSpeed = ManeuverRules.SLAM_START_SPEED;
            throttle = 0;
            locked = autopilot = slipstream = airBraking = false;
            cue.accept(Cue.SLAM);
        } else if (throttle > 0.2F || pace() >= ManeuverRules.LOCK_MIN_SPEED) {
            if (autopilot) {
                autopilot = locked = false;
                cue.accept(Cue.AUTOPILOT_OFF);
            } else if (doubleTap) {
                autopilot = true;
                lockSpeed(f);
                heading = f.yaw();
                cruiseAltitude = f.pos().y;
                ignoreForward = c.forward() > 0.1F;
                cue.accept(Cue.AUTOPILOT_ON);
            } else if (locked) {
                locked = false;
                cue.accept(Cue.LOCK_OFF);
            } else {
                lockSpeed(f);
                cue.accept(Cue.LOCK_ON);
            }
        }
    }

    private void lockSpeed(Flyer f) {
        double top = ManeuverRules.topSpeed(f.graviton(), f.propulsion(), false);
        locked = true;
        lockedSpeed = Mth.clamp(pace(), ManeuverRules.LOCK_MIN_SPEED, top);
        throttle = Mth.clamp((float) (lockedSpeed / top), 0.22F, 1.0F);
    }

    /** A stick or jump takes over; the forward key held at the start of the autopilot counts only after its release. */
    private void overrideAutopilot(Flyer f, Controls c) {
        if (!autopilot) return;
        if (c.forward() <= 0.1F) ignoreForward = false;
        boolean stick = !ignoreForward && c.forward() > 0.1F || c.forward() < -0.1F || Math.abs(c.strafe()) > 0.1F || c.up();
        if (!stick && !f.blocked() && !c.boost()) return;
        autopilot = false;
        if (c.forward() < -0.1F || f.blocked()) locked = false;
    }

    private void airBrake(Controls c, Consumer<Cue> cue) {
        boolean wanted = !c.boost() && c.forward() < -0.1F && !slamming
            && (airBraking ? velocity.length() > ManeuverRules.AIR_BRAKE_HANDOFF_SPEED : velocity.length() > 0.55 || throttle > 0.12F);
        if (wanted && !airBraking) {
            airBraking = true;
            slipstream = locked = autopilot = false;
            cue.accept(Cue.AIR_BRAKE);
        } else if (!wanted && airBraking) {
            airBraking = false;
            if (velocity.length() <= ManeuverRules.AIR_BRAKE_HANDOFF_SPEED + 0.05) {
                velocity = Vec3.ZERO;
                throttle = 0;
                pauseTicks = 6;
            }
        }
        if (c.forward() >= -0.05F) pauseTicks = 0;
        else if (pauseTicks > 0) pauseTicks--;
    }

    private void throttle(Flyer f, Controls c) {
        prevThrottle = throttle;
        if (f.blocked() && throttle > 0) {
            throttle = 0;
            locked = autopilot = slipstream = false;
        } else if (airBraking) {
            throttle = Math.max(0F, throttle - ManeuverMode.THROTTLE_DOWN * 3.2F);
        } else if (!locked) {
            float spool = f.propulsion() ? 1.35F : f.graviton() ? 1.15F : 1.0F;
            throttle = c.boost() ? Math.min(1F, throttle + ManeuverMode.THROTTLE_UP * spool) : Math.max(0F, throttle - ManeuverMode.THROTTLE_DOWN);
        }
        slipBlend = slipstream ? Math.min(1F, slipBlend + 0.045F) : Math.max(0F, slipBlend - 0.075F);
    }

    private Vec3 motion(Flyer f, Controls c, Surroundings world) {
        Vec3 v = velocity;
        if (slamming) {
            if (f.onGround() || !f.graviton() || f.inWater() || c.up()) {
                endSlam();
                return v;
            }
            slamSpeed = Math.min(ManeuverRules.SLAM_MAX_SPEED, slamSpeed + ManeuverRules.SLAM_ACCEL);
            return new Vec3(0, -slamSpeed, 0);
        }
        if (launchTicks > 0) {
            launchTicks--;
            return new Vec3(v.x * 0.6, 1.25, v.z * 0.6);
        }
        if (airBraking) {
            v = ManeuverRules.applyAirBrake(v);
            if (v.lengthSqr() == 0) {
                throttle = 0;
                airBraking = false;
                pauseTicks = 6;
            }
            return v;
        }
        return throttle > 0 || slipBlend > 0.01F || autopilot ? cruise(v, f, c, world) : hover(v, f, c);
    }

    private Vec3 cruise(Vec3 v, Flyer f, Controls c, Surroundings world) {
        double top = ManeuverRules.topSpeed(f.graviton(), f.propulsion(), false);
        double wanted = locked ? Math.min(lockedSpeed, top) : Mth.lerp(slipBlend, throttle * top, ManeuverRules.SLIPSTREAM_TOP_SPEED);
        Vec3 ahead = autopilot ? heading() : v.lengthSqr() > 0.04 ? v : f.look();
        double limit = ManeuverRules.chunkBufferLimit(ManeuverRules.topSpeed(f.graviton(), f.propulsion(), slipstream), world.clearChunks(ahead));
        chunkBuffered = wanted > limit + 0.05;
        double pace = Math.min(wanted, limit);
        if (autopilot) {
            groundAhead = world.groundAhead(heading(), cruiseAltitude);
            double climb = ManeuverRules.autopilotVertical(f.pos().y, cruiseAltitude, groundAhead, v.y);
            wish = heading().scale(pace).add(0, climb, 0);
            return v.add(wish.subtract(v).scale(wishGrip = 0.28));
        }
        groundAhead = Double.NaN;
        double grip = f.graviton() ? ManeuverRules.GRAVITON_CRUISE_GRIP : slipstream ? 0.16 : Math.min(0.6, ManeuverMode.grip(throttle) * f.vectoring());
        wish = f.look().scale(pace);
        v = v.add(wish.subtract(v).scale(wishGrip = grip));
        return c.strafe() == 0 ? v : v.add(right(f.yaw()).scale(-c.strafe() * LATERAL));
    }

    private Vec3 hover(Vec3 v, Flyer f, Controls c) {
        chunkBuffered = false;
        groundAhead = Double.NaN;
        float yaw = (float) Math.toRadians(f.yaw());
        Vec3 wish = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)).scale(pauseTicks > 0 && c.forward() < 0 ? 0F : c.forward())
            .add(right(f.yaw()).scale(-c.strafe()));
        if (wish.lengthSqr() > 1) wish = wish.normalize();
        double climb = (c.up() ? 1 : 0) - (c.down() ? 1 : 0);
        boolean still = wish.lengthSqr() == 0 && climb == 0;
        if (f.graviton() && still) {   // the graviton anchor: stops at once
            v = v.scale(ManeuverRules.GRAVITON_STOP_DRAG);
            return v.lengthSqr() < 4.0E-4 ? Vec3.ZERO : v;
        }
        v = new Vec3(v.x * HOVER_DRAG, v.y * 0.8, v.z * HOVER_DRAG).add(wish.scale(HOVER_ACCEL)).add(0, climb * 0.09, 0);
        double h = v.horizontalDistance();
        if (h > HOVER_MAX) v = new Vec3(v.x / h * HOVER_MAX, v.y, v.z / h * HOVER_MAX);
        v = new Vec3(v.x, Mth.clamp(v.y, -0.55, 0.55), v.z);
        return still && v.lengthSqr() < 1.0E-4 ? Vec3.ZERO : v;
    }

    private static Vec3 right(float yawDegrees) {
        float yaw = (float) Math.toRadians(yawDegrees);
        return new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
    }

    /** After the move: what the flyer really did. A flyer on the ground with a closed throttle stands. */
    public void moved(Vec3 move, boolean onGround, boolean hitVertical) {
        // a commanded vertical speed would stay and push into the floor or the ceiling
        if (hitVertical && launchTicks == 0) velocity = new Vec3(velocity.x, 0, velocity.z);
        prevSpeed = speed;
        speed = move.length();
        gLoad = Mth.lerp(0.35F, gLoad, ManeuverRules.gLoad(lastMove, move));
        lastMove = move;
        if (!onGround) return;
        endSlam();
        if (throttle == 0 && !slipstream) flying = false;
    }

    /** A tick without flight. */
    public void rest() {
        speed = prevSpeed = 0;
        gLoad = 1;
        lastMove = Vec3.ZERO;
    }

    /** The player left the world (0.1.11.412: the old velocity and a locked throttle came back with the next flight). */
    public void reset() {
        closeThrottle();
        rest();
        flying = sneakWasDown = boostWasDown = ignoreForward = false;
        velocity = Vec3.ZERO;
        stickForward = stickSideways = 0;
        launchTicks = groundTicks = 0;
    }

    /** The server's answer: it may end the slipstream and the slam. @return true when it ended the slipstream */
    public boolean allow(byte flags) {
        if ((flags & ManeuverRules.FLAG_GRAVITON_SLAM) == 0) endSlam();
        boolean ended = slipstream && (flags & ManeuverRules.FLAG_SLIPSTREAM) == 0;
        if (ended) slipstream = false;
        return ended;
    }

    public void endSlipstream() { slipstream = false; }

    private void endSlam() {
        slamming = false;
        slamSpeed = 0;
    }

    /** The velocity after a blink, which keeps the momentum. */
    public void carry(Vec3 next) { if (flying && next != null) velocity = next; }

    // ------------------------------------------------------------------ the state

    public boolean flying() { return flying; }
    public boolean locked() { return locked; }
    public boolean slipstream() { return flying && slipstream; }
    /** By the stick or by the guard: the palms do the same. */
    public boolean airBraking() { return flying && (airBraking || guarding); }
    /** The guard brakes before a wall. */
    public boolean guarding() { return flying && guarding; }
    public boolean autopilot() { return flying && autopilot; }
    public boolean slamming() { return flying && slamming; }
    /** Held back by chunks ahead that are not loaded. */
    public boolean chunkBuffered() { return chunkBuffered; }
    public Vec3 velocity() { return velocity; }
    /** The faster of the measured and the commanded speed. */
    public double pace() { return Math.max(speed, velocity.length()); }
    /** The distance of the last move. */
    public double speed() { return speed; }
    public double speed(float partial) { return Mth.lerp(partial, prevSpeed, speed); }
    public float throttle() { return throttle; }
    public float throttle(float partial) { return Mth.lerp(partial, prevThrottle, throttle); }
    public float slipBlend() { return slipBlend; }
    public float gLoad() { return gLoad; }
    public float stickForward() { return stickForward; }
    public float stickSideways() { return stickSideways; }

    /** The direction the autopilot holds. */
    public Vec3 heading() {
        double yaw = Math.toRadians(heading);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** The altitude the autopilot flies to: its own, or higher over the ground ahead. */
    public double guideAltitude() {
        return Double.isFinite(groundAhead) ? Math.max(cruiseAltitude, groundAhead + ManeuverRules.AUTOPILOT_SAFE_CLEARANCE) : cruiseAltitude;
    }

    /** The modes as the bits of {@link ManeuverRules}, for the server. */
    public byte flags() {
        if (!flying) return 0;
        return (byte) ((slipstream ? ManeuverRules.FLAG_SLIPSTREAM : 0) | (airBraking || guarding ? ManeuverRules.FLAG_AIR_BRAKE : 0)
            | (locked ? ManeuverRules.FLAG_SPEED_LOCK : 0) | (autopilot ? ManeuverRules.FLAG_AUTOPILOT : 0)
            | (slamming ? ManeuverRules.FLAG_GRAVITON_SLAM : 0));
    }
}
