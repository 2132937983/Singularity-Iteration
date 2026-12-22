// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;

/**
 * 0.1.11.427: what a Wingman is doing and why, in the few words its squad card shows. A Wingman that judges for itself looks
 * erratic when its owner cannot tell why it does something. Read off its state when the squad view is made, not tracked.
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
    /** Goes for the mob that hurt a squadmate. */
    ASSIST,
    /** Badly hurt, breaks off by itself. */
    WITHDRAW,
    /** Called back by the owner. */
    CLOSE;

    public static final WingmanIntent[] VALUES = values();

    /** Ticks an intercept stays on the card. */
    static final int INTERCEPT_SHOWN = 30;

    public static WingmanIntent byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : FOLLOW; }

    /** True when the card names its target. */
    public boolean named() { return this == PROTECT || this == CALLED || this == FIGHT || this == WAIT || this == ASSIST; }

    public String key() { return "gui.mio_icif.wingman.intent." + name().toLowerCase(Locale.ROOT); }

    static WingmanIntent of(WingmanEntity w, ServerPlayer owner) {
        if (w.duty.withdrawing()) return WITHDRAW;
        if (w.duty.interceptedWithin(INTERCEPT_SHOWN)) return INTERCEPT;
        LivingEntity t = w.currentTarget();
        if (t == null || !t.isAlive()) return w.mode() == WingmanMode.CLOSE ? CLOSE : FOLLOW;
        if (t == w.targeting.assist()) return ASSIST;
        if (w.slots.waiting()) return WAIT;
        if (t instanceof Mob m && m.getTarget() == owner || t == owner.getLastHurtByMob() || t instanceof Creeper && t.distanceToSqr(owner) < 49) return PROTECT;
        return t == w.targeting.call() ? CALLED : FIGHT;
    }
}
