// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

/**
 * 0.1.11.245: how a collab blade glows. The look shows the one rule of its EU ({@link BladeResources}): with EU it glows,
 * without it is an ordinary blade. Its own slash art lights it fully to the end, also when the art took the last of its EU.
 */
public enum BladeGlow {
    OFF, IDLE, ART;

    /** {@code artTicks}: ticks since the blade's own slash art began, or negative when none is played. */
    public static BladeGlow of(BladeCore core, CollabBlade kind, long artTicks) {
        if (artTicks >= 0 && artTicks < kind.artTicks()) return ART;
        return BladeResources.powered(core, kind) ? IDLE : OFF;
    }
}
