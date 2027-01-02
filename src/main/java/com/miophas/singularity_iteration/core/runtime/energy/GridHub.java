// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;

/**
 * 0.1.11.477: a cabinet of a substation. The same face takes energy from its line and gives energy to it; what it does in a tick
 * says {@link HubRule}. It senses the voltage of its line before it sends, so its packets never burn anything, and it takes
 * every voltage. Not a public API: the interface may change with the energy engine.
 */
public interface GridHub {
    /** The face of the line (bit {@code 1 << direction.ordinal()}), 0 while the cabinet is switched off. */
    int hubFaces();

    /** Equal for the cabinets of one station, 0 or more. */
    int hubStation();

    HubRule.State hubState();
}
