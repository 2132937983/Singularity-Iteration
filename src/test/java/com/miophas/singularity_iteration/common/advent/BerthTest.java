package com.miophas.singularity_iteration.common.advent;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.470 (BASTION): a suit that is put on out of its bay: it starts as it hangs there, ends on the body, and the same way leads back. */
class BerthTest {
    private static final String[] SUITS = {"suit_nano", "suit_quantum", "suit_eclipse", "suit_bronze"};
    private static final int[] PIECE = {Formation.HEAD, Formation.CHEST, Formation.LEGS, Formation.FEET};
    private static final Tempo[] TEMPOS = {Tempo.FULL, Tempo.STANDARD, Tempo.QUICK, Tempo.COMBAT, Tempo.EMERGENCY};

    private static Route route(String suit) { return suit.endsWith("nano") ? Route.NANO : suit.endsWith("quantum") ? Route.QUANTUM : suit.endsWith("eclipse") ? Route.ECLIPSE : Route.CARRIER; }

    private interface Case { void of(String name, Assembly a, Choreography c, Formation f, Tempo tempo, int piece); }

    private static void all(Case each) {
        for (String s : SUITS) for (int k = 0; k < 4; k++) for (Tempo t : TEMPOS) {
            Assembly a = ChoreographyTest.assembly(s + ":" + k);
            each.of(s + ":" + k + " " + t, a, new Choreography(a, Plan.docked(route(s), t, 3, PIECE[k]), 2), Berth.of(route(s)), t, PIECE[k]);
        }
    }

    /** A wearer at the origin, and a bay two blocks away that looks another way. */
    private static Body body(float yaw) {
        Body b = new Body().standing(yaw);
        b.floor = 0;
        b.bundle.set(-1.2F, .45F, -1.7F);
        b.bundleTurn.rotationY(3 * 0.7853982F);
        return b;
    }

    @Test
    void aPieceKnowsWhichItIs() {
        for (String s : ChoreographyTest.worn()) assertEquals(PIECE[s.charAt(s.length() - 1) - '0'], Berth.piece(ChoreographyTest.assembly(s)), s);
    }

    /** As long as it is not let go it is exactly the suit that hangs in the bay. */
    @Test
    void itStartsAsItHangs() {
        Body b = body(.4F), hangs = new Body().standing(-3 * 0.7853982F);
        Choreography.Place place = new Choreography.Place();
        Matrix4f m = new Matrix4f();
        Vector3f here = new Vector3f(), there = new Vector3f();
        all((name, a, c, f, tempo, piece) -> {
            for (Assembly.Part p : a.parts) {
                c.at(p.index, -Berth.contact(f, tempo, piece) - 1, b, place);
                assertTrue(place.there && !place.home && place.front == Float.POSITIVE_INFINITY, name + " " + p.id);
                for (int corner = 0; corner < 8; corner++) {
                    here.set(p.middle[0] + ((corner & 1) * 2 - 1) * p.reach[0], p.middle[1] + ((corner >> 1 & 1) * 2 - 1) * p.reach[1], p.middle[2] + ((corner >> 2) * 2 - 1) * p.reach[2]).div(16);
                    hangs.joint[p.joint].transformPosition(here, there).add(b.bundle);
                    place.matrix(p, m).transformPosition(here);
                    assertTrue(here.distance(there) < 1e-3F, name + " " + p.id + " is off by " + here.distance(there));
                }
            }
        });
    }

    /** No part jumps, in any tempo, there and back; what the ring of the eclipse suit passes changes its place, and that is the point of it. */
    @Test
    void nothingJumps() {
        Body b = body(.4F);
        Choreography.Place place = new Choreography.Place();
        Vector3f last = new Vector3f();
        all((name, a, c, f, tempo, piece) -> {
            int whole = Berth.whole(f, tempo), home = Berth.back(f, tempo, piece);
            assertTrue(home <= whole + 1, name);
            for (Assembly.Part p : a.parts) {
                if (p.kind == Assembly.Kind.LINING || f == Formation.RING && c.grows(p)) continue;
                for (boolean back : new boolean[]{false, true}) for (float t = 0, n = 0; t <= whole + 2; t += .05F, n++) {
                    if (back) c.leaving(p.index, t, home, b, place); else c.at(p.index, t - Berth.contact(f, tempo, piece), b, place);
                    if (n > 0) assertTrue(place.pos.distance(last) < (tempo == Tempo.FULL ? .1F : .3F), name + " " + p.id + (back ? " back" : "") + " at " + t + ": " + place.pos.distance(last));
                    assertTrue(place.there && place.pos.y > -.05F, name + " " + p.id);
                    last.set(place.pos);
                }
            }
        });
    }

    /** What closes first is worn first, every part is home in the time of its piece, and the whole takes as long as the brief of the base says. */
    @Test
    void theTimesAreKept() {
        all((name, a, c, f, tempo, piece) -> {
            int contact = Berth.contact(f, tempo, piece);
            assertEquals(Berth.settle(f, tempo, piece), c.plan.settle());
            for (Assembly.Part p : a.parts) {
                float lock = c.schedule.lock[p.index];
                assertTrue(lock > 0 && lock <= c.plan.settle() + 1e-3F, name + " " + p.id + ": " + lock);
                assertTrue(contact + lock <= Berth.whole(f, tempo) + 1.5F, name + " " + p.id);
            }
            for (int i : new int[]{Formation.LEGS, Formation.CHEST, Formation.HEAD}) assertTrue(Berth.contact(f, tempo, i - 1) <= Berth.contact(f, tempo, i));
        });
        for (Formation f : List.of(Formation.DRAWING, Formation.HATCH, Formation.RING)) {
            assertTrue(f.docked() && Berth.whole(f, Tempo.FULL) > 60 && Berth.whole(f, Tempo.FULL) <= 110);
            assertTrue(Berth.whole(f, Tempo.STANDARD) >= 36 && Berth.whole(f, Tempo.STANDARD) <= 80);
            assertTrue(Berth.whole(f, Tempo.EMERGENCY) >= 16 && Berth.whole(f, Tempo.EMERGENCY) <= 36);
        }
    }

    /** The ring goes up once: what it has passed is on the body and no longer in the bay. */
    @Test
    void underTheRingItIsOn() {
        Body b = body(0);
        b.bundle.x = -3;
        Choreography.Place place = new Choreography.Place();
        for (int k = 0; k < 4; k++) {
            Assembly a = ChoreographyTest.assembly("suit_eclipse:" + k);
            Choreography c = new Choreography(a, Plan.docked(Route.ECLIPSE, Tempo.FULL, 0, PIECE[k]), 2);
            for (Assembly.Part p : a.parts) {
                if (!c.grows(p)) continue;
                boolean on = false;
                for (float t = -60; t < c.plan.settle() + 2; t += .25F) {
                    c.at(p.index, t, b, place);
                    boolean here = place.pos.x > -1.5F;
                    assertTrue(here || !on, p.id + " goes back into the bay");
                    assertTrue(here ? place.home || place.front < 1100 : place.front == Float.POSITIVE_INFINITY, p.id);
                    on = here;
                }
                assertTrue(on && place.home, p.id);
            }
        }
    }

    @Test
    void aPlanOutOfABaySurvivesTheWire() {
        for (Route r : Route.VALUES) for (int turn = 0; turn < 8; turn++) {
            Plan p = Plan.docked(r, Tempo.STANDARD, turn, Formation.CHEST);
            assertEquals(p, Plan.unpack(p.pack()));
            assertEquals(turn * Math.PI / 4, p.bay(), 1e-5);
            assertEquals(p.formation(), p.route(r).formation());
        }
    }

    /** Stopped on its way, a piece goes back from where it is. */
    @Test
    void whatIsStoppedGoesBackFromWhereItIs() {
        Body b = body(.4F);
        Choreography.Place p = new Choreography.Place(), q = new Choreography.Place();
        Vector3f early = new Vector3f();
        all((name, a, there, f, tempo, piece) -> {
            Choreography home = new Choreography(a, Plan.docked(there.plan.route(), Tempo.STANDARD, 3, piece), 2);
            int contact = Berth.contact(f, tempo, piece), back = Berth.back(f, Tempo.STANDARD, piece);
            for (int age = 0; age <= contact; age += 2) {
                int behind = Berth.behind(f, tempo, Tempo.STANDARD, piece, age);
                assertTrue(behind <= back + 1, name);
                for (Assembly.Part part : a.parts) {
                    if (part.kind == Assembly.Kind.LINING || f == Formation.RING && there.grows(part)) continue;
                    there.at(part.index, age - contact, b, p);
                    home.leaving(part.index, behind - 1.1F, back, b, q);
                    early.set(q.pos);
                    home.leaving(part.index, behind + 1.1F, back, b, q);
                    float tick = early.distance(q.pos) * 1.15F + .06F;      // both the contact and the way back are whole ticks: it is off by one at most, and its way is no straight line
                    assertTrue(p.pos.distance(q.pos) <= tick && p.pos.distance(early) <= tick, name + " " + part.id + " at " + age + ": " + p.pos.distance(q.pos) + " of " + tick);
                }
            }
        });
    }
}
