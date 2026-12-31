// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Ally;
import com.miophas.singularity_iteration.common.armory.mind.Chase;
import com.miophas.singularity_iteration.common.armory.mind.Contact;
import com.miophas.singularity_iteration.common.armory.mind.Evade;
import com.miophas.singularity_iteration.common.armory.mind.Job;
import com.miophas.singularity_iteration.common.armory.mind.Kit;
import com.miophas.singularity_iteration.common.armory.mind.Owner;
import com.miophas.singularity_iteration.common.armory.mind.Shape;
import com.miophas.singularity_iteration.common.armory.mind.Tactics;
import com.miophas.singularity_iteration.common.armory.mind.Trait;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.445: one Wingman's share of the squad's work. It asks the common mind for its {@link Job} and does it with the parts that fly,
 * strike and shoot. In this order: out of the way of what is about to hit it, a shot at the owner that is its to stop, its job.
 */
final class WingmanWork {
    /** Blocks from a creeper that is about to blow up. */
    private static final double BLAST = 4.5;
    /** Ticks a look at the equipment is kept (a weapon that changes hands is seen at once). */
    private static final int KIT_KEPT = 20;

    private final WingmanEntity self;
    private final Chase chase = new Chase();
    private Kit kit = Kit.PLAIN;
    private Trait trait = Trait.EVEN;
    private int kitAt = Integer.MIN_VALUE / 2;
    @Nullable private ItemStack held;
    private double charge;

    WingmanWork(WingmanEntity self) { this.self = self; }

    Kit kit() {
        ItemStack weapon = self.getMainHandItem();
        if (weapon != held || self.tickCount - kitAt >= KIT_KEPT || self.tickCount < kitAt) {
            held = weapon;
            kitAt = self.tickCount;
            kit = self.frame.parts().limit(WingmanKit.of(self));      // 0.1.11.450: with what its worn parts leave of it
            // the same suit has the same temper on every sortie; 0.1.11.450: whatever row it stands in, and with what it has been through
            trait = Trait.of(kit.suit(), kit.core(), self.log.temper()).grown(self.log.book());
            charge = Math.min(1, (self.upkeep.suitStored() + self.upkeep.reserve()) / 100_000.0);
        }
        return kit;
    }

    Trait trait() { kit(); return trait; }

    /** What it has left for flying fast, 0 to 1. */
    double charge() { return self.upkeep.speedStarved ? 0 : charge; }

    // ---- one tick

    void tick(ServerLevel world, ServerPlayer player) {
        WingmanSquad s = WingmanSquad.of(player).think(player);
        Ally a = s.ally(self);
        Job job = a.job();
        Job.Kind does = self.duty.holdFire && job.kind().fights() ? Job.Kind.ESCORT : job.kind();
        // 0.1.11.450: who goes for one that falls has no time to step aside
        if (does == Job.Kind.CATCH) { self.tow.reach(s, a, player); return; }
        if (does != Job.Kind.FEED) self.tow.idle();
        if (dodge(s, a, player) || self.duty.intercept(world, s, player, !job.kind().fights())) return;
        switch (does) {
            case ESCORT -> rest(player);
            case GUARD -> guard(world, s, a, player);
            case SEARCH -> search(s, a, player);
            case FEED -> self.tow.feed(s, a, player);
            case PICKET -> self.tow.picket(s, player);
            case CATCH, TOW -> rest(player);      // it has let go this moment
            default -> {
                if (world.getEntity(job.on()) instanceof Mob m && self.targeting.valid(m, player, WingmanBoss.leash(player) + 8)) {
                    if (self.targeting.due(10)) self.targeting.relieve(player);
                    fight(s, a, m, player);
                } else {
                    s.mind.picture.drop(job.on());
                    rest(player);
                }
            }
        }
    }

    /** 0.1.11.450: the entity id of the squadmate (or of its owner) it does something for, or -1. */
    int forWhom(ServerPlayer player) {
        if (self.tow.carries()) return self.tow.tows();
        WingmanSquad s = WingmanSquad.of(self);
        int on = s == null ? Contact.NOBODY : s.ally(self).job().on();
        return on == Owner.ID ? player.getId() : Math.max(-1, on);
    }

    /** It goes for one that falls, or is on its watch: in the air whatever roof there is. */
    boolean aloft() {
        WingmanSquad s = WingmanSquad.of(self);
        Job.Kind does = s == null || self.duty.busy() ? Job.Kind.ESCORT : s.ally(self).job().kind();
        return does == Job.Kind.CATCH || does == Job.Kind.PICKET || self.tow.carries();
    }

    /** At its place by the owner. */
    private void rest(ServerPlayer player) {
        self.target = null;
        self.footing.idle(self.formation.place(player), player, false);
    }

    /** Fights {@code m}, until it leads nowhere: then it leaves it to the others for a while. */
    void fight(WingmanSquad s, Ally a, Mob m, ServerPlayer player) {
        self.target = m;
        self.combat.engage(m, player);
        if (self.target != m || self.slots.waiting() || self.gaze.glareTicks > 0 || self.duty.order() == WingmanOrder.FOCUS) return;
        boolean close = a.arm().close(), seen = !self.perception.lost(m);
        Vec3 to = m.position().subtract(self.position());
        // on a way round (up a shaft, through another tunnel) it comes nearer along that way while the straight line grows
        double way = self.nav.way(m.position()), reach = m.getBbWidth() / 2 + 2;
        double gap = close ? Math.max(0, (way >= 0 ? way : to.horizontalDistance()) - reach) : seen ? 0 : way >= 0 ? way : to.length();
        if (!chase.futile(m.getId(), gap, s.now()) && !(close && self.nav.unreachable(m.position()))) return;
        s.mind.failed(a, Job.Kind.STRIKE, m.getId(), 1.2, s.now());
        self.target = null;
    }

    /** By the owner, between them and what comes; it strikes what comes near ({@link Tactics#ward}). */
    private void guard(ServerLevel world, WingmanSquad s, Ally a, ServerPlayer player) {
        Contact c = s.mind.ward(a);
        if (c != null && world.getEntity(c.id) instanceof Mob m && self.targeting.valid(m, player, WingmanBoss.leash(player))) { fight(s, a, m, player); return; }
        self.target = null;
        V3 owner = WingmanGround.v3(player.position()), from = null;
        double least = 16;
        for (Contact k : s.mind.picture.all()) {
            double d = k.where(s.now()).dist(owner);
            if (d < least && !k.sight().is(Contact.Sight.APART)) { least = d; from = k.where(s.now()); }
        }
        if (from == null) { rest(player); return; }
        V3 at = Shape.fan(owner, from.sub(owner), a.job().seat(), s.mind.nerve.guards(s.mind.squad().size()), 3.2);
        if (!self.helm.land.fits(at)) at = at.add(0, -1, 0);
        self.helm.follow(WingmanGround.vec(at), player);
        self.gaze.faceSmooth(WingmanGround.vec(from).add(0, 1.2, 0), 25);
    }

    /** To where an enemy was last seen, or where a blow out of the dark came from. */
    private void search(WingmanSquad s, Ally a, ServerPlayer player) {
        long now = s.now();
        int on = a.job().on();
        Contact c = on >= 0 ? s.mind.picture.get(on) : null;
        V3 at = c != null ? c.where(now) : on == Tactics.HUNCH && s.mind.picture.hunch(now) != null ? s.mind.picture.hunch(now).at() : null;
        if (at == null) { rest(player); return; }
        self.target = null;
        Vec3 there = WingmanGround.vec(at);
        double d = self.position().distanceTo(there);
        self.helm.steer(there, WingmanHelm.COMBAT, player);
        self.gaze.faceSmooth(there.add(0, 1, 0), 20);
        boolean lost = self.nav.unreachable(there);
        if (c != null && (lost || d < 4 && self.helm.land.sees(WingmanGround.v3(self.getEyePosition()), at.add(0, 1, 0)))) s.mind.picture.notThere(c.id, now);
        double way = self.nav.way(there);
        if (chase.futile(on, Math.max(0.1, (way >= 0 ? way : d) - 3), now) || lost) s.mind.failed(a, Job.Kind.SEARCH, on, 1.5, now);
    }

    // ---- out of the way

    /** One burst aside when a shot is about to hit it that nobody stops, or a creeper is about to blow up beside it. */
    boolean dodge(WingmanSquad s, Ally a, ServerPlayer player) {
        if (self.helm.boostCooldown > 0 || !self.melee.free() || self.landed()) return false;
        V3 feet = WingmanGround.v3(self.position()), middle = WingmanGround.v3(self.getBoundingBox().getCenter()), vel = WingmanGround.v3(self.getDeltaMovement()), out = null;
        Evade.Hit h = s.flying().isEmpty() ? null : Evade.first(s.flying(), middle, vel, 0.95, 9);
        if (h != null && !s.dealt(h.shot().id())) out = Evade.dodge(self.helm.land, h, feet, middle, vel, WingmanGround.v3(player.getBoundingBox().getCenter()), true);
        if (out == null) for (Contact c : s.mind.picture.all()) {
            if (!c.sight().is(Contact.Sight.FUSED) || c.where(s.now()).dist(feet) > BLAST) continue;
            if (self.target instanceof Creeper t && t.getId() == c.id && WingmanMelee.throwsOff(t, t, player)) continue;
            V3 off = feet.sub(c.where(s.now())).flat().unitOr(V3.UP).add(0, 0.35, 0).unit();
            if (self.helm.land.sweep(feet, off, 3) >= 2.5) out = off;
        }
        if (out == null || self.ground() && out.flatLen() < 0.5) return false;
        dodgedAt = self.tickCount;
        self.helm.burst(WingmanGround.vec(out.mul(1.1)));
        return true;
    }

    private int dodgedAt = Integer.MIN_VALUE / 2;

    boolean dodgedWithin(int ticks) { return self.tickCount - dodgedAt < ticks; }

    // ---- what comes of it

    /** A blow or shot of this Wingman did {@code did} to {@code enemy} (0: it reached it and did nothing). */
    void did(LivingEntity enemy, double did) {
        WingmanSquad s = WingmanSquad.of(self);
        if (s == null) return;
        if (did > 0) {
            chase.landed(s.now());
            self.duty.landed(s.now());
        }
        s.mind.picture.felt(enemy.getId(), s.ally(self).arm(), did, self.combat.weaponPower(), s.now());
    }

    /** It gives {@code e} up: nothing leads there. */
    void giveUp(Entity e) {
        WingmanSquad s = WingmanSquad.of(self);
        if (s != null) s.mind.failed(s.ally(self), Job.Kind.STRIKE, e.getId(), 2, s.now());
    }
}
