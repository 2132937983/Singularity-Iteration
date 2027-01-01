// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

/**
 * 0.1.11.470 (BASTION): the one answer to "where is it, can I have it, why not, and when". Every window, the wheel, the remote and the displays ask here, so they can no longer
 * say different things about the same suit. The words are in the language files: {@code armory.mio_icif.status.<name>}.
 */
public enum Status {
    READY, CHARGING, MENDING, INCOMPLETE, EMPTY, WORN, SERVING, RESERVED, COMING, GOING_HOME, SHOT_DOWN, NO_POWER, WORN_OUT, OUT_OF_REACH;

    /**
     * What is known of a suit.
     * @param awake   its store can be reached; otherwise everything else is as it was last seen
     * @param pieces  how many pieces it has, and how many it should have
     * @param served  a Wingman wears it
     * @param power   what the store has, EU; price: what the call costs
     * @param mendIn  seconds until it is mended, chargeIn: until it is full
     */
    public record Facts(boolean awake, int pieces, int of, boolean worn, boolean served, boolean shotDown, boolean reserved, boolean coming, boolean leaving, boolean broken, double charge, double least, long power, long price, int mendIn, int chargeIn) { }

    /** call: it can be called now. Not ready is no reason to refuse: a half charged suit is better than none. seconds: until the reason is gone, -1 unknown. */
    public record View(Status status, boolean call, int seconds) { }

    /** The order is the order of importance: what stops a call comes before what only delays it. */
    public static View of(Facts f) {
        if (!f.awake) return new View(OUT_OF_REACH, false, -1);
        if (f.worn) return new View(WORN, false, 0);
        if (f.shotDown) return new View(SHOT_DOWN, false, f.mendIn > 0 ? f.mendIn : -1);
        if (f.coming) return new View(COMING, false, -1);
        if (f.leaving) return new View(GOING_HOME, false, -1);
        if (f.served) return new View(SERVING, true, 0);                 // he can have it: the Wingman lands and hands it over
        if (f.reserved) return new View(RESERVED, true, 0);              // his own order goes before what the house has planned
        if (f.pieces == 0) return new View(EMPTY, false, -1);
        if (f.power < f.price) return new View(NO_POWER, false, -1);
        if (f.broken) return new View(WORN_OUT, true, f.mendIn);
        if (f.pieces < f.of) return new View(INCOMPLETE, true, -1);
        if (f.mendIn > 0) return new View(MENDING, true, f.mendIn);
        if (f.charge < f.least) return new View(CHARGING, true, f.chargeIn);
        return new View(READY, true, 0);
    }
}
