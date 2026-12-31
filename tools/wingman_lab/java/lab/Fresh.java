package lab;

import com.miophas.singularity_iteration.common.armory.mind.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The mind of the game, wired to the lab as {@code WingmanSquad} wires it to the game: it decides nothing by itself. */
final class Fresh implements Policy {
    /** What all squads of one server may spend in a tick on their looks aside, and on their lookout; the laboratory gives each run its own. */
    static final int POOL = 450, LOOKS = 150;
    final Budget budget, looks;
    static final double LEASH = 24, STOP = 4;

    /** The laboratory tries other weights with this. */
    final SquadMind mind;

    /** False: the squad as 0.1.11.449 had it, which sees in its owner a place with a health bar and has work only about enemies. */
    private final boolean aegis;
    private final Wing wing = new Wing();

    Fresh() { this(true); }
    Fresh(boolean aegis) { this(new Budget(POOL), new Budget(LOOKS), Tactics.Weights.TUNED, aegis); }
    Fresh(Budget budget, Budget looks, Tactics.Weights weights) { this(budget, looks, weights, true); }
    Fresh(Budget budget, Budget looks, Tactics.Weights weights, boolean aegis) { this.aegis = aegis; this.budget = budget; this.looks = looks; mind = new SquadMind(new Tactics(weights)); }

    final Watch watch = new Watch();
    private V3 ownerVel = V3.ZERO, ownerLast, forward;
    private Map<Integer, Integer> dealt = Map.of();
    private final Map<Integer, Evade.Hit> atOwner = new HashMap<>();
    private boolean tunnel;
    private final List<Ally> following = new ArrayList<>();
    private final List<V3> places = new ArrayList<>();
    private final List<Evade.Shot> flying = new ArrayList<>();

    static final class Mem { final Flier flier; Mem(Budget b) { flier = new Flier(b); } final Chase chase = new Chase(); long dodgeAt = -100; Approach.Way way; }

    @Override public String name() { return aegis ? "new" : "base"; }
    @Override public boolean aegis() { return aegis; }
    private Mem mem(Drone d) { if (d.own == null) d.own = new Mem(budget); return (Mem) d.own; }

    static FlightLaw.Limits limits(Kit k) { return new FlightLaw.Limits(k.top(), k.thrust(), k.brake(), k.side()); }

    @Override public void hurt(Sim s, Drone d, Mob by, double much) {
        if (by == null) return;
        Contact c = mind.picture.get(by.id);
        if (c != null && c.known(s.now) == Contact.Known.SEEN) mind.picture.struck(by.id, s.now);
        else mind.picture.feltFrom(d.pos, by.pos.sub(d.pos), s.now);
        mind.tactics.stir();
    }
    @Override public void downed(Sim s, Mob m) { mind.down(m.id); }
    @Override public void did(Sim s, Drone d, Mob m, double did, double should) { mind.picture.felt(m.id, d.kit.arm(), did, should, s.now); if (d.on == m.id) mem(d).chase.landed(s.now); }

    @Override public void tick(Sim s) {
        V3 o = s.ownerSeen;
        ownerVel = ownerLast == null || o.dist(ownerLast) > 12 ? V3.ZERO : ownerVel.add(o.sub(ownerLast).sub(ownerVel).mul(0.5));
        ownerLast = o;
        List<Ally> here = new ArrayList<>(s.squad.size());
        for (Drone d : s.squad) {
            if (d.down) continue;
            double k = d.hp / d.kit.body();
            d.withdrawn = d.withdrawn ? k < 0.6 : k < 0.25;
            if (d.withdrawn) d.hp += 0.04;
            Ally a = mind.ally(d.id);
            a.place = d.place; a.kit = d.kit; a.trait = d.trait; a.pos = d.pos; a.vel = d.vel; a.health = Math.max(0, k); a.free = !d.withdrawn; a.dry = d.dry;
            if (aegis) {
                a.stage = d.frame.stage(k); a.linked = d.frame.linked(); a.tows = d.tows;
                a.endurance = d.energy / 160;                                      // seconds at the speed of a walk with its owner
                if (d.tows != Contact.NOBODY) a.free = false;
            }
            here.add(a);
        }
        mind.muster(here);
        if (aegis) {
            List<Errand.Stray> strays = new ArrayList<>();
            for (Drone d : s.squad) if (d.falls || d.hangs)
                strays.add(new Errand.Stray(d.id, d.pos, d.vel, d.falls ? Errand.Stray.State.FALLS : Errand.Stray.State.HANGS, d.pos.y() - s.world.below(d.pos, 64), d.by));
            boolean open = !tunnel && s.world.above(o, 12) >= 9;
            for (int i = 0; i < 4 && open; i++) open = s.world.fits(Errand.round(o, 0, i * 56, 13));
            mind.strays(strays, open);
        }
        if (watch.due(s.now)) {
            List<Watch.Eye> eyes = new ArrayList<>();
            eyes.add(new Watch.Eye(-1, o.add(0, 1.6, 0), 32));
            // 0.1.11.450: what one without a link sees stays with it
            for (Drone d : s.squad) if (!d.down && (!aegis || d.frame.linked())) eyes.add(new Watch.Eye(d.place, d.eyes(), (d.kit.eyes() ? 40 : 32) * (aegis ? d.frame.sight() : 1)));
            watch.round(mind.picture, eyes, s.mobs, s.world::sees, looks, s.now);
            double side = Math.min(2, s.world.sweep(o.add(0, 0.1, 0), new V3(1, 0, 0), 2)) + Math.min(2, s.world.sweep(o.add(0, 0.1, 0), new V3(-1, 0, 0), 2)),
                other = Math.min(2, s.world.sweep(o.add(0, 0.1, 0), new V3(0, 0, 1), 2)) + Math.min(2, s.world.sweep(o.add(0, 0.1, 0), new V3(0, 0, -1), 2));
            // 0.1.11.450: a shaft is a tunnel too, one that stands on its end
            tunnel = Math.min(side, other) < 2.6 && (s.world.above(o, 3) < 2.4 || aegis && Math.max(side, other) < 2.6);
        }
        Owner owner = new Owner(o, ownerVel, o, s.ownerLook, s.ownerHp / 20, false, s.ownerAims, aegis ? s.wearer : Wearer.PLAIN);
        mind.tick(owner, LEASH, s.now);
        shots(s, o);
        form(s, o);
        for (Drone d : s.squad) if (!d.down) one(s, d, mind.ally(d.id), mem(d), owner);
    }

    /** What flies at the owner, and who stops which. */
    private void shots(Sim s, V3 o) {
        flying.clear();
        atOwner.clear();
        for (Sim.Shot t : s.shots) if (!t.ours) flying.add(new Evade.Shot(t.id, t.pos, t.vel, t.drop));
        if (flying.isEmpty()) { dealt = Map.of(); return; }
        for (Evade.Shot t : flying) { Evade.Hit h = Evade.meets(t, o.add(0, 1, 0), ownerVel, 1.3, 16); if (h != null) atOwner.put(t.id(), h); }
        if (atOwner.isEmpty()) { dealt = Map.of(); return; }
        List<Screen.Post> posts = new ArrayList<>();
        for (Drone d : s.squad) if (!d.down && d.charges >= 1) posts.add(new Screen.Post(d.id, d.middle(), STOP, d.kit.top(), (int) d.charges));
        dealt = Screen.deal(new ArrayList<>(atOwner.values()), posts);
    }

    private void form(Sim s, V3 o) {
        following.clear();
        places.clear();
        V3 view = s.ownerLook.flat().unitOr(new V3(0, 0, 1));
        if (forward == null) forward = view;
        for (Ally a : mind.squad()) if (a.job().kind() == Job.Kind.ESCORT) following.add(a);
        if (aegis) {
            wing.step(new Wing.Moves(o, ownerVel, view, 0, ownerVel.flatLen() < 0.05, false, false, s.ownerHp < 8 ? 0.6 : 1), s.wearer, following.size(), mind.squad().size(), s.world);
            forward = view;
        }
        double speed = ownerVel.flatLen(), w = Math.max(0, Math.min(1, (speed - 0.4) / 0.5));
        V3 to = view.lerp(ownerVel.flat().unitOr(view), w).unitOr(view);
        double turn = V3.turn(Math.atan2(forward.z(), forward.x()), Math.atan2(to.z(), to.x()));
        // a look aside does not swing the squad round; a flight does
        double most = speed > 0.4 ? 0.5 : Math.abs(turn) > 1.3 ? 0.1 : speed > 0.05 ? 0.08 : 0;
        forward = forward.yaw(Math.max(-most, Math.min(most, turn))).unit();
        for (int i = 0; i < following.size(); i++) {
            V3 p = tunnel ? Shape.column(mind.trail, o, i) : null;
            if (p == null) p = aegis ? wing.place(i) : Shape.place(o, forward, speed, i, s.ownerHp < 8 ? 0.6 : 1);
            if (!s.world.fits(p)) { V3 low = new V3(p.x(), o.y() + 0.2, p.z()); if (s.world.fits(low)) p = low; }
            places.add(p);
        }
    }

    private void one(Sim s, Drone d, Ally a, Mem m, Owner owner) {
        Job job = a.job();
        FlightLaw.Limits l = limits(d.kit);
        List<Deconflict.Other> others = new ArrayList<>(s.squad.size());
        for (Drone o : s.squad) if (o != d && !o.down && o.pos.dist2(d.pos) < 400) others.add(new Deconflict.Other(o.pos, o.vel, Flier.RADIUS, 0.5));
        if (d.pos.dist2(owner.pos()) < 400) others.add(new Deconflict.Other(owner.pos(), owner.vel(), Flier.OWNER_RADIUS, 1));
        double up = tunnel ? 0.45 : 0;
        d.why = job.why().name();
        d.way = "";
        // out of the way of what flies at it, or out of a blast
        if (d.boost == 0) {
            Evade.Hit h = flying.isEmpty() ? null : Evade.first(flying, d.middle(), d.vel, 0.95, 9);
            V3 out = h == null || dealt.containsKey(h.shot().id()) ? null : Evade.dodge(s.world, h, d.pos, d.middle(), d.vel, owner.pos().add(0, 1, 0), true);
            if (out == null) for (Contact c : mind.picture.all()) {
                if (!c.sight().is(Contact.Sight.FUSED) || c.where(s.now).dist(d.pos) > 4.5 || job.on() == c.id && c.where(s.now).dist(owner.pos()) < 5) continue;
                V3 off = d.pos.sub(c.where(s.now)).flat().unitOr(new V3(1, 0, 0)).add(0, 0.35, 0).unit();
                if (s.world.sweep(d.pos, off, 3) >= 2.5) out = off;
                d.retreat = 12;
            }
            if (out != null) { d.vel = d.vel.mul(0.3).add(out.mul(1.1)); d.boost = 26; d.dodges++; d.act = "dodge"; d.goal = null; return; }
        }
        // a shot at the owner that is its to stop
        for (Map.Entry<Integer, Integer> e : dealt.entrySet()) {
            if (e.getValue() != d.id) continue;
            Evade.Hit h = atOwner.get(e.getKey());
            if (h.shot().pos().dist(d.middle()) < STOP) {
                if (d.chargeRest > 0) break;
                for (Sim.Shot t : s.shots) if (t.id == h.shot().id()) t.age = 999;
                d.charges--; d.chargeRest = 8; d.stopped++;
                break;
            }
            if (job.kind().fights()) break;
            d.act = "intercept"; d.goal = null;
            d.vel = m.flier.go(s.world, d.pos, d.vel, FlightLaw.Goal.through(h.shot().pos().mad(h.shot().vel(), h.in() * 0.5).add(0, -0.9, 0)), l, others, up, s.now);
            return;
        }
        if (d.withdrawn) { d.on(Drone.REST, s.now); d.act = "withdraw"; post(s, d, m, owner, others, away(s, owner, d), up); return; }
        Contact c = job.on() >= 0 ? mind.picture.get(job.on()) : null;
        Contact near = job.kind() == Job.Kind.GUARD ? mind.ward(a) : null;
        d.on(job.kind().fights() ? job.on() : near != null ? near.id : Drone.REST, s.now);
        switch (job.kind()) {
            case ESCORT -> {
                int r = mind.rank(d.id, following, places);
                d.act = "follow";
                carry = aegis && !tunnel ? wing.pace(Math.max(0, r)) : null;
                post(s, d, m, owner, others, places.get(Math.max(0, r)), up);
                carry = null;
            }
            case GUARD -> {
                if (near != null) { fight(s, d, a, m, near, owner, l, others, up); return; }
                V3 from = null;
                double least = 1e9;
                for (Contact k : mind.picture.all()) { double q = k.where(s.now).dist(owner.guard()); if (q < least) { least = q; from = k.where(s.now); } }
                V3 at = Shape.fan(owner.guard(), from == null ? s.ownerLook : from.sub(owner.guard()), job.seat(), mind.nerve.guards(mind.squad().size()), 3.2);
                d.act = "guard";
                post(s, d, m, owner, others, s.world.fits(at) ? at : at.add(0, -1, 0), up);
            }
            case CATCH -> {
                Drone v = s.drone(job.on());
                d.act = "catch";
                if (v == null || !v.falls) { post(s, d, m, owner, others, owner.pos().add(0, 2, 0), up); return; }
                if (Tow.holds(d.pos, d.vel, v.pos, v.vel)) { s.grab(d, v); return; }
                d.goal = v.pos;
                d.vel = m.flier.go(s.world, d.pos, d.vel, Tow.after(v.pos, v.vel, Fall.Law.WRECK), Tow.rush(l), others, up, s.now);
            }
            case TOW -> {
                List<V3> foes = new ArrayList<>();
                V3 sum = V3.ZERO;
                for (Contact k : mind.picture.all()) { foes.add(k.where(s.now)); sum = sum.add(k.where(s.now)); }
                d.act = "tow";
                Drone v = s.drone(d.tows);
                double gap = v == null ? 0 : s.world.below(v.pos, 24);
                V3 down = v != null && mind.pressed() ? Tow.down(d.held, v.pos, gap, foes) : null;
                if (down != null) {
                    d.goal = down;
                    d.vel = m.flier.go(s.world, d.pos, d.vel, FlightLaw.Goal.stop(down), Tow.limits(l), others, up, s.now);
                    if (Tow.sits(gap, d.vel)) s.release(d);
                    return;
                }
                V3 to = Tow.off(owner.pos(), s.ownerLook, foes.isEmpty() ? null : sum.mul(1.0 / foes.size()));
                d.goal = to;
                d.vel = m.flier.go(s.world, d.pos, d.vel, FlightLaw.Goal.stop(to), Tow.limits(l), others, up, s.now);
                if (Tow.done(d.held, d.pos, foes)) s.release(d);
            }
            case FEED -> {
                Drone v = s.drone(job.on());
                d.act = "feed";
                V3 at = v == null ? owner.pos().add(1.4, 1.2, -1) : v.pos.add(v.vel).add(d.pos.sub(v.pos).flat().unitOr(new V3(1, 0, 0)).mul(1.8));
                post(s, d, m, owner, others, at, up);
                if (v != null && d.pos.dist(v.pos) < 3.2) { double q = Math.min(300, d.energy * 0.05); d.energy -= q; v.energy += q; d.given += q; }
            }
            case PICKET -> {
                d.act = "picket";
                V3 at = Errand.round(owner.pos(), d.id, s.now, 13);
                post(s, d, m, owner, others, at, up);
            }
            case SEARCH -> {
                V3 at = c != null ? c.where(s.now) : mind.picture.hunch(s.now) != null ? mind.picture.hunch(s.now).at() : null;
                d.act = "search";
                if (at == null) { post(s, d, m, owner, others, places.isEmpty() ? owner.pos().add(0, 1, -2) : places.get(0), up); return; }
                d.goal = at;
                go(s, d, m, at, l, others, up, false);
                if (c != null && d.pos.dist(at) < 4 && s.world.sees(d.eyes(), at.add(0, 1, 0))) mind.picture.notThere(c.id, s.now);
                if (m.chase.futile(job.on(), Math.max(0.1, d.pos.dist(at) - 3), s.now) || d.nav.lost(at, s.now)) { mind.failed(a, Job.Kind.SEARCH, job.on(), 1.5, s.now); if (c != null && d.nav.lost(at, s.now)) mind.picture.notThere(c.id, s.now); }
            }
            default -> { if (c != null) fight(s, d, a, m, c, owner, l, others, up); }
        }
    }

    /** Behind the owner, seen from what threatens. */
    private V3 away(Sim s, Owner owner, Drone d) {
        V3 from = V3.ZERO;
        if (forward == null) forward = s.ownerLook.flat().unitOr(new V3(0, 0, 1));
        for (Contact c : mind.picture.all()) { V3 q = c.where(s.now).sub(owner.pos()); from = from.add(q.unit().mul(1 / Math.max(1, q.len()))); }
        V3 off = from.flat().unitOr(forward).neg();
        return owner.pos().mad(off, 2.6).add(0, 1.2, 0).mad(new V3(-off.z(), 0, off.x()), d.place % 2 == 0 ? 1 : -1);
    }

    private void go(Sim s, Drone d, Mem m, V3 at, FlightLaw.Limits l, List<Deconflict.Other> others, double up, boolean through) {
        V3 aim = d.nav.aim(d.pos, at, s.now);
        if (aim == at) { d.vel = m.flier.go(s.world, d.pos, d.vel, through ? FlightLaw.Goal.through(at) : FlightLaw.Goal.stop(at), l, others, up, s.now); return; }
        List<V3> rest = d.nav.rest();
        // along a way found: as fast as its corners allow, pulled to the farthest corner it can fly to straight
        double v = rest.isEmpty() ? l.top() * 0.5 : FlightLaw.along(rest, 0, d.pos, l, 0.45, false);
        V3 want = aim.sub(d.pos).unit().mul(Math.max(0.14, Math.min(v, Math.max(0.2, FlightLaw.stopFrom(Math.max(d.nav.left, 0.3), l.brake() * 0.85)))));
        d.vel = m.flier.fly(s.world, d.pos, d.vel, want, l, aim.dist(d.pos) + 0.3, others, up, s.now);
    }

    /** To a place that moves with the owner, at the owner's speed. */
    private V3 carry;

    private void post(Sim s, Drone d, Mem m, Owner owner, List<Deconflict.Other> others, V3 at, double up) {
        d.goal = at;
        double v = ownerVel.len(), top = Math.max(0.95 * d.trait.verve(), Math.min(6, v * 1.25 + 0.5)), a = Math.min(0.9, d.kit.thrust() + v * 0.15);
        FlightLaw.Limits l = new FlightLaw.Limits(top, a, Math.max(d.kit.brake(), Math.max(a, 0.2 * d.vel.len())), Math.max(d.kit.side(), a));
        V3 carry = this.carry != null ? this.carry : s.ownerFlies ? ownerVel : ownerVel.flat(), aim = d.nav.aim(d.pos, at, s.now);
        if (aim != at) { go(s, d, m, at, l, others, up, false); return; }
        V3 want = FlightLaw.want(d.pos, d.vel, FlightLaw.Goal.with(at, carry), l);
        d.vel = m.flier.fly(s.world, d.pos, d.vel, want, l, d.pos.dist(at) + v * 4 + 0.3, others, up, s.now);
    }

    private void fight(Sim s, Drone d, Ally a, Mem m, Contact c, Owner owner, FlightLaw.Limits l, List<Deconflict.Other> others, double up) {
        Contact.Sight t = c.sight();
        boolean seen = c.known(s.now) == Contact.Known.SEEN;
        Mob e = s.mob(c.id);
        V3 at = seen && e != null ? e.pos : c.where(s.now), vel = seen ? t.vel() : V3.ZERO;
        V3 look = e != null && seen ? e.look : owner.pos().sub(at).flat().unit();
        d.goal = null;
        boolean close = a.arm().close();
        double dist = d.pos.dist(at), reach = t.width() / 2 + 1.5;
        if (!d.waits && m.chase.futile(c.id, close ? Math.max(0, d.pos.flatDist(at) - reach - 0.6) : seen ? 0 : dist, s.now) || close && d.nav.lost(at, s.now)) {
            mind.failed(a, Job.Kind.STRIKE, c.id, 1.2, s.now);
            d.act = "give up";
        }
        double sky = s.now % 5 == 0 || m.way == null ? s.world.above(d.pos, 8) : 8;
        Approach.Moment mo = new Approach.Moment(d.kit, d.trait, dist, tunnel ? 1 : sky, tunnel, false, t.is(Contact.Sight.FLIES), t.is(Contact.Sight.BOSS), t.width() > 1.35,
            c.lull(s.now), t.prey() == d.id, t.is(Contact.Sight.FUSED) || a.job().why() == Job.Why.FUSE, t.hurt(), a.health, mind.squad().size() - 1, Math.min(1, d.energy / 20000));
        if (close) {
            V3 go = at.add(0, 0.05, 0), aim = d.nav.aim(d.pos, go, s.now);
            if (aim != go) { d.act = "way to it"; go(s, d, m, go, l, others, up, false); if (e != null) blow(s, d, m, e, false, l); return; }
            if (d.retreat > 0) {
                d.retreat--;
                d.act = "peel off";
                V3 off = d.pos.sub(at).flat().unitOr(new V3(1, 0, 0)), side = new V3(-off.z(), 0, off.x()).mul(m.flier.approach.side());
                d.vel = m.flier.go(s.world, d.pos, d.vel, FlightLaw.Goal.through(at.mad(side, 3.4).mad(off, 1.2).add(0, 1.6, 0)), l, others, up, s.now);
                return;
            }
            // no more at it than have room: the rest hangs back round it until one of them peels off
            int at0 = 0, before = 0;
            for (Drone o : s.squad) if (o != d && !o.down && o.on == c.id && o.kit.arm().close()) {
                boolean out = o.retreat > 0;
                if (!out && o.pos.dist2(at) < d.pos.dist2(at) - (d.waits ? 0 : 1.5)) at0++;
                if (o.id < d.id) before++;
            }
            d.waits = at0 >= Tactics.room(t);
            if (d.waits) {
                d.act = "wait";
                V3 place = Shape.wait(at, t.width(), owner.pos().sub(at), before);
                d.vel = m.flier.go(s.world, d.pos, d.vel, FlightLaw.Goal.with(s.world.fits(place) ? place : place.add(0, -1.2, 0), vel), l, others, up, s.now);
                return;
            }
            Flier.Leg leg = m.flier.close(s.world, d.pos, d.vel, new Flier.Foe(c.id, at, vel, look, t.width(), t.height()), reach, d.cool <= 2, mo, l, others, owner.pos(), up, s.now);
            d.vel = leg.vel();
            d.way = leg.way().name();
            m.way = leg.way();
            d.act = leg.out() ? "extend" : "close in";
            if (e != null && !leg.out()) blow(s, d, m, e, leg.way() == Approach.Way.RUN, l);
            return;
        }
        List<Firing.Lane> lanes = new ArrayList<>();
        List<V3> mates = new ArrayList<>();
        for (Drone o : s.squad) if (o != d && !o.down) { mates.add(o.pos); Contact q = o.on == Drone.REST || o.kit.arm().close() ? null : mind.picture.get(o.on); if (q != null) lanes.add(new Firing.Lane(o.eyes(), q.sight().middle())); }
        List<V3> foes = new ArrayList<>();
        for (Contact q : mind.picture.all()) if (q != c && foes.size() < 6) foes.add(q.sight().middle());
        V3 mid = at.add(0, t.height() * 0.55, 0);
        V3 aim = FlightLaw.meet(d.eyes(), d.kit.shotSpeed(), mid, vel, 30);
        boolean clear = seen && s.world.sees(d.eyes(), aim) && V3.toSegment(owner.pos().add(0, 0.9, 0), d.eyes(), aim) > 1.3
            && !(d.kit.splash() > 0 && (aim.dist(owner.pos()) < Tactics.SPLASH_CLEAR || aim.dist(d.pos) < d.kit.splash() + 1));
        if (clear) for (Drone o : s.squad) if (o != d && !o.down && Firing.crosses(o.middle(), o.vel, d.eyes(), aim, d.kit.shotSpeed())) clear = false;
        if (clear && Firing.crosses(owner.pos().add(0, 0.9, 0), owner.vel(), d.eyes(), aim, d.kit.shotSpeed())) clear = false;
        if (!clear) d.blockedShots++;
        Firing.Scene scene = new Firing.Scene(d.pos, d.vel, mid, look, owner.pos(), owner.look(), owner.aiming(), lanes, mates, foes, d.kit, d.trait, false, tunnel ? 0.6 : 6);
        Flier.Leg leg = m.flier.shoot(s.world, d.pos, d.vel, c.id, scene, mo, l, others, !clear && d.cool <= 1, up, s.now);
        V3 spot = m.flier.spot();
        // the place is round a corner: by the way found
        if (leg.way() == Approach.Way.STAND && spot != null && spot.dist(d.pos) > 1.5) { V3 q = d.nav.aim(d.pos, spot, s.now); if (q != spot) { go(s, d, m, spot, l, others, up, false); leg = new Flier.Leg(d.vel, leg.way(), false, 0); } }
        d.vel = leg.vel();
        d.way = leg.way().name();
        d.act = "shoot";
        if (clear) s.fire(d, aim.sub(d.eyes()));
    }

    private void blow(Sim s, Drone d, Mem m, Mob e, boolean run, FlightLaw.Limits l) {
        if (!s.strike(d, e)) return;
        if (run) { m.flier.past(s.world, d.pos, d.vel, e.pos, l, s.now); return; }
        if (++d.combo % 3 == 0 && e.hp > 0) { d.retreat = 12; m.flier.approach.done(s.now); }
    }
}
