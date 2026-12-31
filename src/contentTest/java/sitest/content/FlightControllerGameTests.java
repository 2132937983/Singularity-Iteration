package sitest.content;

import com.miophas.singularity_iteration.common.suit.FlightController;
import com.miophas.singularity_iteration.common.suit.FlightController.Controls;
import com.miophas.singularity_iteration.common.suit.FlightController.Cue;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.rule.FlightGuard;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.421: {@link FlightController} flown through whole flights over flat ground at height 0, without a client. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class FlightControllerGameTests {
    private FlightControllerGameTests() {}

    private enum Core { PLAIN, GRAVITON, PROPULSION }

    private static final Controls NONE = keys(0, false, false), BOOST = keys(0, false, true), SNEAK = keys(0, true, false),
        FORWARD = keys(1, false, false), BACK = keys(-1, false, false);

    private static Controls keys(float forward, boolean sneak, boolean boost) { return new Controls(forward, 0, false, sneak, boost); }

    /** A flyer; the view is level, yaw 0 is +z. */
    private static final class Pilot implements FlightController.Surroundings {
        final FlightController flight = new FlightController();
        final List<Cue> cues = new ArrayList<>();
        final Core core;
        Vec3 pos;
        float yaw, coherence = 100;
        int chunks = 3;
        double hill = Double.NaN;
        /** A wall across the way at this z; NaN for none, and the guard is off then. */
        double wall = Double.NaN;

        Pilot(Core core, double height) {
            this.core = core;
            pos = new Vec3(0, height, 0);
        }

        Pilot fly(int ticks, Controls keys) {
            for (int i = 0; i < ticks; i++) {
                if (!flight.ready(true, pos.y <= 0, Vec3.ZERO, cues::add)) continue;
                Vec3 v = flight.steer(new FlightController.Flyer(pos, yaw, Vec3.directionFromRotation(0, yaw), pos.y <= 0, false, false,
                    core == Core.GRAVITON, core == Core.PROPULSION, 1, coherence, false), keys, this, cues::add);
                boolean hit = pos.y + v.y <= 0;
                Vec3 to = hit ? new Vec3(pos.x + v.x, 0, pos.z + v.z) : pos.add(v);
                flight.moved(to.subtract(pos), hit, hit);
                pos = to;
                if (!flight.flying()) return this;   // landed
            }
            return this;
        }

        Pilot tapTwice(Controls keys) { return fly(1, keys).fly(1, NONE).fly(1, keys); }

        @Override public double altitude() { return Math.min(128, pos.y); }
        @Override public int clearChunks(Vec3 direction) { return chunks; }
        @Override public double groundAhead(Vec3 direction, double altitude) { return hill; }
        @Override public FlightGuard.Way guarded() {
            return Double.isNaN(wall) ? null : (x, y, z, dx, dy, dz) -> dz > 0 && z <= wall && z + dz > wall ? (wall - z) / dz : 1;
        }
    }

    private static void near(GameTestHelper h, double got, double want, double within, String what) {
        h.assertTrue(Math.abs(got - want) <= within, what + ": " + got + ", not " + want);
    }

    /** Every core reaches its speed; a turn keeps the momentum for a while; the released key slows down. */
    @GameTest(template = "empty")
    public static void cruise(GameTestHelper h) {
        for (Core core : Core.values()) {
            var p = new Pilot(core, 100).fly(160, BOOST);
            near(h, p.flight.speed(), ManeuverRules.topSpeed(core == Core.GRAVITON, core == Core.PROPULSION, false), 0.02, core + " top speed");
            h.assertTrue(p.cues.equals(List.of(Cue.START)), core + " cues " + p.cues);
        }
        var p = new Pilot(Core.PLAIN, 100).fly(160, BOOST);
        p.yaw = 90;   // to -x
        p.fly(1, BOOST);
        h.assertTrue(p.flight.velocity().z > 2, "the turn took the momentum at once: " + p.flight.velocity());
        p.fly(120, BOOST);
        near(h, p.flight.velocity().x, -ManeuverRules.STANDARD_TOP_SPEED, 0.05, "speed after the turn");
        near(h, p.fly(200, NONE).flight.speed(), 0, 0.01, "speed without the key");
        p.chunks = 0;
        p.fly(160, BOOST);
        h.assertTrue(p.flight.chunkBuffered() && p.flight.speed() < 3, "full speed into chunks that are not loaded: " + p.flight.speed());
        h.succeed();
    }

    /** 0.1.11.450: the guard stops a flyer in front of a wall at every speed, and lets go once they look away. */
    @GameTest(template = "empty")
    public static void theGuardBrakesBeforeAWall(GameTestHelper h) {
        for (Core core : Core.values()) {
            var p = new Pilot(core, 100);
            p.fly(110, BOOST);
            double fast = p.flight.speed();
            p.wall = p.pos.z + 150;   // the fastest core would have met a fixed one while it still gained speed
            for (int i = 0; i < 300; i++) {
                p.fly(1, BOOST);
                h.assertTrue(p.pos.z < p.wall || p.flight.speed() < 1.2, core + " met the wall with " + p.flight.speed());
                if (p.cues.contains(Cue.GUARD)) break;
            }
            h.assertTrue(p.cues.contains(Cue.GUARD) && (p.flight.flags() & ManeuverRules.FLAG_AIR_BRAKE) != 0, core + " did not brake, " + p.cues);
            p.yaw = 90;   // along the wall
            for (int i = 0; i < 100; i++) {
                double before = p.pos.z;
                p.fly(1, BOOST);
                h.assertTrue(p.pos.z < p.wall || p.pos.z - before < 0.5, core + " slid into the wall with " + (p.pos.z - before));
            }
            h.assertTrue(!p.flight.guarding() && p.flight.speed() > 1.5, core + " still held at " + p.flight.speed() + " (it had " + fast + ")");
        }
        h.succeed();
    }

    /** A sneak tap locks the speed, two start the autopilot: heading and altitude held, over a hill; the stick takes over. */
    @GameTest(template = "empty")
    public static void lockAndAutopilot(GameTestHelper h) {
        var p = new Pilot(Core.PLAIN, 100).fly(60, BOOST).fly(1, SNEAK);
        double speed = p.flight.pace();
        p.fly(100, NONE);
        h.assertTrue(p.flight.locked(), "one tap does not lock");
        near(h, p.flight.speed(), speed, 0.15, "locked speed");
        p.fly(1, SNEAK);
        h.assertTrue(!p.flight.locked() && p.cues.get(p.cues.size() - 1) == Cue.LOCK_OFF, "a second tap later unlocks");
        p.fly(20, BOOST).tapTwice(SNEAK);
        h.assertTrue(p.flight.autopilot(), "two taps: no autopilot, " + p.cues);
        p.yaw = 90;
        p.hill = 120;
        double x = p.pos.x;
        p.fly(300, NONE);
        near(h, p.pos.x, x, 0.1, "the autopilot followed the view");
        near(h, p.pos.y, 120 + ManeuverRules.AUTOPILOT_SAFE_CLEARANCE, 1.5, "height over the hill");
        p.hill = Double.NaN;
        near(h, p.fly(300, NONE).pos.y, 100, 1.5, "height after the hill");
        h.assertTrue((p.flight.flags() & ManeuverRules.FLAG_AUTOPILOT) != 0, "the flags say nothing of it");
        h.assertTrue(!p.fly(1, FORWARD).flight.autopilot(), "the stick does not take over");
        h.succeed();
    }

    /** Back stick: the brake stops the flight, then waits before it flies backwards. */
    @GameTest(template = "empty")
    public static void airBrake(GameTestHelper h) {
        var p = new Pilot(Core.PLAIN, 100).fly(160, BOOST);
        int ticks = 0;
        while (ticks < 200 && (ticks == 0 || p.flight.airBraking())) {
            p.fly(1, BACK);
            ticks++;
        }
        h.assertTrue(ticks > 3 && ticks < 60 && p.cues.contains(Cue.AIR_BRAKE), "braked for " + ticks + " ticks, " + p.cues);
        near(h, p.flight.velocity().length(), 0, 1.0E-9, "speed after the brake");
        near(h, p.fly(3, BACK).flight.velocity().length(), 0, 1.0E-9, "speed in the pause");
        h.assertTrue(p.fly(20, BACK).flight.velocity().z < -0.3, "does not fly backwards after the pause");
        h.succeed();
    }

    /** The slam: two sneak taps in a hover with the graviton core, high enough; the ground ends it and the flight. */
    @GameTest(template = "empty")
    public static void slam(GameTestHelper h) {
        h.assertTrue(!new Pilot(Core.GRAVITON, ManeuverRules.SLAM_MIN_ALTITUDE - 1).tapTwice(SNEAK).flight.slamming(), "a slam from too low");
        h.assertTrue(!new Pilot(Core.PLAIN, 60).tapTwice(SNEAK).flight.slamming(), "a slam without the core");
        var p = new Pilot(Core.GRAVITON, 60).tapTwice(SNEAK);
        h.assertTrue(p.flight.slamming() && p.flight.velocity().y < -1, "no slam, " + p.cues);
        p.fly(40, NONE);
        h.assertTrue(p.pos.y == 0 && !p.flight.slamming(), "still falling at " + p.pos.y);
        p = new Pilot(Core.GRAVITON, 100).tapTwice(SNEAK);
        p.flight.allow((byte) 0);
        h.assertTrue(!p.flight.slamming(), "the server cannot end it");
        h.succeed();
    }

    /** The slipstream: two taps of boost, the second held, fast and with coherence; the server or the key ends it. */
    @GameTest(template = "empty")
    public static void slipstream(GameTestHelper h) {
        for (boolean coherent : new boolean[] {true, false}) {
            var p = new Pilot(Core.PROPULSION, 100).fly(160, BOOST);
            p.coherence = coherent ? 100 : 0;
            p.fly(1, NONE).fly(1, BOOST).fly(1, NONE).fly(1, BOOST);
            h.assertTrue(p.flight.slipstream() == coherent, "coherent " + coherent + ": " + p.cues);
            if (!coherent) continue;
            near(h, p.fly(120, BOOST).flight.speed(), ManeuverRules.SLIPSTREAM_TOP_SPEED, 0.1, "slipstream speed");
            h.assertTrue(p.flight.allow((byte) 0) && !p.flight.slipstream(), "the server cannot end it");
            near(h, p.fly(160, BOOST).flight.speed(), ManeuverRules.PROPULSION_TOP_SPEED, 0.05, "speed after it");
        }
        h.succeed();
    }

    /** A start from the ground jumps up; a touch of the ground ends the flight; a reset leaves nothing behind. */
    @GameTest(template = "empty")
    public static void startAndEnd(GameTestHelper h) {
        var p = new Pilot(Core.PLAIN, 0);
        p.flight.ready(false, true, Vec3.ZERO, p.cues::add);
        p.fly(6, NONE);
        h.assertTrue(p.cues.equals(List.of(Cue.START, Cue.TAKEOFF)) && p.pos.y > 3, "take-off to " + p.pos.y + ", " + p.cues);
        p.fly(60, SNEAK);
        h.assertTrue(p.pos.y == 0, "does not sink to the ground: " + p.pos.y);
        p = new Pilot(Core.PLAIN, 100).fly(100, BOOST).fly(1, SNEAK);
        p.flight.reset();
        h.assertTrue(!p.flight.flying() && !p.flight.locked() && p.flight.velocity().equals(Vec3.ZERO) && p.flight.throttle() == 0
            && p.flight.speed() == 0 && p.flight.flags() == 0, "left over after the reset");
        h.succeed();
    }
}
