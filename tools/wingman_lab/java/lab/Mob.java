package lab;

import com.miophas.singularity_iteration.common.armory.mind.Contact;
import com.miophas.singularity_iteration.common.armory.mind.Owner;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import com.miophas.singularity_iteration.common.armory.mind.Watch;

/** An enemy: walks (or flies) at its prey and strikes, shoots or blows up. */
final class Mob implements Watch.Subject {
    enum Kind {
        ZOMBIE(20, 0.6, 1.95, 0.115, 3, 20, 0), SPIDER(16, 1.3, 0.9, 0.15, 2, 20, 0), SKELETON(20, 0.6, 1.95, 0.11, 3, 40, 1.6), CREEPER(20, 0.6, 1.7, 0.11, 24, 30, 0),
        BRUTE(100, 1.45, 2.7, 0.15, 12, 24, 0), BLAZE(20, 0.6, 1.8, 0.14, 5, 34, 0.9), PHANTOM(20, 0.9, 0.5, 0.45, 4, 20, 0), BOSS(500, 1.8, 3.4, 0.16, 13, 26, 1.1), DUMMY(60, 0.6, 1.95, 0, 0, 20, 0);
        final double hp, w, h, speed, hurt, shot; final int pace;
        Kind(double hp, double w, double h, double speed, double hurt, int pace, double shot) { this.hp = hp; this.w = w; this.h = h; this.speed = speed; this.hurt = hurt; this.pace = pace; this.shot = shot; }
        boolean flies() { return this == BLAZE || this == PHANTOM || this == BOSS; }
    }

    final int id; final Kind kind;
    V3 pos, vel = V3.ZERO, look = new V3(1, 0, 0);
    double hp;
    int prey = Owner.ID, preyFor, cool, fuse, struckOwner = -1000, calledAt = -1000;
    final long born;
    long firstTaken = -1, firstHit = -1;

    Mob(int id, Kind kind, V3 pos, long born) { this.id = id; this.kind = kind; this.pos = pos; this.hp = kind.hp; this.born = born; this.cool = 10 + id % 20; }

    @Override public int id() { return id; }
    @Override public V3 middle() { return pos.add(0, kind.h * 0.5, 0); }

    long now;
    @Override public Contact.Sight sight() {
        int m = 0;
        if (kind.shot > 0) m |= Contact.Sight.RANGED;
        if (kind == Kind.CREEPER) m |= Contact.Sight.BLAST;
        if (fuse > 0) m |= Contact.Sight.FUSED;
        if (kind.flies()) m |= Contact.Sight.FLIES;
        if (kind == Kind.BOSS) m |= Contact.Sight.BOSS | Contact.Sight.HEAVY;
        if (kind == Kind.BRUTE) m |= Contact.Sight.HEAVY;
        if (now - struckOwner < 100) m |= Contact.Sight.STRUCK_OWNER;
        if (now - calledAt < 60) m |= Contact.Sight.CALLED;
        return new Contact.Sight(pos, vel, hp, kind.hp, kind.w, kind.h, kind.hurt, prey, m);
    }

    void tick(Sim s) {
        now = s.now;
        if (preyFor > 0 && --preyFor == 0) prey = Owner.ID;
        V3 at = s.where(prey);
        if (at == null) { prey = Owner.ID; at = s.ownerPos; }
        V3 to = at.sub(pos), flat = to.flat();
        double d = flat.len();
        boolean sees = s.now % 5 == id % 5 ? (seen = s.world.sees(middle().add(0, kind.h * 0.35, 0), at.add(0, 1.2, 0))) : seen;
        s.world.rays -= s.now % 5 == id % 5 ? 1 : 0;                              // not the squad's
        if (d > 1e-6) look = flat.unit();
        if (cool > 0) cool--;
        V3 want = V3.ZERO;
        switch (kind) {
            case CREEPER -> {
                if (d < 3 && Math.abs(to.y()) < 3 && sees) fuse++; else if (d > 7 || !sees) fuse = 0; else if (fuse > 0) fuse++;
                if (fuse == 0) want = look.mul(kind.speed);
                if (fuse >= 30) { s.blast(pos, 3.4, kind.hurt); hp = 0; s.blasts++; return; }
            }
            case SKELETON, BLAZE, BOSS -> {
                double hold = kind == Kind.SKELETON ? 12 : kind == Kind.BOSS ? 6 : 11;
                want = d > hold || !sees ? look.mul(kind.speed) : new V3(-look.z(), 0, look.x()).mul(kind.speed * ((s.now / 60 + id) % 2 == 0 ? 0.6 : -0.6));
                if (kind.flies()) want = want.add(0, Math.max(-0.12, Math.min(0.12, (at.y() + 3 - pos.y()) * 0.1)), 0);
                if (cool == 0 && sees && d < 20) { s.shoot(this, at); cool = kind.pace; }
                if (kind == Kind.BOSS && to.len() < 3.4 && cool < 14) { s.hurt(prey, kind.hurt, this); cool = kind.pace; }
            }
            case PHANTOM -> {
                double a = (s.now + id * 37) * 0.05;
                boolean dive = (s.now + id * 40) % 120 > 70;
                V3 goal = dive ? at.add(0, 1, 0) : at.add(Math.cos(a) * 9, 8, Math.sin(a) * 9);
                want = goal.sub(pos).unit().mul(kind.speed);
                vel = vel.lerp(want, 0.15);
                move(s);
                if (to.len() < 1.8 && cool == 0) { s.hurt(prey, kind.hurt, this); cool = kind.pace; }
                return;
            }
            case DUMMY -> { }
            default -> {
                if (d > 0.9 + kind.w * 0.3) want = look.mul(kind.speed);
                if (to.len() < 1.4 + kind.w * 0.5 && cool == 0 && sees) { s.hurt(prey, kind.hurt, this); cool = kind.pace; }
            }
        }
        if (kind.flies()) { vel = vel.lerp(want, 0.2); move(s); return; }
        boolean floor = !s.world.room(pos.x(), pos.y() - 0.05, pos.z(), kind.w / 2, 0.5);
        double vy = floor ? Math.max(0, vel.y()) : vel.y() - 0.08;
        V3 h = floor ? vel.flat().lerp(want, 0.4) : vel.flat();
        // a step up
        if (floor && want.len() > 0.01 && !s.world.room(pos.x() + look.x() * 0.6, pos.y(), pos.z() + look.z() * 0.6, kind.w / 2, kind.h)
            && s.world.room(pos.x() + look.x() * 0.6, pos.y() + 1, pos.z() + look.z() * 0.6, kind.w / 2, kind.h)) vy = 0.42;
        vel = new V3(h.x(), Math.max(-1.5, vy), h.z());
        move(s);
    }

    private boolean seen;

    private void move(Sim s) {
        double half = kind.w / 2;
        V3 p = pos;
        if (s.world.room(p.x() + vel.x(), p.y(), p.z(), half, kind.h)) p = p.add(vel.x(), 0, 0); else vel = new V3(0, vel.y(), vel.z());
        if (s.world.room(p.x(), p.y(), p.z() + vel.z(), half, kind.h)) p = p.add(0, 0, vel.z()); else vel = new V3(vel.x(), vel.y(), 0);
        if (s.world.room(p.x(), p.y() + vel.y(), p.z(), half, kind.h)) p = p.add(0, vel.y(), 0);
        else { if (vel.y() < 0) p = new V3(p.x(), Math.floor(p.y() + 1e-6), p.z()); vel = vel.flat(); }
        pos = p;
    }
}
