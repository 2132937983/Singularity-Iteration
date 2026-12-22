// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import com.miophas.singularity_iteration.common.client.suit.SuitMotionFx;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoFx;

/** Asks everything that has light to show, once a frame, in the order in which it may be left out when it gets too much. */
final class FieldSources {
    private FieldSources() {}

    static void collect(FieldFrame frame, float partial) {
        FlightLight.show(frame, partial);
        SuitMotionFx.show(frame, partial);
        NanoFx.show(frame, partial);
    }
}
