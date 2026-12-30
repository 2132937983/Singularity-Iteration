// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.SchemeClient;
import com.miophas.singularity_iteration.common.client.suit.SuitMotionFx;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.miophas.singularity_iteration.common.client.suit.flight.ThrustLight;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoFx;
import java.util.HashSet;
import java.util.Set;

/** Asks everything that has light to show, once a frame, in the order in which it may be left out when it gets too much. */
final class FieldSources {
    private FieldSources() {}

    private interface Source { void show(FieldFrame frame, float partial); }

    /** What failed has its error in the log once; it is asked again all the same. */
    private static final Set<String> FAILED = ClientState.perReload(new HashSet<>());

    static void collect(FieldFrame frame, float partial) {
        ask("flight", FlightLight::show, frame, partial);
        ask("thrust", ThrustLight::show, frame, partial);
        ask("motion", SuitMotionFx::show, frame, partial);
        ask("units", NanoFx::show, frame, partial);
        ask("scheme", SchemeClient::show, frame, partial);
    }

    /** One that fails takes nothing away from the others. */
    private static void ask(String name, Source source, FieldFrame frame, float partial) {
        float strength = frame.strength;
        try {
            source.show(frame, partial);
        } catch (RuntimeException e) {
            frame.strength = strength;
            if (FAILED.add(name)) Singularity_Iteration.LOGGER.error("Coherent field: {} could not show its light", name, e);
        }
    }
}
