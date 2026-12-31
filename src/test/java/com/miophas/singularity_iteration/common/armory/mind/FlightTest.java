package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The body in flight: stops where it wants to, never leaves its limits, keeps off walls and off the others. */
class FlightTest {
    private static final FlightLaw.Limits L = new FlightLaw.Limits(1.6, 0.14, 0.2, 0.16);

    private static V3 any(Random r, double k) { return new V3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).mul(k); }

    @Test void arrivesAndStopsFromAnyStart() {
        Random r = new Random(1);
        for (int i = 0; i < 400; i++) {
            V3 pos = any(r, 14), vel = any(r, 0.6).atMost(L.top());
            double over = 0;
            boolean near = false;
            int ticks = 0;
            for (; ticks < 240; ticks++) {
                vel = FlightLaw.step(vel, FlightLaw.want(pos, vel, FlightLaw.Goal.stop(V3.ZERO), L), L);
                pos = pos.add(vel);
                if (pos.len() < 0.4) near = true;
                if (near) over = Math.max(over, pos.len());
                if (pos.len() < 0.05 && vel.len() < 0.05) break;
            }
            assertTrue(pos.len() < 0.1, "still " + pos.len() + " off after " + ticks);
            assertTrue(over < 0.75, "ran past by " + over);
        }
    }

    @Test void neverLeavesItsLimits() {
        Random r = new Random(2);
        for (int i = 0; i < 20000; i++) {
            V3 vel = any(r, 0.8).atMost(L.top()), want = any(r, 1).atMost(L.top()), next = FlightLaw.step(vel, want, L);
            assertTrue(next.finite());
            assertTrue(next.len() <= Math.max(vel.len(), L.top()) + 1.0E-9);
            assertTrue(next.sub(vel).len() <= Math.hypot(Math.max(L.brake(), L.thrust()), L.side()) + 1.0E-9);
            // no turning on the spot at speed
            if (vel.len() > 1) assertTrue(Math.acos(Math.max(-1, Math.min(1, next.unit().dot(vel.unit())))) < 0.25);
        }
    }

    @Test void keepsPlaceBesideSomebodyWhoMoves() {
        V3 run = new V3(0.9, 0, 0), at = new V3(0, 0, 6), pos = V3.ZERO, vel = V3.ZERO;
        double worst = 0;
        for (int t = 0; t < 200; t++) {
            at = at.add(run);
            vel = FlightLaw.step(vel, FlightLaw.want(pos, vel, FlightLaw.Goal.with(at, run), L), L);
            pos = pos.add(vel);
            if (t > 100) worst = Math.max(worst, pos.dist(at));
        }
        assertTrue(worst < 1.2, "off by " + worst);
    }

    @Test void stopsInTheDistanceItSays() {
        for (double d = 0.2; d < 20; d += 0.37) {
            double v = FlightLaw.stopFrom(d, 0.2), run = 0;
            while (v > 0) { run += v; v -= 0.2; }
            assertTrue(run <= d + 0.25, d + " -> " + run);
        }
    }

    @Test void meetsWhatFlees() {
        V3 at = FlightLaw.meet(V3.ZERO, 1, new V3(10, 0, 0), new V3(0, 0, 0.5), 60);
        double t = at.len();                                                    // at speed 1 the way is the time
        assertEquals(t * 0.5, at.z(), 1.0E-6);
        assertTrue(FlightLaw.meet(V3.ZERO, 0.3, new V3(10, 0, 0), new V3(2, 0, 0), 20).finite());
    }

    @Test void slowsForTheCornersOfAWay() {
        List<V3> round = List.of(new V3(10, 0, 0), new V3(10, 0, 10)), straight = List.of(new V3(10, 0, 0), new V3(20, 0, 0));
        double bend = FlightLaw.along(round, 0, new V3(8, 0, 0), L, 0.4, true), free = FlightLaw.along(straight, 0, new V3(8, 0, 0), L, 0.4, true);
        assertEquals(L.top(), free, 1.0E-9);
        assertTrue(bend < 1.1 && bend > 0.1, "" + bend);
    }

    // ---- walls

    @Test void neverHitsAWallAndGetsRoundIt() {
        Random r = new Random(3);
        int hit = 0, there = 0, runs = 120, most = 0;
        for (int i = 0; i < runs; i++) {
            Boxes b = new Boxes();
            for (int k = 0; k < 10; k++) {
                double x = 5 + r.nextDouble() * 22, z = r.nextDouble() * 20 - 10, w = 0.5 + r.nextDouble() * 1.6;
                b.box(x - w, 0, z - w, x + w, 1 + r.nextDouble() * 9, z + w);
            }
            b.box(-50, -1, -50, 80, 0, 50);
            V3 pos = new V3(0, 0.5, 0), vel = V3.ZERO, goal = new V3(32, 0.5, 0);
            Flier f = new Flier();
            for (int t = 0; t < 260 && pos.dist(goal) > 0.6; t++) {
                vel = f.go(b, pos, vel, FlightLaw.Goal.stop(goal), L, List.of(), 0.1, t);
                most = Math.max(most, f.avoid.sweeps());
                double l = vel.len();
                if (l > 1.0E-6 && b.sweep(pos, vel.unit(), l) < l - 1.0E-6) { hit++; break; }
                pos = pos.add(vel);
            }
            if (pos.dist(goal) <= 0.6) there++;
        }
        assertTrue(hit <= runs / 50, hit + " of " + runs + " touched a wall");
        assertTrue(there >= runs * 0.95, "only " + there + " of " + runs + " got there");
        assertTrue(most <= Avoid.SWEEPS + 3, "sweeps " + most);
    }

    // ---- the others

    /** In a tunnel with the goal up behind the rock it follows the tunnel; before a wall in the open it goes over it; boxed in it stands. */
    @Test void aTunnelDoesNotSendItUp() {
        FlightLaw.Limits l = new FlightLaw.Limits(1.15, 0.14, 0.2, 0.16);
        Boxes tunnel = new Boxes().box(0, -1, 0, 40, 0, 10).box(0, 3, 0, 40, 8, 10).box(0, 0, 0, 40, 3, 4).box(0, 0, 7, 40, 3, 10);
        V3 v = new Avoid().steer(tunnel, new V3(6.5, 0, 5.5), V3.ZERO, new V3(0.8, 0.8, 0), l, 6, 0.45, 0);
        assertTrue(v.y() < 0.05 && v.x() > 0.2, "in the tunnel " + v);
        Boxes wall = new Boxes().box(-20, -1, -20, 60, 0, 30).box(9, 0, 1, 10, 3, 10);
        // with a short look the sides are as free as the way over it: it must not slide along the wall
        for (double need : new double[] {6, 4}) {
            v = new Avoid().steer(wall, new V3(6.5, 0, 5.5), V3.ZERO, new V3(0.9, 0, 0), l, need, 0, 0);
            assertTrue(v.y() > 0.2 && v.x() > 0, "before the wall " + v);
        }
        Boxes pocket = new Boxes().box(0, -1, 0, 12, 0, 12).box(0, 2, 0, 12, 4, 12).box(0, 0, 0, 6, 2, 12).box(7, 0, 0, 12, 2, 12).box(6, 0, 0, 7, 2, 5).box(6, 0, 6, 7, 2, 12);
        Avoid a = new Avoid();
        v = a.steer(pocket, new V3(6.5, 0, 5.5), V3.ZERO, new V3(0.9, 0.3, 0), l, 6, 0.45, 0);
        assertTrue(v.y() <= 0.01 && v.len() < 0.5 && a.blocked(), "boxed in " + v);
    }

    @Test void crossingFliersKeepApart() {
        Random r = new Random(4);
        double least = 9;
        for (int round = 0; round < 40; round++) {
            int n = 2 + r.nextInt(5);
            V3[] pos = new V3[n], vel = new V3[n], goal = new V3[n];
            Flier[] f = new Flier[n];
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n + r.nextDouble() * 0.3;
                pos[i] = new V3(Math.cos(a) * 14, r.nextDouble() * 2, Math.sin(a) * 14);
                goal[i] = new V3(-pos[i].x(), pos[i].y(), -pos[i].z());
                vel[i] = V3.ZERO;
                f[i] = new Flier();
            }
            for (int t = 0; t < 90; t++) {
                V3[] next = new V3[n];
                for (int i = 0; i < n; i++) {
                    List<Deconflict.Other> o = new ArrayList<>();
                    for (int k = 0; k < n; k++) if (k != i) o.add(new Deconflict.Other(pos[k], vel[k], Flier.RADIUS, 0.5));
                    next[i] = f[i].go(Terrain.OPEN, pos[i], vel[i], FlightLaw.Goal.stop(goal[i]), L, o, 0, t);
                    assertTrue(next[i].finite());
                }
                for (int i = 0; i < n; i++) { vel[i] = next[i]; pos[i] = pos[i].add(next[i]); }
                for (int i = 0; i < n; i++) for (int k = 0; k < i; k++) {
                    V3 d = pos[i].sub(pos[k]);
                    least = Math.min(least, new V3(d.x(), d.y() * Deconflict.FLAT, d.z()).len());
                }
            }
            for (int i = 0; i < n; i++) assertTrue(pos[i].dist(goal[i]) < 1, "did not get across: " + pos[i].dist(goal[i]));
        }
        assertTrue(least > 0.55, "as near as " + least);
    }

    @Test void aBodyAtTheVerySamePlaceIsNoTrouble() {
        V3 v = Deconflict.clear(V3.ZERO, V3.ZERO, 0.5, new V3(1, 0, 0), 1.5, List.of(new Deconflict.Other(V3.ZERO, V3.ZERO, 0.5, 0.5)), 9);
        assertTrue(v.finite() && v.len() <= 1.5 + 1.0E-9);
    }

    // ---- places

    @Test void eightPlacesAreEight() {
        for (int i = 0; i < Shape.MOST; i++) for (int k = 0; k < i; k++) {
            for (double[][] p : new double[][][] {{Shape.rest(i), Shape.rest(k)}, {Shape.wedge(i), Shape.wedge(k)}, {Shape.wake(i), Shape.wake(k)}})
                assertTrue(new V3(p[0][0], p[0][1], p[0][2]).dist(new V3(p[1][0], p[1][1], p[1][2])) > 1.3, i + " and " + k);
            for (int n = Math.max(2, i + 1); n <= Shape.MOST; n++)
                assertTrue(Shape.fan(V3.ZERO, new V3(1, 0, 0), i, n, 4).dist(Shape.fan(V3.ZERO, new V3(1, 0, 0), k, n, 4)) > 0.9, "fan " + i + " " + k + " of " + n);
        }
    }

    @Test void placesAreNotSwappedForAHair() {
        List<V3> places = List.of(new V3(0, 0, 0), new V3(4, 0, 0)), at = List.of(new V3(1.9, 0, 0), new V3(2.1, 0, 0)), other = List.of(new V3(2.1, 0, 0), new V3(1.9, 0, 0));
        int[] first = Shape.ranks(at, places, null);
        assertArrayEquals(first, Shape.ranks(other, places, first));
        assertArrayEquals(new int[] {1, 0}, Shape.ranks(List.of(new V3(4, 0, 0), new V3(0, 0, 0)), places, new int[] {0, 1}));
    }

    @Test void followsRoundTheCorner() {
        Trail t = new Trail();
        for (double x = 0; x <= 6; x += 0.25) t.walk(new V3(x, 0, 0));
        for (double z = 0; z <= 3; z += 0.25) t.walk(new V3(6, 0, z));
        V3 at = t.back(new V3(6, 0, 3), 5);
        assertTrue(at.dist(new V3(4, 0, 0)) < 0.4, "" + at);
        assertNull(t.back(new V3(6, 0, 3), 50));
        t.walk(new V3(100, 0, 0));
        assertEquals(1, t.size());
    }
}
