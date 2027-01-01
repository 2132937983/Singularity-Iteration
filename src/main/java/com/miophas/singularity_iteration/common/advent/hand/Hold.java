// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

import static com.miophas.singularity_iteration.common.advent.hand.Channel.*;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.464: how a thing is held by the arms of the game, which have no elbow. The main hand has the grip; the other hand reaches for its own place on the thing, wherever that is at this
 * moment, so that it never lets go while parts move. 0.1.11.469: a player's body moves by its own bones; this is for a body that does not (the setting is off, a monster, an armour stand, a
 * Wingman), and for the moments in which flight has the body.
 */
public final class Hold {
    /** The palm in the space of a right arm of the game: pixels, y down from the shoulder. A left arm: x the other way. */
    public static final float PALM_Y = 9.4F;

    /** A hand on it, or both. */
    public final int hands;
    /** The arm does not swing it like a stick: it works by itself, or the shot moves it. */
    public final boolean steady;
    /** The arms strike with it in their own way, and every second blow comes back. */
    public final boolean strikes;
    /** The other hand has something to do only while it is used: a bow is carried in one hand. */
    private final boolean letsGo;
    /** How far the arm follows the look, up and down and sideways. */
    private final float look;
    /** The arm and the thing in the hand, at rest: degrees up and down, and to the side of that hand. {@code ahead}: how far the thing stands off the palm, pixels. */
    private final float armX, armY, wristX, wristY, ahead;
    private Track[] armMoves = Track.NONE, wristMoves = Track.NONE, twist = Track.NONE;
    /** How the body stands to what both hands hold, sideways to it: the shoulder of the other hand has to come ahead. */
    private Track[] stance = Track.NONE;

    private Hold(int hands, boolean steady, boolean strikes, boolean letsGo, float look, float armX, float armY, float wristX, float wristY, float ahead) {
        this.hands = hands;
        this.steady = steady;
        this.strikes = strikes;
        this.letsGo = letsGo;
        this.look = look;
        this.armX = armX;
        this.armY = armY;
        this.wristX = wristX;
        this.wristY = wristY;
        this.ahead = ahead;
    }

    private Hold arm(Track... t) { armMoves = t; return this; }
    private Hold wrist(Track... t) { wristMoves = t; return this; }
    private Hold twist(Track... t) { twist = t; return this; }
    private Hold stance(Track... t) { stance = t; return this; }

    // ---------------------------------------------------------------------------------------------- the ways to hold a thing
    /** In one hand, and the arm of the game does with it what it does with a stick. {@code tilt}: how far its end lies forward. */
    static Hold lies(float tilt) { return new Hold(1, false, false, false, 0, 0, 0, tilt, 0, 0); }

    /** Held up to be read; a press or a look at it lifts it. */
    static Hold shows(int hands) { return new Hold(hands, true, false, false, 0.25F, -58, -16, 36, 0, 0).arm(Track.of('x', USE, -10), Track.of('x', SNAP, -10, Track.Ease.BUMP)); }

    /** By a grip under its back and one under its nose, turned to what it listens to. */
    static Hold listens() {
        return new Hold(2, true, false, false, 0.25F, -52, -28, 24, 12, 0).arm(Track.of('x', USE, -14), Track.of('x', SNAP, -10, Track.Ease.BUMP)).wrist(Track.of('x', USE, -6)).stance(Track.of('y', READY, 24));
    }

    static Hold copies() { return new Hold(2, true, false, false, 0.3F, -58, -20, 30, 0, 0).arm(Track.of('x', SNAP, -14, Track.Ease.BUMP)); }

    static Hold points() { return new Hold(1, true, false, false, 0.4F, -40, -6, 0, 0, 0).arm(Track.of('x', SNAP, -34, Track.Ease.BUMP), Track.of('x', USE, -34)); }

    static Hold pushes() { return new Hold(2, true, false, true, 0.2F, -48, -20, 38, 0, 0); }

    static Hold casts() { return new Hold(1, false, false, false, 0, 0, 0, 62, 0, 0).arm(Track.of('x', OPEN, -46), Track.of('y', OPEN, -8)).wrist(Track.of('x', OPEN, 20)); }

    static Hold sprays() {
        return new Hold(2, true, false, false, 0.5F, -54, -28, 22, 24, 0).arm(Track.of('x', USE, -39)).wrist(Track.of('y', USE, -53), Track.of('x', USE, -22))
            .stance(Track.of('y', READY, 24), Track.of('y', USE, 10));
    }

    private static Hold motor(float look, float wrist) { return new Hold(2, true, false, false, look, -48, -26, wrist, 22, 0); }

    /** Pushed into the rock: under load it shakes the arms. */
    static Hold bores() { return motor(0.35F, 30).arm(SHAKES).wrist(Track.of('y', WORK, -48), Track.of('x', WORK, -18)).stance(Track.of('y', READY, 24), Track.of('y', AIM, 10), Track.of('y', WORK, 8)); }

    static Hold saws() { return motor(0.35F, 30).arm(SHAKES).wrist(Track.of('y', WORK, -48), Track.of('x', WORK, -18)).stance(Track.of('y', READY, 4), Track.of('y', WORK, -6)); }

    private static final Track[] SHAKES = {Track.of('x', WORK, -26), Track.of('x', LOAD, -4), new Track('x', SPIN, 0.7F, Track.Ease.SINE, LOAD)};

    static Hold tills() {
        return motor(0.3F, 26).arm(Track.of('x', SNAP, -18, Track.Ease.BUMP)).wrist(Track.of('y', SNAP, -48, Track.Ease.BUMP), Track.of('x', SNAP, -24, Track.Ease.BUMP)).stance(Track.of('y', READY, 26));
    }

    /** At the hip, and at the shoulder when it is aimed. {@code kick}: how far a shot throws the arms up. */
    static Hold shoots(float kick) {
        return new Hold(2, true, false, false, 0.5F, -52, -28, 24, 12, 0).arm(Track.of('x', AIM, -38), Track.of('x', KICK, -kick)).wrist(Track.of('y', AIM, -40), Track.of('x', AIM, -24))
            .stance(Track.of('y', READY, 24), Track.of('y', AIM, 10), Track.of('y', WORK, 8));
    }

    static Hold draws() { return new Hold(2, true, false, true, 0, -26, -10, 0, 0, 0).arm(Track.of('x', USE, -64), Track.of('y', USE, 6)).stance(Track.of('y', USE, -52)); }

    static Hold covers() {
        return new Hold(1, false, false, false, 0, 0, 0, -90, 180, -0.92F).arm(Track.of('x', USE, -70), Track.of('y', USE, -36), Track.of('x', KICK, 13), Track.of('y', KICK, -6))
            .wrist(Track.of('x', USE, 90), Track.of('y', USE, -216), Track.of('x', USE, 20));
    }

    static Hold strikes() {
        Track.Ease hit = Track.Ease.STRIKE, whip = Track.Ease.WHIP;
        return new Hold(1, false, true, false, 0, 0, 0, 62, 0, 0)
            .arm(Track.of('x', SWING, -84, hit), Track.of('y', SWING, -56, whip), Track.of('x', SWING, 12, Track.Ease.THROUGH), Track.of('x', CROSS, -88, hit), Track.of('y', CROSS, 52, whip), Track.of('y', CROSS, -10, hit))
            .wrist(Track.of('x', SWING, -50, hit), Track.of('z', SWING, -82, hit), Track.of('x', CROSS, -50, hit), Track.of('z', CROSS, 82, hit))
            .twist(Track.of('y', SWING, -24, whip), Track.of('y', CROSS, 20, whip));
    }

    // ---------------------------------------------------------------------------------------------- how much of it the arms do now
    /** How far the arm is where the thing wants it, 0 to 1; else it hangs as the game has it. A blade takes it only for the blow, a shield only while it is raised. */
    public float carries(float[] ch) {
        if (!strikes) return armX != 0 ? 1 : armMoves.length == 0 ? 0 : Math.min(1, Math.max(Math.max(ch[USE.ordinal()], ch[DRAW.ordinal()]), ch[OPEN.ordinal()]));
        float s = Math.max(ch[SWING.ordinal()], ch[CROSS.ordinal()]);
        return s <= 0 ? 0 : Math.min(1, Math.min(s * 12, (1 - s) * 3));
    }

    /** It is at work, and not only carried: 0 to 1. Then it is held as it must be, whatever the body does. */
    public float busy(float[] ch) {
        float b = Math.max(Math.max(ch[AIM.ordinal()], ch[WORK.ordinal()]), Math.max(ch[USE.ordinal()], ch[DRAW.ordinal()]));
        return Math.max(b, strikes ? carries(ch) : ch[SNAP.ordinal()] > 0 ? 1 : 0);
    }

    /** How far the body is turned on its legs, radians, as the game counts it: the shoulder of a right hand comes ahead below 0. {@code stands}: both hands are free to hold it. */
    public float body(float[] ch, int side, boolean stands) { return sum(twist, ch, side) + (stands && hands > 1 ? sum(stance, ch, side) : 0); }

    private static float sum(Track[] tracks, float[] ch, int side) {
        float a = 0;
        for (Track t : tracks) a += t.amount(ch);
        return side * (float) Math.toRadians(a);
    }

    /** How much of the other hand is on it, 0 to 1. */
    public float grips(float[] ch) {
        if (hands < 2) return 0;
        if (!letsGo) return 1;
        float s = ch[SNAP.ordinal()];
        return Math.max(Math.max(ch[USE.ordinal()], ch[DRAW.ordinal()]), Math.max(0, Math.min(1, Math.min(s * 5, (1 - s) * 4))));
    }

    // ---------------------------------------------------------------------------------------------- where it is
    /** From the space of the thing (sixteenths of a block, the grip at the origin, -z ahead) into that of the hand, as the game leaves it for an item (blocks). {@code side}: 1 right, -1 left. */
    public Matrix4f third(float[] ch, int side) {
        Matrix4f m = rests(side);
        for (Track t : wristMoves) {
            float a = (float) Math.toRadians(t.amount(ch));
            if (a == 0) continue;
            switch (t.axis()) {
                case 'x' -> m.rotateX(a);
                case 'y' -> m.rotateY(side * a);
                default -> m.rotateZ(side * a);
            }
        }
        return m;
    }

    private Matrix4f rests(int side) {
        return palm().rotateY((float) Math.toRadians(side * wristY)).rotateX((float) Math.toRadians(wristX)).scale(1 / 16F).translate(0, 0, ahead);
    }

    private static Matrix4f palm() { return new Matrix4f().translate(0, -0.125F, 0.0375F); }

    /** The same for a body that moves its arms in its own way (a Wingman, a monster, an armour stand): what is aimed points along the arm, everything else lies in the hand as it does at rest. */
    public Matrix4f plain(int side) { return steady ? palm().scale(1 / 16F) : rests(side); }

    /**
     * The turn of both arms, radians: x y z of the arm with the grip, then of the other, which has the thing at {@code fore} in the space of the thing (NaN when that is null, or while
     * nothing of it is there: {@link #grips}). {@code headX}, {@code headY}: the look against the body; {@code shoulders}: pivots of the two arms in pixels.
     */
    public float[] arms(float[] ch, Vector3f fore, float headX, float headY, boolean right, float[] shoulders, float[] out) {
        int side = right ? 1 : -1;
        float x = armX, y = side * armY;
        for (Track t : armMoves) {
            float a = t.amount(ch);
            if (t.axis() == 'x') x += a; else y += side * a;
        }
        // what is aimed, drawn or at work goes where the eyes go
        float a0 = Math.max(Math.max(ch[AIM.ordinal()], ch[WORK.ordinal()]), Math.max(ch[USE.ordinal()], ch[DRAW.ordinal()] * ch[USE.ordinal()])), eyes = look + (1 - look) * a0;
        // the look turns the arm with all it holds, so that what is aimed points there at every height
        Vector3f turn = new Matrix3f().rotateY(headY * eyes + sum(twist, ch, side)).rotateX(headX * eyes).rotateZYX(0, (float) Math.toRadians(y), (float) Math.toRadians(x)).getEulerAnglesZYX(new Vector3f());
        out[0] = turn.x;
        out[1] = turn.y;
        out[2] = turn.z;
        out[3] = Float.NaN;
        if (fore == null || grips(ch) == 0) return out;
        Matrix4f m = new Matrix4f().translate(shoulders[0], shoulders[1], shoulders[2]).rotateZYX(out[2], out[1], out[0]);
        m.scale(16).rotateX((float) -Math.PI / 2).rotateY((float) Math.PI).translate(side / 16F, 0.125F, -0.625F).mul(third(ch, side));
        Vector3f to = m.transformPosition(new Vector3f(fore));
        within(m.getTranslation(new Vector3f()), to, shoulders);
        aim(to.sub(shoulders[3], shoulders[4], shoulders[5]), -side, out, 3);
        return out;
    }

    /** An arm of the game is as long as it is. What is out of its reach it takes as far towards {@code fore} as it can, on the line from the other hand. */
    private static void within(Vector3f grip, Vector3f fore, float[] shoulders) {
        float reach = PALM_Y * PALM_Y + 1;
        if (fore.distanceSquared(shoulders[3], shoulders[4], shoulders[5]) <= reach) return;
        Vector3f way = new Vector3f(fore).sub(grip), from = new Vector3f(grip).sub(shoulders[3], shoulders[4], shoulders[5]);
        float a = way.lengthSquared(), b = way.dot(from), c = from.lengthSquared() - reach, d = b * b - a * c;
        float t = a < 1e-4F ? 0 : Math.max(0, Math.min(1, (-b + (d > 0 ? (float) Math.sqrt(d) : 0)) / a));
        fore.set(grip).fma(t, way);
    }

    /** Turns an arm so that its palm points at {@code to}, seen from its shoulder. The palm lies a pixel beside the axis of the arm. */
    static void aim(Vector3f to, int side, float[] out, int at) {
        Vector3f d = new Vector3f(to).normalize();
        out[at] = -(float) Math.acos(Math.max(-1, Math.min(1, d.y)));
        out[at + 1] = Math.abs(d.x) + Math.abs(d.z) < 1e-3F ? 0 : (float) Math.atan2(-d.x, -d.z);
        out[at + 2] = 0;
        // the palm is at (-side, PALM_Y): turn back what that is beside the axis
        out[at + 1] += side * (float) Math.atan2(1, PALM_Y) * (float) Math.abs(Math.sin(out[at]));
    }
}
