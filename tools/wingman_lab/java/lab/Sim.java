package lab;

import com.miophas.singularity_iteration.common.armory.mind.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** One run: the world, the owner's script, the enemies, the squad and what is measured. Everything random comes from the seed. */
final class Sim {
    /** A shot in the air. {@code by} a mob id, a drone id, or {@link Owner#ID}. */
    static final class Shot { int id, by; boolean ours; V3 pos, vel; double drop, hurt, splash; int age; Kit.Arm arm; }

    final World world;
    final Scene scene;
    final Policy policy;
    final Random random;
    long now;
    V3 ownerPos, ownerVel = V3.ZERO, ownerLook = new V3(0, 0, 1), ownerSeen;
    double ownerHp = 20;
    int ownerHurt;
    boolean ownerAims, ownerFlies;
    /** The tick the owner's script last moved them by a step. */
    long trackAt = -1;
    final List<Mob> mobs = new ArrayList<>();
    final List<Drone> squad = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    private int ids = 1000;

    // measured
    int killed, spawned, blasts, near, ownerIn, doubled, ownerHits, orders, obeyed;
    double ownerLost;
    long clearedAt = -1, thinkNs;
    final List<Long> tickNs = new ArrayList<>();
    final List<Integer> answer = new ArrayList<>();
    final List<Double> form = new ArrayList<>();
    long bytes, sweeps, rays, fitsSum, worst;
    Trace trace;

    Sim(Scene scene, Policy policy, long seed, boolean traced) {
        this.scene = scene;
        this.policy = policy;
        random = new Random(seed);
        world = scene.world(random);
        scene.owner(this);
        ownerSeen = ownerPos;
        if (traced) trace = new Trace(this);
    }

    Drone add(Kit kit, long suit) {
        int i = squad.size();
        Drone d = new Drone(100 + i, i, kit, Trait.of(kit.suit(), kit.core(), suit), ownerPos.add(-1.5 + i % 3 * 1.5, 1.2, -2 - i / 3 * 1.5), world);
        squad.add(d);
        return d;
    }

    Mob spawn(Mob.Kind k, double x, double y, double z) { Mob m = new Mob(ids++, k, new V3(x, y, z), now); m.now = now; mobs.add(m); spawned++; return m; }

    V3 where(int id) {
        if (id == Owner.ID) return ownerPos;
        for (Drone d : squad) if (d.id == id && !d.down) return d.pos;
        return null;
    }

    Mob mob(int id) { for (Mob m : mobs) if (m.id == id) return m; return null; }

    void run() {
        for (long t = 0; t < scene.ticks() && !over; t++) step(t);
        for (Drone d : squad) if (d.on != Drone.REST && !d.hitIt) d.chaseIdle += d.chased;
    }

    private boolean over;

    /** One tick of everything. */
    void step(long t) {
        if (over) return;
        now = t;
        {
            V3 was = ownerPos;
            scene.owner(this);
            ownerVel = now == 0 || ownerPos.dist(was) > 12 ? V3.ZERO : ownerPos.sub(was);
            // the server gets a player's place in uneven steps
            if (scene.lag() <= 1 || now % scene.lag() == 0) ownerSeen = ownerPos;
            scene.events(this);
            for (Mob m : mobs) m.tick(this);
            shotsFly();
            long s0 = world.sweeps, r0 = world.rays, f0 = world.fits, b0 = allocated(), t0 = System.nanoTime();
            policy.tick(this);
            long dt = System.nanoTime() - t0;
            bytes += allocated() - b0;
            tickNs.add(dt);
            sweeps += world.sweeps - s0;
            rays += world.rays - r0;
            fitsSum += world.fits - f0;
            worst = Math.max(worst, world.sweeps - s0 + world.rays - r0);
            for (Drone d : squad) move(d);
            measure();
            for (Iterator<Mob> it = mobs.iterator(); it.hasNext(); ) {
                Mob m = it.next();
                if (m.hp > 0) continue;
                if (m.firstTaken < 0) answer.add((int) (now - m.born));
                it.remove();
                killed++;
                policy.downed(this, m);
                for (Drone d : squad) if (d.on == m.id) { d.hitIt = true; d.on = Drone.REST; }
            }
            if (clearedAt < 0 && spawned > 0 && mobs.isEmpty() && scene.done(now)) clearedAt = now;
            if (trace != null) trace.tick();
            if (ownerHp <= 0) over = true;
        }
    }

    private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
    private static long allocated() { return THREADS.getCurrentThreadAllocatedBytes(); }

    // ---- bodies

    private void move(Drone d) {
        if (d.down) return;
        if (d.cool > 0) d.cool--;
        if (d.boost > 0) d.boost--;
        if (d.chargeRest > 0) d.chargeRest--; else d.charges = Math.min(4, d.charges + 1 / 60.0);
        double v = d.vel.len();
        V3 from = d.pos;
        if (v > 1e-6) {
            V3 dir = d.vel.mul(1 / v);
            double free = world.free(d.pos, dir, v, World.HALF, World.HIGH);
            if (free < v - 1e-3) {
                if (v > 0.12) d.bumps++;
                // slides on along the wall, as a body in the game does
                V3 p = d.pos.mad(dir, Math.max(0, free - 1e-3)), left = d.vel.mul((v - free) / v);
                for (V3 axis : new V3[] {new V3(left.x(), 0, 0), new V3(0, left.y(), 0), new V3(0, 0, left.z())}) {
                    double l = axis.len();
                    if (l > 1e-6) p = p.mad(axis.unit(), Math.max(0, world.free(p, axis.unit(), l, World.HALF, World.HIGH) - 1e-3));
                }
                V3 got = p.sub(d.pos);
                d.vel = new V3(Math.abs(got.x() - d.vel.x()) > 1e-2 ? 0 : d.vel.x(), Math.abs(got.y() - d.vel.y()) > 1e-2 ? 0 : d.vel.y(), Math.abs(got.z() - d.vel.z()) > 1e-2 ? 0 : d.vel.z());
                d.pos = p;
            } else d.pos = d.pos.add(d.vel);
        }
        double went = d.pos.dist(from);
        d.flown += went;
        if (d.on != Drone.REST && !d.hitIt) d.chased += went;
        // the same fare as in the game: above cruise, speed squared
        double cost = 8 + (v > 0.9 ? 30 * (v * v - 0.81) : 0);
        d.energy -= cost;
        d.spent += cost;
        if (d.goal != null && d.goal.dist(d.pos) > 2 && went < 0.04) { if (++d.still > 10) d.stuck++; } else d.still = 0;
        if (v > 0.05) d.look = d.vel.unit();
    }

    private void measure() {
        for (int i = 0; i < squad.size(); i++) {
            Drone a = squad.get(i);
            if (a.down) continue;
            for (int k = 0; k < i; k++) {
                Drone b = squad.get(k);
                if (b.down) continue;
                V3 o = a.pos.sub(b.pos);
                if (o.flatLen() < 0.6 && Math.abs(o.y()) < 1.6) near++;
            }
            V3 o = a.pos.sub(ownerPos);
            if (o.flatLen() < 0.55 && Math.abs(o.y()) < 1.7) ownerIn++;
            if (a.on == Drone.REST && a.goal != null && !a.withdrawn && a.retreat == 0 && now > 40) form.add(a.pos.dist(a.goal.add(ownerVel)));
        }
        for (Mob m : mobs) {
            int blades = 0, all = 0;
            for (Drone d : squad) if (!d.down && d.on == m.id) { all++; if (d.kit.arm().close()) blades++; }
            if (m.firstHit >= 0 && m.firstTaken < 0) { m.firstTaken = now; answer.add((int) (m.firstHit - m.born)); }
            // more on it than its health is worth while others are free
            if (blades > (m.kind.w >= 1.35 ? 3 : 2) || m.hp <= 20 && all > 2 && mobs.size() > 1) doubled += all - 2;
        }
    }

    // ---- fighting

    /** A blow of {@code d} at {@code m}; false when it is not in reach (or the weapon is not ready). */
    boolean strike(Drone d, Mob m) {
        if (d.cool > 0 || !reach(d, m)) return false;
        d.cool = (int) (d.kit.arm().close() ? d.kit.pace() : 14);
        d.strikes++;
        double should = d.kit.arm().close() ? d.kit.hurt() : 3;
        wound(m, should, d, d.kit.arm().close() ? d.kit.arm() : Kit.Arm.BLADE);
        m.vel = m.vel.add(m.pos.sub(d.pos).flat().unit().mul(m.kind.w > 1.4 ? 0.08 : 0.35)).add(0, m.kind.w > 1.4 ? 0 : 0.18, 0);
        return true;
    }

    boolean reach(Drone d, Mob m) {
        V3 o = m.pos.sub(d.pos);
        return o.flatLen() - m.kind.w / 2 < 2.1 && o.y() < 2.6 && o.y() + m.kind.h > -0.9;
    }

    void wound(Mob m, double hurt, Drone by, Kit.Arm arm) {
        m.hp -= hurt;
        by.hits++;
        if (by.on == m.id) by.hitIt = true;
        if (m.firstHit < 0) m.firstHit = now;
        policy.did(this, by, m, hurt, hurt);
        if (random.nextInt(100) < 40) { m.prey = by.id; m.preyFor = 100; }
    }

    /** A shot of {@code d} along {@code dir}. */
    void fire(Drone d, V3 dir) {
        if (d.cool > 0) return;
        d.cool = (int) d.kit.pace();
        d.shots++;
        Shot s = new Shot();
        s.id = ids++; s.by = d.id; s.ours = true; s.arm = d.kit.arm();
        double k = 0.012;
        s.pos = d.eyes();
        s.vel = dir.unit().add(random.nextGaussian() * k, random.nextGaussian() * k, random.nextGaussian() * k).unit().mul(d.kit.shotSpeed());
        s.hurt = d.kit.hurt(); s.splash = d.kit.splash();
        shots.add(s);
    }

    void shoot(Mob m, V3 at) {
        Shot s = new Shot();
        s.id = ids++; s.by = m.id; s.hurt = m.kind.hurt;
        s.pos = m.pos.add(0, m.kind.h * 0.85, 0);
        s.drop = m.kind == Mob.Kind.SKELETON ? 0.05 : 0;
        V3 to = at.add(0, 1.0, 0).sub(s.pos);
        double t = to.len() / m.kind.shot;
        double k = 0.02;
        s.vel = to.mul(1 / t).add(0, 0.5 * s.drop * t, 0).add(random.nextGaussian() * k, random.nextGaussian() * k, random.nextGaussian() * k);
        s.splash = m.kind == Mob.Kind.BOSS ? 2 : 0;
        shots.add(s);
    }

    private void shotsFly() {
        for (Iterator<Shot> it = shots.iterator(); it.hasNext(); ) {
            Shot s = it.next();
            double v = s.vel.len();
            V3 to = s.pos.add(s.vel);
            boolean gone = ++s.age > 80;
            double wall = world.free(s.pos, s.vel.unit(), v, 0.05, 0.1);
            V3 end = s.pos.mad(s.vel.unit(), wall);
            if (wall < v - 1e-3) gone = true;
            if (s.ours) {
                Drone by = null;
                for (Drone d : squad) if (d.id == s.by) by = d;
                if (s.age > 1) for (Drone d : squad) if (d != by && !d.down && V3.toSegment(d.middle(), s.pos, end) < 0.6) { gone = true; by.friendly++; }
                if (V3.toSegment(ownerPos.add(0, 0.9, 0), s.pos, end) < 0.6 && s.age > 1) { gone = true; by.friendly++; }
                if (!gone || wall < v - 1e-3) for (Mob m : mobs) {
                    V3 foot = m.pos.add(0, Math.max(0.3, Math.min(m.kind.h - 0.2, end.y() - m.pos.y())), 0);
                    if (V3.toSegment(foot, s.pos, end) > m.kind.w / 2 + 0.3) continue;
                    gone = true;
                    by.shotHits++;
                    if (s.splash <= 0) wound(m, s.hurt, by, s.arm);
                    end = m.middle();
                    break;
                }
                if (gone && s.splash > 0) {
                    for (Mob m : mobs) { double d = m.middle().dist(end); if (d < s.splash) wound(m, s.hurt * (1 - d / s.splash * 0.6), by, s.arm); }
                    if (ownerPos.dist(end) < s.splash) by.friendly++;
                }
            } else {
                if (V3.toSegment(ownerPos.add(0, 0.9, 0), s.pos, end) < 0.65) { hurtOwner(s.hurt, mob(s.by)); gone = true; }
                else for (Drone d : squad) if (!d.down && V3.toSegment(d.middle(), s.pos, end) < 0.65) { hurt(d.id, s.hurt, mob(s.by)); gone = true; break; }
            }
            s.vel = s.vel.add(0, -s.drop, 0);
            s.pos = to;
            if (gone) it.remove();
        }
    }

    void hurt(int id, double much, Mob by) {
        if (id == Owner.ID) { hurtOwner(much, by); return; }
        for (Drone d : squad) if (d.id == id && !d.down) {
            d.hp -= much * d.kit.armour();
            d.taken++;
            policy.hurt(this, d, by, much);
            if (d.hp <= 0) { d.down = true; d.act = "down"; d.on = Drone.REST; }
        }
    }

    void hurtOwner(double much, Mob by) {
        if (now - ownerHurt < 10 && now > 10) return;
        ownerHurt = (int) now;
        double real = much * 0.45;
        ownerHp -= real;
        ownerLost += real;
        ownerHits++;
        if (by != null) by.struckOwner = (int) now;
        if (scene.immortal()) ownerHp = Math.max(ownerHp, 1);
    }

    void blast(V3 at, double wide, double hurt) {
        double d = ownerPos.dist(at);
        if (d < wide * 2) hurtOwner(hurt * Math.max(0, 1 - d / (wide * 2)), null);
        for (Drone o : squad) { double q = o.pos.dist(at); if (!o.down && q < wide * 2) hurt(o.id, hurt * Math.max(0, 1 - q / (wide * 2)), null); }
    }
}
