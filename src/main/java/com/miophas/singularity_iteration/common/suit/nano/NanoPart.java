// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.nano;

import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.rule.UnitLineage;

/**
 * What a nano unit brought into the unit that took it over (0.1.11.447). The switch a server had for the old unit keeps its name in
 * the common config and still turns off this part alone, so an effect that a server had banned does not come back with the merge.
 */
public enum NanoPart {
    JAMMER, THERMAL_CAMO, GECKO_SETAE, HEAT_SINK_FINS, HYDROPHOBIC, KINETIC_GENERATOR, SOLAR_SKIN;

    public static final NanoPart[] VALUES = values();

    /** The id of the old unit. */
    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    /** The unit it is a part of now. */
    public final SuitModuleType unit = SuitModuleType.byId(UnitLineage.current(id));

    public boolean enabled() { return NanoConfig.enabled(this); }
}
