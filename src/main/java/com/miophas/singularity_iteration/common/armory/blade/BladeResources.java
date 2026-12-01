// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.233 (SlashBlade collab B1), 0.1.11.238 (R0): the rules of the collab blades' EU, on {@link BladeCore} values only
 * (no SlashBlade, no player), so the GameTests check them without SlashBlade. There is one rule: with EU the blade has its
 * slash art and its passive; without, it is an ordinary SlashBlade with SlashBlade's own slash art. Nothing is refused.
 * {@code common.compat.slashblade} calls this from SlashBlade's events.
 */
public final class BladeResources {
    private BladeResources() {}

    /** The core after paying one slash art, or null when the blade cannot pay (it uses SlashBlade's own art instead). */
    @Nullable
    public static BladeCore slashArt(BladeCore c, CollabBlade kind) {
        return pay(c, kind.saEu);
    }

    /** The core after paying one use of the passive, or null when the blade cannot pay (an ordinary hit). */
    @Nullable
    public static BladeCore passive(BladeCore c, CollabBlade kind) {
        return pay(c, kind.hitEu);
    }

    @Nullable
    private static BladeCore pay(BladeCore c, long eu) {
        return c.eu() < eu ? null : c.withEu(c.eu() - eu);
    }

    /** True when the blade can pay its slash art (a Wingman saves its art for a charged blade). */
    public static boolean affordable(BladeCore c, CollabBlade kind) {
        return c.eu() >= kind.saEu;
    }

    /** True when the passive works. */
    public static boolean powered(BladeCore c, CollabBlade kind) {
        return c.eu() >= kind.hitEu;
    }

    /**
     * 0.1.11.244: the wear a blade takes of {@code amount}. With EU the nanobots and fields keep the edge whole: none. Half
     * of its durability or more at once is the price of a super art, which is always paid.
     */
    public static int wear(BladeCore c, CollabBlade kind, int amount, int maxDamage) {
        return powered(c, kind) && amount < maxDamage / 2 ? 0 : amount;
    }

    /** True when the HUD shows the blade's EU. */
    public static boolean low(BladeCore c, CollabBlade kind) {
        return c.eu() < kind.euMax * CollabBlade.LOW;
    }

    /** EU the blade can still take. */
    public static long room(BladeCore c, CollabBlade kind) {
        return Math.max(0, kind.euMax - c.eu());
    }

    /**
     * EU the worn suit gives the blade each {@link CollabBlade#CHARGE_INTERVAL}: a full charge takes
     * {@link CollabBlade#CHARGE_STEPS} of them, and the suit keeps {@link CollabBlade#SUIT_RESERVE} of its capacity.
     */
    public static long suitCharge(BladeCore c, CollabBlade kind, long suitStored, long suitCapacity) {
        long spare = suitStored - (long) Math.ceil(suitCapacity * CollabBlade.SUIT_RESERVE);
        return Math.max(0, Math.min(spare, Math.min(room(c, kind), kind.euMax / CollabBlade.CHARGE_STEPS)));
    }
}
