package com.miophas.singularity_iteration.common.armory.mind;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * A Wingman keeps its place behind an owner of any speed. The owner flies on paper, the Wingman with the very law of the game
 * ({@link Escort}, {@link Flier#fly}), in the open. The scenes and what they allow are those of the GameTests this was
 * before 0.1.11.445 (Round11550, Round11551, Round111322); the kit is the plainest suit's.
 */
class EscortTest {
    private static final double BRAKE = 0.2, SIDE = 0.16;
    private static final Terrain SKY = new Terrain() {
        @Override public double sweep(V3 feet, V3 dir, double far) { return far; }
        @Override public boolean sees(V3 a, V3 b) { return true; }
        @Override public boolean fits(V3 feet) { return true; }
        @Override public double above(V3 feet, double far) { return far; }
        @Override public double below(V3 feet, double far) { return far; }
    };

    private interface Profile { double at(int tick); }

    /** One tick on the way to {@code place}, as WingmanHelm.follow flies it. */
    private static V3 step(Flier f, V3 pos, V3 vel, V3 place, V3 ownerVel, long now) {
        FlightLaw.Limits l = Escort.limits(ownerVel.len(), vel.len(), BRAKE, SIDE);
        V3 want = FlightLaw.want(pos, vel, FlightLaw.Goal.with(place, ownerVel), l);
        return f.fly(SKY, pos, vel, want, l, place.dist(pos) + ownerVel.len() * 4 + 0.3, List.of(), 0, now);
    }

    /** {worst distance from the place after tick 30, top speed}; {@code uneven}: every third move of the owner comes a tick late. */
    private static double[] fly(Profile speed, Profile heading, boolean uneven) {
        V3 owner = V3.ZERO, ownerVel = V3.ZERO, pending = V3.ZERO;
        V3 pos = new V3(-1.6, 1.2, -1.8), vel = V3.ZERO;
        Flier f = new Flier(new Budget(600));
        double worst = 0, top = 0;
        for (int t = 0; t < 400; t++) {
            double s = speed.at(t), hd = heading.at(t);
            V3 move = new V3(-Math.sin(hd) * s, 0, Math.cos(hd) * s);
            if (uneven) {
                pending = pending.add(move);
                move = t % 3 == 1 ? V3.ZERO : pending;
                if (t % 3 != 1) pending = V3.ZERO;
            }
            owner = owner.add(move);
            ownerVel = Escort.velocity(ownerVel, move);
            double fx = -Math.sin(hd), fz = Math.cos(hd), rx = -Math.cos(hd), rz = -Math.sin(hd);
            V3 place = new V3(owner.x() + rx * -1.6 + fx * -1.8, owner.y() + 1.2, owner.z() + rz * -1.6 + fz * -1.8);
            if (t > 30) worst = Math.max(worst, place.dist(pos));
            vel = step(f, pos, vel, place, ownerVel, t);
            pos = pos.add(vel);
            top = Math.max(top, vel.len());
        }
        return new double[]{worst, top};
    }

    @Test void keepsUpAtEverySpeed() {
        Profile straight = t -> 0;
        Object[][] cases = {
            {"sprint", (Profile) t -> 0.28, straight, 0.5, 1.0},
            {"creative flight", (Profile) t -> 1.09, straight, 0.5, 2.5},
            {"elytra", (Profile) t -> 1.7, straight, 0.5, 3.5},
            {"to the shock barrier", (Profile) t -> Math.min(2.4, t * 4 / 59.0), straight, 1.0, 4.5},
            {"full maneuver", (Profile) t -> Math.min(4.0, t * 4 / 59.0), straight, 1.0, 7.0},
            {"turn at full speed", (Profile) t -> Math.min(4.0, t * 4 / 59.0), (Profile) t -> t < 100 ? 0 : Math.min(Math.PI, (t - 100) * 0.06), 2.0, 7.0},
            {"stop from full speed", (Profile) t -> t < 150 ? 4.0 : Math.max(0, 4.0 - (t - 150) * 0.4), straight, 4.5, 9.0}};
        for (Object[] c : cases) {
            double[] even = fly((Profile) c[1], (Profile) c[2], false), uneven = fly((Profile) c[1], (Profile) c[2], true);
            assertTrue(even[0] <= (Double) c[3], c[0] + ": " + even[0] + " blocks from the place");
            assertTrue(uneven[0] <= (Double) c[4], c[0] + " (uneven positions): " + uneven[0] + " blocks from the place");
            assertTrue(even[1] <= 6.0 + 1e-9 && uneven[1] <= 6.0 + 1e-9, c[0] + ": top speed " + Math.max(even[1], uneven[1]));
        }
    }

    /** All eight places on a circle of 64 blocks at 4 blocks a tick. */
    @Test void holdsTheVOnACircle() {
        double radius = 64;
        V3[] pos = new V3[8], vel = new V3[8];
        Flier[] f = new Flier[8];
        V3 owner = new V3(radius, 0, 0), ownerVel = V3.ZERO;
        for (int s = 0; s < 8; s++) { pos[s] = Shape.place(owner, new V3(0, 0, 1), 0, s, 1); vel[s] = V3.ZERO; f[s] = new Flier(new Budget(600)); }
        double angle = 0;
        double[] worst = new double[8];
        for (int t = 0; t < 500; t++) {
            angle += Math.min(4.0, (t + 1) * 4.0 / 60) / radius;
            V3 next = new V3(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            ownerVel = Escort.velocity(ownerVel, next.sub(owner));
            owner = next;
            for (int s = 0; s < 8; s++) {
                V3 place = Shape.place(owner, ownerVel.flat().unitOr(new V3(0, 0, 1)), ownerVel.flatLen(), s, 1);
                if (t > 120) worst[s] = Math.max(worst[s], place.dist(pos[s]));
                vel[s] = step(f[s], pos[s], vel[s], place, ownerVel, t);
                pos[s] = pos[s].add(vel[s]);
            }
        }
        for (int s = 0; s < 8; s++) assertTrue(worst[s] < 1.5, "place " + s + ": " + worst[s] + " blocks off on the circle");
    }

    /** The owner stops dead from 4 blocks a tick; the Wingman does not sail far past its place, and settles. */
    @Test void brakesInTime() {
        assertEquals(0.6, Escort.brake(3.0, 0.15), 1.0E-9);
        assertEquals(0.15, Escort.brake(0.0, 0.15));
        V3 pos = new V3(-2, 0, 0), vel = new V3(3, 0, 0);
        Flier f = new Flier(new Budget(600));
        double owner = 4, furthest = -2;
        for (int t = 0; t < 200; t++) {
            owner *= 0.5;
            // (the smoothed speed of the owner is still felt in the limits, the place itself stands)
            FlightLaw.Limits l = Escort.limits(owner, vel.len(), BRAKE, SIDE);
            vel = f.fly(SKY, pos, vel, FlightLaw.want(pos, vel, FlightLaw.Goal.stop(V3.ZERO), l), l, pos.len() + 0.3, List.of(), 0, t);
            pos = pos.add(vel);
            furthest = Math.max(furthest, pos.x());
        }
        assertTrue(furthest < 10, "it sailed " + furthest + " blocks past its place");
        assertTrue(pos.len() < 0.5, "it did not settle at its place: " + pos);
    }
}
