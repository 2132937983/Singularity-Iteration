package sitest.content;

import com.miophas.singularity_iteration.common.armory.WingmanBearing;
import com.miophas.singularity_iteration.common.armory.WingmanBearing.Body;
import com.miophas.singularity_iteration.common.armory.WingmanBearing.Sense;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanHold;
import com.miophas.singularity_iteration.common.armory.WingmanMoves;
import com.miophas.singularity_iteration.common.armory.WingmanPilot;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import com.miophas.singularity_iteration.common.armory.WingmanStrikes;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** 0.1.11.434: how a Wingman carries itself between its strikes ({@link WingmanBearing}), checked as the renderer draws it: tilt and roll about the waist, then the parts. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanBearingGameTests {
    private WingmanBearingGameTests() {}

    private static final float RAD = (float) Math.PI / 180;

    private static Sense sense(Consumer<Sense> as) {
        Sense s = new Sense();
        s.hold = WingmanHold.HELD;
        as.accept(s);
        return s;
    }

    /** The body after {@code ticks} of {@code s}, {@code step} ticks a frame. */
    private static void run(Body b, Sense s, float ticks, float step) {
        float to = s.time + ticks;
        b.step(s);
        while (s.time < to - 1.0E-3F) {
            s.time = Math.min(to, s.time + step);
            b.step(s);
        }
    }

    private static float[] settled(Consumer<Sense> as) {
        Body b = new Body();
        run(b, sense(as), 40, 0.5F);
        return b.pose;
    }

    private static Matrix3f lean(float[] p) { return new Matrix3f().rotationX(p[WingmanMoves.TILT] * RAD).rotateZ(-p[WingmanMoves.ROLL] * RAD); }

    /** Where the end of a limb is against the neck, model pixels in the world's frame: y down, ahead is -z. */
    private static Vector3f end(float[] p, int part, float stride, boolean left) {
        WingmanRig.Part a = WingmanBearing.parts(p, stride, 0, 0, 0, left)[part];
        return lean(p).transform(new Matrix3f().rotationZYX(a.zRot(), a.yRot(), a.xRot()).transform(new Vector3f(0, 12, 0)).add(a.x(), a.y(), a.z()));
    }

    private static Vector3f feet(float[] p) { return end(p, WingmanRig.RIGHT_LEG, 0, false).add(end(p, WingmanRig.LEFT_LEG, 0, false)).mul(0.5F); }

    /** A start, a dash, a stop, a slide, a climb and a dive each have an outline of their own. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void whatItDoesReadsInItsOutline(GameTestHelper h) {
        float[] hover = settled(s -> { }), coil = settled(s -> s.push = 0.12F), dash = settled(s -> s.ahead = 1), stop = settled(s -> { s.ahead = 0.4F; s.push = -0.12F; });
        h.assertTrue(feet(hover).y > 22, "a hover does not stand upright: " + feet(hover));
        h.assertTrue(feet(coil).y < feet(hover).y - 3 && feet(coil).z < -4, "a start does not draw the legs up: " + feet(coil));
        h.assertTrue(feet(dash).z > 16 && feet(dash).y < 14, "a dash does not lie along its way: " + feet(dash));
        h.assertTrue(end(dash, WingmanRig.RIGHT_ARM, 0, false).z > 6, "a dash does not trail the weapon: " + end(dash, WingmanRig.RIGHT_ARM, 0, false));
        h.assertTrue(feet(stop).z < -14, "a stop does not throw the legs ahead: " + feet(stop));
        float[] right = settled(s -> s.right = 0.6F), left = settled(s -> s.right = -0.6F);
        h.assertTrue(right[WingmanMoves.ROLL] > 25 && left[WingmanMoves.ROLL] < -25, "a slide does not lean to its side: " + right[WingmanMoves.ROLL] + " " + left[WingmanMoves.ROLL]);
        float apart = end(right, WingmanRig.LEFT_LEG, 0, false).distance(end(right, WingmanRig.RIGHT_LEG, 0, false));
        h.assertTrue(apart > 11, "the legs stay together in a slide: " + apart);
        float[] climb = settled(s -> s.up = 0.6F), sink = settled(s -> s.up = -0.6F);
        float[] check = settled(s -> { s.landed = 1; s.onFloor = s.check = true; });
        h.assertTrue(end(check, WingmanRig.LEFT_ARM, 0, false).z < -8 && check[WingmanBearing.LOOK] > 30, "it does not look over its suit: " + end(check, WingmanRig.LEFT_ARM, 0, false));
        h.assertTrue(feet(climb).y > feet(sink).y && Math.abs(feet(climb).z) < 5, "a climb is not drawn out: " + feet(climb) + " " + feet(sink));
        h.succeed();
    }

    /** 0.1.11.450: whoever falls, hangs, pulls, dives after somebody, holds somebody or gives charge can be told apart with the HUD off. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void theBodyTellsWhoIsInTrouble(GameTestHelper h) {
        float[][] pose = new float[WingmanBearing.GIVES + 1][];
        for (int i = 0; i < pose.length; i++) {
            int plight = i;
            pose[i] = settled(s -> { s.plight = plight; if (plight == WingmanBearing.FALLS) s.up = -1; });
        }
        int right = WingmanRig.RIGHT_ARM, left = WingmanRig.LEFT_ARM;
        float neck = 0;
        h.assertTrue(end(pose[WingmanBearing.FALLS], right, 0, false).y < neck && end(pose[WingmanBearing.FALLS], left, 0, false).y < neck, "the air does not blow the arms of a falling suit up");
        h.assertTrue(end(pose[WingmanBearing.HANGS], right, 0, false).y > neck + 6, "what hangs on a line does not let its arms down");
        h.assertTrue(end(pose[WingmanBearing.DIVES], right, 0, false).y < neck - 6 || end(pose[WingmanBearing.DIVES], right, 0, false).z < -8, "it does not reach for the one that falls");
        h.assertTrue(end(pose[WingmanBearing.CRADLES], right, 0, false).z < -5 && end(pose[WingmanBearing.CRADLES], left, 0, false).z < -5, "it does not hold its owner in both arms");
        h.assertTrue(end(pose[WingmanBearing.GIVES], left, 0, false).z < -6 && end(pose[WingmanBearing.GIVES], right, 0, false).z > -6, "it does not hold one hand out");
        for (int i = 0; i < pose.length; i++) for (int j = i + 1; j < pose.length; j++) {
            float apart = 0;
            for (int part : new int[]{right, left, WingmanRig.RIGHT_LEG, WingmanRig.LEFT_LEG}) apart += end(pose[i], part, 0, false).distance(end(pose[j], part, 0, false));
            h.assertTrue(apart > 14, i + " and " + j + " look alike: " + apart);
        }
        h.succeed();
    }

    /** 0.1.11.450: a worn part is seen on the body, a whole suit shows nothing, and a thruster cuts out more often the worse it is. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void wearShowsInTheBody(GameTestHelper h) {
        float[] whole = settled(s -> { }), left = settled(s -> s.wornLeft = 0.9F), right = settled(s -> s.wornRight = 0.9F);
        h.assertTrue(Math.abs(whole[WingmanMoves.ROLL]) < 1, "a whole suit lists");
        h.assertTrue(left[WingmanMoves.ROLL] * right[WingmanMoves.ROLL] < 0 && Math.abs(left[WingmanMoves.ROLL]) > 5, "a dead thruster does not let its side down: " + left[WingmanMoves.ROLL] + " " + right[WingmanMoves.ROLL]);
        float before = 0;
        for (float worn : new float[]{0, 0.4F, 0.7F, 1}) {
            float out = 0;
            for (int t = 0; t < 4000; t++) out += WingmanBearing.cough(t, worn) > 0.5F ? 1 : 0;
            h.assertTrue(worn == 0 ? out == 0 : out > before && out < 3600, "worn " + worn + ": out for " + out + " of 4000");
            before = out;
        }
        h.succeed();
    }

    /** 0.1.11.445: what drives it shows: thrust throws the body into a start and a turn, a gravity core hardly leans, light alone spreads the arms. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void theCoreShowsInTheFlight(GameTestHelper h) {
        float[][] fast = new float[4][], start = new float[4][], slide = new float[4][];
        for (int core = 0; core < 4; core++) {
            int c = core;
            fast[c] = settled(s -> { s.core = c; s.ahead = 0.6F; });
            start[c] = settled(s -> { s.core = c; s.ahead = 0.5F; s.push = 0.1F; });
            slide[c] = settled(s -> { s.core = c; s.right = 0.6F; });
        }
        int tilt = WingmanMoves.TILT, roll = WingmanMoves.ROLL, arm = WingmanMoves.RIGHT_ARM + 2;
        h.assertTrue(start[WingmanBearing.THRUST][tilt] > start[WingmanBearing.PLAIN][tilt] + 5, "thrust does not dig in");
        h.assertTrue(fast[WingmanBearing.GRAVITY][tilt] < fast[WingmanBearing.PLAIN][tilt] * 0.6F && slide[WingmanBearing.GRAVITY][roll] < slide[WingmanBearing.PLAIN][roll] * 0.6F, "a fall leans like thrust");
        h.assertTrue(fast[WingmanBearing.SOLAR][arm] > fast[WingmanBearing.PLAIN][arm] + 6, "a glide does not spread the arms");
        h.assertTrue(WingmanBearing.tumbles(WingmanBearing.THRUST, 0.1F, 0.9F) == 1 && WingmanBearing.tumbles(WingmanBearing.PLAIN, 0.1F, -0.9F) == -1
            && WingmanBearing.tumbles(WingmanBearing.GRAVITY, 0, 0.9F) == 0 && WingmanBearing.tumbles(WingmanBearing.THRUST, 1.2F, 0.6F) == 0, "which kicks roll it");
        float last = 0;
        for (float t = 0.1F; t < WingmanBearing.TUMBLE; t += 0.1F) {
            float now = WingmanBearing.tumble(t, 1);
            h.assertTrue(now > last && now - last < 6 && now <= 360, "the roll jumps at " + t);
            last = now;
        }
        h.assertTrue(last > 355 && WingmanBearing.tumble(WingmanBearing.TUMBLE, 1) == 0 && WingmanBearing.tumble(-1, 1) == 0, "it does not end the way it was");
        h.succeed();
    }

    /** The springs are exact: 7 or 240 frames a second give the same body, no number jumps, and at rest it is in the pose it goes for. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void theBodyDoesNotHangOnTheFrameRate(GameTestHelper h) {
        List<Consumer<Sense>> flight = List.of(s -> { }, s -> { s.ahead = 0.2F; s.push = 0.12F; }, s -> { s.ahead = 1.1F; s.push = 0; }, s -> { s.ahead = 0.5F; s.push = -0.12F; },
            s -> { s.ahead = 0; s.push = 0; s.right = 0.6F; s.combat = 1; }, s -> { s.right = 0; s.combat = 0; s.landed = 1; s.onFloor = true; });
        Body[] bodies = {new Body(), new Body(), new Body()};
        float[] frames = {3, 1, 1 / 12F};
        Sense[] senses = {sense(s -> { }), sense(s -> { }), sense(s -> { })};
        for (int leg = 0; leg < flight.size(); leg++) {
            for (int i = 0; i < 3; i++) {
                flight.get(leg).accept(senses[i]);
                if (leg == 1) bodies[i].boost(senses[i].core);
                if (leg == 3) bodies[i].hurt(70);
                float[] last = bodies[i].pose.clone();
                if (i < 2) run(bodies[i], senses[i], 6, frames[i]);
                else for (int f = 0; f < 72; f++) {
                    run(bodies[i], senses[i], frames[i], frames[i]);
                    for (int c = 0; c < WingmanBearing.SIZE; c++) {
                        float now = bodies[i].pose[c];
                        h.assertTrue(Float.isFinite(now) && (leg == 0 || Math.abs(now - last[c]) < 6), "number " + c + " jumps from " + last[c] + " to " + now + " in leg " + leg);
                        last[c] = now;
                    }
                }
            }
            for (int c = 0; c < WingmanBearing.SIZE; c++)
                h.assertTrue(Math.abs(bodies[0].pose[c] - bodies[2].pose[c]) < 0.6F && Math.abs(bodies[1].pose[c] - bodies[2].pose[c]) < 0.6F,
                    "number " + c + " after leg " + leg + ": " + bodies[0].pose[c] + " " + bodies[1].pose[c] + " " + bodies[2].pose[c]);
        }
        run(bodies[1], senses[1], 60, 1);
        float[] to = WingmanBearing.target(senses[1]);
        for (int c = 0; c < WingmanBearing.SIZE; c++) h.assertTrue(Math.abs(bodies[1].pose[c] - to[c]) < 1.5F, "number " + c + " rests at " + bodies[1].pose[c] + ", not at " + to[c]);
        h.succeed();
    }

    /** A gun, a crossbow and a bow point where the Wingman looks, however the body lies in the air, in either hand. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void anAimedWeaponPointsAtItsTarget(GameTestHelper h) {
        List<Consumer<Sense>> flights = List.of(s -> { }, s -> s.ahead = 0.9F, s -> s.ahead = -0.5F, s -> s.right = 0.6F, s -> s.right = -0.6F, s -> s.push = -0.12F, s -> { s.landed = 1; s.onFloor = true; });
        for (WingmanHold hold : new WingmanHold[]{WingmanHold.RANGED, WingmanHold.CROSSBOW, WingmanHold.BOW})
            for (int i = 0; i < flights.size(); i++)
                for (int look = 0; look < 6; look++)
                    for (boolean left : new boolean[]{false, true}) {
                        float yaw = (look % 3 - 1) * 35, pitch = look < 3 ? -25 : 40;
                        var flight = flights.get(i);
                        float[] p = settled(s -> { flight.accept(s); s.hold = hold; s.combat = 1; s.left = left; });
                        WingmanRig.Part arm = WingmanBearing.parts(p, 0, 0, yaw, pitch, left)[left ? WingmanRig.LEFT_ARM : WingmanRig.RIGHT_ARM];
                        Vector3f along = lean(p).transform(new Matrix3f().rotationZYX(arm.zRot(), arm.yRot(), arm.xRot()).transform(new Vector3f(0, 1, 0)));
                        Vector3f sight = new Matrix3f().rotationY(yaw * RAD).rotateX(pitch * RAD).transform(new Vector3f(0, 0, -1));
                        float off = (float) Math.toDegrees(along.angle(sight));
                        h.assertTrue(off < 9 && p[WingmanMoves.WRIST] == 0, hold + " in flight " + i + " looking " + yaw + " " + pitch + " points " + off + " degrees off");
                    }
        h.succeed();
    }

    /** What an arm of a right-handed Wingman points along, seen from it: y down, ahead is -z. */
    private static Vector3f arm(float[] p, int part) {
        WingmanRig.Part a = WingmanBearing.parts(p, 0, 0, 0, 0, false)[part];
        return lean(p).transform(new Matrix3f().rotationZYX(a.zRot(), a.yRot(), a.xRot()).transform(new Vector3f(0, 1, 0)));
    }

    /** Out of a fight a gun is carried low in both hands; a bow opens until the shot, a crossbow goes down for its string and is up in time. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void aWeaponMovesWithItsShots(GameTestHelper h) {
        for (WingmanHold hold : new WingmanHold[]{WingmanHold.RANGED, WingmanHold.CROSSBOW}) {
            float[] p = settled(s -> { s.hold = hold; s.landed = 1; s.onFloor = true; });
            float low = (float) Math.toDegrees(Math.asin(arm(p, WingmanRig.RIGHT_ARM).y));
            h.assertTrue(low > 20 && low < 65, hold + " is carried " + low + " degrees down");
            float hands = end(p, WingmanRig.RIGHT_ARM, 0, false).distance(end(p, WingmanRig.LEFT_ARM, 0, false));
            h.assertTrue(hands < 9 && end(p, WingmanRig.LEFT_ARM, 0, false).z < -5, hold + " is not carried in both hands: " + hands + " apart");
        }
        float[][] bow = new float[2][], crossbow = new float[3][];
        for (int i = 0; i < 2; i++) { float shot = i * 20; bow[i] = settled(s -> { s.hold = WingmanHold.BOW; s.combat = 1; s.shot = shot; }); }
        for (int i = 0; i < 3; i++) { float shot = new float[]{0, 10, 20}[i]; crossbow[i] = settled(s -> { s.hold = WingmanHold.CROSSBOW; s.combat = 1; s.shot = shot; }); }
        float shut = arm(bow[0], WingmanRig.LEFT_ARM).x, open = arm(bow[1], WingmanRig.LEFT_ARM).x;   // the hand at the string: in front of the chest, then out past it
        h.assertTrue(shut < -0.3F && open > 0.3F, "the bow is not drawn: " + shut + " to " + open);
        float[] off = new float[3];
        for (int i = 0; i < 3; i++) off[i] = (float) Math.toDegrees(arm(crossbow[i], WingmanRig.RIGHT_ARM).angle(new Vector3f(0, 0, -1)));
        h.assertTrue(off[1] > 30 && off[0] < 10 && off[2] < 10, "the crossbow is " + Arrays.toString(off) + " degrees off its target");
        h.succeed();
    }

    /** In cover it keeps down between its shots and leans out to the open side just before and after each. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void itLeansOutOfCoverToShoot(GameTestHelper h) {
        float[][] at = new float[3][];
        for (int side = 1; side <= 2; side++) {
            int open = side;
            for (int i = 0; i < 3; i++) {
                float shot = new float[]{2, 12, 25}[i];
                at[i] = settled(s -> { s.hold = WingmanHold.RANGED; s.combat = 1; s.foot = s.onFloor = true; s.cover = open; s.cooldown = 30; s.shot = shot; });
            }
            float to = side == 1 ? -1 : 1, down = WingmanBearing.parts(at[1], 0, 0, 0, 0, false)[WingmanRig.HEAD].y();
            h.assertTrue(at[0][WingmanMoves.ROLL] * to > 12 && at[2][WingmanMoves.ROLL] * to > 12, "it does not lean out to side " + side);
            h.assertTrue(Math.abs(at[1][WingmanMoves.ROLL]) < 3, "between its shots it stays out of its cover");
            for (int i = 0; i < 3; i += 2) {
                float up = WingmanBearing.parts(at[i], 0, 0, 0, 0, false)[WingmanRig.HEAD].y();
                h.assertTrue(down > up + 1, "it does not keep down between its shots: the head at " + down + " and " + up);
            }
        }
        h.succeed();
    }

    /** However broken the numbers are that it gets, the pose is one that can be drawn, and it finds back when they are sound again. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void brokenNumbersDoNotStay(GameTestHelper h) {
        for (WingmanHold hold : WingmanHold.values())
            for (float bad : new float[]{Float.NaN, Float.POSITIVE_INFINITY, -1.0E9F}) {
                Body b = new Body();
                Sense s = sense(v -> { v.hold = hold; v.foot = v.onFloor = true; v.pace = v.ahead = 0.25F; v.combat = 0.5F; });
                run(b, s, 10, 1);
                Sense broken = sense(v -> { v.hold = hold; v.foot = v.onFloor = true; v.time = 10; v.ahead = v.right = v.up = v.push = v.turn = v.pace = v.combat = v.brace = bad; });
                for (int i = 0; i < 4; i++) {
                    broken.time += 1;
                    b.step(broken);
                    for (float n : b.pose) h.assertTrue(Float.isFinite(n), hold + " with " + bad + " has the number " + n);
                    h.assertTrue(Float.isFinite(b.stride), hold + " with " + bad + " steps by " + b.stride);
                }
                s.time = broken.time;
                run(b, s, 80, 1);
                float[] to = WingmanBearing.target(s);
                for (int c = 0; c < WingmanBearing.SIZE; c++) h.assertTrue(Math.abs(b.pose[c] - to[c]) < 2, hold + " after " + bad + ": number " + c + " is " + b.pose[c] + ", not " + to[c]);
            }
        h.succeed();
    }

    /** On its feet a foot is on the floor, the legs go past each other, and the steps carry it as far as it goes. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void itsStepsCarryIt(GameTestHelper h) {
        Body turning = new Body();
        Sense about = sense(v -> { v.landed = 1; v.onFloor = true; v.turn = 8; });
        float apart = 0;
        for (int i = 0; i < 60; i++) {
            run(turning, about, 0.5F, 0.5F);
            apart = Math.max(apart, Math.abs(end(turning.pose, WingmanRig.RIGHT_LEG, turning.stride, false).z - end(turning.pose, WingmanRig.LEFT_LEG, turning.stride, false).z));
        }
        h.assertTrue(turning.stride != 0 && apart > 4, "it turns on fixed feet: " + apart);
        for (float pace : new float[]{0, 0.08F, 0.13F, 0.25F, 0.34F}) {
            Body b = new Body();
            Sense s = sense(v -> { v.foot = v.onFloor = true; v.pace = pace; v.ahead = pace; });
            run(b, s, 40, 0.5F);
            float turned = 0, most = 0, last = b.stride, floorAt = 0;
            for (int i = 0; i < 200; i++) {
                run(b, s, 0.2F, 0.2F);
                turned += (b.stride - last + (float) Math.PI * 2) % ((float) Math.PI * 2);
                last = b.stride;
                Vector3f r = end(b.pose, WingmanRig.RIGHT_LEG, b.stride, false), l = end(b.pose, WingmanRig.LEFT_LEG, b.stride, false);
                most = Math.max(most, Math.abs(r.z - l.z));
                floorAt = Math.max(floorAt, Math.abs(Math.max(r.y, l.y) - 24));
            }
            if (pace == 0) {
                h.assertTrue(turned == 0 && floorAt < 1, "standing it steps " + turned + ", its feet are " + floorAt + " pixels off the floor");
                continue;
            }
            float cycle = turned == 0 ? 99 : 40 * pace / (turned / ((float) Math.PI * 2)), reach = 2 * most / 16;   // blocks; two steps as long as the legs are apart
            h.assertTrue(most > 8, "at " + pace + " the legs are never more than " + most + " pixels apart");
            h.assertTrue(cycle < reach * 1.25F && cycle > reach * 0.75F, "at " + pace + " it goes " + cycle + " blocks in two steps of " + reach / 2);
            h.assertTrue(floorAt < 3.5F, "at " + pace + " the lower foot is " + floorAt + " pixels off the floor");
        }
        h.succeed();
    }

    /** In the left hand all of it is mirrored: a slide to the right is the mirror of one to the left. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing")
    public static void theLeftHandMirrorsIt(GameTestHelper h) {
        for (WingmanHold hold : WingmanHold.values()) {
            float[] r = settled(s -> { s.hold = hold; s.combat = 0.7F; s.ahead = 0.4F; s.right = 0.5F; }), l = settled(s -> { s.hold = hold; s.combat = 0.7F; s.ahead = 0.4F; s.right = -0.5F; s.left = true; });
            int[][] pairs = {{WingmanRig.RIGHT_ARM, WingmanRig.LEFT_ARM}, {WingmanRig.LEFT_ARM, WingmanRig.RIGHT_ARM}, {WingmanRig.RIGHT_LEG, WingmanRig.LEFT_LEG}, {WingmanRig.LEFT_LEG, WingmanRig.RIGHT_LEG}};
            for (int[] pair : pairs) {
                Vector3f a = end(r, pair[0], 0, false), b = end(l, pair[1], 0, true);
                h.assertTrue(Math.abs(a.x + b.x) < 0.05F && Math.abs(a.y - b.y) < 0.05F && Math.abs(a.z - b.z) < 0.05F, hold + ": " + a + " is not mirrored by " + b);
            }
        }
        h.succeed();
    }

    /** At a steady high speed it lies in its flight however unevenly the packets come in; when it really brakes it shows. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bearing_network")
    public static void anUnevenNetworkIsNoBraking(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 2, 6.5));
        w.yBodyRot = w.yBodyRotO = 0;   // it looks along z
        int[] packets = {1, 0, 2, 1, 1, 0, 0, 3, 1, 1, 0, 2, 0, 2, 1};
        double z = 0, speed = 3;
        float least = 90, most = 0, brake = 90;
        for (int tick = 0; tick < 150; tick++) {
            for (int i = packets[tick % packets.length]; i > 0; i--) {
                if (tick > 90) speed = Math.max(0, speed - 0.14);
                w.anim.heard(0, 80, z += speed);
            }
            w.tickCount++;
            w.anim.tickClient();
            float tilt = w.anim.bearing(0)[WingmanMoves.TILT];
            if (tick > 45 && tick <= 90) { least = Math.min(least, tilt); most = Math.max(most, tilt); }
            if (tick > 90) brake = Math.min(brake, tilt);
        }
        float rest = w.anim.bearing(0)[WingmanMoves.TILT];
        WingmanMeleeGameTests.end(h, owner, List.of(), w);
        h.assertTrue(least > 70 && most < 95, "at a steady speed its tilt goes from " + least + " to " + most);
        h.assertTrue(brake < -15, "it does not throw itself back to brake: " + brake);
        h.assertTrue(Math.abs(rest) < 12, "standing in the air it tilts " + rest);
        h.succeed();
    }

    /** Flown by its owner, a cut is a strike of {@link WingmanMoves} too: it winds up, and lands on what is in the owner's sight. */
    @GameTest(template = "arena", timeoutTicks = 40, batch = "wingman_bearing_pilot")
    public static void anOwnersCutIsAStrike(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 2, 6.5));
        Zombie z = WingmanMeleeGameTests.husk(h, new Vec3(12.5, 2, 8.7), 100, true);
        h.assertTrue(WingmanPilot.start(owner, w) == null, "the flight did not start");
        WingmanPilot.input(owner, new WingmanPilot.Input(0, 0, 0, false, 0, 12, true, false));
        int[] struck = {-1};
        h.onEachTick(() -> {
            if (struck[0] < 0 && w.action() != WingmanStrikes.Action.NONE) struck[0] = (int) h.getTick();
            if (struck[0] >= 0 && h.getTick() < struck[0] + w.action().impact - 1) h.assertTrue(z.getHealth() == 100, "it lands before the wind-up is over");
            if (h.getTick() < 24) return;
            float hp = z.getHealth();
            WingmanPilot.stop(owner, null);
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
            h.assertTrue(struck[0] >= 0, "no strike");
            h.assertTrue(hp < 100, "the cut did not land");
            h.succeed();
        });
    }
}
