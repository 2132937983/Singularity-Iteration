package lab;

import com.miophas.singularity_iteration.common.armory.mind.*;
import java.util.HashMap;
import java.util.Map;

/**
 * The rules up to 0.1.11.444, for comparison: each Wingman scores the enemies for itself ({@code WingmanTactics.threat}), flies with one
 * acceleration limit in all directions ({@code WingmanHelm}), looks ahead a fixed way and picks among 64 headings ({@code avoid}), has
 * four places in the formation, two strikers to a mob and a ring for the rest, 36 firing stations. Left out: the roles, the relay, the
 * slam and the dash (they need the game's combat), so what is compared is choice, movement and positions, not the blows.
 */
final class Old implements Policy {
    static final double CRUISE = 0.9, COMBAT = 1.15, ACCEL = 0.14;

    private static final class Mem {
        V3 station; int stationTicks, blocked, side = 1; long answerAt = -1000; int hitBy = -1; int banned = -1; long banUntil; double best = 1e9; long bestAt; V3 push = V3.ZERO;
    }

    private final Map<Integer, Long> seen = new HashMap<>();
    private final Map<Integer, V3> last = new HashMap<>();
    private V3 ownerVel = V3.ZERO, ownerLast;
    private double yaw = Double.NaN;

    @Override public String name() { return "old"; }
    private static Mem mem(Drone d) { if (d.own == null) { Mem m = new Mem(); m.side = d.id % 2 == 0 ? 1 : -1; d.own = m; } return (Mem) d.own; }

    @Override public void hurt(Sim s, Drone d, Mob by, double much) { if (by != null) { mem(d).hitBy = by.id; mem(d).answerAt = s.now; } }

    @Override public void tick(Sim s) {
        V3 o = s.ownerSeen;
        ownerVel = ownerLast == null ? V3.ZERO : ownerVel.add(o.sub(ownerLast).sub(ownerVel).mul(0.5));
        ownerLast = o;
        double view = Math.atan2(s.ownerLook.z(), s.ownerLook.x());
        yaw = Double.isNaN(yaw) ? view : yaw + Math.max(-0.14, Math.min(0.14, V3.turn(yaw, view)));
        for (Drone d : s.squad) if (!d.down) one(s, d, o);
    }

    private void one(Sim s, Drone d, V3 owner) {
        Mem m = mem(d);
        if ((s.now + d.id) % 5 == 0) for (Mob e : s.mobs)
            if (e.pos.dist(d.pos) < 32 && s.world.sees(d.eyes(), e.middle())) { seen.put(e.id, s.now); last.put(e.id, e.pos); }
        double k = d.hp / d.kit.body();
        d.withdrawn = d.withdrawn ? k < 0.6 : k < 0.25;
        if (d.withdrawn) { d.on(Drone.REST, s.now); d.hp += 0.04; d.act = "withdraw"; follow(s, d, owner); return; }
        // everybody in reach shoots the same arrow down, the first in the list gets it
        if (d.charges >= 1 && d.chargeRest == 0) for (Sim.Shot t : s.shots) {
            if (t.ours || t.age < 1) continue;
            V3 to = owner.add(0, 1, 0).sub(t.pos);
            double w = to.dot(t.vel) / Math.max(1e-6, t.vel.len2());
            if (w < 0 || w > 14 || t.pos.mad(t.vel, w).dist(owner.add(0, 1, 0)) > 1.5) continue;
            if (t.pos.dist(d.pos) < 4) { t.age = 999; d.charges--; d.chargeRest = 8; d.stopped++; break; }
            if (d.on == Drone.REST) { d.act = "intercept"; steer(s, d, t.pos, COMBAT * 1.3); return; }
        }
        Mob cur = s.mob(d.on);
        if (cur != null && !valid(s, d, cur, owner)) cur = null;
        if ((s.now + d.id) % 5 == 0 || cur == null) {
            Mob best = null;
            double top = -1e9;
            for (Mob e : s.mobs) {
                if (!valid(s, d, e, owner)) continue;
                double v = threat(s, d, m, e, cur, owner);
                if (v > top) { top = v; best = e; }
            }
            cur = best;
        }
        d.on(cur == null ? Drone.REST : cur.id, s.now);
        if (cur == null) { d.act = "follow"; follow(s, d, owner); return; }
        V3 at = known(s, cur) ? cur.pos : last.getOrDefault(cur.id, cur.pos);
        if (d.kit.arm().close()) melee(s, d, m, cur, at); else ranged(s, d, m, cur, at, owner);
        // the stall monitor: 60 ticks without getting nearer, then another target for 200
        double far = d.pos.dist(at);
        if (far < m.best - 0.5 || far < 3.5) { m.best = far; m.bestAt = s.now; }
        else if (s.now - m.bestAt > (d.kit.arm().close() ? 100 : 100000)) { m.banned = cur.id; m.banUntil = s.now + 200; m.best = 1e9; d.on(Drone.REST, s.now); }
    }

    private boolean known(Sim s, Mob e) { return e.prey == Owner.ID || e.prey >= 100 && e.prey < 200 || s.now - seen.getOrDefault(e.id, -9999L) < 8; }

    private boolean valid(Sim s, Drone d, Mob e, V3 owner) {
        Mem m = mem(d);
        return e.hp > 0 && e.pos.dist(owner) < 24 && (known(s, e) || s.now - seen.getOrDefault(e.id, -9999L) < 160) && !(m.banned == e.id && s.now < m.banUntil)
            && !(d.kit.splash() > 0 && e.pos.dist(owner) < 5.5);
    }

    private double threat(Sim s, Drone d, Mem m, Mob e, Mob cur, V3 owner) {
        double toOwner = e.pos.dist(owner), v = 20;
        boolean called = s.now - e.calledAt < 60, attacker = s.now - e.struckOwner < 100, hunter = e.prey == Owner.ID;
        if (called) v += 240;
        if (attacker) v += 70;
        if (hunter) v += 35;
        if ((attacker || hunter) && s.ownerHp < 8) v += 40;
        if (hunter && e.kind.shot > 0) v += 18;
        if (e.kind == Mob.Kind.CREEPER) v += 25 + Math.max(0, 8 - toOwner) * 9 + (e.fuse > 0 ? 90 : 0);
        V3 dir = owner.sub(e.pos).flat();
        if (dir.len2() > 1e-4 && e.vel.flat().len2() > 1e-4) { double c = e.vel.flat().unit().dot(dir.unit()); if (c > 0.3) v += 12 * c; }
        v -= 1.8 * toOwner + 0.7 * e.pos.dist(d.pos);
        v += 14 * (1 - e.hp / e.kind.hp);
        if (e == cur) v += 22;
        if (e.prey == d.id) v += m.hitBy == e.id && s.now - m.answerAt < 60 && (cur == null || cur == e || cur.prey != d.id) ? 55 : 15;
        if (e.fuse == 0) {
            int on = 0;
            for (Drone o : s.squad) if (o != d && !o.down && o.on == e.id && (!d.kit.arm().close() || o.kit.arm().close())) on++;
            if (on > 0 && !(called && !d.kit.arm().close())) v -= d.kit.arm().close() && on >= (e.kind.w >= 1.35 ? 3 : 2) ? called ? 260 : 60 : called ? 0 : 28;
        }
        if (!known(s, e)) v -= 6;
        return v;
    }

    private void melee(Sim s, Drone d, Mem m, Mob e, V3 at) {
        V3 aim = at.add(0, e.kind.h * 0.5, 0);
        d.goal = null;
        if (e.fuse > 0 && d.boost == 0 && e.pos.dist(d.pos) < 4.5 && e.pos.dist(s.ownerPos) >= 4) { boost(d, d.pos.sub(e.pos), m.side); d.retreat = 12; d.act = "flee fuse"; return; }
        V3 side = e.pos.sub(d.pos).flat().unitOr(new V3(1, 0, 0));
        side = new V3(-side.z() * m.side, 0, side.x() * m.side);
        if (d.retreat > 0) { d.retreat--; d.act = "peel off"; steer(s, d, aim.mad(side, 3.2).add(0, 1.6, 0), COMBAT); return; }
        int before = 0;
        for (Drone o : s.squad) if (o != d && !o.down && o.on == e.id && o.kit.arm().close() && (o.pos.dist(e.pos) < d.pos.dist(e.pos) || o.pos.dist(e.pos) == d.pos.dist(e.pos) && o.id < d.id)) before++;
        if (before >= (e.kind.w >= 1.35 ? 3 : 2)) {
            double a = d.place * Math.PI / 4 + s.now * 0.006, r = (e.kind.w + 0.6) / 2 + 3;
            d.act = "wait";
            steer(s, d, at.add(Math.cos(a) * r, e.kind.h * 0.5 + 1, Math.sin(a) * r), CRUISE);
            return;
        }
        double far = d.pos.dist(e.pos), flank = Math.max(0, Math.min(1, (far - 2.5) / 3.5));
        V3 p = aim.mad(e.vel, 4).mad(e.look.flat(), -1.5 * flank).mad(side, 1.5 * flank);
        V3 off = d.pos.sub(p).flat();
        double gap = (e.kind.w + 0.6) / 2 + 0.5, l = off.len();
        p = l <= gap ? new V3(d.pos.x(), p.y(), d.pos.z()) : p.mad(off, gap / l);
        d.act = "close in";
        d.goal = l > gap + 1 ? p : null;
        steer(s, d, p, COMBAT);
        if (s.strike(d, e) && ++d.combo % 3 == 0) { boost(d, d.pos.sub(e.pos).mad(side, 0.8), m.side); d.retreat = 12; }
    }

    private void ranged(Sim s, Drone d, Mem m, Mob e, V3 at, V3 owner) {
        Kit k = d.kit;
        if (d.boost == 0) { Mob near = null; double b = Math.max(3.5, k.near() * 0.55); for (Mob o : s.mobs) if (o.pos.dist(d.pos) < b) { b = o.pos.dist(d.pos); near = o; } if (near != null) { boost(d, d.pos.sub(near.pos), m.side); m.station = null; } }
        V3 c = at.add(0, e.kind.h * 0.6, 0);
        if (m.station == null || --m.stationTicks <= 0 || m.blocked > 10) {
            V3 keep = m.blocked > 10 ? null : m.station;
            m.station = station(s, d, e, c, owner, keep);
            m.stationTicks = 8;
            m.blocked = 0;
        }
        V3 side = e.pos.sub(d.pos).flat().unitOr(new V3(1, 0, 0));
        side = new V3(-side.z() * m.side, 0, side.x() * m.side);
        d.act = "station";
        d.goal = null;
        steer(s, d, m.station.mad(side, 0.9 * Math.sin(s.now * 0.09)), CRUISE * 1.15);
        V3 aim = lead(d.eyes(), e, at, k.shotSpeed());
        boolean clear = s.world.sees(d.eyes(), aim) && V3.toSegment(owner.add(0, 0.9, 0), d.eyes(), aim) > 1.3;
        if (clear) for (Drone o : s.squad) if (o != d && !o.down && V3.toSegment(o.middle(), d.eyes(), aim) < 0.8) clear = false;
        if (!clear) { m.blocked++; d.blockedShots++; return; }
        m.blocked = 0;
        if (k.splash() > 0 && e.pos.dist(owner) < 5.5) return;
        s.fire(d, aim.sub(d.eyes()));
    }

    static V3 lead(V3 from, Mob e, V3 at, double speed) {
        V3 p = at.add(0, e.kind.h * 0.55, 0);
        double t = 0;
        for (int i = 0; i < 3; i++) t = p.mad(e.vel, t).dist(from) / speed;
        return p.add(e.vel.x() * t, Math.max(-0.5, e.vel.y()) * t, e.vel.z() * t);
    }

    private V3 station(Sim s, Drone d, Mob e, V3 c, V3 owner, V3 keep) {
        double[] radii = {d.kit.near() + 1, (d.kit.near() + d.kit.far()) / 2, d.kit.far() - 1}, up = {0.8, 2.2, 4.5};
        V3 flank = c.sub(owner).flat().unit(), best = null;
        double top = -1e9;
        for (int i = 0; i < 12; i++) for (int r = 0; r < 3; r++) {
            double a = i * Math.PI / 6 + d.id % 7 * 0.13;
            V3 dir = new V3(Math.cos(a), 0, Math.sin(a)), p = c.mad(dir, radii[r]).add(0, up[(i + r) % 3], 0);
            double v = stationWorth(s, d, e, c, p, dir, flank, owner);
            if (v > top) { top = v; best = p; }
        }
        if (keep != null && best != null) {
            double v = stationWorth(s, d, e, c, keep, keep.sub(c).flat().unit(), flank, owner);
            if (v > top - 8) return keep;
        }
        return best == null ? c.add(0, 4, 0) : best;
    }

    private double stationWorth(Sim s, Drone d, Mob e, V3 c, V3 p, V3 dir, V3 flank, V3 owner) {
        if (!s.world.fits(p)) return -1e6;
        double v = 22 * dir.dot(flank) - 8 * e.look.flat().dot(dir) + Math.min(p.y() - c.y(), 6) * 2.2;
        if (V3.toSegment(owner.add(0, 0.9, 0), p, c) < 1.6) v -= 70;
        if (V3.toSegment(p, owner.add(0, 1.6, 0), c) < 1.8) v -= 35;
        v -= 0.55 * p.dist(d.pos);
        for (Drone o : s.squad) if (o != d && !o.down && o.pos.dist(p) < 3.3) v -= 22;
        for (Mob o : s.mobs) if (o != e && o.pos.dist(p) < 4.5) v -= 14;
        return s.world.sees(p.add(0, 0.2, 0), c) ? v : v - 120;
    }

    private void follow(Sim s, Drone d, V3 owner) {
        double speed = ownerVel.flatLen();
        V3 view = new V3(Math.cos(yaw), 0, Math.sin(yaw));
        double w = Math.max(0, Math.min(1, (speed - 0.4) / 0.5));
        V3 fwd = view.lerp(ownerVel.flat().unitOr(view), w).unitOr(view);
        V3 post = Shape.place(owner, fwd, speed, d.place % 4, s.ownerHp < 8 ? 0.6 : 1);
        d.goal = post;
        V3 aim = d.nav.aim(d.pos, post, s.now);
        double cap = Math.max(CRUISE, Math.min(6, ownerVel.len() * 1.25 + 0.5)), accel = Math.min(0.9, ACCEL + ownerVel.len() * 0.15);
        if (aim != post) { steerTo(s, d, aim, cap, d.nav.left); return; }
        V3 to = post.sub(d.pos), fix = to.mul(0.3);
        double stop = Math.min(cap, Math.sqrt(0.6 * to.len()));
        V3 want = avoid(s, d, (s.ownerFlies ? ownerVel : ownerVel.flat()).add(fix.atMost(stop)).atMost(cap).add(apart(s, d)));
        d.vel = accelerate(d.vel, want, Math.min(0.9, Math.max(accel, 0.2 * d.vel.len())));
    }

    private V3 apart(Sim s, Drone d) {
        Mem m = mem(d);
        if (s.now % 2 != 0) return m.push;
        V3 push = V3.ZERO;
        Mob t = s.mob(d.on);
        double gain = t != null && t.pos.dist(d.pos) < 5 ? 0.16 : 0.08;
        for (Drone o : s.squad) if (o != d && !o.down) { V3 a = d.pos.sub(o.pos); double l = a.len(); if (l < 2.2) push = push.mad(a.unitOr(new V3(d.id % 2 == 0 ? 1 : -1, 0, 0)), (2.2 - l) * gain); }
        V3 near = new V3(s.ownerSeen.x(), Math.max(s.ownerSeen.y(), Math.min(s.ownerSeen.y() + 1.9, d.pos.y() + 0.9)), s.ownerSeen.z()), a = d.middle().sub(near);
        double clear = t != null ? 1.8 : 1.2;
        if (a.len() < clear) push = push.mad(a.unitOr(V3.UP), (clear - a.len()) * 0.22);
        return m.push = push;
    }

    private void steer(Sim s, Drone d, V3 goal, double speed) {
        V3 aim = d.nav.aim(d.pos, goal, s.now);
        steerTo(s, d, aim, speed, aim == goal ? -1 : d.nav.left);
    }

    private void steerTo(Sim s, Drone d, V3 goal, double speed, double left) {
        V3 to = goal.sub(d.pos);
        double dist = to.len(), brake = Math.max(left, dist), top = Math.min(speed, brake * 0.3);
        if (d.on != Drone.REST) top = Math.min(top, Math.sqrt(2 * ACCEL * 0.8 * brake));
        V3 want = dist < 1e-3 ? V3.ZERO : to.mul(top / dist);
        d.vel = accelerate(d.vel, avoid(s, d, want.add(apart(s, d))), ACCEL);
    }

    private static V3 accelerate(V3 v, V3 want, double a) { return v.add(want.sub(v).atMost(a)); }

    static void boost(Drone d, V3 dir, int side) {
        if (d.boost > 0) return;
        V3 flat = dir.flat().unitOr(new V3(side, 0, 0));
        d.vel = d.vel.mul(0.3).add(flat.mul(1.1)).add(0, 0.38, 0);
        d.boost = 26;
        d.dodges++;
    }

    private V3 avoid(Sim s, Drone d, V3 want) {
        double speed = want.len();
        if (speed < 0.01) return want;
        V3 dir = want.mul(1 / speed);
        double look = Math.min(Math.max(4, speed * 4), 1.5 + speed * 6);
        if (s.world.sweep(d.pos, dir, look) >= look) return want;
        boolean roof = s.world.above(d.pos, 6) < 6;
        double upCost = roof ? 0.3 : 0, top = 0.05;
        V3 flat = dir.flat().unitOr(new V3(1, 0, 0)), best = null;
        double reach = 0;
        for (int h = 0; h < 16; h++) for (double p : new double[] {-35, 0, 35, 60}) {
            double pitch = Math.toRadians(p);
            V3 q = flat.yaw(Math.toRadians(h * 22.5)).mul(Math.cos(pitch)).add(0, Math.sin(pitch), 0);
            double interest = (1 + q.dot(dir)) / 2, cost = q.y() > 0.2 ? upCost * q.y() : 0;
            if (interest - cost <= top) continue;
            double r = s.world.sweep(d.pos, q, look) / look;
            if (interest * r - cost > top) { top = interest * r - cost; best = q; reach = r; }
        }
        return best == null ? want.mul(0.3) : best.mul(speed * Math.max(0.35, reach));
    }
}
