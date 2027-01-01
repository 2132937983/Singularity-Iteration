// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.kinesis.Body;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Hold;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import com.miophas.singularity_iteration.common.kinesis.Sight;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.469 (FORGE): the files are whole, and a suit that was put on is the suit that was built, however it came. */
class ArmamentTest {
    private static final String[] SUITS = {"suit_nano", "suit_quantum", "suit_eclipse"};
    private static final String[] THINGS = Issue.all().values().stream().map(Issue::file).toArray(String[]::new), HOW = Issue.all().values().stream().map(Issue::hold).toArray(String[]::new);
    private static final String AT = "/assets/mio_icif/armament/";

    private static ArmsModel model(String name) throws Exception {
        try (InputStream in = ArmamentTest.class.getResourceAsStream(AT + name + ".arms")) {
            assertNotNull(in, name);
            return ArmsModel.read(in);
        }
    }

    private static List<String> all() {
        List<String> out = new ArrayList<>(List.of(SUITS));
        out.addAll(List.of(THINGS));
        return out;
    }

    private static float apart(Matrix4f a, Matrix4f b, Vector3f p) { return a.transformPosition(new Vector3f(p)).distance(b.transformPosition(new Vector3f(p))); }

    @Test
    void everyFileIsWhole() throws Exception {
        for (String n : all()) {
            ArmsModel m = model(n);
            assertEquals(n, m.name);
            try (InputStream in = ArmamentTest.class.getResourceAsStream(AT + n + ".png")) {
                var im = ImageIO.read(in);
                assertEquals(m.width, im.getWidth(), n);
                assertEquals(m.height, im.getHeight(), n);
            }
            assertTrue(m.faces() > 20 && m.faces() < 900, n + " has " + m.faces() + " faces");
            for (ArmsModel.Part p : m.parts) {
                assertTrue(p.parent < p.index, n + "." + p.name + " comes before what carries it");
                if (n.startsWith("suit_")) assertNotNull(Bone.of(p.bone), n + "." + p.name + " hangs on no bone");
                for (float[] f : p.faces) {
                    for (int c = 0; c < 20; c += 5) assertTrue(f[c + 3] >= 0 && f[c + 3] <= 1 && f[c + 4] >= 0 && f[c + 4] <= 1, n + "." + p.name + " looks beside its picture");
                    Vector3f a = new Vector3f(f[10] - f[0], f[11] - f[1], f[12] - f[2]).cross(f[15] - f[5], f[16] - f[6], f[17] - f[7]);
                    assertTrue(a.length() > 1e-3F, n + "." + p.name + " has a face without a size");
                    assertTrue(a.normalize().dot(f[20], f[21], f[22]) > .99F, n + "." + p.name + " has a face that looks the wrong way");
                }
            }
        }
    }

    private interface Plate { void at(String suit, int piece, String joint, float[] face); }

    private static void plates(Plate to) throws Exception {
        for (String suit : SUITS) for (int piece = 0; piece < 4; piece++) for (var e : Hull.rest(model(suit), piece).entrySet()) for (float[] f : e.getValue()) to.at(suit, piece, e.getKey(), f);
    }

    /** The space of a leg in the game: y down from the hip, the toes at -z. */
    @Test
    void theBootsPointForward() throws Exception {
        java.util.Map<String, float[]> reach = new java.util.HashMap<>();
        plates((suit, piece, joint, f) -> {
            if (piece != 3) return;
            boolean fin = Math.max(Math.max(f[0], f[5]), Math.max(f[10], f[15])) - Math.min(Math.min(f[0], f[5]), Math.min(f[10], f[15])) < 2;      // the narrow one at a heel may reach far
            float[] z = reach.computeIfAbsent(suit + " " + joint, k -> new float[2]);
            for (int c = 0; c < 20; c += 5) if (f[c + 1] > 10.5F) { z[0] = Math.min(z[0], f[c + 2]); if (!fin) z[1] = Math.max(z[1], f[c + 2]); }
        });
        assertEquals(6, reach.size());
        reach.forEach((of, z) -> assertTrue(-z[0] > z[1], of + " from " + z[0] + " to " + z[1]));
    }

    /** A plate that lies exactly in the skin of an arm flickers, on the arms of both kinds of players. */
    @Test
    void noPlateLiesInTheSkinOfAnArm() throws Exception {
        List<String> bad = new ArrayList<>();
        plates((suit, piece, joint, f) -> {
            if (!joint.endsWith("arm")) return;
            boolean right = joint.startsWith("right");
            for (int wide = 3; wide <= 4; wide++) {
                float[] lo = {right ? 1 - wide : -1, -2, -2}, hi = {right ? 1 : wide - 1, 10, 2};
                for (int axis = 0; axis < 3; axis++) for (float skin : new float[]{lo[axis], hi[axis]}) {
                    boolean in = true;
                    for (int c = 0; c < 20; c += 5) in &= Math.abs(f[c + axis] - skin) < 1e-3F;
                    for (int o = 1; o < 3 && in; o++) {
                        int b = (axis + o) % 3;
                        in = Math.max(Math.max(f[b], f[5 + b]), Math.max(f[10 + b], f[15 + b])) > lo[b] + 1e-3F && Math.min(Math.min(f[b], f[5 + b]), Math.min(f[10 + b], f[15 + b])) < hi[b] - 1e-3F;
                    }
                    if (in) bad.add(suit + " " + joint + " at " + "xyz".charAt(axis) + "=" + skin);
                }
            }
        });
        assertEquals(List.of(), bad);
    }

    /** Every flame that the flight asks for by a name of its own has an engine that it comes out of. */
    @Test
    void everyFlameHasItsEngine() throws Exception {
        for (String shell : new String[]{"quantum", "eclipse"}) {
            ArmsModel suit = model("suit_" + shell);
            for (String s : new String[]{"sole_l", "sole_r"}) assertTrue(suit.sockets.containsKey(s), shell + " " + s);
            for (String s : new String[]{"jet_l", "jet_r"}) assertTrue(suit.sockets.containsKey(s) || model("core_" + shell + "_propulsion").sockets.containsKey(s), shell + " " + s);
        }
        assertTrue(model("core_eclipse_graviton").sockets.containsKey("gyro"));
    }

    @Test
    void everyThingIsHeldInAWayThatThereIs() {
        for (Issue i : Issue.all().values()) assertEquals(i.hold(), Hold.of(i.hold()).name(), i.item());
        assertSame(Issue.of("tools/item_tool_bronze_axe"), Issue.of("item_tool_bronze_axe"));
        assertNull(Issue.of("item_tool_of_nobody"));
    }

    /** A stroke takes the thing far back and far ahead; the hands stay where its grips are, and nothing of it is thrown about. */
    @Test
    void noHandLetsGoInAStroke() throws Exception {
        for (int k = 0; k < THINGS.length; k++) {
            int n = Hold.of(HOW[k]).strokes();
            for (int of = 0; of < n; of++) {
                Actor a = new Actor();
                a.take(model(THINGS[k]), HOW[k], 1);
                a.in.ready = 1;
                for (int i = 0; i < 90; i++) a.step(1 / 60F, 0);
                a.body.strike(of);
                assertEquals(0, a.body.striking(), 1e-6F);
                Vector3f last = new Vector3f(a.body.palm);
                int steps = 0;
                for (; a.body.striking() >= 0; steps++) {
                    a.step(1 / 120F, 0);
                    assertTrue(a.body.miss[0] < 1.2F && a.body.miss[1] < .6F, THINGS[k] + " stroke " + of + " leaves the hands by " + a.body.miss[0] + ", " + a.body.miss[1] + " at " + a.body.striking());
                    assertTrue(last.distance(a.body.palm) < 4, THINGS[k] + " jumps");
                    last.set(a.body.palm);
                }
                assertEquals(Hold.of(HOW[k]).seconds(of), steps / 120F, .03F);
            }
        }
    }

    @Test
    void bothHandsAreAtTheGripsWhereverThePlayerLooks() throws Exception {
        for (int k = 0; k < THINGS.length; k++) {
            ArmsModel m = model(THINGS[k]);
            assertTrue(m.sockets.containsKey("grip_r"), THINGS[k] + " has no grip");
            for (float look = -75; look <= 75; look += 25) for (int work = 0; work < 2; work++) for (float walk : new float[]{0, 69}) {
                Actor a = new Actor();
                a.take(m, HOW[k], 1);
                a.in.ready = 1;
                a.in.work = work;
                a.in.lookDown = look;
                a.in.ahead = walk;
                for (int i = 0; i < 200; i++) {
                    a.step(1 / 60F, 0);
                    if (i < 90) continue;
                    assertTrue(a.body.miss[1] < .5F, THINGS[k] + " looking " + look + ": right hand off by " + a.body.miss[1]);
                    if (a.in.hold.both()) assertTrue(a.body.miss[0] < 1, THINGS[k] + " looking " + look + ": left hand off by " + a.body.miss[0]);
                }
            }
        }
    }

    @Test
    void aPlateThatGrowsEndsAsItself() throws Exception {
        for (ArmsModel.Part p : model("suit_nano").parts) {
            assertEquals(0, ArmsModel.grown(p, 0).length);
            int last = 0;
            for (float g = .1F; g < 1; g += .1F) {
                int n = ArmsModel.grown(p, g).length;
                assertTrue(n >= last, p.name + " loses blocks while it grows");
                last = n;
            }
            assertTrue(ArmsModel.grown(p, 1) == p.faces);
        }
    }

    @Test
    void everySuitEndsExactlyAsItWasBuilt() throws Exception {
        for (String n : SUITS) for (Donning.Way way : Donning.Way.values()) for (float pace : new float[]{.6F, 1, 1.6F}) {
            ArmsModel m = model(n);
            Donning d = new Donning(m, way, 11, pace);
            Matrix4f bone = new Matrix4f().translate(3, 1, -2).rotateY(.4F).rotateX(-.3F);
            for (Donning.Piece p : d.pieces) {
                assertEquals(0, d.open(p, d.total), 1e-5F, n + "." + p.part.name + " stays open");
                assertEquals(1, d.light(p, d.total), 1e-5F);
                assertEquals(0, apart(bone, d.place(p, d.total, bone, new Vector3f(), 0, new Matrix4f()), p.part.middle), 1e-4F);
                // from the seat on it goes with the bone, whatever the bone does
                assertEquals(0, apart(bone, d.place(p, p.start + p.length * (Donning.SEAT + .02F), bone, new Vector3f(), 0, new Matrix4f()), p.part.middle), .05F, n + "." + p.part.name);
            }
            for (ArmsModel.Part q : m.parts) if (q.level > 0) assertEquals(1, d.grown(d.of[q.index], q, d.total), 1e-5F, q.name);
            assertTrue(d.total < 5 * pace, n + " takes " + d.total + " s");
        }
    }

    @Test
    void noAssemblyJumpsOnItsWay() throws Exception {
        for (String n : SUITS) for (Donning.Way way : Donning.Way.values()) {
            Donning d = new Donning(model(n), way, 5, 1);
            Matrix4f bone = new Matrix4f();
            for (Donning.Piece p : d.pieces) {
                Vector3f was = null;
                float open = 0;
                for (float t = p.start + .002F; t <= p.start + p.length; t += 1 / 120F) {
                    Vector3f at = d.place(p, t, bone, new Vector3f(), 0, new Matrix4f()).transformPosition(new Vector3f(p.part.middle));
                    if (was != null) assertTrue(at.distance(was) < 9, n + "." + p.part.name + " jumps " + at.distance(was) + " px at " + p.at(t));
                    was = at;
                    float o = d.open(p, t);
                    assertTrue(Math.abs(o - open) < .25F, n + "." + p.part.name + " snaps from " + open + " to " + o);
                    open = o;
                }
            }
        }
    }

    /** Another suit for the one that is worn: nothing old leaves before what takes its place is near, and no bone that both cover is ever without one of them. */
    @Test
    void oneSuitGivesWayToAnotherAndLeavesNobodyBare() throws Exception {
        for (String from : SUITS) for (String to : SUITS) {
            if (from.equals(to)) continue;
            ArmsModel old = model(from), now = model(to);
            Donning was = new Donning(old, way(from), 3, 1), is = new Donning(now, way(to), 5, 1);
            for (float t = 0; t <= is.total + .5F; t += 1 / 60F) for (Donning.Piece p : was.pieces) {
                float u = p.at(is.giving(p, t));
                if (u < 1) {
                    boolean near = false;
                    for (Donning.Piece n : is.pieces) near |= n.group == p.group && n.at(t) >= Donning.OPEN - .03F;
                    assertTrue(near, from + "." + p.part.name + " left for " + to + " at " + t + " before anything came");
                }
            }
            assertTrue(is.relieved(was, is.total + .5F), from + " is still there when " + to + " is on");

            Actor a = new Actor();
            a.wear(old, 0);
            java.util.Set<String> both = new java.util.TreeSet<>(), seen = new java.util.TreeSet<>(), other = new java.util.TreeSet<>();
            for (ArmsModel.Part p : old.parts) if (p.level == 0) both.add(p.bone);
            for (ArmsModel.Part p : now.parts) if (p.level == 0) other.add(p.bone);
            both.retainAll(other);
            a.change(now, 0, is);
            boolean[] left = {false};
            for (float t = 0; t <= is.total + 1; t += 1 / 60F) {
                a.step(1 / 60F, 1);
                seen.clear();
                left[0] = false;
                a.draw((m, p, at, light, grown, ghost) -> { if (p.level == 0) seen.add(p.bone); if (m == old) left[0] = true; });
                assertTrue(seen.containsAll(both), from + " to " + to + ": bare at " + t + ", only " + seen);
            }
            assertFalse(left[0], from + " is still drawn");
        }
    }

    /** What is called is caught where the hand is: it neither jumps into the hand nor out of it, and then both hands are on it. */
    @Test
    void whatIsCalledIsCaughtAndSentBackWithoutAJump() throws Exception {
        for (int k = 0; k < THINGS.length; k++) {
            ArmsModel m = model(THINGS[k]);
            Actor a = new Actor();
            for (int i = 0; i < 60; i++) a.step(1 / 60F, 0);
            a.call(m, HOW[k], 1);
            Vector3f[] was = {null, null}, now = {null};
            boolean caught = false;
            for (int i = 0; i < 300; i++) {
                if (i == 180) a.send();
                a.step(1 / 60F, 0);
                now[0] = null;
                a.draw((model, p, at, light, grown, ghost) -> { if (now[0] == null) now[0] = at.transformPosition(new Vector3f(p.middle)); });
                if (now[0] == null) { assertTrue(i > 180, THINGS[k] + " is nowhere at " + i); break; }
                if (was[0] != null && was[1] != null) {                          // as fast as a moment ago, give or take what a blow of its weight does
                    float turn = new Vector3f(now[0]).sub(was[0]).sub(new Vector3f(was[0]).sub(was[1])).length();
                    if (i > 2 && i != 180) assertTrue(turn < 3.5F, THINGS[k] + " jumps " + turn + " px at " + i);
                }
                was[1] = i == 180 ? null : was[0];
                was[0] = new Vector3f(now[0]);
                caught |= a.item == m;
                if (i == 150) assertTrue(a.body.miss[1] < .5F && a.body.miss[0] < 1, THINGS[k] + " is not in the hands: " + a.body.miss[0] + " " + a.body.miss[1]);
            }
            assertTrue(caught && a.item == null && !a.sending(), THINGS[k]);
        }
    }

    private static Donning.Way way(String suit) { return suit.contains("quantum") ? Donning.Way.PHASE : suit.contains("eclipse") ? Donning.Way.POINT : Donning.Way.GROW; }

    private static Actor armed(String n, float open) throws Exception {
        Actor a = new Actor();
        a.take(model(n), "saber", 1);
        a.in.ready = 1;
        a.itemGear[Gear.OPEN.ordinal()] = open;
        for (int i = 0; i < 90; i++) a.step(1 / 60F, 0);
        return a;
    }

    private static float[] where(Actor a) {
        float[] y = {Float.MAX_VALUE, 0, 0};                                     // the lowest, how many, the farthest from the grip
        a.draw((model, p, at, light, grown, ghost) -> {
            if (!p.kind.equals(Swarm.KIND)) return;
            Vector3f m = at.transformPosition(new Vector3f(p.middle));
            y[0] = Math.min(y[0], m.y);
            y[1]++;
            y[2] = Math.max(y[2], m.distance(a.body.palm));
        });
        return y;
    }

    @Test
    void aBladeOfPiecesIsWholeAgainAfterABlow() throws Exception {
        for (boolean heavy : new boolean[]{false, true}) {
            Actor a = armed("nano_saber", 1);
            float all = where(a)[1];
            a.hit(heavy);
            assertEquals(heavy ? 6 : 3, a.swarm.loose());
            for (int i = 0; i < 60; i++) { a.step(1 / 60F, 0); assertTrue(where(a)[0] > 0, "a cube is under the ground"); }
            assertEquals(0, a.swarm.loose());
            assertEquals(all, where(a)[1]);
        }
    }

    @Test
    void withoutPowerNothingOfTheBladeIsLeftOutside() throws Exception {
        Actor a = armed("nano_saber", 1);
        a.fail();
        assertEquals((int) where(a)[1], a.swarm.loose());
        for (int i = 0; i < 120; i++) { a.itemGear[Gear.OPEN.ordinal()] = Math.max(0, 1 - Math.max(0, i - 30) / 30F); a.step(1 / 60F, 0); }
        assertEquals(0, a.swarm.loose());
        assertEquals(0, where(a)[1]);
    }

    @Test
    void theBladeIsLongForACutAndShortForAHeavyBlow() throws Exception {
        float[] far = new float[3];
        for (int k = 0; k < 3; k++) {
            Actor a = armed("nano_saber", 1);
            a.itemGear[(k == 1 ? Gear.SWING : Gear.WIDE).ordinal()] = k == 0 ? 0 : 1;
            far[k] = where(a)[2];
        }
        assertTrue(far[1] > far[0] + 6 && far[2] < far[0] - 3, far[0] + " " + far[1] + " " + far[2]);
    }

    @Test
    void anEdgeThatMeetsSomethingStandsStillForAMoment() {
        Body b = new Body();
        Intent in = new Intent();
        in.hold = Hold.of("saber");
        in.ready = 1;
        b.update(1 / 60F, in);                                                   // the thing is in the hand first
        b.strike(2);
        for (int i = 0; i < 12; i++) b.update(1 / 60F, in);
        float at = b.striking();
        b.stick(.1F);
        for (int i = 0; i < 6; i++) b.update(1 / 60F, in);
        assertEquals(at, b.striking(), 1e-5F);
        for (int i = 0; i < 6; i++) b.update(1 / 60F, in);
        assertTrue(b.striking() > at);
    }

    /** What the wearer sees: a thing in the hand that is carried, readied, used, walked with, turned with and looked down with. */
    private interface Look { void at(Actor a, int tick, Matrix4f eyes); }

    private static void look(String name, Look look) throws Exception {
        String hold = HOW[List.of(THINGS).indexOf(name)];
        Actor a = new Actor();
        a.first = true;
        a.take(model(name), hold, 1);
        a.itemGear[Gear.OPEN.ordinal()] = 1;
        for (int i = 0; i < 780; i++) {
            a.in.ready = i > 100 ? 1 : 0;
            a.in.work = i > 200 && i < 320 ? 1 : 0;
            a.in.draw = i > 230 && i < 300 ? 1 : 0;
            a.in.ahead = i > 330 && i < 430 ? 90 : 0;
            a.in.lookDown = i > 430 && i < 500 ? 60 : 0;
            a.in.turning = i > 500 && i < 530 ? 200 : 0;
            if (i >= 600 && i % 50 == 0 && i < 750) a.body.strike((i - 600) / 50);
            a.step(1 / 60F, 0);
            look.at(a, i, new Matrix4f().translation(a.eye()).rotateX((float) Math.toRadians(a.in.lookDown)).invert());
        }
    }

    @Test
    void theWearerHoldsTheThingInTheHand() throws Exception {
        for (String n : THINGS) look(n, (a, i, eyes) -> {
            Sight s = a.sight;
            assertTrue(s.item.isFinite(), n);
            Vector3f hand = s.bones[Bone.HAND_R.ordinal()].transformPosition(new Vector3f(Bone.HAND_R.pivot));
            assertTrue(hand.distance(s.item.transformPosition(new Vector3f(a.in.gripR))) < .05F, n + " is beside the hand at " + i);
            if (s.sees(Bone.HAND_L)) assertTrue(s.bones[Bone.HAND_L.ordinal()].transformPosition(new Vector3f(Bone.HAND_L.pivot)).distance(s.item.transformPosition(new Vector3f(a.in.gripL))) < .05F, n + ", left, at " + i);
        });
    }

    @Test
    void noArmEndsInsideOfThePicture() throws Exception {
        float edge = (float) Math.tan(Math.toRadians(35));
        for (String n : THINGS) look(n, (a, i, eyes) -> {
            if (i > 90) for (Bone b : new Bone[]{Bone.UPPERARM_L, Bone.UPPERARM_R}) if (a.sight.sees(b)) {
                Vector3f end = eyes.transformPosition(a.sight.bones[b.ordinal()].transformPosition(new Vector3f(b.pivot).add(0, -1, 0)));
                assertTrue(end.y + edge * Math.max(0, end.z) < 0, n + ": the end of " + b + " is in the picture at " + i);
            }
        });
    }

    @Test
    void aThingForOneHandShowsOneArm() throws Exception {
        for (String n : new String[]{"wrench", "nano_saber", "quantum_saber", "shield"}) look(n, (a, i, eyes) -> assertFalse(a.sight.sees(Bone.FOREARM_L), n));
        for (String n : new String[]{"scanner", "laser"}) look(n, (a, i, eyes) -> assertTrue(a.sight.sees(Bone.FOREARM_L), n));
    }

    /** A blade that points straight ahead is hidden behind its own grip: then there is an arm in the picture, and no blade. */
    @Test
    void theBladeIsSeenAllThroughTheBlow() throws Exception {
        for (String n : new String[]{"nano_saber", "quantum_saber"}) look(n, (a, i, eyes) -> {
            if (i < 100 || i > 430 && i < 500) return;
            Vector3f hand = eyes.transformPosition(new Vector3f(a.sight.palm)), tip = eyes.transformPosition(a.tip());
            if (a.body.striking() < 0 && a.in.work == 0) assertTrue(tip.x / tip.z > -.9F && Math.abs(tip.y / tip.z) < .7F, n + " stands outside of the picture at " + i);
            if (a.in.work == 0) assertTrue(Math.hypot(tip.x / tip.z - hand.x / hand.z, tip.y / tip.z - hand.y / hand.z) > .35F, n + " hides behind its grip at " + i);
        });
    }

    @Test
    void theSameThrowOfTheDiceIsTheSameFlight() throws Exception {
        ArmsModel m = model("suit_quantum");
        Donning a = new Donning(m, Donning.Way.PHASE, 42, 1), b = new Donning(m, Donning.Way.PHASE, 42, 1), c = new Donning(m, Donning.Way.PHASE, 43, 1);
        boolean other = false;
        for (int i = 0; i < a.pieces.size(); i++) {
            assertEquals(a.pieces.get(i).from, b.pieces.get(i).from);
            other |= !a.pieces.get(i).from.equals(c.pieces.get(i).from);
        }
        assertTrue(other);
    }

    @Test
    void handsThatWorkAreNotAskedToWait() throws Exception {
        Donning d = new Donning(model("suit_nano"), Donning.Way.GROW, 1, 1);
        Intent busy = new Intent(), idle = new Intent();
        float most = 0;
        for (float t = 0; t < d.total; t += .02F) {
            d.ask(t, 1, busy);
            d.ask(t, 0, idle);
            assertEquals(0, busy.meetArmL + busy.meetArmR + busy.meetChest, 1e-6F);
            most = Math.max(most, idle.meetArmL);
        }
        assertTrue(most > .9F, "an arm that is free goes to meet its plate");
        d.ask(d.total, 0, idle);
        assertEquals(0, idle.meetHead + idle.meetChest + idle.meetArmL + idle.meetArmR + idle.meetLegL + idle.meetLegR, 1e-5F);
    }

    @Test
    void aWearerInTheAirIsDressedWithoutStandingStill() throws Exception {
        Donning d = new Donning(model("suit_eclipse"), Donning.Way.POINT, 3, .7F);
        Body b = new Body();
        Intent in = new Intent();
        in.ground = false;
        in.up = -500;
        in.height = 900;
        float was = 0;
        for (float t = 0; t < d.total + .3F; t += 1 / 60F) {
            d.ask(t, 0, in);
            d.land(was, t, b);
            b.update(1 / 60F, in);
            was = t;
            for (Matrix4f m : b.bones) assertTrue(m.isFinite());
        }
        assertFalse(d.pieces.isEmpty());
    }
}
