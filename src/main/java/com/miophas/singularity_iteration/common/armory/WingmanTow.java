// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Logbook;
import com.miophas.singularity_iteration.common.armory.mind.Ally;
import com.miophas.singularity_iteration.common.armory.mind.Contact;
import com.miophas.singularity_iteration.common.armory.mind.Errand;
import com.miophas.singularity_iteration.common.armory.mind.Fall;
import com.miophas.singularity_iteration.common.armory.mind.FlightLaw;
import com.miophas.singularity_iteration.common.armory.mind.Job;
import com.miophas.singularity_iteration.common.armory.mind.Owner;
import com.miophas.singularity_iteration.common.armory.mind.Tow;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.450: one Wingman catches another that was shot down, flies it out on a line and lets it go when its core runs again
 * ({@link Tow}). Both halves of it: who has hold, and who hangs. Nothing here moves an item: the suit that hangs is the same entity
 * that fell, with the same sortie, and goes home by the way every other does ({@link WingmanHomeward}).
 */
public final class WingmanTow {
    /**
     * What {@link WingmanEntity#DATA_LINE} says: this one holds a line, hangs on it, or gives charge along it; it dives after somebody
     * who falls; it has its owner in its arms.
     */
    public static final int NONE = 0, HOLDS = 1, HANGS = 2, FEEDS = 3, DIVES = 4, ARMS = 5;
    /** Farther than this from the one that holds it, the line has come off (it was caught on something). */
    private static final double TEARS = 5;

    private final WingmanEntity self;
    /** Who hangs on its line; who has hold of it. */
    @Nullable private WingmanEntity load, holder;
    /** Who caught it, until its core runs again. */
    @Nullable private WingmanEntity by;
    private int held;
    /** It was set down, and one heard it. */
    private boolean down;
    private double line;

    WingmanTow(WingmanEntity self) { this.self = self; }

    /** The id of the one on its line, or {@link Contact#NOBODY}. */
    int tows() { return carries() ? load.getId() : Contact.NOBODY; }
    int holder() { return hangs() ? holder.getId() : Contact.NOBODY; }
    boolean carries() { return load != null && load.tow.holder == self && !load.isRemoved(); }
    /** Someone has hold of it: one of the squad, or one that is on its way home and takes it along. */
    boolean hangs() { return holder != null && holder.tow.load == self && !holder.isRemoved() && holder.state() != WingmanEntity.DOWNED && holder.level() == self.level(); }

    // ---- the one that goes for it

    /** After one that falls: to it, with its speed; then it has hold of it, or came too late. */
    void reach(WingmanSquad s, Ally a, ServerPlayer player) {
        self.target = null;
        self.footing.setGround(false);
        WingmanEntity v = self.level().getEntity(a.job().on()) instanceof WingmanEntity w ? w : null;
        if (v == null || v.state() != WingmanEntity.DOWNED || v.tow.hangs() || v.homeward.sits()) {
            s.mind.tactics.stir();
            idle();
            self.helm.follow(self.formation.place(player), player);
            return;
        }
        V3 at = WingmanGround.v3(v.position()), fall = WingmanGround.v3(v.getDeltaMovement());
        if (Tow.holds(WingmanGround.v3(self.position()), WingmanGround.v3(self.getDeltaMovement()), at, fall) && self.hasLineOfSight(v)) { grab(v); return; }
        if (does() != DIVES) {
            self.count(WingmanEntity.DATA_BOOSTS);
            self.sound(mio_icif_sounds.WINGMAN_BOOST.get(), 1.0F, 0.8F);
        }
        self.show(WingmanEntity.DATA_LINE, pack(DIVES, v.getId()));
        self.helm.rush(Tow.after(at, fall, Fall.Law.WRECK), v.position(), player);
        self.gaze.faceSmooth(v.position().add(0, 1, 0), 60);
    }

    private void grab(WingmanEntity v) {
        load = v;
        v.tow.holder = v.tow.by = self;
        v.tow.held = 0;
        v.tow.down = false;
        v.tow.line = Math.min(Tow.LINE, Math.max(0.4, self.getY() - v.getY()));
        Vec3 both = WingmanGround.vec(Tow.together(WingmanGround.v3(self.getDeltaMovement()), WingmanGround.v3(v.getDeltaMovement())));
        self.setDeltaMovement(both);
        v.setDeltaMovement(both);
        self.show(WingmanEntity.DATA_LINE, pack(HOLDS, v.getId()));
        v.show(WingmanEntity.DATA_LINE, pack(HANGS, self.getId()));
        v.homeward.caught = true;
        if (self.level() instanceof ServerLevel world) {
            Vec3 p = v.position().add(0, 1.2, 0);
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 14, 0.2, 0.2, 0.2, 0.2);
            self.sound(p, mio_icif_sounds.WINGMAN_CATCH.get(), 1.0F, 1.0F);
        }
        WingmanCallouts.say(self, WingmanCallouts.Kind.GOT_MATE, () -> !self.isRemoved() && !v.isRemoved(), v.label());
    }

    /** With one on its line: out of the fight with it, until it can fly by itself. */
    void carry(WingmanSquad s, ServerPlayer player) {
        WingmanEntity v = load;
        if (!carries()) { letGo(); return; }
        self.target = null;
        List<V3> foes = new ArrayList<>();
        V3 sum = V3.ZERO;
        for (Contact c : s.mind.picture.all()) if (!c.sight().is(Contact.Sight.CALM) && !c.sight().is(Contact.Sight.APART)) {
            V3 at = c.where(s.now());
            if (at.dist(WingmanGround.v3(player.position())) > 40) continue;
            foes.add(at);
            sum = sum.add(at);
        }
        V3 to = Tow.off(WingmanGround.v3(player.position()), WingmanGround.v3(player.getViewVector(1)), foes.isEmpty() ? null : sum.mul(1.0 / foes.size()));
        // the owner is in the middle of a fight: down with it right here, and back
        V3 hangs = WingmanGround.v3(v.position());
        double gap = v.onGround() ? 0 : hangs.y() - WingmanSquad.floor(v, hangs);
        V3 down = s.mind.pressed() ? Tow.down(v.tow.held, hangs, gap, foes) : null;
        if (down != null) {
            if (Tow.sits(gap, WingmanGround.v3(self.getDeltaMovement()))) { release(); return; }
            self.helm.tow(FlightLaw.Goal.stop(down), WingmanGround.vec(down), player);
            return;
        }
        // under a roof lower than that: as high as there is room
        double room = self.helm.land.above(WingmanGround.v3(player.position()), 10);
        if (to.y() - player.getY() > room) to = new V3(to.x(), player.getY() + Math.max(0.4, room), to.z());
        self.helm.tow(FlightLaw.Goal.stop(to), WingmanGround.vec(to), player);
        if (Tow.done(v.tow.held, WingmanGround.v3(self.position()), foes)) {
            v.tow.wake(false);
            release();
        }
    }

    /** 0.1.11.454: opens the hook because the work is done. One hears that; a line that tears, or whose holder is shot down, makes no such sound. */
    private void release() {
        if (load != null) self.sound(load.position().add(0, 1.2, 0), mio_icif_sounds.WINGMAN_RELEASE.get(), 0.9F, 1.0F);
        letGo();
    }

    /** Lets go of whoever is on its line (it falls on, when nobody woke it). */
    void letGo() {
        WingmanEntity v = load;
        load = null;
        self.show(WingmanEntity.DATA_LINE, 0);
        if (v != null && v.tow.holder == self) v.tow.loose();
    }

    private void loose() {
        holder = null;
        self.show(WingmanEntity.DATA_LINE, 0);
    }

    // ---- the one that hangs

    /** One tick on the line. False when it does not hang on one: it falls. */
    boolean hang(ServerLevel world) {
        if (holder == null) return false;
        if (!hangs() || holder.distanceToSqr(self) > TEARS * TEARS) {
            WingmanEntity h = holder;
            if (h.tow.load == self) h.tow.letGo(); else loose();
            return false;
        }
        held++;
        line = Math.min(Tow.LINE, line + 0.2);
        // what hangs trails a little behind what pulls it
        Vec3 to = holder.position().add(0, -line, 0).subtract(self.position());
        self.setDeltaMovement(to.scale(0.8));
        double down = -holder.getDeltaMovement().y;
        if (self.onGround() && down > Tow.SOFT) {      // they came down with more than they could stop
            WingmanEntity h = holder;
            h.tow.letGo();
            if (down > Tow.HARD) h.hurt(self.damageSources().flyIntoWall(), (float) (8 * down));
            return false;
        }
        if (held % 9 == 0) world.sendParticles(ParticleTypes.SMOKE, self.getX(), self.getY() + 1.1, self.getZ(), 1, 0.12, 0.15, 0.12, 0.01);
        // called home with it on the line, it takes it along as far as it needs; and nobody hangs for ever
        if (held > (holder.state() == WingmanEntity.RETURNING ? Tow.REBOOT : Tow.LONGEST + 40)) { WingmanEntity h = holder; wake(false); h.tow.release(); }
        return true;
    }

    /** Set down before its core runs: it sits there until it does. */
    void sit(ServerLevel world) {
        if (!down) self.sound(mio_icif_sounds.WINGMAN_GROUND.get(), 0.9F, 1.0F);
        down = true;
        self.setDeltaMovement(0, -0.08, 0);
        if (++held % 9 == 0) world.sendParticles(ParticleTypes.SMOKE, self.getX(), self.getY() + 0.9, self.getZ(), 1, 0.12, 0.15, 0.12, 0.01);
        if (held >= Tow.REBOOT) wake(true);
    }

    /** Its core runs again: it flies home by itself, badly. {@code down}: it lies on the ground. */
    void wake(boolean down) {
        held = 0;
        if (by != null) by.log.caught(self);
        by = null;
        self.homeward.wake();
        if (down) self.setDeltaMovement(self.getDeltaMovement().add(0, 0.25, 0));
    }

    // ---- charge for one that runs dry

    /** EU a tick for a squadmate, and for the suit of its owner; the share of its own charge it keeps for itself. */
    private static final long FEED_MATE = 400, FEED_OWNER = 5_000;
    static final double KEEPS = 0.3;
    /** Blocks within which charge goes over. */
    private static final double FEED_REACH = 3.4;
    private int feeding;
    /** The last time it gave, something went over. */
    private boolean flows;

    /** Beside one that runs dry, giving of its own charge. */
    void feed(WingmanSquad s, Ally a, ServerPlayer player) {
        self.target = null;
        int on = a.job().on();
        boolean owner = on == Owner.ID;
        WingmanEntity mate = !owner && self.level().getEntity(on) instanceof WingmanEntity w && w.state() == WingmanEntity.ACTIVE ? w : null;
        if (!owner && mate == null) { s.mind.failed(a, Job.Kind.FEED, on, 1, s.now()); return; }
        Vec3 there = owner ? player.position() : mate.position(), moves = owner ? self.formation.ownerVelocity : mate.getDeltaMovement();
        Vec3 off = self.position().subtract(there).multiply(1, 0, 1);
        off = off.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, player.getYRot() + 140) : off.normalize();
        self.helm.follow(there.add(moves).add(off.scale(1.9)).add(0, owner ? 0.5 : 0.1, 0), player);
        self.gaze.faceSmooth(there.add(0, 1.1, 0), 25);
        boolean near = self.position().distanceTo(there) < FEED_REACH;
        self.show(WingmanEntity.DATA_LINE, near && (feeding < 5 || flows) ? pack(FEEDS, owner ? player.getId() : on) : 0);
        if (!near) { feeding = 0; return; }
        if (++feeding % 5 != 0) return;
        long gave = owner ? WingmanCharge.toOwner(self, player, FEED_OWNER * 5, KEEPS) : WingmanCharge.toMate(self, mate, FEED_MATE * 5, KEEPS);
        flows = gave > 0;
        if (feeding == 5 && gave > 0) self.log.count(Logbook.Count.FED, 1);
        if (feeding == 5 && gave > 0 && owner) WingmanCallouts.say(self, WingmanCallouts.Kind.FEED_YOU);
        if (gave <= 0) s.mind.failed(a, Job.Kind.FEED, on, 3, s.now());
    }

    /** Whatever it did with a line before, it does something else now. */
    void idle() {
        if (load != null && !carries()) load = null;      // it is gone from the world
        if (load == null && holder == null && self.getEntityData().get(WingmanEntity.DATA_LINE) != 0) self.show(WingmanEntity.DATA_LINE, 0);
        feeding = 0;
    }

    // ---- on its watch

    /** Blocks out on its round. */
    static final double ROUND = 13;

    /** A wide round over its owner while the others rest, looking outwards. */
    void picket(WingmanSquad s, ServerPlayer player) {
        self.target = null;
        self.footing.setGround(false);
        V3 at = Errand.round(WingmanGround.v3(player.position()), self.set(), s.now(), ROUND);
        self.helm.follow(WingmanGround.vec(at), player);
        Vec3 out = self.position().subtract(player.position()).multiply(1, 0, 1);
        if (self.distanceToSqr(player) > 7 * 7) self.gaze.faceSmooth(self.getEyePosition().add(out.normalize().scale(16)).add(0, -5, 0), 8);
    }

    // ---- for the clients

    static int pack(int what, int id) { return id << 3 | what; }
    public static int what(int packed) { return packed & 7; }
    public static int who(int packed) { return packed >>> 3; }

    /** Client and server: what it does with another now, and the entity id of that one. */
    public int does() { return what(self.getEntityData().get(WingmanEntity.DATA_LINE)); }
    public int with() { return who(self.getEntityData().get(WingmanEntity.DATA_LINE)); }
}
