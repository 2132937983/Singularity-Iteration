// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.463: the parts of a suit: every face belongs to one, they come one after another, smoothly, and end exactly where they belong. */
class ChoreographyTest {
    private static final Path MODELS = Path.of("src/main/resources/assets/mio_icif/armor_models");
    private static final String[] PIECES = {"boots", "leggings", "chestplate", "helmet"}, SUITS = {"nano", "quantum", "quantum_apex"};
    private static final Map<String, Assembly> READ = new HashMap<>();

    static Map<String, float[][]> mesh(String model) throws IOException {
        Map<String, float[][]> parts = new HashMap<>();
        try (Reader in = Files.newBufferedReader(MODELS.resolve(model + ".json"))) {
            for (var e : JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("parts").entrySet()) {
                JsonArray a = e.getValue().getAsJsonArray();
                float[][] q = new float[a.size()][20];
                for (int i = 0; i < q.length; i++) for (int k = 0; k < 20; k++) q[i][k] = a.get(i).getAsJsonObject().getAsJsonArray("v").get(k).getAsFloat();
                parts.put(e.getKey(), q);
            }
        }
        return parts;
    }

    static Assembly assembly(String model) {
        return READ.computeIfAbsent(model, m -> {
            try (Reader in = Files.newBufferedReader(MODELS.resolve("assembly/" + m + ".json"))) {
                return Assembly.read(in, mesh(m));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static Body body(float yaw) {
        Body b = new Body().standing(yaw);
        b.bundle.set(1.4F, 1.9F, 2.2F);
        b.flow.set(0.3F, 0, 0.2F);
        return b;
    }

    @Test
    void everyFaceBelongsToOnePart() throws IOException {
        for (String suit : SUITS) for (String piece : PIECES) {
            Assembly a = assembly(suit + "_" + piece);
            for (var mesh : mesh(suit + "_" + piece).entrySet()) for (int i = 0; i < mesh.getValue().length; i++) {
                int owners = 0;
                for (Assembly.Part p : a.parts) if (p.mesh.equals(mesh.getKey()) && p.has(i)) owners++;
                assertEquals(1, owners, suit + " " + piece + " " + mesh.getKey() + " face " + i);
            }
        }
    }

    @Test
    void nothingGoesHomeBeforeWhatCarriesIt() {
        for (String suit : SUITS) for (String piece : PIECES) for (Formation f : Formation.VALUES) for (int seed = 0; seed < 24; seed++) {
            Assembly a = assembly(suit + "_" + piece);
            for (Tempo tempo : Tempo.VALUES) for (int detail = 1; detail < 3; detail++) {
                Schedule s = new Schedule(a, new Plan(Route.QUANTUM, f, tempo, seed, tempo.settle), detail);
                for (Assembly.Part p : a.parts) {
                    assertTrue(s.lock[p.index] <= tempo.settle + 1e-3F, p.id);
                    assertTrue(s.leave[p.index] < s.lock[p.index] && s.swing[p.index] < s.stand[p.index] && s.stand[p.index] <= s.press[p.index] && s.press[p.index] < s.lock[p.index], p.id);
                    if (detail == 2) for (int n : p.need) if (a.parts.get(n).kind != Assembly.Kind.LINING) {
                        assertTrue(s.lock[n] <= s.lock[p.index] + 1e-3F, suit + " " + f + " " + seed + ": " + p.id + " before " + a.parts.get(n).id);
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
        for (String suit : SUITS) for (String piece : PIECES) for (Formation f : Formation.VALUES) {
            Assembly a = assembly(suit + "_" + piece);
            Choreography c = new Choreography(a, new Plan(Route.QUANTUM, f, Tempo.STANDARD, 5, 20), 2);
            for (Assembly.Part p : a.parts) {
                c.at(p.index, 60, b, place);
                assertTrue(place.home && place.there, p.id);
                for (int corner = 0; corner < 8; corner++) {
                    here.set(p.middle[0] + ((corner & 1) * 2 - 1) * p.reach[0], p.middle[1] + ((corner >> 1 & 1) * 2 - 1) * p.reach[1], p.middle[2] + ((corner >> 2) * 2 - 1) * p.reach[2]).div(16);
                    b.joint[p.joint].transformPosition(here, there);
                    place.matrix(p, m).transformPosition(here);
                    assertTrue(here.distance(there) < 1e-4F, suit + " " + piece + " " + p.id + ": " + here.distance(there));
                }
            }
        }
    }

    /** No part jumps, and only the blow of going home changes its speed at once. */
    @Test
    void noPartEverJumps() {
        Body b = body(0);
        b.floor = 0;
        Choreography.Place place = new Choreography.Place();
        Vector3f last = new Vector3f(), before = new Vector3f();
        for (String suit : SUITS) for (String piece : PIECES) for (Formation f : Formation.VALUES) for (Tempo tempo : Tempo.VALUES) for (int seed = 0; seed < 4; seed++) {
            Route route = suit.equals("nano") ? Route.NANO : suit.equals("quantum") ? Route.QUANTUM : Route.ECLIPSE;
            if (!f.suits(route) || f == Formation.PHASE || f == Formation.ORBIT && tempo != Tempo.FULL && tempo != Tempo.STANDARD) continue;
            Assembly a = assembly(suit + "_" + piece);
            Choreography c = new Choreography(a, new Plan(route, f, tempo, seed, tempo.settle), 2);
            float step = 0.05F;
            for (Assembly.Part p : a.parts) {
                int n = 0;
                float speed = 0;
                for (float t = c.schedule.first - 2; t < tempo.settle + 3; t += step) {
                    c.at(p.index, t, b, place);
                    float now = place.pos.distance(last) / step;
                    if (n > 0) assertTrue(now * step < (tempo == Tempo.EMERGENCY ? 0.42F : 0.3F), suit + " " + piece + " " + p.id + " " + f + " " + tempo + " at " + t + ": " + now * step);
                    if (n > 1 && Math.abs(t - c.schedule.lock[p.index]) > 0.3F) assertTrue(Math.abs(now - speed) < 0.5F, suit + " " + p.id + " " + f + " " + tempo + " at " + t + ": " + speed + " to " + now);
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
        for (String suit : SUITS) for (String piece : PIECES) for (Formation f : Formation.VALUES) for (int seed = 0; seed < 4; seed++) {
            Choreography c = new Choreography(assembly(suit + "_" + piece), new Plan(Route.QUANTUM, f, Tempo.FULL, seed, 30), 2);
            for (Assembly.Part p : c.assembly.parts) for (float t = -12; t < 31; t += 0.5F) assertTrue(c.at(p.index, t, b, place).pos.y > -0.01F, p.id + " " + f + " " + t + " " + place.pos.y);
        }
    }

    /** The middle of a part never goes through the trunk of the wearer on its way round. */
    @Test
    void thePartsGoRoundTheBody() {
        Body b = body(0);
        Choreography.Place place = new Choreography.Place();
        Set<String> bad = new HashSet<>();
        for (String suit : SUITS) for (String piece : PIECES) for (Formation f : Formation.VALUES) for (int seed = 0; seed < 6; seed++) {
            if (f == Formation.PHASE || f == Formation.UNFOLD || f == Formation.GROW) continue;
            for (float side = -1; side <= 1; side += 2) {
                b.bundle.set(side * 1.3F, 1.5F, 2.3F);
                Choreography c = new Choreography(assembly(suit + "_" + piece), new Plan(Route.QUANTUM, f, Tempo.STANDARD, seed, 20), 2);
                for (Assembly.Part p : c.assembly.parts) if (!p.ring && p.kind != Assembly.Kind.LINING) for (float t = c.schedule.first; t < c.schedule.press[p.index]; t += 0.25F) {
                    Vector3f at = c.at(p.index, t, b, place).pos;
                    if (Math.abs(at.x) < 0.2F && at.y > 0.75F && at.y < 1.4F && Math.abs(at.z) < 0.1F) bad.add(suit + " " + p.id + " " + f);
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
