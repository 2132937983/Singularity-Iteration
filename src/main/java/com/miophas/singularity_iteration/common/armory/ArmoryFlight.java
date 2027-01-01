package com.miophas.singularity_iteration.common.armory;

import java.util.function.DoubleFunction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Where pieces start and end, and the ways between the Armory, its hall and a wearer; shared by the simulation, the clients and the
 * read-out of the remote, so that all agree.
 *
 * <p>0.1.11.463: how long a piece takes, the way it meets its wearer and how its parts close is {@code common.advent}'s
 * ({@link com.miophas.singularity_iteration.common.advent.Course}, {@code Choreography}). What is left here: the hatch before the start
 * ({@link #HATCH_TICKS}), the way out of a bay of the hall ({@link #leave}), and the way home.
 */
public final class ArmoryFlight {
    private ArmoryFlight() {}

    private static final int MAX_TICKS = 80;
    /** Warning buzzer and hatch opening before the first launch. */
    public static final int SEQUENCE_LEAD = 14;
    /** Visible pressurise-and-rise out of the hatch before a piece launches. */
    public static final int HATCH_TICKS = 10;
    /** A drawn blade turns once round itself before it comes into the hand: when that starts, and how long it takes. */
    public static final int HOVER_TICKS = 9;
    public static final int SNAP_TICKS = 7;
    /** Fraction of the flight at which the retro-thrust air brake fires. */
    public static final double BRAKE_AT = 0.76;
    /** Launch / assembly order: legs up, helmet last. */
    public static final ArmoryPiece[] SEQUENCE = {ArmoryPiece.FEET, ArmoryPiece.LEGS, ArmoryPiece.CHEST,
        ArmoryPiece.OFFHAND, ArmoryPiece.MAINHAND, ArmoryPiece.HEAD};
    public static final float DOCK_FRACTION = 0.25F;
    /** Within this distance pieces launch from the Armory itself, beyond it they arrive from the sky. */
    public static final double LOCAL_LAUNCH_RANGE = 64.0;

    /** Body point a piece docks to, from an entity position (feet) and body yaw in degrees. */
    public static Vec3 dockPoint(Vec3 feet, float height, float bodyYaw, ArmoryPiece piece) {
        double yaw = Math.toRadians(bodyYaw);
        // Minecraft: yaw 0 faces +Z; the entity's right is -X rotated by yaw
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        return new Vec3(feet.x + rx * piece.side, feet.y + height * piece.heightFraction, feet.z + rz * piece.side);
    }

    public static Vec3 dockPoint(Entity entity, float partialTick, ArmoryPiece piece) {
        Vec3 feet = entity.getPosition(partialTick);
        float yaw = entity instanceof LivingEntity living
            ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot) : entity.getYRot();
        return dockPoint(feet, entity.getBbHeight(), yaw, piece);
    }

    /** Ticks a detached piece spends popping off the body before its thrusters fire. */
    public static final int PURGE_TICKS = 12;
    /** Detached pieces leave faster than suits arrive. */
    public static final double RETURN_SPEED = 1.7;

    /** Ease: smooth start and smooth docking. */
    public static double ease(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static Vec3 forward(float bodyYaw) {
        double yaw = Math.toRadians(bodyYaw);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /**
     * Delivery curve from the launch point to the hold point: climbs out of the hatch,
     * swings wide to one side (alternating per piece) and comes in from in front of the
     * wearer, so pieces line up face-on before the snap.
     */
    public static Vec3 approach(Vec3 start, Vec3 hold, Vec3 forward, ArmoryPiece piece, double e) {
        double d = start.distanceTo(hold);
        Vec3 dir = hold.subtract(start);
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x).scale((piece.ordinal() % 2 == 0 ? 1 : -1) * (1.5 + Math.min(d, 40) * 0.08));
        Vec3 c1 = start.add(0, 3.0 + 0.12 * Math.min(d, 60), 0).add(side);
        Vec3 c2 = hold.add(forward.scale(Math.min(5.0, 2.0 + d / 4))).add(0, 0.9, 0);
        double u = 1 - e;
        return start.scale(u * u * u).add(c1.scale(3 * u * u * e)).add(c2.scale(3 * u * e * e)).add(hold.scale(e * e * e));
    }

    private static double length(DoubleFunction<Vec3> curve) {
        double len = 0;
        Vec3 prev = curve.apply(0);
        for (int i = 1; i <= 32; i++) {
            Vec3 p = curve.apply(i / 32.0);
            len += p.distanceTo(prev);
            prev = p;
        }
        return len;
    }

    // ------------------------------------------------------------------ 0.1.11.445: the full-size hall

    /**
     * The way of a piece between its place on the suit in a bay ({@code seat}) and the open: level out to the {@code mouth} of the
     * bay, then through the {@code gate} in the direction {@code through}: the ring overhead or the open front. {@code gate} is null
     * while the wearer stands in the hall. So nothing flies through the frame, and what comes home goes the same way back.
     */
    public record Way(Vec3 seat, Vec3 mouth, @Nullable Vec3 gate, Vec3 through) {
        /** The way the bay looks. */
        public Vec3 ahead() { return new Vec3(mouth.x - seat.x, 0, mouth.z - seat.z).normalize(); }
    }

    /** Ticks a piece that comes home needs from the mouth of its bay to its place on the suit. */
    public static final int SEAT_TICKS = 12;

    /** The delivery curve from the mouth of a bay to the hold point, as {@link #approach} from a hatch. */
    public static Vec3 leave(Way way, Vec3 hold, Vec3 forward, ArmoryPiece piece, double e) {
        Vec3 mouth = way.mouth;
        if (way.gate == null) {
            double d = mouth.distanceTo(hold);
            return cubic(mouth, mouth.add(way.ahead().scale(Math.min(1.5, d * 0.5))).add(0, 0.3, 0),
                hold.add(forward.scale(Math.min(2.0, d * 0.4))).add(0, 0.3, 0), hold, e);
        }
        double in = mouth.distanceTo(way.gate) * 1.1, out = way.gate.distanceTo(hold) * 1.25 + 1, split = in / (in + out), bend = in * 0.38;
        if (e < split) return cubic(mouth, mouth.add(way.ahead().scale(bend)), way.gate.subtract(way.through.scale(bend)), way.gate, e / split);
        // once in the open the pieces fan out to both sides, as they do over a hatch
        Vec3 flat = new Vec3(hold.x - way.gate.x, 0, hold.z - way.gate.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x).scale((piece.ordinal() % 2 == 0 ? 1 : -1) * (0.6 + Math.min(out, 40) * 0.08));
        double on = Mth.clamp(bend * (1 - split) / split, 0.5, out * 0.45);
        return cubic(way.gate, way.gate.add(way.through.scale(on)), hold.add(forward.scale(Math.min(5.0, 2.0 + out / 4))).add(0, 0.9, 0).add(side), hold, (e - split) / (1 - split));
    }

    public static double leaveLength(Way way, Vec3 hold, Vec3 forward, ArmoryPiece piece) { return length(e -> leave(way, hold, forward, piece, e)); }

    /** The curve home from {@code from} to the mouth of the bay. */
    public static Vec3 comeHome(Way way, Vec3 from, double e) {
        Vec3 mouth = way.mouth;
        if (way.gate == null) return cubic(from, from.add(0, 0.6, 0), mouth.add(way.ahead().scale(1.2)), mouth, e);
        double out = from.distanceTo(way.gate) * 1.25 + 1, in = way.gate.distanceTo(mouth) * 1.1, split = out / (in + out), bend = in * 0.38;
        double on = Mth.clamp(bend * split / (1 - split), 0.5, out * 0.45);
        if (e < split) return cubic(from, from.add(0, 1.5 + 0.08 * Math.min(out, 60), 0), way.gate.add(way.through.scale(on)), way.gate, e / split);
        return cubic(way.gate, way.gate.subtract(way.through.scale(bend)), mouth.add(way.ahead().scale(bend)), mouth, (e - split) / (1 - split));
    }

    /** Ticks of the flight home into a bay, with the last glide onto the suit. */
    public static int homeTicks(Way way, Vec3 from) {
        return Mth.clamp((int) Math.round(length(e -> comeHome(way, from, e)) / (RETURN_SPEED * 0.6)), 16, MAX_TICKS) + SEAT_TICKS;
    }

    private static Vec3 cubic(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double e) {
        double u = 1 - e, k0 = u * u * u, k1 = 3 * u * u * e, k2 = 3 * u * e * e, k3 = e * e * e;
        return new Vec3(a.x * k0 + b.x * k1 + c.x * k2 + d.x * k3, a.y * k0 + b.y * k1 + c.y * k2 + d.y * k3, a.z * k0 + b.z * k1 + c.z * k2 + d.z * k3);
    }

    /** Detached pieces accelerate hard away from the body. */
    public static double boost(double t) {
        t = Mth.clamp(t, 0, 1);
        return Math.pow(t, 2.2);
    }

    /** How far (blocks) a purged piece is blown off the body. */
    public static final double BURST_DISTANCE = 1.9;

    /** Burst displacement curve over the purge: explosive pop in 5 ticks, then a slow drift. */
    public static double burstCurve(float age) {
        if (age <= 0) return 0;
        if (age < 5) return 1 - Math.pow(1 - age / 5.0, 4);
        return 1 + 0.025 * (age - 5);
    }

    /**
     * Where a piece pops to when it is purged off the body: every piece blows out in its own
     * direction (helmet up and back, chest forward and up, legs out front-low, boots back and
     * down, hands sideways) so the suit bursts open in all directions at once; in blocks,
     * rotated by body yaw.
     */
    public static Vec3 purgeOffset(ArmoryPiece piece, float bodyYaw, double amount) {
        double fwd, up, right;
        switch (piece) {
            case HEAD -> { fwd = -0.3; up = 0.62; right = 0.12; }
            case CHEST -> { fwd = 0.62; up = 0.3; right = -0.1; }
            case LEGS -> { fwd = 0.35; up = -0.1; right = 0.55; }
            case FEET -> { fwd = -0.55; up = -0.05; right = -0.4; }
            case OFFHAND -> { fwd = 0.1; up = 0.2; right = -0.7; }
            default -> { fwd = 0.1; up = 0.2; right = 0.7; }
        }
        double yaw = Math.toRadians(bodyYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);       // body forward
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);      // body right
        return new Vec3((fx * fwd + rx * right) * amount, up * amount, (fz * fwd + rz * right) * amount);
    }

    /** Point on the curve at already-eased parameter e. */
    public static Vec3 bezier(Vec3 start, Vec3 end, double e) {
        double d = start.distanceTo(end);
        Vec3 c1 = start.add(0, 2.5 + 0.12 * Math.min(d, 60), 0);
        Vec3 back = start.subtract(end);
        Vec3 flat = new Vec3(back.x, 0, back.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 c2 = end.add(flat.scale(Math.min(3.0, 0.3 + d / 3))).add(0, 1.2, 0);
        double u = 1 - e;
        return start.scale(u * u * u).add(c1.scale(3 * u * u * e)).add(c2.scale(3 * u * e * e)).add(end.scale(e * e * e));
    }

    /** Length of the curve, sampled. */
    public static double length(Vec3 start, Vec3 end) {
        double len = 0;
        Vec3 prev = start;
        for (int i = 1; i <= 24; i++) {
            Vec3 p = bezier(start, end, i / 24.0);
            len += p.distanceTo(prev);
            prev = p;
        }
        return len;
    }

    public static int returnTicksFor(double length) {
        return Mth.clamp((int) Math.round(length / RETURN_SPEED), 12, MAX_TICKS);
    }

    /**
     * Launch point: the Armory top when it is in the same dimension and close by,
     * otherwise a point high in the sky towards the Armory (or straight above for
     * another dimension) so the flight stays visible and inside loaded chunks.
     */
    public static Vec3 launchPoint(Vec3 player, Vec3 armoryTop, boolean sameDimension, ArmoryPiece piece) {
        if (sameDimension && player.distanceTo(armoryTop) <= LOCAL_LAUNCH_RANGE) {
            return armoryTop.add((piece.ordinal() - 2.5) * 0.12, 0, 0);
        }
        Vec3 dir = sameDimension ? armoryTop.subtract(player) : new Vec3(1, 0, 0.35);
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        double spread = (piece.ordinal() - 2.5) * 1.5;
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        return player.add(flat.scale(30)).add(side.scale(spread)).add(0, 16 + piece.ordinal(), 0);
    }
}
