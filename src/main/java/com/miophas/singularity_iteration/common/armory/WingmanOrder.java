// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.Locale;

/**
 * Orders of the quantum command (0.1.10.2). An order overrides the tactical mode of a Wingman
 * until the owner gives "form up". An anchored order (move, hold, suppress) frees the Wingman from
 * the owner leash: it guards its order point instead, at any distance in the owner's dimension.
 */
public enum WingmanOrder {
    /** No order: the tactical mode applies (the Wingman flies with the owner). */
    NONE,
    /** Fly to the point, then hold it: engage the hostile creatures that come near the point. */
    MOVE,
    /** Hold the point (or the place where the order found the Wingman) and engage what comes near. */
    HOLD,
    /** Patrol a ring above the point and engage every hostile creature in the area. */
    SUPPRESS,
    /** Attack one creature until it is down, wherever it goes in the dimension; then back to the order before it, or form up. */
    FOCUS,
    /** 0.1.11.445: keep by a friend (another player, a pet, a villager) as by the owner, wherever they go in the dimension. */
    PROTECT;

    public static final WingmanOrder[] VALUES = values();

    public static WingmanOrder byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : NONE;
    }

    /** True for the orders that keep the Wingman at a point. */
    public boolean anchored() {
        return this == MOVE || this == HOLD || this == SUPPRESS;
    }

    public String key() {
        return "gui.mio_icif.wingman.order." + name().toLowerCase(Locale.ROOT);
    }
}
