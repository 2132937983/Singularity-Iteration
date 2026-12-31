// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Job;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;

/**
 * 0.1.11.427: what a Wingman is doing, in the few words its squad card shows. A Wingman that judges for itself looks erratic when
 * its owner cannot tell why it does something. Read off its state when the squad view is made, not tracked. 0.1.11.445: everything it
 * can be doing has a word, orders and special flights too; {@link WingmanReason} says why.
 */
public enum WingmanIntent {
    /** In formation, nothing to do. */
    FOLLOW,
    /** Fights a mob that goes for the owner. */
    PROTECT,
    /** Has just shot down a projectile at the owner. */
    INTERCEPT,
    /** Fights the mob the owner called. */
    CALLED,
    /** Clears a hostile mob of its own choice. */
    FIGHT,
    /** Waits its turn at a mob two others are on. */
    WAIT,
    /** Takes a mob off a squadmate. */
    ASSIST,
    /** Badly hurt, breaks off by itself. */
    WITHDRAW,
    /** Called back by the owner. */
    CLOSE,
    /** Stands between the owner and what may come. */
    GUARD,
    /** Looks where an enemy was last seen, or where a blow came from. */
    SEARCH,
    /** Gets out of the way of a shot or a blast. */
    DODGE,
    /** An order: on the way to a point; there; sweeps an area; after one enemy; by a friend. */
    MOVE, HOLD, SWEEP, FOCUS, WARD,
    /** Finishes its fight before it flies home; flies home; shot down. */
    LEAVING, HOMEWARD, DOWN,
    PILOTED, SWAP, RESCUE, FINISHER, CLEAN_SLATE,
    /** Guards the place where its owner died. */
    VIGIL,
    /** 0.1.11.450: after a squadmate that falls; flies one out; gives of its charge; keeps watch while the others rest. */
    CATCH, TOW, FEED, PICKET;

    public static final WingmanIntent[] VALUES = values();

    /** Ticks an intercept and a dodge stay on the card. */
    static final int INTERCEPT_SHOWN = 30, DODGE_SHOWN = 12;

    public static WingmanIntent byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : FOLLOW; }

    /** True when the card names its target. */
    public boolean named() { return this == PROTECT || this == CALLED || this == FIGHT || this == WAIT || this == ASSIST || this == FOCUS || this == WARD || mates(); }

    /** 0.1.11.450: it does something for one of the squad (or for its owner), whom the card names. */
    public boolean mates() { return this == CATCH || this == TOW || this == FEED; }

    /** True while it goes for an enemy. */
    public boolean fights() { return this == PROTECT || this == CALLED || this == FIGHT || this == ASSIST || this == FOCUS || this == LEAVING; }

    /** True for what its owner told it to do. */
    public boolean told() { return this == MOVE || this == HOLD || this == SWEEP || this == FOCUS || this == WARD || this == CLOSE; }

    public String key() { return "gui.mio_icif.wingman.intent." + name().toLowerCase(Locale.ROOT); }

    static WingmanIntent of(WingmanEntity w, ServerPlayer owner) {
        if (w.state() == WingmanEntity.DOWNED) return DOWN;
        if (w.state() == WingmanEntity.RETURNING) return HOMEWARD;
        if (w.tow.carries()) return TOW;
        if (w.special.pilot != null) return PILOTED;
        if (w.special.cleaningSlate()) return CLEAN_SLATE;
        if (w.special.rescuing()) return RESCUE;
        if (w.swap.running()) return SWAP;
        if (w.special.finisherTicks > 0) return FINISHER;
        if (w.duty.interceptedWithin(INTERCEPT_SHOWN)) return INTERCEPT;
        if (w.work.dodgedWithin(DODGE_SHOWN)) return DODGE;
        if (w.duty.withdrawing()) return WITHDRAW;
        if (w.upkeep.departing()) return LEAVING;
        LivingEntity t = w.currentTarget();
        boolean fights = t != null && t.isAlive();
        switch (w.duty.order()) {
            case FOCUS -> { return FOCUS; }
            case MOVE -> { return fights ? FIGHT : w.duty.underWay() ? MOVE : HOLD; }
            case HOLD -> { return w.duty.deathGuard() ? VIGIL : fights ? FIGHT : HOLD; }
            case SUPPRESS -> { return fights ? FIGHT : SWEEP; }
            case PROTECT -> { return fights ? FIGHT : WARD; }
            default -> { }
        }
        WingmanSquad s = WingmanSquad.of(w);
        if (!fights) {
            Job.Kind does = s == null || w.duty.holdFire() ? Job.Kind.ESCORT : s.ally(w).job().kind();
            if (w.mode() == WingmanMode.AUTO) switch (does) {
                case CATCH, TOW -> { return CATCH; }
                case FEED -> { return FEED; }
                case PICKET -> { return PICKET; }
                default -> { }
            }
            return w.mode() == WingmanMode.CLOSE ? CLOSE : does == Job.Kind.SEARCH ? SEARCH : does == Job.Kind.GUARD ? GUARD : FOLLOW;
        }
        if (t == w.targeting.assist()) return ASSIST;
        if (w.slots.waiting()) return WAIT;
        if (t instanceof Mob m && m.getTarget() == owner || t == owner.getLastHurtByMob() || t instanceof Creeper && t.distanceToSqr(owner) < 49) return PROTECT;
        if (s != null && t == s.call()) return CALLED;
        return s != null && s.ally(w).job().kind() == Job.Kind.RELIEVE ? ASSIST : FIGHT;
    }
}
