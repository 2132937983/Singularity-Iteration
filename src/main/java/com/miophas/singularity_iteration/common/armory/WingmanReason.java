// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Ally;
import com.miophas.singularity_iteration.common.armory.mind.Job;
import java.util.Locale;

/**
 * 0.1.11.445: the second line of a Wingman's card: why it does what it does ({@link WingmanIntent}), or why it does not do what its
 * owner may wait for. Read off its state when the squad view is made. The word for it is short, for there is a fight going on.
 */
public enum WingmanReason {
    NONE,
    // why this one: the reason that weighed most in the squad's plan
    CALLED, FUSE, AT_YOU, STRUCK_YOU, AT_MATE, AT_ME, ARCHER, WEAK, NEAR, BOSS, LOST_SIGHT, YOU_HURT,
    // why it does not strike
    TURN, FRIEND_AHEAD, NO_SHOT, DRY, HELD_FIRE, CLOSED,
    // why it leaves, or goes round
    HURT, POWER, WORN, ORDERED, OWNER_GONE, FAULT, NO_WAY, SLOW,
    // 0.1.11.450: the owner's suit does nothing for them; its own parts are worn; it hears nobody
    BARE, BROKEN, CUT_OFF;

    private static final WingmanReason[] VALUES = values();

    public static WingmanReason byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : NONE; }

    /** True for what its owner may want to do something about. */
    public boolean bad() { return this == DRY || this == HURT || this == POWER || this == WORN || this == NO_WAY || this == FAULT || this == BROKEN || this == CUT_OFF; }

    public String key() { return "gui.mio_icif.wingman.reason." + name().toLowerCase(Locale.ROOT); }

    static WingmanReason of(WingmanEntity w, WingmanIntent intent) {
        if (w.tickCount < w.upkeep.dryUntil && intent.fights()) return DRY;
        switch (intent) {
            case HOMEWARD, LEAVING -> { return w.homeward.why; }
            case WITHDRAW -> { return HURT; }
            case WAIT -> { return TURN; }
            case DOWN, PILOTED, SWAP, RESCUE, FINISHER, CLEAN_SLATE, VIGIL, INTERCEPT, DODGE -> { return NONE; }
            default -> { }
        }
        if (w.stuck.level() >= 2) return NO_WAY;
        if (w.duty.holdFire()) return HELD_FIRE;
        if (intent.fights()) {
            if (WingmanBoss.isBoss(w.currentTarget()) && !WingmanBoss.open(w.currentTarget())) return CLOSED;
            WingmanReason held = w.combat.weaponKind() == WingmanCombat.WeaponKind.RANGED ? w.guns.held() : null;
            if (held != null) return held;
        }
        if (w.upkeep.speedStarved()) return SLOW;
        // 0.1.11.450: a part that has failed; and one that hears nobody fights for itself
        if (!w.frame.parts().linked()) return CUT_OFF;
        if (w.frame.spent()) return BROKEN;
        if (w.duty.busy() || intent == WingmanIntent.CALLED) return NONE;   // the first line says it
        WingmanSquad s = WingmanSquad.of(w);
        Ally a = s == null ? null : s.ally(w);
        return a == null ? NONE : of(a.job(), intent);
    }

    /** The word for what weighed most, unless the first line has said it. */
    static WingmanReason of(Job job, WingmanIntent intent) {
        return switch (job.why()) {
            case CALLED -> intent == WingmanIntent.CALLED ? NONE : CALLED;
            case FUSE -> FUSE;
            case AT_OWNER -> intent == WingmanIntent.PROTECT || intent == WingmanIntent.GUARD ? NONE : AT_YOU;
            case STRUCK_OWNER -> STRUCK_YOU;
            case AT_MATE -> intent == WingmanIntent.ASSIST ? NONE : AT_MATE;
            case AT_ME -> AT_ME;
            case ARCHER -> ARCHER;
            case WEAK -> WEAK;
            case NEAR -> NEAR;
            case BOSS -> BOSS;
            case LOST_SIGHT -> intent == WingmanIntent.SEARCH ? NONE : LOST_SIGHT;
            case OWNER_HURT -> YOU_HURT;
            case OWNER_BARE -> BARE;
            case MATE_FALLS, RUNS_DRY, QUIET -> NONE;                        // the first line says it
            case NOTHING, OUTNUMBERED, CROWD -> NONE;
        };
    }
}
