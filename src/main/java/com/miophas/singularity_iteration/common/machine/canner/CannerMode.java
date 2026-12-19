// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.canner;

/** What the canner does. The order is saved and sent to the screen: new modes go to the end. */
public enum CannerMode {
    /** A can and food (or a fuel) make a filled can. */
    CANNING,
    /** The fluid of a container goes into the output tank. */
    EMPTY_TO_TANK,
    /** The input tank fills a container. */
    FILL_FROM_TANK,
    /** The input tank and a material make another fluid, into a container first, the rest into the output tank. */
    MIX;

    private static final CannerMode[] ALL = values();

    public static CannerMode fromId(int id) { return id >= 0 && id < ALL.length ? ALL[id] : CANNING; }

    public int getId() { return ordinal(); }

    public CannerMode next() { return ALL[(ordinal() + 1) % ALL.length]; }
}
