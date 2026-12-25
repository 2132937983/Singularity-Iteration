// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.445: what can be done with a suit of the open Armory, and if not, why. The window asks before the player presses: a key
 * that would be refused looks so and says the reason. The server decides again, by the same order of reasons
 * ({@code mio_icif_armory.summon}, {@code WingmanService.deploy}, {@code ArmoryRemoteService.returnSuit}). Pure (java.* only).
 */
public final class ArmoryAdvice {
    private ArmoryAdvice() {}

    /** A reason: a language key and what goes into it. */
    public record No(String key, Object... args) {}

    /** What the window knows. */
    public static final class Facts {
        /** The player owns the Armory; the suit flies as a Wingman. */
        public boolean owner, out;
        /** Ticks until the last call is over; pieces of the suit, armour pieces among them; ticks of repair after it was shot down. */
        public int busy, pieces, armor, repair;
        /** Pieces the player wears or holds that an Armory takes; the player's Wingmen and how many are allowed. */
        public int wearing, wingmen, wingmenMax;
        /** What is stored; what a call costs, what taking in costs. */
        public long energy, cost, home;
        public String name = "";
        /** The piece that is too worn to fly, or null. */
        @Nullable public String worn;
    }

    @Nullable
    public static No wear(Facts f) {
        if (!f.owner) return new No("message.mio_icif.armory.not_owner");
        if (f.out) return new No("message.mio_icif.hangar.out", f.name);
        if (f.busy > 0) return new No("message.mio_icif.armory.busy");
        if (f.pieces == 0) return new No("message.mio_icif.armory.empty", f.name);
        return f.energy < f.cost ? new No("message.mio_icif.armory.no_energy", f.cost, f.energy) : null;
    }

    @Nullable
    public static No sortie(Facts f) {
        if (!f.owner) return new No("message.mio_icif.armory.not_owner");
        if (f.out) return null;      // the key recalls it
        if (f.busy > 0) return new No("message.mio_icif.armory.busy");
        if (f.wingmen >= f.wingmenMax) return new No("message.mio_icif.wingman.limit", f.wingmenMax);
        if (f.armor == 0) return new No("message.mio_icif.wingman.no_armor", f.name);
        if (f.repair > 0) return new No("message.mio_icif.wingman.repairing", f.name, clock(f.repair));
        if (f.worn != null) return new No("message.mio_icif.wingman.needs_repair", f.worn);
        return f.energy < f.cost ? new No("message.mio_icif.armory.no_energy", f.cost, f.energy) : null;
    }

    @Nullable
    public static No takeIn(Facts f) {
        if (!f.owner) return new No("message.mio_icif.armory.not_owner");
        if (f.out) return new No("message.mio_icif.hangar.out", f.name);
        if (f.wearing == 0) return new No("message.mio_icif.armory.nothing_worn");
        return f.energy < f.home ? new No("message.mio_icif.armory.no_energy", f.home, f.energy) : null;
    }

    @Nullable
    public static No first(Facts f) {
        if (!f.owner) return new No("message.mio_icif.armory.not_owner");
        return f.pieces == 0 ? new No("message.mio_icif.armory.empty", f.name) : null;
    }

    /** {@code ticks} as m:ss or h:mm:ss, rounded up; dashes for a time nobody knows. */
    public static String clock(int ticks) {
        if (ticks < 0) return "--:--";
        int s = (ticks + 19) / 20;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }
}
