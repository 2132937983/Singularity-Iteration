// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.Locale;

/**
 * What the owner leaves to a Wingman. 0.1.11.427 (one automatic behaviour): the three tactical modes (offensive, dispersal,
 * escort) are gone, a Wingman tells by itself whether to protect its owner, to break off or to fight ({@link WingmanDuty}).
 * The one thing left to say is "back to me". Wingmen of older saves load as {@link #AUTO}, whatever mode they had.
 */
public enum WingmanMode {
    /** Judges for itself. */
    AUTO("OFFENSIVE"),
    /** Called back: stays by its owner, stops what flies at the owner and fights only what goes for the owner or for it. */
    CLOSE("ESCORT");

    public static final WingmanMode[] VALUES = values();

    /** The name addons see ({@code ArmoryEvent.WingmanDeploy#getMode}): the one of the old mode it is nearest to. */
    public final String apiName;

    WingmanMode(String apiName) { this.apiName = apiName; }

    public static WingmanMode byId(int id) { return id == 1 ? CLOSE : AUTO; }

    public String key() { return "gui.mio_icif.wingman.mode." + name().toLowerCase(Locale.ROOT); }
}
