// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.464: how a thing is held, for the one who holds it and for those who look on. The main hand has the grip; the other hand reaches
 * for its own place on the thing ({@code fore}), wherever that is at this moment, so that it never lets go while parts move.
 */
public final class Hold {
    /** The palm in the space of a right arm of the game: pixels, y down from the shoulder. A left arm: x the other way. */
    public static final float PALM_X = -1, PALM_Y = 9.4F;
    /** Where the arms come from for the one who looks out of his eyes: blocks, x to the side of the main hand, -z ahead. The other arm comes up from below, so that it covers nothing. */
    private static final float[] MAIN = {0.58F, -0.72F, 0.12F}, OTHER = {0.02F, -1.05F, -0.12F};
    /** An arm is drawn as large against the eye as the thing it holds is. */
    private static final float ARM = 0.72F;

    /** A hand on it, or both. */
    public final int hands;
    /** The arm does not swing it like a stick: it works by itself, or the shot moves it. */
    public final boolean steady;
    public final float scale, scaleThird;
    private final float[] first, arm, wrist;
    /** Where the palm is on the thing, when not at its origin: what is read lies on the hand, not in it. */
    private final float[] palm;
    /** Where the two arms come from, when it is held so that the usual way would hide it. */
    private final float[] from, other;
    /** The other hand has something to do only while it is used: a bow is carried in one hand. */
    private final boolean letsGo;
    /** {@code eyeMoves}: as seen, before the thing is turned (x ahead to the other side, y up, -z ahead; sixteenths of a block). {@code twist}: of the body. */
    private final Track[] firstMoves, armMoves, wristMoves, eyeMoves, twist;
    /** How the body stands to what both hands hold, sideways to it: the arms of the game have no elbow, so the shoulder of the other hand has to come ahead. */
    private final Track[] stance;
    /** The arms strike with it in their own way, and every second blow comes back. */
    public final boolean strikes;
    /** How far the arm follows the look, up and down and sideways. */
    private final float look;

    Hold(JsonObject o) {
        hands = o.has("hands") ? o.get("hands").getAsInt() : 1;
        steady = o.has("steady") && o.get("steady").getAsBoolean();
        scale = Rig.num(o, "scale", 0.6F);
        scaleThird = Rig.num(o, "scale3", 0.75F);
        look = Rig.num(o, "look", 0);
        first = six(o.getAsJsonArray("first"));
        firstMoves = Rig.tracks(o.getAsJsonArray("firstMoves"));
        arm = six(o.getAsJsonArray("arm"));
        armMoves = Rig.tracks(o.getAsJsonArray("armMoves"));
        wrist = six(o.getAsJsonArray("wrist"));
        wristMoves = Rig.tracks(o.getAsJsonArray("wristMoves"));
        palm = six(o.getAsJsonArray("palm"));
        eyeMoves = Rig.tracks(o.getAsJsonArray("eyeMoves"));
        twist = Rig.tracks(o.getAsJsonArray("twist"));
        stance = Rig.tracks(o.getAsJsonArray("stance"));
        strikes = o.has("strikes");
        letsGo = o.has("letsGo");
        from = o.has("from") ? six(o.getAsJsonArray("from")) : MAIN;
        other = o.has("other") ? six(o.getAsJsonArray("other")) : OTHER;
    }

    private static float[] six(JsonArray a) {
        float[] out = new float[6];
        if (a != null) for (int i = 0; i < a.size(); i++) out[i] = a.get(i).getAsFloat();
        return out;
    }

    /** How far the arm is where the thing wants it, 0 to 1; else it hangs as the game has it. A blade takes it only for the blow, a shield only while it is raised. */
    public float carries(float[] ch) {
        if (!strikes) return arm[0] != 0 ? 1 : armMoves.length == 0 ? 0 : Math.min(1, Math.max(Math.max(ch[Channel.USE.ordinal()], ch[Channel.DRAW.ordinal()]), ch[Channel.OPEN.ordinal()]));
        float s = Math.max(ch[Channel.SWING.ordinal()], ch[Channel.CROSS.ordinal()]);
        return s <= 0 ? 0 : Math.min(1, Math.min(s * 12, (1 - s) * 3));
    }

    /** It is at work, and not only carried: 0 to 1. Then it is held as it must be, whatever the body does. */
    public float busy(float[] ch) {
        float b = Math.max(Math.max(ch[Channel.AIM.ordinal()], ch[Channel.WORK.ordinal()]), Math.max(ch[Channel.USE.ordinal()], ch[Channel.DRAW.ordinal()]));
        return Math.max(b, strikes ? carries(ch) : ch[Channel.SNAP.ordinal()] > 0 ? 1 : 0);
    }

    /** How far the body is turned on its legs, radians, as the game counts it: the shoulder of a right hand comes ahead below 0. {@code stands}: both hands are free to hold it. */
    public float body(float[] ch, int side, boolean stands) { return twist(ch, side) + (stands && hands > 1 ? sum(stance, ch, side) : 0); }

    private float twist(float[] ch, int side) { return sum(twist, ch, side); }

    private static float sum(Track[] tracks, float[] ch, int side) {
        float a = 0;
        for (Track t : tracks) a += t.amount(ch);
        return side * (float) Math.toRadians(a);
    }

    // ---------------------------------------------------------------------------------------------- the one who holds it
    /**
     * From the space of the thing into that of the eye (blocks, -z ahead). {@code away}: 1 while it is put away; {@code side} 1 right, -1 left.
     * It stays in its lower corner: nothing of the hold moves the grip over the middle of the view.
     */
    public Matrix4f first(Motion motion, float away, int side) {
        float[] ch = motion.ch;
        float ready = 1 - ch[Channel.READY.ordinal()];
        ready = ready * ready * (3 - 2 * ready);
        Matrix4f m = new Matrix4f().translate(side * first[0] / 16, first[1] / 16 - 0.6F * away - 0.22F * ready, first[2] / 16);
        if (eyeMoves.length > 0) move(m.scale(1 / 16F), eyeMoves, ch, side).scale(16);
        m.rotateY((float) Math.toRadians(side * first[4] - motion.lagYaw)).rotateX((float) Math.toRadians(first[3] + motion.lagPitch - 24 * ready))
            .rotateZ((float) Math.toRadians(side * (first[5] + 16 * ready)));
        m.scale(scale / 16);
        move(m, firstMoves, ch, side);
        return m.translate(-side * palm[0], -palm[1], -palm[2]);
    }

    /** Where the palm is, in the space of the thing. */
    public Vector3f palm(int side) { return new Vector3f(side * palm[0], palm[1], palm[2]); }

    /** Where the other hand goes, in the space of the thing: always on its own side of it. Null: it has nothing to do there. */
    public Vector3f fore(Rig rig, Matrix4f[] at, int side) { return hands < 2 ? null : rig.socket("fore", at, side < 0); }

    /** How much of the other hand is on it, 0 to 1. */
    public float grips(float[] ch) {
        if (hands < 2) return 0;
        if (!letsGo) return 1;
        float s = ch[Channel.SNAP.ordinal()];
        return Math.max(Math.max(ch[Channel.USE.ordinal()], ch[Channel.DRAW.ordinal()]), Math.max(0, Math.min(1, Math.min(s * 5, (1 - s) * 4))));
    }

    /** An arm of the one who looks, {@code main}: the one with the grip: from the space of the arm part (blocks, y down, as the game draws a single arm) into that of the eye. */
    public Matrix4f reach(Vector3f grip, boolean right, boolean main, boolean slim) {
        int side = right ? 1 : -1;
        float[] from = main ? this.from : other;
        Vector3f y = new Vector3f(grip).sub((main ? side : -side) * from[0], from[1], from[2]).normalize();
        Vector3f z = new Vector3f(0, -1, 0);
        z.fma(-z.dot(y), y);
        if (z.lengthSquared() < 1e-4F) z.set(0, 0, 1).fma(-y.z, y);
        z.normalize();
        Vector3f x = new Vector3f(y).cross(z);
        // the arm hangs from its pivot (5 to the side, 2 down, as the game sets it for both widths); the palm goes to the grip
        float px = -side * 5 + side * (slim ? PALM_X / 2 : PALM_X), py = 2 + PALM_Y;
        return new Matrix4f(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, grip.x, grip.y, grip.z, 1).scale(ARM).translate(-px / 16, -py / 16, 0);
    }

    // ---------------------------------------------------------------------------------------------- those who look on
    /** From the space of the thing into that of the hand, as the game leaves it for an item (blocks). */
    public Matrix4f third(float[] ch, int side) {
        Matrix4f m = new Matrix4f().translate(0, -0.125F, 0.0375F);
        m.rotateY((float) Math.toRadians(side * wrist[1])).rotateX((float) Math.toRadians(wrist[0])).rotateZ((float) Math.toRadians(side * wrist[2]));
        m.scale(scaleThird / 16);
        m.translate(side * wrist[3], wrist[4], wrist[5]);
        move(m, wristMoves, ch, side);
        return m.translate(-side * palm[0], -palm[1], -palm[2]);
    }

    /**
     * The same for a body that moves its arms in its own way (a Wingman, a monster, an armour stand): what is aimed points along the arm,
     * everything else lies in the hand as it does at rest.
     */
    public Matrix4f plain(int side) {
        float s = scaleThird / 16;
        Matrix4f m = new Matrix4f().translate(0, -0.125F, 0.0375F);
        if (!steady) m.rotateY((float) Math.toRadians(side * wrist[1])).rotateX((float) Math.toRadians(wrist[0])).rotateZ((float) Math.toRadians(side * wrist[2]));
        m.scale(s);
        if (!steady) m.translate(side * wrist[3], wrist[4], wrist[5]);
        return m.translate(-side * palm[0], -palm[1], -palm[2]);
    }

    private static Matrix4f move(Matrix4f m, Track[] tracks, float[] ch, int side) {
        for (Track t : tracks) {
            float a = t.amount(ch);
            if (a == 0) continue;
            float s = t.op == 0 || t.op == 4 || t.op == 5 ? side * a : a, r = (float) Math.toRadians(s);
            switch (t.op) {
                case 0 -> m.translate(s, 0, 0);
                case 1 -> m.translate(0, s, 0);
                case 2 -> m.translate(0, 0, s);
                case 3 -> m.rotateX(r);
                case 4 -> m.rotateY(r);
                default -> m.rotateZ(r);
            }
        }
        return m;
    }

    /**
     * The turn of both arms, radians: x y z of the arm with the grip, then of the other, which has the thing at {@code fore} (NaN when it has
     * no place there; how much of it is there says {@link #grips}). {@code headX}, {@code headY}: the look against the body; {@code shoulders}: pivots of the two arms in pixels.
     */
    public float[] arms(Rig rig, float[] ch, Matrix4f[] at, float headX, float headY, boolean right, float[] shoulders, float[] out) {
        int side = right ? 1 : -1;
        float x = arm[0], y = side * arm[1], z = side * arm[2];
        for (Track t : armMoves) {
            float a = t.amount(ch);
            if (t.op == 3) x += a; else if (t.op == 4) y += side * a; else if (t.op == 5) z += side * a;
        }
        // what is aimed, drawn or at work goes where the eyes go
        float a0 = Math.max(Math.max(ch[Channel.AIM.ordinal()], ch[Channel.WORK.ordinal()]), Math.max(ch[Channel.USE.ordinal()], ch[Channel.DRAW.ordinal()] * ch[Channel.USE.ordinal()])), eyes = look + (1 - look) * a0;
        // the look turns the arm with all it holds, so that what is aimed points there at every height
        Vector3f turn = new Matrix3f().rotateY(headY * eyes + twist(ch, side)).rotateX(headX * eyes).rotateZYX((float) Math.toRadians(z), (float) Math.toRadians(y), (float) Math.toRadians(x)).getEulerAnglesZYX(new Vector3f());
        out[0] = turn.x;
        out[1] = turn.y;
        out[2] = turn.z;
        out[3] = Float.NaN;
        Vector3f fore = grips(ch) == 0 ? null : fore(rig, at, side);
        if (fore == null) return out;
        Matrix4f m = new Matrix4f().translate(shoulders[0], shoulders[1], shoulders[2]).rotateZYX(out[2], out[1], out[0]);
        m.scale(16).rotateX((float) -Math.PI / 2).rotateY((float) Math.PI).translate(side / 16F, 0.125F, -0.625F).mul(third(ch, side)).transformPosition(fore);
        within(m.transformPosition(palm(side)), fore, shoulders);
        aim(fore.sub(shoulders[3], shoulders[4], shoulders[5]), -side, out, 3);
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
