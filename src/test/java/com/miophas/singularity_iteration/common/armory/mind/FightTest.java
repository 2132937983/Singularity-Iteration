package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** One Wingman in a fight: which way it goes at an enemy, where it shoots from, what it dodges and stops. */
class FightTest {
    private enum Way { A, B, C }

    @Test void aChoiceHoldsAndAFailedOneRests() {
        Choice<Way> c = new Choice<>(Way.class, 0.25);
        assertEquals(Way.A, c.weigh().offer(Way.A, 1).offer(Way.B, 0.9).settle(0, 20));
        assertEquals(Way.A, c.weigh().offer(Way.A, 1).offer(Way.B, 3).settle(10, 20), "not before its time");
        assertEquals(Way.A, c.weigh().offer(Way.A, 1).offer(Way.B, 1.2).settle(30, 20), "not for a hair");
        assertEquals(Way.B, c.weigh().offer(Way.A, 1).offer(Way.B, 1.5).settle(31, 20));
        c.failed(40, 60);
        assertEquals(Way.A, c.weigh().offer(Way.A, 1).offer(Way.B, 9).settle(41, 20));
        assertEquals(Way.B, c.weigh().offer(Way.A, 1).offer(Way.B, 9).settle(101, 20));
        c.failed(110, 60);
        assertEquals(Way.A, c.weigh().offer(Way.A, 1).offer(Way.B, 9).settle(200, 20), "twice in a row: longer");
        assertNull(c.weigh().offer(Way.A, 0).settle(300, 20));
    }

    private static Approach.Moment moment(Kit k, double dist, double sky, boolean urgent, boolean tunnel) { return moment(k, dist, sky, urgent, tunnel, 12); }

    private static Approach.Moment moment(Kit k, double dist, double sky, boolean urgent, boolean tunnel, double hurt) {
        return new Approach.Moment(k, Trait.EVEN, dist, sky, tunnel, false, false, false, hurt > 10, 0.5, false, urgent, hurt, 1, 1, 1);
    }

    @Test void suitsGoAtThingsDifferently() {
        Kit slow = Kit.PLAIN.flying(1.05, 0.14, 0.2, 0.16), fast = Kit.PLAIN.suited(Kit.Suit.APEX, Kit.Core.PROPULSION).flying(1.75, 0.2, 0.24, 0.2);
        Trait nano = new Trait(1.05, 1, 1.1, 1.3, 0.95);
        assertEquals(Approach.Way.RUN, new Approach().pick(moment(fast, 12, 10, false, false), 0), "past what hits hard");
        assertNotEquals(Approach.Way.RUN, new Approach().pick(moment(fast, 12, 10, false, false, 3), 0), "a quick blade stays on what is weak");
        assertNotEquals(Approach.Way.RUN, new Approach().pick(moment(fast, 12, 10, false, true), 0), "no room in a tunnel");
        assertEquals(Approach.Way.DIRECT, new Approach().pick(moment(fast, 12, 10, true, false), 0), "no time for it");
        assertEquals(Approach.Way.FLANK, new Approach().pick(new Approach.Moment(slow, nano, 10, 10, false, false, false, false, false, 0.5, false, false, 3, 1, 1, 1), 0));
    }

    @Test void shootsPastTheOwnerAndTheMates() {
        Random r = new Random(6);
        Kit gun = Kit.PLAIN.armed(Kit.Arm.SHOT, 6, 18, 3, 6, 10, 0);
        for (int i = 0; i < 200; i++) {
            V3 enemy = new V3(12, 1, 0), owner = new V3(0, 0, r.nextDouble() * 4 - 2), self = new V3(-6 + r.nextDouble() * 4, 1, r.nextDouble() * 6 - 3);
            V3 mate = new V3(8, 1, r.nextDouble() * 8 - 4);
            Firing.Scene s = new Firing.Scene(self, V3.ZERO, enemy, new V3(-1, 0, 0), owner, new V3(1, 0, 0), true, List.of(new Firing.Lane(mate, enemy)), List.of(mate), List.of(), gun, Trait.EVEN, false, 8);
            V3 at = Firing.place(Terrain.OPEN, s, null);
            assertNotNull(at);
            V3 eye = at.add(0, 1.5, 0);
            assertTrue(V3.toSegment(owner.add(0, 0.9, 0), eye, enemy) > 1.5, "the owner is in the line");
            assertTrue(V3.toSegment(eye, owner.add(0, 1.6, 0), owner.add(32, 1.6, 0)) > 1.6, "it is in the owner's line");
            assertTrue(enemy.dist(eye) > 5 && enemy.dist(eye) < 19, "" + enemy.dist(eye));
        }
    }

    @Test void looksForALineRoundTheWall() {
        Boxes b = new Boxes().box(4, 0, -4, 5, 12, 4);
        Kit gun = Kit.PLAIN.armed(Kit.Arm.SHOT, 5, 16, 3, 6, 10, 0);
        V3 enemy = new V3(10, 1, 0);
        V3 at = Firing.place(b, new Firing.Scene(V3.ZERO, V3.ZERO, enemy, new V3(-1, 0, 0), new V3(-3, 0, 0), new V3(1, 0, 0), false, List.of(), List.of(), List.of(), gun, Trait.EVEN, false, 8), null);
        assertTrue(b.sees(at.add(0, 1.5, 0), enemy));
    }

    @Test void seesWhatWillHitAndWhatWillNot() {
        Evade.Shot arrow = new Evade.Shot(1, new V3(20, 1, 0), new V3(-2, 0, 0), 0), wide = new Evade.Shot(2, new V3(20, 1, 5), new V3(-2, 0, 0), 0);
        Evade.Hit h = Evade.first(List.of(wide, arrow), new V3(0, 1, 0), V3.ZERO, 1, 20);
        assertEquals(1, h.shot().id());
        assertEquals(10, h.in(), 0.01);
        assertNull(Evade.first(List.of(new Evade.Shot(3, new V3(20, 1, 0), new V3(2, 0, 0), 0)), new V3(0, 1, 0), V3.ZERO, 1, 20), "it flies away");
        V3 d = Evade.dodge(Terrain.OPEN, h, V3.ZERO, new V3(0, 1, 0), V3.ZERO, null, false);
        assertTrue(Math.abs(d.x()) < 0.1, "across the shot, not along it: " + d);
        assertNull(Evade.dodge(Terrain.OPEN, h, V3.ZERO, new V3(0, 1, 0), V3.ZERO, new V3(-4, 1, 0), true), "the owner is behind it");
    }

    @Test void eachShotGetsOne() {
        List<Evade.Hit> hits = new ArrayList<>();
        for (int i = 0; i < 3; i++) hits.add(new Evade.Hit(new Evade.Shot(i, new V3(16, 1, i * 0.5), new V3(-2, 0, 0), 0), 8, 0));
        Map<Integer, Integer> d = Screen.deal(hits, List.of(new Screen.Post(10, new V3(2, 1, 0), 3, 1, 2), new Screen.Post(11, new V3(3, 1, 1), 3, 1, 2)));
        assertEquals(3, d.size());
        assertEquals(2, d.values().stream().distinct().count());
        assertTrue(Screen.deal(hits, List.of(new Screen.Post(10, new V3(-40, 1, 0), 3, 1, 9))).isEmpty(), "too far to be in time");
        assertEquals(1, Screen.deal(hits, List.of(new Screen.Post(10, new V3(2, 1, 0), 3, 1, 1))).size());
    }

    /** Whatever the way, it gets at an enemy that walks, and comes round again after a run. */
    @Test void everyWayGetsThere() {
        for (int seed = 0; seed < 40; seed++) {
            Trait trait = Trait.of(Kit.Suit.values()[seed % 4], Kit.Core.values()[seed / 4 % 4], seed);
            Kit kit = Kit.PLAIN.suited(Kit.Suit.values()[seed % 4], Kit.Core.values()[seed / 4 % 4]).flying(1.05 + seed % 5 * 0.15, 0.15, 0.2, 0.17);
            FlightLaw.Limits l = new FlightLaw.Limits(kit.top(), kit.thrust(), kit.brake(), kit.side());
            Flier f = new Flier();
            V3 pos = new V3(-12, 2, 4), vel = V3.ZERO, enemy = V3.ZERO;
            int blows = 0;
            long next = 0;
            for (int t = 0; t < 400; t++) {
                V3 walk = new V3(Math.cos(t * 0.02), 0, Math.sin(t * 0.02)).mul(0.12);
                enemy = enemy.add(walk);
                Flier.Foe e = new Flier.Foe(1, enemy, walk, walk.unit(), 0.6, 1.95);
                double d = pos.dist(enemy);
                Approach.Moment m = new Approach.Moment(kit, trait, d, 12, false, false, false, false, false, 0.5, false, false, 5, 1, 1, 1);
                Flier.Leg leg = f.close(Terrain.OPEN, pos, vel, e, 1.8, t >= next, m, l, List.of(), V3.ZERO, 0, t);
                vel = leg.vel();
                pos = pos.add(vel);
                assertTrue(vel.finite());
                if (!leg.out() && t >= next && pos.flatDist(enemy) < 2.6 && Math.abs(pos.y() - enemy.y()) < 2.2) {
                    blows++;
                    next = t + 16;
                    if (leg.way() == Approach.Way.RUN) f.past(Terrain.OPEN, pos, vel, enemy, l, t);
                }
            }
            assertTrue(blows >= 5, "suit " + seed + " struck only " + blows + " times in 20 seconds, way " + f.approach.way());
        }
    }

    /** However long the Wingman has been out, and at the second enemy as at the first: a run is given time to get there. */
    @Test void aRunIsNotOverBeforeItHasBegun() {
        Kit fast = Kit.PLAIN.suited(Kit.Suit.APEX, Kit.Core.PROPULSION).flying(1.75, 0.2, 0.24, 0.2);
        FlightLaw.Limits l = new FlightLaw.Limits(fast.top(), fast.thrust(), fast.brake(), fast.side());
        Flier f = new Flier();
        long now = 100_000;
        for (int enemy = 1; enemy <= 3; enemy++, now += 400) {
            f.reset();
            V3 feet = new V3(-30, 2, 0), vel = V3.ZERO;
            Flier.Foe e = new Flier.Foe(enemy, V3.ZERO, V3.ZERO, new V3(-1, 0, 0), 1.4, 2.7);
            for (int t = 0; t < 12; t++) {
                Flier.Leg leg = f.close(Terrain.OPEN, feet, vel, e, 2, true, moment(fast, feet.dist(e.feet()), 10, false, false), l, List.of(), new V3(0, 0, 20), 0, now + t);
                assertEquals(Approach.Way.RUN, leg.way(), "enemy " + enemy + ", tick " + t);
                vel = leg.vel();
                feet = feet.add(vel);
            }
            assertTrue(vel.x() > 1, "it is under way: " + vel);
        }
    }

    /** What waits for its turn does not fail; what cannot get nearer does. */
    @Test void onlyTriesCount() {
        Chase c = new Chase();
        for (int t = 0; t < Chase.NO_NEARER; t++) assertFalse(c.futile(7, 6, t));
        assertTrue(c.futile(7, 6, Chase.NO_NEARER));
        for (int t = 100; t < 130; t++) assertFalse(c.futile(7, 6, t));
        assertFalse(c.futile(7, 6, 400), "it has waited since then");
        for (int t = 401; t < 400 + Chase.NO_NEARER; t++) assertFalse(c.futile(7, 6, t), "tick " + t);
        assertTrue(c.futile(7, 6, 400 + Chase.NO_NEARER));
    }
}
