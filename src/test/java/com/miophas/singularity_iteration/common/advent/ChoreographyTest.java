// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Hull;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.463: the parts of a suit: every face belongs to one, they come one after another, smoothly, and end exactly where they belong. 0.1.11.469: on a body that bends, and for all that is worn. */
class ChoreographyTest {
    private static final int HELMET = 0, CHEST = 1, LEGS = 2, BOOTS = 3;
    private static final String[] SUITS = {"suit_nano", "suit_quantum", "suit_eclipse"}, OTHERS = {"suit_bronze", "suit_hazmat", "pack_jet", "pack_jet_x", "pack_battery", "pack_lapotron", "gear_goggles", "gear_mask", "gear_earmuffs"};
    private static final List<String> PIECES = new ArrayList<>(), ALL = new ArrayList<>();
    private static final Map<String, Assembly> READ = new HashMap<>();

    static ArmsModel model(String file) {
        try (InputStream in = ChoreographyTest.class.getResourceAsStream("/assets/mio_icif/armament/" + file + ".arms")) {
            return ArmsModel.read(in);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Map<String, float[][]> mesh(String piece) { return Hull.rest(model(piece.substring(0, piece.length() - 2)), piece.charAt(piece.length() - 1) - '0'); }

    /** {@code piece}: a model and the number of the piece. */
    static Assembly assembly(String piece) {
        return READ.computeIfAbsent(piece, k -> Assembly.of(model(k.substring(0, k.length() - 2)), p -> Hull.piece(p) == k.charAt(k.length() - 1) - '0', mesh(k)));
    }

    static {
        for (String s : SUITS) for (int i = HELMET; i <= BOOTS; i++) PIECES.add(s + ":" + i);
        ALL.addAll(PIECES);
        for (String s : OTHERS) for (int i = HELMET; i <= BOOTS; i++) if (!mesh(s + ":" + i).isEmpty()) ALL.add(s + ":" + i);
    }

    /** Everything that is worn: a model and the number of the piece. */
    static List<String> worn() { return ALL; }

    private static Route route(String piece) { return piece.startsWith("suit_nano") ? Route.NANO : piece.startsWith("suit_quantum") ? Route.QUANTUM : piece.startsWith("suit_eclipse") ? Route.ECLIPSE : Route.CARRIER; }

    private static Body body(float yaw) {
        Body b = new Body().standing(yaw);
        b.bundle.set(1.4F, 1.9F, 2.2F);
        b.flow.set(0.3F, 0, 0.2F);
        return b;
    }

    @Test
    void everyFaceBelongsToOnePart() throws IOException {
        for (String piece : ALL) {
            Assembly a = assembly(piece);
            for (var mesh : mesh(piece).entrySet()) for (int i = 0; i < mesh.getValue().length; i++) {
                int owners = 0;
                for (Assembly.Part p : a.parts) if (p.mesh.equals(mesh.getKey()) && p.has(i)) owners++;
                assertEquals(1, owners, piece + " " + mesh.getKey() + " face " + i);
            }
        }
    }

    @Test
    void nothingGoesHomeBeforeWhatCarriesIt() {
        for (String piece : ALL) for (Formation f : Formation.VALUES) for (int seed = 0; seed < 24; seed++) {
            if (f.docked() && !f.suits(route(piece))) continue;      // a way out of a bay is made for one kind of suit
            Assembly a = assembly(piece);
            for (Tempo tempo : Tempo.VALUES) for (int detail = 1; detail < 3; detail++) {
                Schedule s = new Schedule(a, new Plan(Route.QUANTUM, f, tempo, seed, tempo.settle), detail);
                for (Assembly.Part p : a.parts) {
                    assertTrue(s.lock[p.index] <= tempo.settle + 1e-3F, p.id);
                    assertTrue(s.leave[p.index] < s.lock[p.index] && s.swing[p.index] < s.stand[p.index] && s.stand[p.index] <= s.press[p.index] && s.press[p.index] < s.lock[p.index], p.id);
                    if (detail == 2) if (f != Formation.RING) for (int n : p.need) if (a.parts.get(n).kind != Assembly.Kind.LINING) {      // the ring does not ask what carries what
                        assertTrue(s.lock[n] <= s.lock[p.index] + 1e-3F, piece + " " + f + " " + seed + ": " + p.id + " before " + a.parts.get(n).id);
                    }
                }
            }
        }
    }

    @Test
    void everyPartEndsExactlyInItsPlace() {
        Body b = body(0.7F);
        Choreography.Place place = new Choreography.Place();
        Matrix4f m = new Matrix4f();
        Vector3f here = new Vector3f(), there = new Vector3f();
        for (String piece : ALL) for (Formation f : Formation.VALUES) {
            Assembly a = assembly(piece);
            Choreography c = new Choreography(a, new Plan(Route.QUANTUM, f, Tempo.STANDARD, 5, 20), 2);
            for (Assembly.Part p : a.parts) {
                c.at(p.index, 60, b, place);
                assertTrue(place.home && place.there, p.id);
                for (int corner = 0; corner < 8; corner++) {
                    here.set(p.middle[0] + ((corner & 1) * 2 - 1) * p.reach[0], p.middle[1] + ((corner >> 1 & 1) * 2 - 1) * p.reach[1], p.middle[2] + ((corner >> 2) * 2 - 1) * p.reach[2]).div(16);
                    b.joint[p.joint].transformPosition(here, there);
                    place.matrix(p, m).transformPosition(here);
                    assertTrue(here.distance(there) < 1e-4F, piece + " " + p.id + ": " + here.distance(there));
                }
            }
        }
    }

    /** A body in the middle of a step, with bent knees and elbows, as the game draws it. */
    private static Body bent(Frame f) {
        com.miophas.singularity_iteration.common.kinesis.Body runs = new com.miophas.singularity_iteration.common.kinesis.Body();
        Intent in = new Intent();
        in.ahead = 110;
        in.meetArmL = in.meetLegR = in.meetChest = 1;
        for (int i = 0; i < 70; i++) runs.update(.02F, in);
        f.set(runs.bones, 0);
        Body b = body(0.4F);
        Matrix4f model = new Matrix4f().rotateY((float) Math.PI - 0.4F).scale(-Body.SCALE, -Body.SCALE, Body.SCALE).translate(0, -1.501F, 0);
        Body.bones(f, model, b.bone);
        b.bends = true;
        return b;
    }

    /** 0.1.11.469: where a part has gone home it stands exactly where the armour layer draws it from then on: on its own bone. */
    @Test
    void aBentLimbTakesItsPartsWithoutAJump() {
        Frame f = new Frame();
        Body b = bent(f);
        Matrix4f model = new Matrix4f().rotateY((float) Math.PI - 0.4F).scale(-Body.SCALE, -Body.SCALE, Body.SCALE).translate(0, -1.501F, 0), m = new Matrix4f(), worn = new Matrix4f();
        Choreography.Place place = new Choreography.Place();
        Vector3f flown = new Vector3f(), drawn = new Vector3f();
        float off = 0;
        for (String piece : ALL) {
            ArmsModel of = model(piece.substring(0, piece.length() - 2));
            Assembly a = assembly(piece);
            var mesh = mesh(piece);
            Choreography c = new Choreography(a, new Plan(Route.CARRIER, Formation.EMERGENCY, Tempo.STANDARD, 5, 20), 2);
            Matrix4f[] built = new Matrix4f[of.parts.size()];
            of.pose(Hull.still(), built);
            for (Assembly.Part p : a.parts) {
                c.at(p.index, 90, b, place).matrix(p, m);
                ArmsModel.Part from = of.parts.get(p.source);
                model.mul(Frame.TO_GAME, worn).mul(f.matrix(Bone.of(from.bone), new Matrix4f())).mul(built[p.source]);
                for (int i = 0; i < from.faces.length; i++) for (int k = 0; k < 20; k += 5) {
                    float[] q = mesh.get(p.mesh)[p.faces[0] + i], g = from.faces[i];
                    m.transformPosition(flown.set(q[k], q[k + 1], q[k + 2]).div(16));
                    worn.transformPosition(drawn.set(g[k], g[k + 1], g[k + 2]));
                    assertTrue(flown.distance(drawn) < 2e-3F, piece + " " + p.id + " is off by " + flown.distance(drawn));
                }
                b.joint[p.joint].transformPosition(flown.set(p.middle[0], p.middle[1], p.middle[2]).div(16));
                off = Math.max(off, flown.distance(b.of(p).transformPosition(drawn.set(p.middle[0], p.middle[1], p.middle[2]).div(16))));
            }
        }
        assertTrue(off > 0.1F, "this body does not bend at all");
    }

    /** 0.1.11.469: the parts of the suits are what they look like: a frame for every limb, plates over it, engines behind the back, a face that closes last. */
    @Test
    void theComponentsKnowWhatTheyAre() {
        for (String suit : SUITS) {
            Assembly head = assembly(suit + ":0"), chest = assembly(suit + ":1"), legs = assembly(suit + ":2"), boots = assembly(suit + ":3");
            assertTrue(head.parts.size() > 3 && chest.parts.size() > 16 && legs.parts.size() > 8 && boots.parts.size() > 3, suit);
            assertTrue(head.parts.stream().anyMatch(p -> p.kind == Assembly.Kind.SENSOR && p.pack.equals("visor") && p.axis[2] == -1), suit);
            assertTrue(chest.parts.stream().anyMatch(p -> p.kind == Assembly.Kind.POWER && p.axis[2] == 1), suit);
            for (Assembly a : List.of(head, chest, legs, boots)) for (Assembly.Part p : a.parts) {
                if (p.kind != Assembly.Kind.LINING) assertTrue(p.ring || p.slides(), suit + " " + p.id + " comes from nowhere");
                if (p.layer > 1 && a != legs) assertTrue(p.need.length > 0, suit + " " + p.id + " lies on nothing");
            }
        }
    }

    /** 0.1.11.469: each limb goes to meet its own parts and is back when they are home; one foot after the other, and every blow is felt once. */
    @Test
    void theBodyGoesToMeetItsParts() {
        for (String piece : PIECES) for (int seed = 0; seed < 8; seed++) for (Tempo tempo : Tempo.VALUES) {
            Choreography c = new Choreography(assembly(piece), new Plan(route(piece), Formation.ORBIT, tempo, seed, tempo.settle), 2);
            Welcome w = new Welcome(c);
            float[] most = new float[6], last = new float[6];
            float alone = 0;
            int[] felt = {0};
            for (float t = -60; t < tempo.settle + 10; t += .25F) {
                float[] now = new float[6];
                w.ask(t, now);
                w.land(t - .25F, t, (p, power, ahead) -> { assertTrue(power > 0 && power < .5F); felt[0]++; });
                for (int i = 0; i < 6; i++) {
                    assertTrue(Math.abs(now[i] - last[i]) < .3F, piece + " " + tempo + ": member " + i + " starts at once");
                    most[i] = Math.max(most[i], now[i]);
                }
                alone = Math.max(alone, Math.abs(now[Welcome.LEG_L] - now[Welcome.LEG_R]));
                last = now;
            }
            for (int i = 0; i < 6; i++) assertEquals(0, last[i], piece);
            int n = piece.charAt(piece.length() - 1) - '0';
            assertEquals(n == HELMET, most[Welcome.HEAD] > 0, piece);
            assertEquals(n == CHEST, most[Welcome.ARM_L] > 0 && most[Welcome.ARM_R] > 0, piece);
            assertEquals(n >= LEGS, most[Welcome.LEG_L] > 0 && most[Welcome.LEG_R] > 0, piece);
            if (n >= LEGS && tempo == Tempo.FULL && route(piece) != Route.ECLIPSE) assertTrue(alone > .5F, piece + " " + seed + ": both feet at once, " + alone);
            assertEquals(c.assembly.parts.stream().filter(p -> !c.grows(p)).count(), felt[0], piece);
        }
    }

    /** No part jumps, and only the blow of going home changes its speed at once. */
    @Test
    void noPartEverJumps() {
        Body b = body(0);
        b.floor = 0;
        Choreography.Place place = new Choreography.Place();
        Vector3f last = new Vector3f(), before = new Vector3f();
        for (String piece : ALL) for (Formation f : Formation.VALUES) for (Tempo tempo : Tempo.VALUES) for (int seed = 0; seed < 4; seed++) {
            Route route = route(piece);
            if (!f.suits(route) || f.docked() || f == Formation.PHASE || f == Formation.ORBIT && tempo != Tempo.FULL && tempo != Tempo.STANDARD) continue;
            Assembly a = assembly(piece);
            Choreography c = new Choreography(a, new Plan(route, f, tempo, seed, tempo.settle), 2);
            float step = 0.05F;
            for (Assembly.Part p : a.parts) {
                int n = 0;
                float speed = 0;
                for (float t = c.schedule.first - 2; t < tempo.settle + 3; t += step) {
                    c.at(p.index, t, b, place);
                    float now = place.pos.distance(last) / step;
                    if (n > 0) assertTrue(now * step < (tempo == Tempo.EMERGENCY ? 0.42F : 0.3F), piece + " " + p.id + " " + f + " " + tempo + " at " + t + ": " + now * step);
                    if (n > 1 && Math.abs(t - c.schedule.lock[p.index]) > 0.3F) assertTrue(Math.abs(now - speed) < (tempo == Tempo.EMERGENCY ? 0.6F : 0.5F), piece + " " + p.id + " " + f + " " + tempo + " at " + t + ": " + speed + " to " + now);
                    speed = now;
                    last.set(place.pos);
                    n++;
                }
            }
        }
    }

    /** Who stands on the ground gets nothing out of it. */
    @Test
    void nothingComesOutOfTheGround() {
        Body b = body(0.3F);
        b.floor = 0;
        b.bundle.y = 1.2F;
        Choreography.Place place = new Choreography.Place();
        for (String piece : ALL) for (Formation f : Formation.VALUES) for (int seed = 0; seed < 4; seed++) {
            Choreography c = new Choreography(assembly(piece), new Plan(Route.QUANTUM, f, Tempo.FULL, seed, 30), 2);
            for (Assembly.Part p : c.assembly.parts) for (float t = -12; t < 31; t += 0.5F) assertTrue(c.at(p.index, t, b, place).pos.y > -0.01F, p.id + " " + f + " " + t + " " + place.pos.y);
        }
    }

    /** The middle of a part never goes through the trunk of the wearer on its way round. */
    @Test
    void thePartsGoRoundTheBody() {
        Body b = body(0);
        Choreography.Place place = new Choreography.Place();
        Set<String> bad = new HashSet<>();
        for (String piece : ALL) for (Formation f : Formation.VALUES) for (int seed = 0; seed < 6; seed++) {
            if (f == Formation.PHASE || f == Formation.UNFOLD || f == Formation.GROW || f == Formation.HATCH || f == Formation.RING) continue;
            for (float side = -1; side <= 1; side += 2) {
                b.bundle.set(side * 1.3F, 1.5F, 2.3F);
                Choreography c = new Choreography(assembly(piece), new Plan(Route.QUANTUM, f, Tempo.STANDARD, seed, 20), 2);
                for (Assembly.Part p : c.assembly.parts) if (!p.ring && p.kind != Assembly.Kind.LINING) for (float t = c.schedule.first; t < c.schedule.press[p.index]; t += 0.25F) {
                    Vector3f at = c.at(p.index, t, b, place).pos;
                    if (Math.abs(at.x) < 0.2F && at.y > 0.75F && at.y < 1.4F && Math.abs(at.z) < 0.1F) bad.add(piece + " " + p.id + " " + f);
                }
            }
        }
        assertTrue(bad.isEmpty(), bad.toString());
    }

    @Test
    void aPlanSurvivesTheWire() {
        for (Route r : Route.VALUES) for (Formation f : Formation.VALUES) for (Tempo t : Tempo.VALUES) {
            Plan p = new Plan(r, f, t, 0xBEEF, 77);
            assertEquals(p, Plan.unpack(p.pack()));
        }
    }

    /** A wearer at any steady speed: what keeps station is in place; the frame rate changes nothing. */
    @Test
    void whoKeepsStationIsInPlaceAtAnySpeed() {
        for (double speed : new double[] {0.2, 2, 20, 200}) {
            Follow f = new Follow();
            for (int i = 0; i < 80; i++) f.step(0, 0, speed < 8 ? i * speed : speed * (i < 40 ? i * i / 80.0 : i - 20));
            assertTrue(f.trail(1, new Vector3f()).length() < 0.02F, speed + ": " + f.trail(1, new Vector3f()).length());
        }
    }

    /**
     * 0.1.11.468: a wearer seen through a bad line: its place comes late and in lumps, and the client draws it gliding after them. The parts
     * hang on the body that is drawn, so they never come off it, and when the line is good again they are in place.
     */
    @Test
    void aBadLineDoesNotPullThePartsOff() {
        for (int seed = 0; seed < 50; seed++) {
            java.util.Random r = new java.util.Random(seed);
            Follow f = new Follow();
            double real = 0, told = 0, drawn = 0;
            int glide = 0, next = 0;
            for (int t = 0; t < 400; t++) {
                real += t < 300 ? 1.6 * Math.cos(t / 23.0) : 0;
                if (t >= next) {
                    told = real;
                    glide = 3;
                    next = t + 1 + (t < 300 ? r.nextInt(12) : 0);
                }
                if (glide > 0) drawn += (told - drawn) / glide--;
                f.step(drawn, 70, 0);
                float off = f.trail(1, new Vector3f()).length();
                assertTrue(off <= 1.5001F, "off by " + off);
            }
            assertTrue(f.trail(1, new Vector3f()).length() < 0.02F, "not in place again");
        }
    }

    @Test
    void aTeleportTakesThePartsAlong() {
        Follow f = new Follow();
        for (int i = 0; i < 20; i++) f.step(i * 0.3, 64, 0);
        f.step(5000, 90, 12);
        assertTrue(f.jump.length() > 4900);
        assertTrue(f.trail(1, new Vector3f()).length() < 0.5F);
        for (int i = 0; i < 30; i++) f.step(5000, 90, 12);
        assertTrue(f.trail(1, new Vector3f()).length() < 0.02F);
        assertEquals(0, f.jump.length());
    }

    /** However fast the wearer goes and turns, the piece is at its meeting point at the end, with the speed of the wearer. */
    @Test
    void aPieceMeetsAWearerThatTurns() {
        Body b = new Body().standing(0);
        Plan plan = new Plan(Route.QUANTUM, Formation.ESCORT, Tempo.QUICK, 11, 12);
        Vector3f start = new Vector3f(-20, 8, -20), a = new Vector3f(), c = new Vector3f(), end = new Vector3f();
        for (int piece = 0; piece < 6; piece++) for (float turn = 0; turn < 6; turn += 0.7F) {
            b.flow.set((float) Math.sin(turn) * 3, -1, (float) Math.cos(turn) * 3);
            Course.meeting(plan, piece, b, start, end);
            assertTrue(Course.at(plan, piece, b, start, 1, a).distance(end) < 1e-3F);
            assertTrue(Course.at(plan, piece, b, start, 0, a).distance(start) < 1e-3F);
            Course.at(plan, piece, b, start, 0.97F, a);
            Course.at(plan, piece, b, start, 1, c);
            assertTrue(a.distance(c) < 0.1F, "it comes in at " + a.distance(c));
        }
    }
}
