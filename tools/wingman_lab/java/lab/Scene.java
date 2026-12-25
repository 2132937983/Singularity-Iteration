package lab;

import com.miophas.singularity_iteration.common.armory.mind.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** A scenario: the ground, what the owner does and what happens when. The same seed gives the same input to every policy. */
abstract class Scene {
    final String name, what;
    Scene(String name, String what) { this.name = name; this.what = what; }

    int ticks() { return 600; }
    int lag() { return 1; }
    /** The owner cannot die (so that both policies are measured over the same time). */
    boolean immortal() { return true; }
    /** Nothing more is coming at {@code now}. */
    boolean done(long now) { return now > 100; }
    World world(Random r) { return new World(1, 1, 1); }
    /** Sets the owner's place, look and state for {@code s.now} (first called before the run, at 0). */
    abstract void owner(Sim s);
    void events(Sim s) { }

    static Kit kit(Kit.Suit suit, Kit.Core core, Kit.Arm arm) {
        double top = 1.15, thrust = 0.14, brake = 0.2, side = 0.16;
        switch (core) { case PROPULSION -> { top = 1.6; thrust = 0.18; side = 0.18; } case GRAVITY -> { top = 1.2; brake = 0.26; side = 0.2; } default -> { } }
        top *= suit == Kit.Suit.APEX ? 1.1 : suit == Kit.Suit.QUANTUM ? 1.05 : 1;
        Kit k = Kit.PLAIN.suited(suit, core).flying(top, thrust, brake, side)
            .standing(suit == Kit.Suit.APEX ? 44 : suit == Kit.Suit.QUANTUM ? 36 : 30, suit == Kit.Suit.APEX ? 0.2 : suit == Kit.Suit.QUANTUM ? 0.25 : 0.3);
        return switch (arm) {
            case BLADE -> k.armed(arm, 0, 2.5, 0, 8, 12, 0);
            case HEAVY -> k.armed(arm, 0, 2.5, 0, 13, 22, 0);
            case SHOT -> k.armed(arm, 7, 18, 3, 7, 14, 0);
            case BLAST -> k.armed(arm, 9, 20, 1.6, 16, 50, 4);
        };
    }

    static final Kit.Suit N = Kit.Suit.NANO, Q = Kit.Suit.QUANTUM, A = Kit.Suit.APEX;
    static final Kit.Core SOL = Kit.Core.SOLAR, PRO = Kit.Core.PROPULSION, GRA = Kit.Core.GRAVITY;
    static final Kit.Arm B = Kit.Arm.BLADE, H = Kit.Arm.HEAVY, S = Kit.Arm.SHOT, R = Kit.Arm.BLAST;

    /** Six suits as a player would collect them. */
    static void mixed(Sim s, int n) {
        Kit[] k = {kit(N, SOL, B), kit(Q, PRO, S), kit(A, GRA, H), kit(Q, SOL, B), kit(N, PRO, S), kit(A, PRO, B)};
        for (int i = 0; i < n; i++) s.add(k[i % 6], 17 + i * 31L);
    }

    static World plain(Random r, int trees) {
        World w = new World(96, 24, 96);
        for (int i = 0; i < trees; i++) {
            int x = 4 + r.nextInt(88), z = 4 + r.nextInt(88);
            if (Math.abs(x - 48) < 5 && Math.abs(z - 48) < 5) continue;
            int h = 4 + r.nextInt(4);
            w.fill(x, 0, z, x, h, z, 1).fill(x - 1, h - 1, z - 1, x + 1, h, z + 1, 1);
        }
        return w;
    }

    private static final V3 MID = new V3(48.5, 0, 48.5);

    static void look(Sim s, V3 at) { V3 d = at.sub(s.ownerPos).flat(); if (d.len2() > 1e-6) s.ownerLook = d.unit(); }

    /** The owner flies along a line of points at {@code speed}, slowing only where the script says. */
    static V3 along(double run, double[][] p) {
        for (int i = 0; i + 1 < p.length; i++) {
            V3 a = new V3(p[i][0], p[i][1], p[i][2]), b = new V3(p[i + 1][0], p[i + 1][1], p[i + 1][2]);
            double l = a.dist(b);
            if (run <= l) return a.lerp(b, run / l);
            run -= l;
        }
        double[] e = p[p.length - 1];
        return new V3(e[0], e[1], e[2]);
    }

    static final Map<String, Scene> ALL = new LinkedHashMap<>();
    private static void put(Scene s) { ALL.put(s.name, s); }

    static {
        put(new Scene("walk", "one Wingman beside an owner who walks, stops and looks round") {
            @Override World world(Random r) { return plain(r, 60); }
            @Override void owner(Sim s) {
                double t = s.now, run = 0.2 * (t < 150 ? t : t < 260 ? 150 : t - 110);
                s.ownerPos = along(run, new double[][] {{48.5, 0, 48.5}, {48.5, 0, 66.5}, {66.5, 0, 66.5}, {66.5, 0, 30.5}, {40.5, 0, 30.5}});
                double a = t > 150 && t < 260 ? Math.sin(t * 0.12) * 2.4 : 0;
                V3 v = s.now == 0 ? new V3(0, 0, 1) : s.ownerVel.flat().unitOr(s.ownerLook);
                s.ownerLook = t > 150 && t < 260 ? new V3(0, 0, 1).yaw(a) : v;
                if (s.now == 0 && s.squad.isEmpty()) s.add(kit(N, SOL, B), 1);
            }
        });
        put(new Scene("fast6", "six in formation behind an owner who flies 2.4 blocks a tick through wide turns") {
            @Override void owner(Sim s) {
                double t = s.now, v = Math.min(2.4, t * 0.04), a = Math.sin(t * 0.012) * 1.6;
                s.ownerFlies = true;
                if (t == 0) { s.ownerPos = new V3(0, 40, 0); if (s.squad.isEmpty()) mixed(s, 6); }
                else if (s.trackAt != t) { s.trackAt = (long) t; s.ownerPos = s.ownerPos.add(Math.cos(a) * v, 0.3 * Math.sin(t * 0.03), Math.sin(a) * v); }
                s.ownerLook = new V3(Math.cos(a), 0, Math.sin(a));
            }
        });
        put(new Scene("turns", "six behind an owner at 3 blocks a tick who turns at right angles and stops dead") {
            @Override void owner(Sim s) {
                int t = (int) s.now;
                s.ownerFlies = true;
                if (t == 0) { s.ownerPos = new V3(0, 40, 0); if (s.squad.isEmpty()) mixed(s, 6); return; }
                double v = t % 200 < 120 ? 3 : 0, a = t / 60 * Math.PI / 2;
                if (s.trackAt != t) { s.trackAt = t; s.ownerPos = s.ownerPos.add(Math.cos(a) * v, 0, Math.sin(a) * v); }
                s.ownerLook = new V3(Math.cos(a), 0, Math.sin(a));
            }
        });
        put(new Scene("tunnel", "six through a tunnel one wide and two high, with corners and a door") {
            final double[][] way = {{6.5, 0, 6.5}, {6.5, 0, 26.5}, {24.5, 0, 26.5}, {24.5, 0, 12.5}, {40.5, 0, 12.5}, {40.5, 0, 40.5}, {30.5, 0, 48.5}};
            @Override World world(Random r) {
                World w = new World(64, 8, 64).fill(0, 0, 0, 63, 7, 63, 1).fill(2, 0, 2, 10, 4, 10, 0);
                for (int i = 0; i + 2 < way.length; i++) w.fill((int) Math.min(way[i][0], way[i + 1][0]), 0, (int) Math.min(way[i][2], way[i + 1][2]), (int) Math.max(way[i][0], way[i + 1][0]), 1, (int) Math.max(way[i][2], way[i + 1][2]), 0);
                return w.fill(26, 0, 38, 46, 5, 54, 0);
            }
            @Override void owner(Sim s) {
                s.ownerPos = along(Math.max(0, s.now - 40) * 0.24, way);
                if (s.now == 0) { s.ownerLook = new V3(0, 0, 1); if (s.squad.isEmpty()) { mixed(s, 6); int i = 0; for (Drone d : s.squad) d.pos = new V3(3.5 + i % 3 * 2.5, 0.2, 3.2 + i++ / 3 * 1.8); } }
                else if (s.ownerVel.flatLen() > 0.01) s.ownerLook = s.ownerVel.flat().unit();
            }
        });
        put(new Scene("shut", "a tunnel that falls in behind the owner: another way must be found") {
            @Override World world(Random r) { return new World(64, 8, 64).fill(0, 0, 0, 63, 7, 63, 1).fill(4, 0, 4, 40, 2, 6, 0).fill(10, 0, 4, 12, 2, 20, 0).fill(10, 0, 18, 32, 2, 20, 0).fill(30, 0, 4, 32, 2, 20, 0); }
            @Override void owner(Sim s) {
                s.ownerPos = along(s.now * 0.22, new double[][] {{22.5, 0, 5.5}, {38.5, 0, 5.5}});
                s.ownerLook = new V3(1, 0, 0);
                if (s.now == 0 && s.squad.isEmpty()) { mixed(s, 3); int i = 0; for (Drone d : s.squad) d.pos = new V3(4.6 + i * 0.1, 0.2, 4.6 + i++ * 0.9); }
            }
            @Override void events(Sim s) { if (s.now == 6) s.world.fill(15, 0, 4, 17, 2, 6, 1); }
        });
        put(new Scene("zigzag", "three beside an owner who changes direction every half second") {
            @Override World world(Random r) { return plain(r, 40); }
            @Override void owner(Sim s) {
                int t = (int) s.now;
                if (t == 0) { s.ownerPos = MID; if (s.squad.isEmpty()) mixed(s, 3); }
                else if (s.trackAt != t) { s.trackAt = t; double a = (t / 10 * 2.4) % 6.28; V3 v = new V3(Math.cos(a), 0, Math.sin(a)).mul(0.28); s.ownerPos = s.ownerPos.add(v); s.ownerLook = v.unit(); }
            }
        });
        put(new Fight("horde", "four against eight zombies, three archers, two creepers and a spider", 4) {
            @Override void events(Sim s) {
                if (s.now == 20) { for (int i = 0; i < 8; i++) ring(s, Mob.Kind.ZOMBIE, 14 + i % 3, i * 0.8); for (int i = 0; i < 3; i++) ring(s, Mob.Kind.SKELETON, 17, 1 + i * 2); ring(s, Mob.Kind.SPIDER, 13, 4); }
                if (s.now == 90) { ring(s, Mob.Kind.CREEPER, 12, 0.5); ring(s, Mob.Kind.CREEPER, 13, 3.5); }
            }
        });
        put(new Fight("caged", "one in a glass cage that no blade reaches, and two that can be fought", 2) {
            @Override World world(Random r) { return new World(96, 24, 96).fill(55, 0, 46, 59, 4, 50, 2).fill(56, 0, 47, 58, 3, 49, 0); }
            @Override void events(Sim s) { if (s.now == 20) s.spawn(Mob.Kind.DUMMY, 57.5, 0, 48.5); if (s.now == 200) { ring(s, Mob.Kind.ZOMBIE, 14, 2); ring(s, Mob.Kind.ZOMBIE, 14, 4); } }
            @Override void squad(Sim s, int n) { s.add(kit(N, SOL, B), 3); s.add(kit(A, GRA, H), 4); }
        });
        put(new Fight("fallen", "two of five are shot down in the middle of a fight", 5) {
            @Override void events(Sim s) { if (s.now == 20) for (int i = 0; i < 10; i++) ring(s, i % 4 == 3 ? Mob.Kind.SKELETON : Mob.Kind.ZOMBIE, 14, i * 0.63); if (s.now == 60) for (int i = 0; i < 2; i++) { s.squad.get(i * 2).down = true; s.squad.get(i * 2).on = Drone.REST; } }
        });
        put(new Fight("one6", "six and a single zombie at a time: who goes, and who stays", 6) {
            @Override boolean done(long now) { return now > 420; }
            @Override void events(Sim s) { if (s.now % 100 == 20 && s.now < 500) ring(s, Mob.Kind.ZOMBIE, 13, s.now * 0.7); }
        });
        put(new Fight("brutes", "six suits with different cores against three brutes and four flyers", 6) {
            @Override int ticks() { return 900; }
            @Override void events(Sim s) { if (s.now == 20) { for (int i = 0; i < 3; i++) ring(s, Mob.Kind.BRUTE, 16, i * 2.1); for (int i = 0; i < 2; i++) { ring(s, Mob.Kind.BLAZE, 16, 1 + i * 3); ring(s, Mob.Kind.PHANTOM, 15, 2 + i * 3); } } }
        });
        put(new Fight("boss", "six against one that flies, shoots and hits hard, with zombies coming now and then", 6) {
            @Override int ticks() { return 1200; }
            @Override boolean done(long now) { return now > 500; }
            @Override void events(Sim s) { if (s.now == 20) s.spawn(Mob.Kind.BOSS, 62, 4, 48); if (s.now % 150 == 100 && s.now < 500) for (int i = 0; i < 2; i++) ring(s, Mob.Kind.ZOMBIE, 14, s.now + i * 3); }
        });
        put(new Fight("archers", "six archers shoot at the owner: what gets through", 4) {
            @Override void events(Sim s) { if (s.now == 20) for (int i = 0; i < 6; i++) ring(s, Mob.Kind.SKELETON, 15, i * 1.05); }
        });
        put(new Fight("hurt", "a squad that starts the fight badly hurt", 3) {
            @Override int ticks() { return 900; }
            @Override void events(Sim s) { if (s.now == 1) { s.squad.get(0).hp *= 0.2; s.squad.get(1).hp *= 0.35; } if (s.now == 20) for (int i = 0; i < 6; i++) ring(s, Mob.Kind.ZOMBIE, 14, i); }
        });
        put(new Fight("calls", "the owner calls another target every 15 ticks", 4) {
            @Override void events(Sim s) {
                if (s.now == 20) for (int i = 0; i < 5; i++) { Mob m = ring(s, Mob.Kind.BRUTE, 15, i * 1.25); m.hp = 60; }
                if (s.now > 40 && s.now < 240 && s.now % 15 == 0 && !s.mobs.isEmpty()) { for (Mob m : s.mobs) m.calledAt = -1000; s.mobs.get((int) (s.now / 15) % s.mobs.size()).calledAt = (int) s.now; }
            }
        });
        put(new Fight("walls", "a fight among trees and walls, with much out of sight", 4) {
            @Override World world(Random r) { World w = plain(r, 260); for (int i = 0; i < 14; i++) { int x = 24 + r.nextInt(48), z = 24 + r.nextInt(48); if (Math.abs(x - 48) < 7 && Math.abs(z - 48) < 7) continue; boolean q = r.nextBoolean(); w.fill(x, 0, z, x + (q ? 7 : 0), 4, z + (q ? 0 : 7), 1); } return w; }
            @Override void events(Sim s) { if (s.now == 20) for (int i = 0; i < 9; i++) ring(s, i % 3 == 2 ? Mob.Kind.SKELETON : Mob.Kind.ZOMBIE, 17, i * 0.7); }
        });
        put(new Fight("room", "a fight in a low hall with pillars", 4) {
            @Override World world(Random r) { World w = new World(96, 6, 96).fill(0, 0, 0, 95, 5, 95, 1).fill(34, 0, 34, 63, 3, 63, 0); for (int x = 38; x < 62; x += 6) for (int z = 38; z < 62; z += 6) if (Math.abs(x - 48) > 2 || Math.abs(z - 48) > 2) w.fill(x, 0, z, x, 3, z, 1); return w; }
            @Override void events(Sim s) { if (s.now == 20) for (int i = 0; i < 8; i++) ring(s, i % 4 == 3 ? Mob.Kind.SKELETON : Mob.Kind.ZOMBIE, 12, i * 0.8); }
        });
        put(new Fight("lag", "the horde again, the owner's place arriving every third tick", 4) {
            @Override int lag() { return 3; }
            @Override V3 at(Sim s) { double a = s.now * 0.01; return MID.add(Math.cos(a) * 8 - 8, 0, Math.sin(a) * 8); }
            @Override void events(Sim s) { if (s.now == 20) for (int i = 0; i < 9; i++) ring(s, i % 3 == 2 ? Mob.Kind.SKELETON : Mob.Kind.ZOMBIE, 14, i * 0.7); }
        });
        put(new Fight("run", "the owner flees at a sprint from six fast ones: cover on the move", 4) {
            @Override V3 at(Sim s) { return MID.add(-30, 0, 0).add(Math.min(72, Math.max(0, s.now - 30) * 0.13), 0, 0); }
            @Override void events(Sim s) { if (s.now == 20) for (int i = 0; i < 6; i++) ring(s, Mob.Kind.SPIDER, 11, i * 1.05); }
        });
    }

    /** A fight round an owner who stands in the middle of a meadow and looks at the nearest enemy. */
    private abstract static class Fight extends Scene {
        private final int n;
        Fight(String name, String what, int n) { super(name, what); this.n = n; }
        @Override World world(Random r) { return plain(r, 24); }
        V3 at(Sim s) { return MID; }
        void squad(Sim s, int n) { mixed(s, n); }
        @Override void owner(Sim s) {
            s.ownerPos = at(s);
            if (s.now == 0 && s.squad.isEmpty()) squad(s, n);
            Mob near = null;
            double d = 1e9;
            for (Mob m : s.mobs) if (m.pos.dist(s.ownerPos) < d) { d = m.pos.dist(s.ownerPos); near = m; }
            if (near != null) look(s, near.pos);
        }
        static Mob ring(Sim s, Mob.Kind k, double r, double a) {
            for (int i = 0; i < 40; i++, a += 0.17) {
                V3 p = s.ownerPos.add(Math.cos(a) * r, k.flies() ? 5 : 0, Math.sin(a) * r);
                if (s.world.room(p.x(), p.y(), p.z(), k.w / 2, k.h)) return s.spawn(k, p.x(), p.y(), p.z());
            }
            return s.spawn(k, s.ownerPos.x() + 2, 0, s.ownerPos.z());
        }
    }
}
